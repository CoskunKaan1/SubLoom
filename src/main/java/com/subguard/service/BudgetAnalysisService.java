package com.subguard.service;

import com.subguard.exception.BudgetExceededException;
import com.subguard.exception.InvalidAmountException;
import com.subguard.model.*;
import com.subguard.model.Currency;
import com.subguard.model.ExecutiveReportData.IdleSeatSummary;
import com.subguard.model.ExecutiveReportData.PlannedCancellationItem;
import com.subguard.model.ExecutiveReportData.UpcomingRenewalItem;
import com.subguard.pattern.observer.BudgetObserver;
import com.subguard.pattern.strategy.ExchangeRateProvider;
import com.subguard.repository.Repository;
import com.subguard.service.ServiceTemplateCatalog.AnnualPlanMapping;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Çekirdek iş mantığını, çok biçimli ve dinamik baz para birimli (`baseCurrency`) bütçe hesaplamalarını,
 * TCMB çapraz kur dönüşümlerini, departman bütçe limitlerini, abonelik fiyat artışı analizlerini,
 * gerçek katalog verisine dayalı yıllık plan tasarruf önerilerini ve yönetici rapor verilerini yöneten servis sınıfı.
 */
public class BudgetAnalysisService {
    private static final Locale TR_LOCALE = Locale.forLanguageTag("tr-TR");
    private static final BigDecimal TWELVE = new BigDecimal("12");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    /** Fiyat artışı uyarı eşiği (%10.00) */
    public static final BigDecimal PRICE_INCREASE_WARNING_THRESHOLD = new BigDecimal("10.00");

    /** Departman bütçesi uyarı eşiği (%80.0) ve aşım eşiği (%100.0) */
    public static final BigDecimal DEPT_BUDGET_WARNING_THRESHOLD_PERCENT = new BigDecimal("80.0");
    public static final BigDecimal DEPT_BUDGET_EXCEEDED_THRESHOLD_PERCENT = new BigDecimal("100.0");

    public enum DepartmentBudgetStatus {
        NORMAL,
        WARNING,
        EXCEEDED,
        UNSET,
        UNCONFIGURED
    }

    /**
     * Aylık abonelikten yıllık plana geçiş tasarruf önerisi modeli (baz para biriminde).
     * Geriye uyumluluk için TRY isimli erişimciler baz para birimi değerlerini döndürür.
     */
    public record SavingsRecommendation(
            MonthlySubscription subscription,
            BigDecimal currentAnnualCostTRY,
            BigDecimal discountedAnnualCostTRY,
            BigDecimal estimatedAnnualSavingsTRY,
            BigDecimal suggestedDiscountPercent,
            Currency currency,
            String catalogAnnualPlanTitle
    ) {
        public SavingsRecommendation(MonthlySubscription subscription,
                                     BigDecimal currentAnnualCost,
                                     BigDecimal discountedAnnualCost,
                                     BigDecimal estimatedAnnualSavings,
                                     BigDecimal suggestedDiscountPercent) {
            this(subscription, currentAnnualCost, discountedAnnualCost, estimatedAnnualSavings,
                    suggestedDiscountPercent, Currency.TRY, "");
        }

        public BigDecimal currentAnnualCost() {
            return currentAnnualCostTRY;
        }

        public BigDecimal discountedAnnualCost() {
            return discountedAnnualCostTRY;
        }

        public BigDecimal estimatedAnnualSavings() {
            return estimatedAnnualSavingsTRY;
        }

        public BigDecimal currentAnnualCostInBaseCurrency() {
            return currentAnnualCostTRY;
        }

        public BigDecimal discountedAnnualCostInBaseCurrency() {
            return discountedAnnualCostTRY;
        }

        public BigDecimal estimatedAnnualSavingsInBaseCurrency() {
            return estimatedAnnualSavingsTRY;
        }
    }

    /**
     * Aynı kategoride birden fazla aktif abonelik bulunduğunda üretilen çakışma uyarısı modeli.
     */
    public record CategoryOverlapWarning(
            Category category,
            List<Subscription> activeSubscriptions,
            BigDecimal totalCategoryMonthlyCostTRY
    ) {
        public BigDecimal totalCategoryMonthlyCost() {
            return totalCategoryMonthlyCostTRY;
        }

        public BigDecimal totalCategoryMonthlyCostInBaseCurrency() {
            return totalCategoryMonthlyCostTRY;
        }
    }

    /**
     * Departman bazlı aylık harcama ve bütçe kullanım özeti modeli.
     */
    public record DepartmentBudgetSummary(
            String department,
            Currency currency,
            BigDecimal monthlySpend,
            BigDecimal monthlyBudgetLimit,
            BigDecimal usagePercent,
            BigDecimal remainingBudget,
            BigDecimal exceededAmount,
            DepartmentBudgetStatus status
    ) {
        public boolean hasBudgetLimit() {
            return status != DepartmentBudgetStatus.UNSET
                    && status != DepartmentBudgetStatus.UNCONFIGURED
                    && monthlyBudgetLimit != null
                    && monthlyBudgetLimit.compareTo(BigDecimal.ZERO) > 0;
        }

        public BigDecimal monthlySpendInBaseCurrency() {
            return monthlySpend;
        }

        public BigDecimal budgetLimitInBaseCurrency() {
            return monthlyBudgetLimit;
        }

        public BigDecimal remainingBudgetInBaseCurrency() {
            return remainingBudget;
        }

        public BigDecimal exceededAmountInBaseCurrency() {
            return exceededAmount;
        }
    }

    /**
     * Abonelik fiyat geçmişi ve dönem bazlı (3/6/12 ay + başlangıçtan bugüne) maliyet artışı analizi modeli.
     * Farklı para birimlerindeki geçmiş fiyatları karıştırmaz; aboneliğin kendi para biriminde analiz yapar.
     */
    public record PriceChangeAnalysis(
            String subscriptionId,
            String subscriptionTitle,
            Currency currency,
            BigDecimal initialPrice,
            BigDecimal previousPrice,
            BigDecimal currentPrice,
            BigDecimal nominalIncreaseFromPrevious,
            BigDecimal latestChangePercent,
            BigDecimal change3MonthsPercent,
            BigDecimal change6MonthsPercent,
            BigDecimal change12MonthsPercent,
            BigDecimal totalChangeFromInitialPercent,
            LocalDate lastEffectiveDate,
            boolean exceedsWarningThreshold,
            List<PriceHistoryEntry> timeline
    ) {
        public List<PriceHistoryEntry> history() {
            return timeline;
        }

        public Currency originalCurrency() {
            return currency;
        }

        public BigDecimal initialRecordedPrice() {
            return initialPrice;
        }

        public BigDecimal nominalChangeFromInitial() {
            return currentPrice.subtract(initialPrice).setScale(2, RoundingMode.HALF_UP);
        }

        public BigDecimal changeFromInitialPercent() {
            return totalChangeFromInitialPercent;
        }

        public boolean isSignificantIncreaseWarning() {
            return exceedsWarningThreshold;
        }
    }

    /**
     * Kur riski ve döviz maruziyeti özeti modeli.
     */
    public record CurrencyExposureItem(
            Currency currency,
            BigDecimal originalMonthlyAmount,
            BigDecimal baseCurrencyEquivalentMonthly,
            BigDecimal sharePercent
    ) {
    }

    public record CurrencyExposureSummary(
            Currency baseCurrency,
            Map<Currency, BigDecimal> originalMonthlyAmounts,
            Map<Currency, BigDecimal> convertedMonthlyAmountsInBaseCurrency,
            Map<Currency, BigDecimal> sharePercentByCurrency,
            BigDecimal totalMonthlyInBaseCurrency,
            BigDecimal foreignCurrencyTotalInBaseCurrency,
            BigDecimal foreignCurrencySharePercent,
            Currency highestForeignExposureCurrency,
            BigDecimal highestForeignExposureSharePercent
    ) {
        public List<CurrencyExposureItem> items() {
            List<CurrencyExposureItem> list = new ArrayList<>();
            if (convertedMonthlyAmountsInBaseCurrency != null) {
                for (Map.Entry<Currency, BigDecimal> e : convertedMonthlyAmountsInBaseCurrency.entrySet()) {
                    Currency c = e.getKey();
                    BigDecimal conv = e.getValue();
                    if (conv == null || conv.compareTo(BigDecimal.ZERO) <= 0) continue;
                    BigDecimal orig = originalMonthlyAmounts != null
                            ? originalMonthlyAmounts.getOrDefault(c, BigDecimal.ZERO)
                            : BigDecimal.ZERO;
                    BigDecimal pct = sharePercentByCurrency != null
                            ? sharePercentByCurrency.getOrDefault(c, BigDecimal.ZERO)
                            : BigDecimal.ZERO;
                    list.add(new CurrencyExposureItem(c, orig, conv, pct));
                }
            }
            list.sort(Comparator.comparing(CurrencyExposureItem::baseCurrencyEquivalentMonthly).reversed());
            return list;
        }

        public Currency highestForeignCurrency() {
            return highestForeignExposureCurrency;
        }

        public BigDecimal highestForeignSharePercent() {
            return highestForeignExposureSharePercent;
        }

        public BigDecimal totalForeignMonthlyInBaseCurrency() {
            return foreignCurrencyTotalInBaseCurrency;
        }
    }

    private final Repository<FinancialRecord, String> repository;
    private ExchangeRateProvider exchangeRateProvider;
    private CurrencyConversionService currencyConversionService;
    private BigDecimal monthlyBudgetLimitTRY;
    private Currency baseCurrency = Currency.TRY;
    private final List<BudgetObserver> observers = new ArrayList<>();

    public BudgetAnalysisService(Repository<FinancialRecord, String> repository,
                                 ExchangeRateProvider exchangeRateProvider) {
        this(repository, exchangeRateProvider, new BigDecimal("50000.00"), Currency.TRY);
    }

    public BudgetAnalysisService(Repository<FinancialRecord, String> repository,
                                 ExchangeRateProvider exchangeRateProvider,
                                 BigDecimal monthlyBudgetLimit) {
        this(repository, exchangeRateProvider, monthlyBudgetLimit, Currency.TRY);
    }

    public BudgetAnalysisService(Repository<FinancialRecord, String> repository,
                                 ExchangeRateProvider exchangeRateProvider,
                                 BigDecimal monthlyBudgetLimit,
                                 Currency baseCurrency) {
        this.repository = Objects.requireNonNull(repository, "Repository boş olamaz");
        this.exchangeRateProvider = Objects.requireNonNull(exchangeRateProvider, "Kur sağlayıcı boş olamaz");
        this.currencyConversionService = new CurrencyConversionService(this.exchangeRateProvider);
        this.baseCurrency = baseCurrency == null ? Currency.TRY : baseCurrency;
        setMonthlyBudgetLimitTRY(monthlyBudgetLimit);
    }

    public Currency getBaseCurrency() {
        return baseCurrency;
    }

    /**
     * Kullanıcının baz para birimini günceller. Mevcut aboneliklerin orijinal para birimini değiştirmez;
     * yalnızca analiz, grafik ve özet hesaplamalarını yeni baz para birimine göre yeniden hesaplar.
     */
    public void setBaseCurrency(Currency newBaseCurrency) {
        Currency target = Objects.requireNonNull(newBaseCurrency, "Baz para birimi boş olamaz");
        if (this.baseCurrency != target) {
            if (this.monthlyBudgetLimitTRY != null && this.monthlyBudgetLimitTRY.compareTo(BigDecimal.ZERO) > 0
                    && this.monthlyBudgetLimitTRY.compareTo(new BigDecimal("999999999.00")) < 0
                    && currencyConversionService.isRateAvailable(this.baseCurrency)
                    && currencyConversionService.isRateAvailable(target)) {
                this.monthlyBudgetLimitTRY = currencyConversionService.convert(
                        this.monthlyBudgetLimitTRY, this.baseCurrency, target);
            }
            this.baseCurrency = target;
            notifyExchangeRatesUpdated();
        }
    }

    public CurrencyConversionService getCurrencyConversionService() {
        return currencyConversionService;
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
        repository.saveAuditLog(new AuditLogEntry(
                saved.getWorkspaceId(),
                "KAYIT_EKLENDI",
                saved.getTitle(),
                saved.getBaseAmount().toPlainString() + " " + saved.getCurrency().name() + " (" + saved.getDepartment() + ")"
        ));
        BigDecimal newTotal = calculateTotalMonthlyCostInBaseCurrency();

        for (BudgetObserver observer : observers) {
            observer.onRecordAdded(saved, newTotal);
        }

        notifyIfBudgetExceeded(newTotal);
        return saved;
    }

    public FinancialRecord updateRecord(FinancialRecord record) {
        FinancialRecord saved = repository.save(record);
        repository.saveAuditLog(new AuditLogEntry(
                saved.getWorkspaceId(),
                "KAYIT_GUNCELLENDI",
                saved.getTitle(),
                saved.getBaseAmount().toPlainString() + " " + saved.getCurrency().name() + " (" + saved.getDepartment() + ")"
        ));
        BigDecimal newTotal = calculateTotalMonthlyCostInBaseCurrency();

        for (BudgetObserver observer : observers) {
            observer.onRecordUpdated(saved, newTotal);
        }

        notifyIfBudgetExceeded(newTotal);
        return saved;
    }

    public void removeRecord(String id) {
        Optional<FinancialRecord> existing = repository.findById(id);
        repository.deleteById(id);
        existing.ifPresent(r -> repository.saveAuditLog(new AuditLogEntry(
                r.getWorkspaceId(),
                "KAYIT_SILINDI",
                r.getTitle(),
                "ID: " + r.getId()
        )));
        BigDecimal newTotal = calculateTotalMonthlyCostInBaseCurrency();
        existing.ifPresent(record -> {
            for (BudgetObserver observer : observers) {
                observer.onRecordRemoved(record, newTotal);
            }
        });
    }

    public void notifyExchangeRatesUpdated() {
        BigDecimal currentTotal = calculateTotalMonthlyCostInBaseCurrency();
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

    private List<FinancialRecord> resolveRecords(List<FinancialRecord> records) {
        return records != null ? records : repository.findAll();
    }

    /**
     * Tek bir kaydın aylık maliyetini aktif baz para biriminde (`baseCurrency`) hesaplar.
     */
    public BigDecimal calculateRecordMonthlyCostInBaseCurrency(FinancialRecord record) {
        return calculateRecordMonthlyCost(record, baseCurrency);
    }

    /**
     * Tek bir kaydın aylık maliyetini belirtilen hedef para biriminde hesaplar.
     */
    public BigDecimal calculateRecordMonthlyCost(FinancialRecord record, Currency targetCurrency) {
        if (record == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        Currency target = targetCurrency == null ? baseCurrency : targetCurrency;
        if (record instanceof MonthlySubscription monthly) {
            if (!monthly.isActive()) {
                return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            }
            return currencyConversionService.convert(monthly.getBaseAmount(), monthly.getCurrency(), target);
        }
        if (record instanceof AnnualSubscription annual) {
            if (!annual.isActive()) {
                return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            }
            BigDecimal annualInTarget = currencyConversionService.convert(
                    annual.getEffectiveAnnualAmount(), annual.getCurrency(), target);
            return annualInTarget.divide(TWELVE, 2, RoundingMode.HALF_UP);
        }
        if (record instanceof OneTimeExpense expense) {
            if (YearMonth.from(expense.getPurchaseDate()).equals(YearMonth.now())) {
                return currencyConversionService.convert(expense.getBaseAmount(), expense.getCurrency(), target);
            }
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return record.calculateMonthlyCost(exchangeRateProvider, target);
    }

    public BigDecimal calculateTotalMonthlyCostInBaseCurrency() {
        return calculateTotalMonthlyCost(repository.findAll(), baseCurrency);
    }

    public BigDecimal calculateTotalMonthlyCost(Currency targetCurrency) {
        return calculateTotalMonthlyCost(repository.findAll(), targetCurrency);
    }

    public BigDecimal calculateTotalMonthlyCostInTRY() {
        return calculateTotalMonthlyCost(repository.findAll(), baseCurrency);
    }

    private BigDecimal calculateTotalMonthlyCost(List<FinancialRecord> records, Currency targetCurrency) {
        Currency target = targetCurrency == null ? baseCurrency : targetCurrency;
        return resolveRecords(records).stream()
                .map(record -> calculateRecordMonthlyCost(record, target))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal calculateRemainingBudgetInBaseCurrency() {
        return monthlyBudgetLimitTRY.subtract(calculateTotalMonthlyCostInBaseCurrency())
                .setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal calculateRemainingBudgetInTRY() {
        return calculateRemainingBudgetInBaseCurrency();
    }

    public BigDecimal calculateAnnualProjectionInBaseCurrency() {
        return calculateAnnualProjection(repository.findAll(), baseCurrency);
    }

    public BigDecimal calculateAnnualProjection(Currency targetCurrency) {
        return calculateAnnualProjection(repository.findAll(), targetCurrency);
    }

    public BigDecimal calculateAnnualProjectionInTRY() {
        return calculateAnnualProjection(repository.findAll(), baseCurrency);
    }

    private BigDecimal calculateAnnualProjection(List<FinancialRecord> records, Currency targetCurrency) {
        Currency target = targetCurrency == null ? baseCurrency : targetCurrency;
        return resolveRecords(records).stream().map(record -> {
            if (record instanceof AnnualSubscription annual) {
                return annual.isActive()
                        ? currencyConversionService.convert(annual.getEffectiveAnnualAmount(), annual.getCurrency(), target)
                        : BigDecimal.ZERO;
            }
            BigDecimal monthly = calculateRecordMonthlyCost(record, target);
            return record instanceof Subscription ? monthly.multiply(TWELVE) : monthly;
        }).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
    }

    public long getActiveSubscriptionCount() {
        return repository.findAll().stream()
                .filter(Subscription.class::isInstance)
                .map(Subscription.class::cast)
                .filter(Subscription::isActive)
                .count();
    }

    public void verifyBudgetCompliance() throws BudgetExceededException {
        BigDecimal total = calculateTotalMonthlyCostInBaseCurrency();
        if (total.compareTo(monthlyBudgetLimitTRY) > 0) {
            throw new BudgetExceededException(monthlyBudgetLimitTRY, total);
        }
    }

    @Deprecated
    public int syncSubscriptionCatalogPrices() {
        return 0;
    }

    public List<FinancialRecord> loadOptionalDemoSubscriptions(AccountType accountType, String associatedEmail) {
        List<ServicePreset> presets = ServiceTemplateCatalog.getPresetsForAccountType(
                accountType == null ? AccountType.PERSONAL : accountType
        );
        String email = (associatedEmail == null || associatedEmail.isBlank()) ? "demo@subloom.local" : associatedEmail.trim();
        List<FinancialRecord> created = new ArrayList<>();
        int limit = Math.min(3, presets.size());
        for (int i = 0; i < limit; i++) {
            Subscription sub = presets.get(i).createSubscriptionInstance(LocalDate.now().minusDays(i * 5L), email);
            created.add(addRecord(sub));
        }
        return created;
    }

    public Map<Category, BigDecimal> getCategoryBreakdownInBaseCurrency() {
        return getCategoryBreakdown(repository.findAll(), baseCurrency);
    }

    public Map<Category, BigDecimal> getCategoryBreakdownInTRY() {
        return getCategoryBreakdown(repository.findAll(), baseCurrency);
    }

    private Map<Category, BigDecimal> getCategoryBreakdown(List<FinancialRecord> records, Currency targetCurrency) {
        Currency target = targetCurrency == null ? baseCurrency : targetCurrency;
        Map<Category, BigDecimal> breakdown = new EnumMap<>(Category.class);
        for (FinancialRecord record : resolveRecords(records)) {
            BigDecimal monthlyCost = calculateRecordMonthlyCost(record, target);
            if (monthlyCost.compareTo(BigDecimal.ZERO) > 0) {
                breakdown.merge(record.getCategory(), monthlyCost, BigDecimal::add);
            }
        }
        return breakdown;
    }

    /**
     * Aylık harcamaların orijinal para birimine göre baz para birimi karşılığı dağılımını hesaplar.
     */
    public Map<Currency, BigDecimal> getCurrencyExposureInBaseCurrency() {
        Map<Currency, BigDecimal> exposure = new EnumMap<>(Currency.class);
        for (FinancialRecord record : repository.findAll()) {
            BigDecimal monthlyCost = calculateRecordMonthlyCost(record, baseCurrency);
            if (monthlyCost.compareTo(BigDecimal.ZERO) > 0) {
                exposure.merge(record.getCurrency(), monthlyCost, BigDecimal::add);
            }
        }
        return exposure;
    }

    public Map<Currency, BigDecimal> getCurrencyExposureInTRY() {
        return getCurrencyExposureInBaseCurrency();
    }

    /**
     * Orijinal para birimi yükümlülüklerini, baz para birimi karşılıklarını ve yabancı para oranlarını içeren
     * kapsamlı Kur Riski Analizi özetini üretir. Gelecek kur tahmini yapmaz; mevcut yükümlülük dağılımını gösterir.
     */
    public CurrencyExposureSummary getCurrencyExposureSummary() {
        Map<Currency, BigDecimal> originalAmounts = new EnumMap<>(Currency.class);
        Map<Currency, BigDecimal> convertedAmounts = new EnumMap<>(Currency.class);

        for (FinancialRecord record : repository.findAll()) {
            BigDecimal convertedMonthly = calculateRecordMonthlyCost(record, baseCurrency);
            if (convertedMonthly.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal origMonthly;
            if (record instanceof AnnualSubscription annual) {
                origMonthly = annual.getEffectiveAnnualAmount().divide(TWELVE, 2, RoundingMode.HALF_UP);
            } else {
                origMonthly = record.getBaseAmount().setScale(2, RoundingMode.HALF_UP);
            }
            originalAmounts.merge(record.getCurrency(), origMonthly, BigDecimal::add);
            convertedAmounts.merge(record.getCurrency(), convertedMonthly, BigDecimal::add);
        }

        BigDecimal totalBase = convertedAmounts.values().stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        Map<Currency, BigDecimal> sharePercents = new EnumMap<>(Currency.class);
        BigDecimal foreignTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        Currency highestForeignCurrency = null;
        BigDecimal highestForeignAmount = BigDecimal.ZERO;

        for (Map.Entry<Currency, BigDecimal> entry : convertedAmounts.entrySet()) {
            Currency cur = entry.getKey();
            BigDecimal val = entry.getValue();
            BigDecimal pct = totalBase.compareTo(BigDecimal.ZERO) > 0
                    ? val.multiply(HUNDRED).divide(totalBase, 1, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
            sharePercents.put(cur, pct);

            if (cur != baseCurrency) {
                foreignTotal = foreignTotal.add(val).setScale(2, RoundingMode.HALF_UP);
                if (val.compareTo(highestForeignAmount) > 0) {
                    highestForeignAmount = val;
                    highestForeignCurrency = cur;
                }
            }
        }

        BigDecimal foreignSharePct = totalBase.compareTo(BigDecimal.ZERO) > 0
                ? foreignTotal.multiply(HUNDRED).divide(totalBase, 1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);

        BigDecimal highestForeignPct = highestForeignCurrency != null
                ? sharePercents.getOrDefault(highestForeignCurrency, BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP))
                : BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);

        return new CurrencyExposureSummary(
                baseCurrency,
                originalAmounts,
                convertedAmounts,
                sharePercents,
                totalBase,
                foreignTotal,
                foreignSharePct,
                highestForeignCurrency,
                highestForeignPct
        );
    }

    /**
     * Toplam aylık gider içinde baz para birimi dışındaki yabancı para harcamalarının yüzdesini döndürür.
     */
    public BigDecimal getForeignCurrencySharePercent() {
        return getCurrencyExposureSummary().foreignCurrencySharePercent();
    }

    /**
     * Bağlı e-posta hesabı veya satıcı bazında aylık maliyet dağılımını baz para biriminde hesaplar.
     */
    public Map<String, BigDecimal> getAccountBreakdownInBaseCurrency() {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        for (FinancialRecord record : repository.findAll()) {
            BigDecimal monthlyCost = calculateRecordMonthlyCost(record, baseCurrency);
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

    public Map<String, BigDecimal> getAccountBreakdownInTRY() {
        return getAccountBreakdownInBaseCurrency();
    }

    /**
     * ServiceTemplateCatalog içinde aynı servis ve aynı paket seviyesi için gerçek yıllık plan fiyatı
     * bulunduğunda gerçek fiyat farkını ve gerçek indirim oranını hesaplar.
     * Sabit %17 varsayımı kullanılmaz; katalogda yıllık karşılığı olmayan servisler için sahte öneri üretilmez.
     */
    public List<SavingsRecommendation> getAnnualSwitchRecommendations() {
        List<SavingsRecommendation> list = new ArrayList<>();

        for (FinancialRecord record : repository.findAll()) {
            if (!(record instanceof MonthlySubscription monthly) || !monthly.isActive()) {
                continue;
            }
            Optional<AnnualPlanMapping> optMapping = ServiceTemplateCatalog.findAnnualPlanMapping(monthly);
            if (optMapping.isEmpty()) {
                continue;
            }
            AnnualPlanMapping mapping = optMapping.get();

            // Mevcut aylık planın 12 aylık maliyeti (baz para biriminde)
            BigDecimal monthlyInBase = calculateRecordMonthlyCost(monthly, baseCurrency);
            BigDecimal currentAnnualInBase = monthlyInBase.multiply(TWELVE).setScale(2, RoundingMode.HALF_UP);

            // Katalogdaki gerçek yıllık plan fiyatı üzerinden indirim oranı ve yıllık hedef maliyet
            BigDecimal realDiscountPercent = mapping.calculateRealDiscountPercent();
            BigDecimal catalogAnnualInSubCurrency;
            if (monthly.getCurrency() == mapping.currency()
                    && monthly.getBaseAmount().compareTo(mapping.referenceMonthlyAmount()) == 0) {
                catalogAnnualInSubCurrency = mapping.catalogAnnualAmount();
            } else if (monthly.getCurrency() == mapping.currency()
                    && mapping.catalogAnnualAmount().compareTo(monthly.getBaseAmount().multiply(TWELVE)) < 0
                    && monthly.getBaseAmount().subtract(mapping.referenceMonthlyAmount()).abs()
                    .compareTo(mapping.referenceMonthlyAmount().multiply(new BigDecimal("0.20"))) <= 0) {
                catalogAnnualInSubCurrency = mapping.catalogAnnualAmount();
                BigDecimal userAnnual = monthly.getBaseAmount().multiply(TWELVE);
                realDiscountPercent = userAnnual.subtract(catalogAnnualInSubCurrency)
                        .multiply(HUNDRED)
                        .divide(userAnnual, 2, RoundingMode.HALF_UP);
            } else {
                BigDecimal factor = HUNDRED.subtract(realDiscountPercent);
                catalogAnnualInSubCurrency = monthly.getBaseAmount().multiply(TWELVE)
                        .multiply(factor)
                        .divide(HUNDRED, 2, RoundingMode.HALF_UP);
            }

            BigDecimal discountedAnnualInBase = currencyConversionService.convert(
                    catalogAnnualInSubCurrency, monthly.getCurrency(), baseCurrency);
            BigDecimal savingsInBase = currentAnnualInBase.subtract(discountedAnnualInBase)
                    .setScale(2, RoundingMode.HALF_UP);

            if (savingsInBase.compareTo(BigDecimal.ZERO) > 0 && realDiscountPercent.compareTo(BigDecimal.ZERO) > 0) {
                list.add(new SavingsRecommendation(
                        monthly,
                        currentAnnualInBase,
                        discountedAnnualInBase,
                        savingsInBase,
                        realDiscountPercent,
                        baseCurrency,
                        mapping.serviceName() + " (" + mapping.annualPlanName() + ")"
                ));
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
                        .map(s -> calculateRecordMonthlyCost(s, baseCurrency))
                        .reduce(BigDecimal.ZERO, BigDecimal::add)
                        .setScale(2, RoundingMode.HALF_UP);
                warnings.add(new CategoryOverlapWarning(entry.getKey(), entry.getValue(), sum));
            }
        }
        warnings.sort(Comparator.comparing(CategoryOverlapWarning::totalCategoryMonthlyCostTRY).reversed());
        return warnings;
    }

    /**
     * Bir aylık aboneliği katalogdaki gerçek yıllık plan indirim oranıyla yıllık aboneliğe dönüştürür.
     */
    public Optional<AnnualSubscription> convertMonthlyToAnnualFromCatalog(MonthlySubscription monthly) {
        return ServiceTemplateCatalog.findAnnualPlanMapping(monthly)
                .map(mapping -> convertMonthlyToAnnualWithDiscount(monthly, mapping.calculateRealDiscountPercent()));
    }

    /**
     * Bir aylık aboneliği ID'sini ve ek meta verilerini koruyarak indirimli yıllık aboneliğe dönüştürür.
     */
    public AnnualSubscription convertMonthlyToAnnualWithDiscount(MonthlySubscription monthly, BigDecimal discountPercent) {
        BigDecimal annualBase = monthly.getBaseAmount().multiply(TWELVE).setScale(2, RoundingMode.HALF_UP);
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

    // ==================== ABONELİK FİYAT GEÇMİŞİ VE MALİYET ARTIŞI ANALİZİ ====================

    public void recordPriceChange(String subscriptionId,
                                  String subscriptionTitle,
                                  BigDecimal oldPrice,
                                  BigDecimal newPrice,
                                  Currency currency,
                                  LocalDate effectiveDate,
                                  String changeSource) {
        repository.recordPriceChange(subscriptionId, subscriptionTitle, oldPrice, newPrice,
                currency, effectiveDate, changeSource);
    }

    public List<PriceHistoryEntry> getPriceHistoryForSubscription(String subscriptionId) {
        return repository.findPriceHistoryBySubscription(subscriptionId);
    }

    public List<PriceHistoryEntry> getAllPriceHistory() {
        return repository.findAllPriceHistory();
    }

    /**
     * Fiyat geçmişi bulunan tüm abonelikler için aynı orijinal para biriminde
     * son değişim, 3 ay, 6 ay, 12 ay ve ilk kayıttan bugüne maliyet değişim yüzdelerini hesaplar.
     */
    public List<PriceChangeAnalysis> analyzeSubscriptionPriceChanges() {
        return analyzeSubscriptionPriceChanges(LocalDate.now());
    }

    public List<PriceChangeAnalysis> analyzeSubscriptionPriceChanges(LocalDate referenceDate) {
        LocalDate refDate = referenceDate == null ? LocalDate.now() : referenceDate;
        Map<String, FinancialRecord> recordsById = repository.findAll().stream()
                .collect(Collectors.toMap(FinancialRecord::getId, r -> r, (a, b) -> a, LinkedHashMap::new));

        Map<String, List<PriceHistoryEntry>> grouped = new LinkedHashMap<>();
        for (PriceHistoryEntry entry : repository.findAllPriceHistory()) {
            grouped.computeIfAbsent(entry.getSubscriptionId(), k -> new ArrayList<>()).add(entry);
        }

        List<PriceChangeAnalysis> results = new ArrayList<>();
        for (Map.Entry<String, List<PriceHistoryEntry>> mapEntry : grouped.entrySet()) {
            String subId = mapEntry.getKey();
            FinancialRecord currentRec = recordsById.get(subId);
            List<PriceHistoryEntry> rawList = mapEntry.getValue();
            if (rawList.isEmpty()) continue;

            Currency targetCur = currentRec != null ? currentRec.getCurrency() : rawList.get(rawList.size() - 1).getCurrency();
            // Yalnızca aynı orijinal para birimindeki geçmiş kayıtları karşılaştır
            List<PriceHistoryEntry> timeline = rawList.stream()
                    .filter(e -> e.getCurrency() == targetCur)
                    .sorted(Comparator.comparing(PriceHistoryEntry::getEffectiveDate)
                            .thenComparing(PriceHistoryEntry::getCreatedAt))
                    .toList();
            if (timeline.isEmpty()) continue;

            PriceHistoryEntry first = timeline.get(0);
            PriceHistoryEntry latest = timeline.get(timeline.size() - 1);

            String title = currentRec != null ? currentRec.getTitle() : latest.getSubscriptionTitle();
            BigDecimal initialPrice = first.getOldPrice();
            BigDecimal previousPrice = latest.getOldPrice();
            BigDecimal currentPrice = currentRec != null ? currentRec.getBaseAmount().setScale(2, RoundingMode.HALF_UP) : latest.getNewPrice();

            BigDecimal nominalIncrease = currentPrice.subtract(previousPrice).setScale(2, RoundingMode.HALF_UP);
            BigDecimal latestPct = calculatePercentChange(previousPrice, currentPrice);
            BigDecimal totalPct = calculatePercentChange(initialPrice, currentPrice);
            BigDecimal pct3m = calculatePeriodPercentChange(timeline, currentPrice, refDate.minusMonths(3));
            BigDecimal pct6m = calculatePeriodPercentChange(timeline, currentPrice, refDate.minusMonths(6));
            BigDecimal pct12m = calculatePeriodPercentChange(timeline, currentPrice, refDate.minusMonths(12));

            boolean warning = latestPct.compareTo(PRICE_INCREASE_WARNING_THRESHOLD) > 0
                    || pct12m.compareTo(PRICE_INCREASE_WARNING_THRESHOLD) > 0;

            results.add(new PriceChangeAnalysis(
                    subId,
                    title,
                    targetCur,
                    initialPrice,
                    previousPrice,
                    currentPrice,
                    nominalIncrease,
                    latestPct,
                    pct3m,
                    pct6m,
                    pct12m,
                    totalPct,
                    latest.getEffectiveDate(),
                    warning,
                    timeline
            ));
        }

        results.sort(Comparator.comparing(PriceChangeAnalysis::latestChangePercent).reversed());
        return results;
    }

    public List<PriceChangeAnalysis> getPriceIncreaseAlerts() {
        return analyzeSubscriptionPriceChanges().stream()
                .filter(PriceChangeAnalysis::exceedsWarningThreshold)
                .collect(Collectors.toList());
    }

    private static BigDecimal calculatePercentChange(BigDecimal baseline, BigDecimal current) {
        if (baseline == null || baseline.compareTo(BigDecimal.ZERO) <= 0 || current == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return current.subtract(baseline)
                .multiply(HUNDRED)
                .divide(baseline, 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal calculatePeriodPercentChange(List<PriceHistoryEntry> timeline,
                                                           BigDecimal currentPrice,
                                                           LocalDate cutoffDate) {
        BigDecimal baselineAtCutoff = null;
        for (PriceHistoryEntry entry : timeline) {
            if (!entry.getEffectiveDate().isBefore(cutoffDate)) {
                baselineAtCutoff = entry.getOldPrice();
                break;
            }
        }
        if (baselineAtCutoff == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return calculatePercentChange(baselineAtCutoff, currentPrice);
    }

    // ==================== DEPARTMAN BAZLI BÜTÇE LİMİTLERİ ====================

    public DepartmentBudget setDepartmentBudget(String department, BigDecimal monthlyLimit, Currency currency) {
        DepartmentBudget budget = new DepartmentBudget(
                "default",
                department,
                monthlyLimit,
                currency == null ? baseCurrency : currency
        );
        return repository.saveDepartmentBudget(budget);
    }

    public void removeDepartmentBudget(String department) {
        repository.deleteDepartmentBudget(department);
    }

    public List<DepartmentBudget> getDepartmentBudgets() {
        return repository.findAllDepartmentBudgets();
    }

    /**
     * Her departman için aylık gideri, tanımlı bütçe limitini, kullanım yüzdesini,
     * kalan bütçeyi, aşım miktarını ve uyarı durumunu (<%80 NORMAL, %80-100 WARNING, >%100 EXCEEDED) hesaplar.
     */
    public List<DepartmentBudgetSummary> getDepartmentBudgetSummaries() {
        Map<String, DepartmentBudget> configuredBudgets = new LinkedHashMap<>();
        for (DepartmentBudget b : repository.findAllDepartmentBudgets()) {
            configuredBudgets.put(b.getDepartment().toLowerCase(Locale.ROOT), b);
        }

        Map<String, List<FinancialRecord>> recordsByDept = new LinkedHashMap<>();
        Map<String, String> canonicalDeptNames = new LinkedHashMap<>();

        for (FinancialRecord record : repository.findAll()) {
            String dept = (record.getDepartment() == null || record.getDepartment().isBlank())
                    ? "Genel" : record.getDepartment().trim();
            String key = dept.toLowerCase(Locale.ROOT);
            canonicalDeptNames.putIfAbsent(key, dept);
            recordsByDept.computeIfAbsent(key, k -> new ArrayList<>()).add(record);
        }
        for (DepartmentBudget b : configuredBudgets.values()) {
            String key = b.getDepartment().toLowerCase(Locale.ROOT);
            canonicalDeptNames.putIfAbsent(key, b.getDepartment());
            recordsByDept.putIfAbsent(key, List.of());
        }
        for (String corpDept : ServiceTemplateCatalog.CORPORATE_DEPARTMENTS) {
            if ("Genel".equalsIgnoreCase(corpDept)) continue;
            String key = corpDept.toLowerCase(Locale.ROOT);
            canonicalDeptNames.putIfAbsent(key, corpDept);
            recordsByDept.putIfAbsent(key, List.of());
        }

        List<DepartmentBudgetSummary> summaries = new ArrayList<>();
        for (Map.Entry<String, List<FinancialRecord>> entry : recordsByDept.entrySet()) {
            String key = entry.getKey();
            String deptName = canonicalDeptNames.getOrDefault(key, key);
            DepartmentBudget budget = configuredBudgets.get(key);
            Currency deptCurrency = baseCurrency;

            BigDecimal spend = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            for (FinancialRecord rec : entry.getValue()) {
                BigDecimal cost = calculateRecordMonthlyCost(rec, baseCurrency);
                if (cost.compareTo(BigDecimal.ZERO) > 0) {
                    spend = spend.add(cost).setScale(2, RoundingMode.HALF_UP);
                }
            }

            if (budget == null) {
                if (spend.compareTo(BigDecimal.ZERO) <= 0 && "genel".equalsIgnoreCase(key)) continue;
                summaries.add(new DepartmentBudgetSummary(
                        deptName,
                        baseCurrency,
                        spend,
                        BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                        BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                        BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                        BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                        DepartmentBudgetStatus.UNSET
                ));
            } else {
                BigDecimal limit = currencyConversionService.convert(
                        budget.getMonthlyBudgetLimit(), budget.getBudgetCurrency(), baseCurrency);
                BigDecimal usagePct = limit.compareTo(BigDecimal.ZERO) > 0
                        ? spend.multiply(HUNDRED).divide(limit, 2, RoundingMode.HALF_UP)
                        : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                BigDecimal remaining = limit.subtract(spend).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
                BigDecimal exceeded = spend.subtract(limit).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

                DepartmentBudgetStatus status;
                if (usagePct.compareTo(DEPT_BUDGET_EXCEEDED_THRESHOLD_PERCENT) > 0
                        || spend.compareTo(limit) > 0) {
                    status = DepartmentBudgetStatus.EXCEEDED;
                } else if (usagePct.compareTo(DEPT_BUDGET_WARNING_THRESHOLD_PERCENT) >= 0) {
                    status = DepartmentBudgetStatus.WARNING;
                } else {
                    status = DepartmentBudgetStatus.NORMAL;
                }

                summaries.add(new DepartmentBudgetSummary(
                        deptName,
                        deptCurrency,
                        spend,
                        limit,
                        usagePct,
                        remaining,
                        exceeded,
                        status
                ));
            }
        }

        summaries.sort(Comparator.comparing(
                (DepartmentBudgetSummary s) -> currencyConversionService.convert(s.monthlySpend(), s.currency(), baseCurrency)
        ).reversed());
        return summaries;
    }

    /**
     * İptal planı / hatırlatıcısı oluşturulmuş abonelikleri döndürür.
     */
    public List<Subscription> getPlannedCancellations() {
        return getPlannedCancellations(repository.findAll());
    }

    /**
     * Şirket Yönetimi modu için departman / ekip bazlı aylık maliyet dağılımını baz para biriminde döndürür.
     */
    public Map<String, BigDecimal> getDepartmentBreakdownInBaseCurrency() {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        for (FinancialRecord record : repository.findAll()) {
            BigDecimal monthlyCost = calculateRecordMonthlyCost(record, baseCurrency);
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

    public Map<String, BigDecimal> getDepartmentBreakdownInTRY() {
        return getDepartmentBreakdownInBaseCurrency();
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

    /**
     * Satın alınan, kullanılan ve atıl (boşta) kalan lisans koltuklarını ve tahmini aylık atıl koltuk maliyetini
     * baz para biriminde hesaplar.
     */
    public IdleSeatSummary calculateIdleSeatSummary() {
        List<Subscription> activeSubs = repository.findAll().stream()
                .filter(Subscription.class::isInstance)
                .map(Subscription.class::cast)
                .filter(Subscription::isActive)
                .toList();

        if (activeSubs.isEmpty()) {
            return new IdleSeatSummary(0, 0, 0, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), false);
        }

        int totalSeats = 0;
        int usedSeats = 0;
        BigDecimal totalIdleCost = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        for (Subscription sub : activeSubs) {
            int subTotal = Math.max(1, sub.getLicenseTotalSeats());
            int subUsed = Math.max(0, Math.min(subTotal, sub.getLicenseUsedSeats()));
            int subIdle = subTotal - subUsed;

            totalSeats += subTotal;
            usedSeats += subUsed;

            if (subIdle > 0) {
                BigDecimal subMonthlyBase = calculateRecordMonthlyCost(sub, baseCurrency);
                BigDecimal idleCost = subMonthlyBase
                        .multiply(BigDecimal.valueOf(subIdle))
                        .divide(BigDecimal.valueOf(subTotal), 2, RoundingMode.HALF_UP);
                totalIdleCost = totalIdleCost.add(idleCost).setScale(2, RoundingMode.HALF_UP);
            }
        }

        return new IdleSeatSummary(
                totalSeats,
                usedSeats,
                Math.max(0, totalSeats - usedSeats),
                totalIdleCost,
                true
        );
    }

    /**
     * Yönetici Özeti (Executive Summary) PDF raporu ve kurumsal ekranlar için ortak rapor verisini üretir.
     */
    public ExecutiveReportData buildExecutiveReportData(String companyName, String reportPeriod) {
        LocalDate today = LocalDate.now();
        String resolvedCompany = (companyName == null || companyName.isBlank())
                ? "Kurumsal Çalışma Alanı" : companyName.trim();
        String resolvedPeriod = (reportPeriod == null || reportPeriod.isBlank())
                ? YearMonth.from(today).format(DateTimeFormatter.ofPattern("yyyy-MM"))
                : reportPeriod.trim();

        List<UpcomingRenewalItem> renewals = getUpcomingSubscriptions(today, 30).stream()
                .map(sub -> new UpcomingRenewalItem(
                        sub.getTitle(),
                        sub.getDepartment(),
                        sub.getNextBillingDate(today),
                        sub.getDaysUntilNextBilling(today),
                        sub.getBaseAmount(),
                        sub.getCurrency(),
                        calculateRecordMonthlyCost(sub, baseCurrency)
                ))
                .toList();

        List<PlannedCancellationItem> cancellations = getPlannedCancellations().stream()
                .map(sub -> new PlannedCancellationItem(
                        sub.getTitle(),
                        sub.getDepartment(),
                        sub.getPlannedCancellationDate() != null ? sub.getPlannedCancellationDate() : sub.getNextBillingDate(today),
                        sub.getCancellationReason(),
                        calculateRecordMonthlyCost(sub, baseCurrency)
                ))
                .toList();

        return new ExecutiveReportData(
                resolvedCompany,
                resolvedPeriod,
                today,
                baseCurrency,
                calculateTotalMonthlyCostInBaseCurrency(),
                calculateAnnualProjectionInBaseCurrency(),
                monthlyBudgetLimitTRY,
                calculateRemainingBudgetInBaseCurrency(),
                (int) getActiveSubscriptionCount(),
                renewals,
                cancellations,
                getDepartmentBudgetSummaries(),
                getCurrencyExposureSummary(),
                getPriceIncreaseAlerts(),
                calculateIdleSeatSummary()
        );
    }

    public List<Subscription> getUpcomingSubscriptions(LocalDate referenceDate, int withinDays) {
        return getUpcomingSubscriptions(repository.findAll(), referenceDate, withinDays);
    }

    private List<Subscription> getUpcomingSubscriptions(List<FinancialRecord> records, LocalDate referenceDate, int withinDays) {
        LocalDate ref = referenceDate == null ? LocalDate.now() : referenceDate;
        return resolveRecords(records).stream()
                .filter(Subscription.class::isInstance)
                .map(Subscription.class::cast)
                .filter(Subscription::isActive)
                .filter(sub -> sub.isDueWithinDays(ref, withinDays))
                .sorted(Comparator.comparing(sub -> sub.getNextBillingDate(ref)))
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
                    String upperTr = statusFilter.toUpperCase(TR_LOCALE);
                    String upperRoot = statusFilter.toUpperCase(Locale.ROOT);
                    if (statusFilter.equalsIgnoreCase(activeLabel)
                            || "AKTİF".equals(upperTr)
                            || "AKTIF".equals(upperRoot)
                            || "ACTIVE".equals(upperRoot)) {
                        return (record instanceof Subscription sub) && sub.isActive();
                    }
                    if (statusFilter.equalsIgnoreCase(pausedLabel)
                            || "PASİF".equals(upperTr)
                            || "PASIF".equals(upperRoot)
                            || "PAUSED".equals(upperRoot)) {
                        return (record instanceof Subscription sub) && !sub.isActive();
                    }
                    if (statusFilter.equalsIgnoreCase(cancelLabel)
                            || upperTr.contains("İPTAL")
                            || upperRoot.contains("IPTAL")
                            || upperRoot.contains("CANCEL")) {
                        return (record instanceof Subscription sub) && sub.isCancellationPlanned();
                    }
                    if (statusFilter.equalsIgnoreCase(oneTimeLabel)
                            || "TEK SEFERLİK".equals(upperTr)
                            || "TEK SEFERLIK".equals(upperRoot)
                            || "ONE-TIME".equals(upperRoot)) {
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

    public BigDecimal getMonthlyBudgetLimitInBaseCurrency() {
        return monthlyBudgetLimitTRY;
    }

    public BigDecimal getMonthlyBudgetLimitTRY() {
        return monthlyBudgetLimitTRY;
    }

    public void setMonthlyBudgetLimitTRY(BigDecimal monthlyBudgetLimitTRY) {
        if (monthlyBudgetLimitTRY == null || monthlyBudgetLimitTRY.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidAmountException("Aylık bütçe limiti sıfırdan büyük olmalıdır", monthlyBudgetLimitTRY);
        }
        this.monthlyBudgetLimitTRY = monthlyBudgetLimitTRY.setScale(2, RoundingMode.HALF_UP);
        BigDecimal currentTotal = calculateTotalMonthlyCostInBaseCurrency();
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
        this.currencyConversionService.setRateProvider(this.exchangeRateProvider);
    }

    public BigDecimal calculateMonthlyFixedBurnRate(List<FinancialRecord> records) {
        return calculateTotalMonthlyCost(records, baseCurrency);
    }

    public BigDecimal calculateAnnualizedSubscriptionCost(List<FinancialRecord> records) {
        return calculateAnnualProjection(records, baseCurrency);
    }

    public double calculateMonthlyFixedBurnRateInTRY(List<FinancialRecord> records) {
        return calculateTotalMonthlyCost(records, baseCurrency).doubleValue();
    }

    public double calculateAnnualizedSubscriptionCostInTRY(List<FinancialRecord> records) {
        return calculateAnnualProjection(records, baseCurrency).doubleValue();
    }

    public List<Subscription> getUpcomingRenewals(List<FinancialRecord> records, int withinDays) {
        return getUpcomingSubscriptions(records, LocalDate.now(), withinDays);
    }

    public List<Subscription> getPlannedCancellations(List<FinancialRecord> records) {
        return resolveRecords(records).stream()
                .filter(Subscription.class::isInstance)
                .map(Subscription.class::cast)
                .filter(Subscription::isCancellationPlanned)
                .sorted(Comparator.comparing(sub ->
                        sub.getPlannedCancellationDate() != null
                                ? sub.getPlannedCancellationDate()
                                : sub.getNextBillingDate(LocalDate.now())))
                .collect(Collectors.toList());
    }

    public Map<Category, Double> getSpendingBreakdownByCategory(List<FinancialRecord> records) {
        return getSpendingBreakdownByCategoryInTRY(records);
    }

    public Map<Category, Double> getSpendingBreakdownByCategoryInTRY(List<FinancialRecord> records) {
        Map<Category, Double> map = new EnumMap<>(Category.class);
        getCategoryBreakdown(records, baseCurrency).forEach((k, v) -> map.put(k, v.doubleValue()));
        return map;
    }

    // ==================== GENEL ALIAS VE KOLAYLIK METOTLARI ====================

    public BigDecimal calculateTotalMonthlyCost() {
        return calculateTotalMonthlyCostInBaseCurrency();
    }

    public BigDecimal calculateAnnualProjection() {
        return calculateAnnualProjectionInBaseCurrency();
    }

    public BigDecimal calculateRemainingBudget() {
        return calculateRemainingBudgetInBaseCurrency();
    }

    public BigDecimal getMonthlyBudgetLimit() {
        return getMonthlyBudgetLimitInBaseCurrency();
    }

    public void setMonthlyBudgetLimit(BigDecimal limit) {
        setMonthlyBudgetLimitTRY(limit);
    }

    public Map<Category, BigDecimal> getCategoryBreakdown() {
        return getCategoryBreakdownInBaseCurrency();
    }

    public DepartmentBudget saveDepartmentBudget(String department, BigDecimal monthlyLimit, Currency currency) {
        DepartmentBudget saved = setDepartmentBudget(department, monthlyLimit, currency);
        repository.saveAuditLog(new AuditLogEntry(
                saved.getWorkspaceId(),
                "DEPARTMAN_BUTCESI",
                saved.getDepartment(),
                saved.getMonthlyBudgetLimit().toPlainString() + " " + saved.getBudgetCurrency().name()
        ));
        return saved;
    }

    public List<PriceHistoryEntry> getPriceHistory(String subscriptionId) {
        return getPriceHistoryForSubscription(subscriptionId);
    }

    public AnnualSubscription convertMonthlyToAnnual(MonthlySubscription monthly) {
        Optional<AnnualPlanMapping> optMapping = ServiceTemplateCatalog.findAnnualPlanMapping(monthly);
        if (optMapping.isPresent()) {
            AnnualPlanMapping mapping = optMapping.get();
            BigDecimal targetAnnualBase = (monthly.getCurrency() == mapping.currency())
                    ? mapping.catalogAnnualAmount()
                    : monthly.getBaseAmount().multiply(TWELVE);
            BigDecimal discountPct = (monthly.getCurrency() == mapping.currency())
                    ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                    : mapping.calculateRealDiscountPercent();
            AnnualSubscription annual = new AnnualSubscription(
                    monthly.getId(),
                    monthly.getTitle(),
                    targetAnnualBase,
                    monthly.getCurrency(),
                    monthly.getCategory(),
                    monthly.getCreatedAt(),
                    monthly.getBillingStartDate(),
                    monthly.isActive(),
                    monthly.getAssociatedEmail(),
                    discountPct
            );
            annual.copyExtendedMetadataFrom(monthly);
            updateRecord(annual);
            return annual;
        }
        return convertMonthlyToAnnualWithDiscount(monthly, BigDecimal.ZERO);
    }

    public ExecutiveReportData buildExecutiveReportData(String companyName, LocalDate referenceDate) {
        LocalDate ref = referenceDate == null ? LocalDate.now() : referenceDate;
        String period = YearMonth.from(ref).format(DateTimeFormatter.ofPattern("yyyy-MM"));
        return buildExecutiveReportData(companyName, period);
    }

    // ==================== GERÇEKLEŞEN TAHSİLAT VE ÖDEME DEFTERİ (PAYMENT LEDGER) ====================

    public boolean isSubscriptionPaidForCycle(Subscription sub, LocalDate targetDate) {
        if (sub == null) return false;
        LocalDate ref = targetDate == null ? LocalDate.now() : targetDate;
        LocalDate today = LocalDate.now();
        for (PaymentHistoryEntry pe : repository.findPaymentHistoryBySubscription(sub.getId())) {
            LocalDate pDate = pe.getPaymentDate();
            if (pDate == null) continue;
            if (pDate.equals(ref) || pDate.equals(today)) {
                return true;
            }
            long diffDays = Math.abs(java.time.temporal.ChronoUnit.DAYS.between(pDate, ref));
            if (sub.getBillingCycle() == BillingCycle.ANNUAL && diffDays <= 30) {
                return true;
            }
            if (sub.getBillingCycle() == BillingCycle.MONTHLY && diffDays <= 10) {
                return true;
            }
        }
        return false;
    }

    public PaymentHistoryEntry recordPayment(PaymentHistoryEntry entry) {
        if (entry == null) return null;
        for (PaymentHistoryEntry existing : repository.findPaymentHistoryBySubscription(entry.getSubscriptionId())) {
            if (Objects.equals(existing.getPaymentDate(), entry.getPaymentDate())) {
                return existing;
            }
        }
        PaymentHistoryEntry saved = repository.savePaymentHistory(entry);
        if (saved != null && saved.getId().equals(entry.getId())) {
            repository.saveAuditLog(new AuditLogEntry(
                    saved.getWorkspaceId(),
                    "TAHSILAT_ISLENDI",
                    saved.getSubscriptionTitle(),
                    saved.getAmount().toPlainString() + " " + saved.getCurrency().name() + " (" + saved.getPaymentDate() + ")"
            ));
        }
        return saved;
    }

    public PaymentHistoryEntry recordSubscriptionPayment(Subscription sub, LocalDate paymentDate, String notes) {
        Objects.requireNonNull(sub, "Abonelik boş olamaz");
        LocalDate effectiveDate = paymentDate == null ? LocalDate.now() : paymentDate;
        if (isSubscriptionPaidForCycle(sub, effectiveDate)) {
            List<PaymentHistoryEntry> existing = repository.findPaymentHistoryBySubscription(sub.getId());
            if (!existing.isEmpty()) {
                return existing.get(0);
            }
        }
        BigDecimal inBase = currencyConversionService.convert(sub.getBaseAmount(), sub.getCurrency(), baseCurrency);
        PaymentHistoryEntry entry = new PaymentHistoryEntry(
                sub.getWorkspaceId(),
                sub.getId(),
                sub.getTitle(),
                sub.getBaseAmount(),
                sub.getCurrency(),
                inBase,
                baseCurrency,
                effectiveDate,
                sub.getPaymentMethod(),
                notes
        );
        return recordPayment(entry);
    }

    public void removePaymentHistory(String paymentId) {
        if (paymentId == null || paymentId.isBlank()) return;
        repository.deletePaymentHistory(paymentId);
    }

    public List<PaymentHistoryEntry> getPaymentHistory() {
        return repository.findAllPaymentHistory();
    }

    public List<PaymentHistoryEntry> getPaymentHistoryForSubscription(String subscriptionId) {
        return repository.findPaymentHistoryBySubscription(subscriptionId);
    }

    /**
     * Kurumsal çalışma alanında tüm kayıtlar varsayılan 'Genel' departmanında kalmışsa,
     * servis başlığı ve kategorisine göre akıllı kurumsal departmanlara dağıtır.
     */
    public void ensureCompanyDepartmentsAssigned() {
        List<FinancialRecord> all = repository.findAll();
        if (all.isEmpty()) return;
        for (FinancialRecord rec : all) {
            String currentDept = rec.getDepartment();
            if (currentDept == null || currentDept.isBlank() || currentDept.equalsIgnoreCase("Genel")) {
                String suggested = ServiceTemplateCatalog.suggestDepartmentForService(rec.getTitle(), rec.getCategory());
                if (suggested != null && !suggested.isBlank() && !suggested.equalsIgnoreCase("Genel")) {
                    rec.setDepartment(suggested);
                    repository.save(rec);
                }
            }
        }
    }

    public BigDecimal calculateTotalRealizedPaymentsInBaseCurrency() {
        BigDecimal sum = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (PaymentHistoryEntry p : repository.findAllPaymentHistory()) {
            BigDecimal converted = p.getCurrency() == baseCurrency
                    ? p.getAmount()
                    : currencyConversionService.convert(p.getAmount(), p.getCurrency(), baseCurrency);
            sum = sum.add(converted).setScale(2, RoundingMode.HALF_UP);
        }
        return sum;
    }

    public Map<String, BigDecimal> getSpendingBreakdownByPaymentMethod() {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        for (FinancialRecord record : repository.findAll()) {
            BigDecimal monthlyCost = calculateRecordMonthlyCost(record, baseCurrency);
            if (monthlyCost.compareTo(BigDecimal.ZERO) <= 0) continue;
            String method = record.getPaymentMethod() == null || record.getPaymentMethod().isBlank()
                    ? "Kredi Kartı" : record.getPaymentMethod();
            map.merge(method, monthlyCost, BigDecimal::add);
        }
        return map;
    }

    // ==================== KURUMSAL DENETİM İZİ (AUDIT LOG) & ÇALIŞAN OFFBOARDING ====================

    public List<AuditLogEntry> getAuditLogs() {
        return repository.findAllAuditLogs();
    }

    public List<Subscription> findSubscriptionsByAssignedMember(String memberQuery) {
        if (memberQuery == null || memberQuery.isBlank()) {
            return Collections.emptyList();
        }
        return repository.findAll().stream()
                .filter(Subscription.class::isInstance)
                .map(Subscription.class::cast)
                .filter(Subscription::isActive)
                .filter(sub -> sub.hasAssignedMember(memberQuery))
                .collect(Collectors.toList());
    }

    public int offboardMemberFromAllSubscriptions(String memberEmailOrName) {
        if (memberEmailOrName == null || memberEmailOrName.isBlank()) {
            return 0;
        }
        int modifiedCount = 0;
        for (FinancialRecord record : repository.findAll()) {
            if (record instanceof Subscription sub && sub.removeAssignedMember(memberEmailOrName)) {
                repository.save(sub);
                modifiedCount++;
            }
        }
        if (modifiedCount > 0) {
            repository.saveAuditLog(new AuditLogEntry(
                    "default",
                    "CALISAN_OFFBOARDING",
                    memberEmailOrName.trim(),
                    modifiedCount + " abonelikten lisans erişimi kaldırıldı ve koltuk sayısı güncellendi."
            ));
            notifyExchangeRatesUpdated();
        }
        return modifiedCount;
    }
}
