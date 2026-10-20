package com.subguard.service;

import com.subguard.exception.BudgetExceededException;
import com.subguard.exception.InvalidAmountException;
import com.subguard.model.AnnualSubscription;
import com.subguard.model.BillingCycle;
import com.subguard.model.Category;
import com.subguard.model.Currency;
import com.subguard.model.FinancialRecord;
import com.subguard.model.MonthlySubscription;
import com.subguard.model.OneTimeExpense;
import com.subguard.model.ServicePreset;
import com.subguard.model.Subscription;
import com.subguard.pattern.observer.BudgetObserver;
import com.subguard.pattern.strategy.ExchangeRateProvider;
import com.subguard.repository.Repository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Çekirdek iş mantığını, çok biçimli bütçe hesaplamalarını, Stream API analizlerini,
 * kur riski / hesap dağılımlarını, akıllı tasarruf önerilerini ve Observer bildirimlerini yöneten servis sınıfı.
 */
public class BudgetAnalysisService {
    private final Repository<FinancialRecord, String> repository;
    private ExchangeRateProvider exchangeRateProvider;
    private BigDecimal monthlyBudgetLimitTRY;
    private final List<BudgetObserver> observers = new ArrayList<>();

    /**
     * Aylık abonelikten yıllık plana geçiş tasarruf önerisi modeli.
     */
    public record SavingsRecommendation(
            MonthlySubscription subscription,
            BigDecimal currentAnnualCostTRY,
            BigDecimal discountedAnnualCostTRY,
            BigDecimal estimatedAnnualSavingsTRY,
            BigDecimal suggestedDiscountPercent
    ) {
    }

    /**
     * Aynı kategoride birden fazla aktif abonelik bulunduğunda üretilen çakışma uyarısı modeli.
     */
    public record CategoryOverlapWarning(
            Category category,
            List<Subscription> activeSubscriptions,
            BigDecimal totalCategoryMonthlyCostTRY
    ) {
    }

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

    /**
     * Uygulama açılışında katalogdaki güncel abonelik ücretlerini mevcut abonelik kayıtlarıyla senkronize eder.
     *
     * @return Fiyatı güncellenen abonelik adedi
     */
    public int syncSubscriptionCatalogPrices() {
        int updatedCount = 0;
        for (FinancialRecord record : repository.findAll()) {
            if (record instanceof Subscription sub) {
                ServicePreset preset = ServiceTemplateCatalog.findMatchingPreset(sub.getTitle());
                if (preset != null && preset.getDefaultAmount() != null) {
                    if (sub.getBaseAmount().compareTo(preset.getDefaultAmount()) != 0) {
                        sub.setBaseAmount(preset.getDefaultAmount());
                        repository.save(sub);
                        updatedCount++;
                    }
                }
            }
        }
        if (updatedCount > 0) {
            notifyExchangeRatesUpdated();
        }
        return updatedCount;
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

    /**
     * Aylık harcamaların orijinal para birimine göre TL karşılığı dağılımını hesaplar (Kur Riski Analizi).
     */
    public Map<Currency, BigDecimal> getCurrencyExposureInTRY() {
        Map<Currency, BigDecimal> exposure = new EnumMap<>(Currency.class);
        for (FinancialRecord record : repository.findAll()) {
            BigDecimal monthlyCost = record.calculateMonthlyCostInTRY(exchangeRateProvider);
            if (monthlyCost.compareTo(BigDecimal.ZERO) > 0) {
                exposure.merge(record.getCurrency(), monthlyCost, BigDecimal::add);
            }
        }
        return exposure;
    }

    /**
     * Toplam aylık gider içinde döviz (USD, EUR, GBP) cinsinden olan harcamaların yüzdesini döndürür.
     */
    public BigDecimal getForeignCurrencySharePercent() {
        BigDecimal total = calculateTotalMonthlyCostInTRY();
        if (total.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        }
        Map<Currency, BigDecimal> exposure = getCurrencyExposureInTRY();
        BigDecimal tryAmount = exposure.getOrDefault(Currency.TRY, BigDecimal.ZERO);
        BigDecimal fxAmount = total.subtract(tryAmount).max(BigDecimal.ZERO);
        return fxAmount.multiply(new BigDecimal("100")).divide(total, 1, RoundingMode.HALF_UP);
    }

    /**
     * Bağlı e-posta hesabı veya satıcı bazında aylık TL maliyet dağılımını hesaplar.
     */
    public Map<String, BigDecimal> getAccountBreakdownInTRY() {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        for (FinancialRecord record : repository.findAll()) {
            BigDecimal monthlyCost = record.calculateMonthlyCostInTRY(exchangeRateProvider);
            if (monthlyCost.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            String account = "Genel";
            if (record instanceof Subscription sub) {
                account = (sub.getAssociatedEmail() == null || sub.getAssociatedEmail().isBlank())
                        ? "Belirtilmedi" : sub.getAssociatedEmail();
            } else if (record instanceof OneTimeExpense exp) {
                account = (exp.getVendor() == null || exp.getVendor().isBlank())
                        ? "Genel Satıcı" : exp.getVendor();
            }
            map.merge(account, monthlyCost, BigDecimal::add);
        }
        return map.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (a, b) -> a,
                        LinkedHashMap::new
                ));
    }

    /**
     * Aktif aylık abonelikleri analiz ederek yıllık plana (%17 / 2 ay ücretsiz standart indirimle)
     * geçildiğinde elde edilecek yıllık TL tasarruf önerilerini döndürür.
     */
    public List<SavingsRecommendation> getAnnualSwitchRecommendations() {
        BigDecimal suggestedDiscount = new BigDecimal("17");
        BigDecimal discountMultiplier = new BigDecimal("0.83");
        List<SavingsRecommendation> list = new ArrayList<>();

        for (FinancialRecord record : repository.findAll()) {
            if (record instanceof MonthlySubscription monthly && monthly.isActive()) {
                BigDecimal monthlyTRY = monthly.calculateMonthlyCostInTRY(exchangeRateProvider);
                BigDecimal currentAnnualTRY = monthlyTRY.multiply(new BigDecimal("12")).setScale(2, RoundingMode.HALF_UP);
                BigDecimal discountedAnnualTRY = currentAnnualTRY.multiply(discountMultiplier).setScale(2, RoundingMode.HALF_UP);
                BigDecimal savingsTRY = currentAnnualTRY.subtract(discountedAnnualTRY).setScale(2, RoundingMode.HALF_UP);
                if (savingsTRY.compareTo(BigDecimal.ZERO) > 0) {
                    list.add(new SavingsRecommendation(
                            monthly, currentAnnualTRY, discountedAnnualTRY, savingsTRY, suggestedDiscount
                    ));
                }
            }
        }
        list.sort(Comparator.comparing(SavingsRecommendation::estimatedAnnualSavingsTRY).reversed());
        return list;
    }

    /**
     * Aynı kategoride 2 veya daha fazla aktif abonelik varsa çakışma uyarılarını döndürür.
     */
    public List<CategoryOverlapWarning> getDuplicateCategoryWarnings() {
        Map<Category, List<Subscription>> grouped = new EnumMap<>(Category.class);
        for (FinancialRecord record : repository.findAll()) {
            if (record instanceof Subscription sub && sub.isActive()) {
                grouped.computeIfAbsent(sub.getCategory(), k -> new ArrayList<>()).add(sub);
            }
        }

        List<CategoryOverlapWarning> warnings = new ArrayList<>();
        for (Map.Entry<Category, List<Subscription>> entry : grouped.entrySet()) {
            if (entry.getValue().size() >= 2) {
                BigDecimal sum = entry.getValue().stream()
                        .map(s -> s.calculateMonthlyCostInTRY(exchangeRateProvider))
                        .reduce(BigDecimal.ZERO, BigDecimal::add)
                        .setScale(2, RoundingMode.HALF_UP);
                warnings.add(new CategoryOverlapWarning(entry.getKey(), entry.getValue(), sum));
            }
        }
        warnings.sort(Comparator.comparing(CategoryOverlapWarning::totalCategoryMonthlyCostTRY).reversed());
        return warnings;
    }

    /**
     * Bir aylık aboneliği ID'sini ve ek meta verilerini koruyarak indirimli yıllık aboneliğe dönüştürür.
     */
    public AnnualSubscription convertMonthlyToAnnualWithDiscount(MonthlySubscription monthly, BigDecimal discountPercent) {
        BigDecimal annualBase = monthly.getBaseAmount().multiply(new BigDecimal("12")).setScale(2, RoundingMode.HALF_UP);
        AnnualSubscription annual = new AnnualSubscription(
                monthly.getId(),
                monthly.getTitle(),
                annualBase,
                monthly.getCurrency(),
                monthly.getCategory(),
                monthly.getCreatedAt(),
                monthly.getBillingStartDate(),
                monthly.isActive(),
                monthly.getAssociatedEmail(),
                discountPercent
        );
        annual.copyExtendedMetadataFrom(monthly);
        updateRecord(annual);
        return annual;
    }

    /**
     * İptal planı / hatırlatıcısı oluşturulmuş abonelikleri döndürür.
     */
    public List<Subscription> getPlannedCancellations() {
        return repository.findAll().stream()
                .filter(Subscription.class::isInstance)
                .map(Subscription.class::cast)
                .filter(Subscription::isCancellationPlanned)
                .sorted(Comparator.comparing(sub ->
                        sub.getPlannedCancellationDate() != null
                                ? sub.getPlannedCancellationDate()
                                : sub.getNextBillingDate(LocalDate.now())))
                .collect(Collectors.toList());
    }

    /**
     * Şirket Yönetimi modu için departman / ekip bazlı aylık TL maliyet dağılımını döndürür.
     */
    public Map<String, BigDecimal> getDepartmentBreakdownInTRY() {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        for (FinancialRecord record : repository.findAll()) {
            BigDecimal monthlyCost = record.calculateMonthlyCostInTRY(exchangeRateProvider);
            if (monthlyCost.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            String dept = (record.getDepartment() == null || record.getDepartment().isBlank())
                    ? "Genel" : record.getDepartment();
            map.merge(dept, monthlyCost, BigDecimal::add);
        }
        return map.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (a, b) -> a,
                        LinkedHashMap::new
                ));
    }

    public int getTotalLicenseSeats() {
        return repository.findAll().stream()
                .filter(Subscription.class::isInstance)
                .map(Subscription.class::cast)
                .filter(Subscription::isActive)
                .mapToInt(Subscription::getLicenseTotalSeats)
                .sum();
    }

    public int getUsedLicenseSeats() {
        return repository.findAll().stream()
                .filter(Subscription.class::isInstance)
                .map(Subscription.class::cast)
                .filter(Subscription::isActive)
                .mapToInt(Subscription::getLicenseUsedSeats)
                .sum();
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
        return searchRecords(keyword, categoryFilter, null);
    }

    public List<FinancialRecord> searchRecords(String keyword, Category categoryFilter, String statusFilter) {
        String query = (keyword == null) ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        String allLabel = com.subguard.util.I18n.t("filter.all.statuses", "Tümü");
        String activeLabel = com.subguard.util.I18n.t("status.active", "Aktif");
        String pausedLabel = com.subguard.util.I18n.t("status.paused", "Pasif");
        String cancelLabel = com.subguard.util.I18n.t("status.cancel.planned", "İptal Planlandı");
        String oneTimeLabel = com.subguard.util.I18n.t("status.onetime", "Tek Seferlik");

        return repository.findAll().stream()
                .filter(record -> categoryFilter == null || record.getCategory() == categoryFilter)
                .filter(record -> {
                    if (statusFilter == null || statusFilter.isBlank()
                            || statusFilter.equalsIgnoreCase(allLabel)
                            || "TÜMÜ".equalsIgnoreCase(statusFilter)
                            || "ALL".equalsIgnoreCase(statusFilter)) {
                        return true;
                    }
                    if (statusFilter.equalsIgnoreCase(activeLabel)
                            || "AKTİF".equalsIgnoreCase(statusFilter)
                            || "ACTIVE".equalsIgnoreCase(statusFilter)) {
                        return (record instanceof Subscription sub) && sub.isActive();
                    }
                    if (statusFilter.equalsIgnoreCase(pausedLabel)
                            || "PASİF".equalsIgnoreCase(statusFilter)
                            || "PAUSED".equalsIgnoreCase(statusFilter)) {
                        return (record instanceof Subscription sub) && !sub.isActive();
                    }
                    if (statusFilter.equalsIgnoreCase(cancelLabel)
                            || statusFilter.toUpperCase(Locale.ROOT).contains("İPTAL")
                            || statusFilter.toUpperCase(Locale.ROOT).contains("CANCEL")) {
                        return (record instanceof Subscription sub) && sub.isCancellationPlanned();
                    }
                    if (statusFilter.equalsIgnoreCase(oneTimeLabel)
                            || "TEK SEFERLİK".equalsIgnoreCase(statusFilter)
                            || "ONE-TIME".equalsIgnoreCase(statusFilter)) {
                        return record instanceof OneTimeExpense;
                    }
                    return true;
                })
                .filter(record -> {
                    if (query.isEmpty()) {
                        return true;
                    }
                    boolean titleMatch = record.getTitle().toLowerCase(Locale.ROOT).contains(query);
                    boolean deptMatch = record.getDepartment() != null
                            && record.getDepartment().toLowerCase(Locale.ROOT).contains(query);
                    boolean emailOrVendorMatch = false;
                    if (record instanceof Subscription sub) {
                        emailOrVendorMatch = sub.getAssociatedEmail().toLowerCase(Locale.ROOT).contains(query);
                    } else if (record instanceof OneTimeExpense exp) {
                        emailOrVendorMatch = exp.getVendor().toLowerCase(Locale.ROOT).contains(query);
                    }
                    return titleMatch || deptMatch || emailOrVendorMatch;
                })
                .collect(Collectors.toList());
    }

    /**
     * Şirket çalışma alanında önceki sürümlerden kalmış olabilecek öğrenci ("Öğrenci" / "ogrenci@")
     * kayıtlarını kurumsal kayıtlara dönüştürür veya temizler.
     */
    public void sanitizeCompanyStudentRecords(String companyFallbackEmail) {
        String cleanEmail = (companyFallbackEmail == null || companyFallbackEmail.isBlank())
                ? "finans@sirket.com" : companyFallbackEmail;
        for (FinancialRecord record : new ArrayList<>(repository.findAll())) {
            String titleLower = record.getTitle() == null ? "" : record.getTitle().toLowerCase(Locale.ROOT);
            if (titleLower.contains("öğrenci") || titleLower.contains("ogrenci") || titleLower.contains("student")) {
                repository.deleteById(record.getId());
                continue;
            }
            if (record instanceof Subscription sub && sub.getAssociatedEmail() != null) {
                String mailLower = sub.getAssociatedEmail().toLowerCase(Locale.ROOT);
                if (mailLower.contains("ogrenci@") || mailLower.contains("marmara.edu")) {
                    sub.setAssociatedEmail(cleanEmail);
                    repository.save(sub);
                }
            }
        }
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

    public double calculateMonthlyFixedBurnRateInTRY(List<FinancialRecord> records) {
        return calculateTotalMonthlyCostInTRY().doubleValue();
    }

    public double calculateAnnualizedSubscriptionCostInTRY(List<FinancialRecord> records) {
        return calculateAnnualProjectionInTRY().doubleValue();
    }

    public List<Subscription> getUpcomingRenewals(List<FinancialRecord> records, int withinDays) {
        return getUpcomingSubscriptions(LocalDate.now(), withinDays);
    }

    public List<Subscription> getPlannedCancellations(List<FinancialRecord> records) {
        return getPlannedCancellations();
    }

    public Map<Category, Double> getSpendingBreakdownByCategoryInTRY(List<FinancialRecord> records) {
        Map<Category, Double> map = new EnumMap<>(Category.class);
        getCategoryBreakdownInTRY().forEach((k, v) -> map.put(k, v.doubleValue()));
        return map;
    }
}
