package tr.edu.marmara.blm2005.subguard.service;

import tr.edu.marmara.blm2005.subguard.exception.BudgetExceededException;
import tr.edu.marmara.blm2005.subguard.exception.InvalidAmountException;
import tr.edu.marmara.blm2005.subguard.model.Category;
import tr.edu.marmara.blm2005.subguard.model.FinancialRecord;
import tr.edu.marmara.blm2005.subguard.model.OneTimeExpense;
import tr.edu.marmara.blm2005.subguard.model.Subscription;
import tr.edu.marmara.blm2005.subguard.pattern.observer.BudgetObserver;
import tr.edu.marmara.blm2005.subguard.pattern.strategy.ExchangeRateProvider;
import tr.edu.marmara.blm2005.subguard.repository.Repository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Çekirdek iş mantığını, çok biçimli bütçe hesaplamalarını, Stream API analizlerini
 * ve Observer bildirimlerini yöneten servis sınıfı.
 */
public class BudgetAnalysisService {
    private final Repository<FinancialRecord, String> repository;
    private ExchangeRateProvider exchangeRateProvider;
    private BigDecimal monthlyBudgetLimitTRY;
    private final List<BudgetObserver> observers = new ArrayList<>();

    public BudgetAnalysisService(Repository<FinancialRecord, String> repository,
                                 ExchangeRateProvider exchangeRateProvider,
                                 BigDecimal monthlyBudgetLimitTRY) {
        this.repository = Objects.requireNonNull(repository, "Repository boş olamaz");
        this.exchangeRateProvider = Objects.requireNonNull(exchangeRateProvider, "Kur sağlayıcı boş olamaz");
        setMonthlyBudgetLimitTRY(monthlyBudgetLimitTRY);
    }

    public void addObserver(BudgetObserver observer) {
        if (observer != null && !observers.contains(observer)) {
            observers.add(observer);
        }
    }

    public void removeObserver(BudgetObserver observer) {
        observers.remove(observer);
    }

    public FinancialRecord addRecord(FinancialRecord record) {
        FinancialRecord saved = repository.save(record);
        BigDecimal newTotal = calculateTotalMonthlyCostInTRY();

        for (BudgetObserver observer : observers) {
            observer.onRecordAdded(saved, newTotal);
        }

        notifyIfBudgetExceeded(newTotal);
        return saved;
    }

    public FinancialRecord updateRecord(FinancialRecord record) {
        FinancialRecord saved = repository.save(record);
        BigDecimal newTotal = calculateTotalMonthlyCostInTRY();

        for (BudgetObserver observer : observers) {
            observer.onRecordUpdated(saved, newTotal);
        }

        notifyIfBudgetExceeded(newTotal);
        return saved;
    }

    public void removeRecord(String id) {
        Optional<FinancialRecord> existing = repository.findById(id);
        repository.deleteById(id);
        BigDecimal newTotal = calculateTotalMonthlyCostInTRY();
        existing.ifPresent(record -> {
            for (BudgetObserver observer : observers) {
                observer.onRecordRemoved(record, newTotal);
            }
        });
    }

    public void notifyExchangeRatesUpdated() {
        BigDecimal currentTotal = calculateTotalMonthlyCostInTRY();
        for (BudgetObserver observer : observers) {
            observer.onExchangeRatesUpdated(currentTotal);
        }
        notifyIfBudgetExceeded(currentTotal);
    }

    private void notifyIfBudgetExceeded(BigDecimal currentTotal) {
        if (currentTotal.compareTo(monthlyBudgetLimitTRY) > 0) {
            BudgetExceededException ex = new BudgetExceededException(monthlyBudgetLimitTRY, currentTotal);
            for (BudgetObserver observer : observers) {
                observer.onBudgetExceeded(ex);
            }
        }
    }

    public BigDecimal calculateTotalMonthlyCostInTRY() {
        return repository.findAll().stream()
                .map(record -> record.calculateMonthlyCostInTRY(exchangeRateProvider))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal calculateRemainingBudgetInTRY() {
        return monthlyBudgetLimitTRY.subtract(calculateTotalMonthlyCostInTRY())
                .setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal calculateAnnualProjectionInTRY() {
        return calculateTotalMonthlyCostInTRY()
                .multiply(new BigDecimal("12"))
                .setScale(2, RoundingMode.HALF_UP);
    }

    public long getActiveSubscriptionCount() {
        return repository.findAll().stream()
                .filter(Subscription.class::isInstance)
                .map(Subscription.class::cast)
                .filter(Subscription::isActive)
                .count();
    }

    public void verifyBudgetCompliance() throws BudgetExceededException {
        BigDecimal total = calculateTotalMonthlyCostInTRY();
        if (total.compareTo(monthlyBudgetLimitTRY) > 0) {
            throw new BudgetExceededException(monthlyBudgetLimitTRY, total);
        }
    }

    public Map<Category, BigDecimal> getCategoryBreakdownInTRY() {
        Map<Category, BigDecimal> breakdown = new EnumMap<>(Category.class);
        for (FinancialRecord record : repository.findAll()) {
            BigDecimal monthlyCost = record.calculateMonthlyCostInTRY(exchangeRateProvider);
            if (monthlyCost.compareTo(BigDecimal.ZERO) > 0) {
                breakdown.merge(record.getCategory(), monthlyCost, BigDecimal::add);
            }
        }
        return breakdown;
    }

    public List<Subscription> getUpcomingSubscriptions(LocalDate referenceDate, int withinDays) {
        return repository.findAll().stream()
                .filter(Subscription.class::isInstance)
                .map(Subscription.class::cast)
                .filter(Subscription::isActive)
                .filter(sub -> sub.isDueWithinDays(referenceDate, withinDays))
                .sorted(Comparator.comparing(sub -> sub.getNextBillingDate(referenceDate)))
                .collect(Collectors.toList());
    }

    public List<Subscription> findSubscriptionsByEmail(String emailQuery) {
        if (emailQuery == null || emailQuery.isBlank()) {
            return Collections.emptyList();
        }
        String normalized = emailQuery.trim().toLowerCase(Locale.ROOT);
        return repository.findAll().stream()
                .filter(Subscription.class::isInstance)
                .map(Subscription.class::cast)
                .filter(sub -> sub.getAssociatedEmail().toLowerCase(Locale.ROOT).contains(normalized))
                .collect(Collectors.toList());
    }

    public List<FinancialRecord> searchRecords(String keyword, Category categoryFilter) {
        String query = (keyword == null) ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        return repository.findAll().stream()
                .filter(record -> categoryFilter == null || record.getCategory() == categoryFilter)
                .filter(record -> {
                    if (query.isEmpty()) {
                        return true;
                    }
                    boolean titleMatch = record.getTitle().toLowerCase(Locale.ROOT).contains(query);
                    boolean emailOrVendorMatch = false;
                    if (record instanceof Subscription sub) {
                        emailOrVendorMatch = sub.getAssociatedEmail().toLowerCase(Locale.ROOT).contains(query);
                    } else if (record instanceof OneTimeExpense exp) {
                        emailOrVendorMatch = exp.getVendor().toLowerCase(Locale.ROOT).contains(query);
                    }
                    return titleMatch || emailOrVendorMatch;
                })
                .collect(Collectors.toList());
    }

    public List<FinancialRecord> getAllRecords() {
        return repository.findAll();
    }

    public BigDecimal getMonthlyBudgetLimitTRY() {
        return monthlyBudgetLimitTRY;
    }

    public void setMonthlyBudgetLimitTRY(BigDecimal monthlyBudgetLimitTRY) {
        if (monthlyBudgetLimitTRY == null || monthlyBudgetLimitTRY.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidAmountException("Aylık bütçe limiti sıfırdan büyük olmalıdır", monthlyBudgetLimitTRY);
        }
        this.monthlyBudgetLimitTRY = monthlyBudgetLimitTRY.setScale(2, RoundingMode.HALF_UP);
        BigDecimal currentTotal = calculateTotalMonthlyCostInTRY();
        for (BudgetObserver observer : observers) {
            observer.onBudgetLimitChanged(this.monthlyBudgetLimitTRY, currentTotal);
        }
        notifyIfBudgetExceeded(currentTotal);
    }

    public ExchangeRateProvider getExchangeRateProvider() {
        return exchangeRateProvider;
    }

    public void setExchangeRateProvider(ExchangeRateProvider exchangeRateProvider) {
        this.exchangeRateProvider = Objects.requireNonNull(exchangeRateProvider);
    }
}
