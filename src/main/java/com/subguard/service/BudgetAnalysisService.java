package com.subguard.service;
import com.subguard.core.usecase.FinancialAnalyticsUseCase;
import com.subguard.core.usecase.InvoiceIngestionUseCase;
import com.subguard.core.usecase.SubscriptionManagementUseCase;
import com.subguard.exception.BudgetExceededException;
import com.subguard.exception.InvalidAmountException;
import com.subguard.model.*;
import com.subguard.model.Currency;
import com.subguard.model.ExecutiveReportData.IdleSeatSummary;
import com.subguard.pattern.observer.BudgetObserver;
import com.subguard.pattern.strategy.ExchangeRateProvider;
import com.subguard.repository.Repository;
import com.subguard.repository.RepositoryPortAdapter;
import com.subguard.service.ServiceTemplateCatalog.AnnualPlanMapping;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
/**
 * Clean Architecture Facade & Gözlemci (Observer) Koordinatörü:
 * Çekirdek abonelik yaşam döngüsü işlemlerini {@link SubscriptionManagementUseCase} sınıfına,
 * finansal/bütçe/departman/kur analitiği hesaplamalarını ise {@link FinancialAnalyticsUseCase}
 * sınıfına delege eder ve arayüz bileşenlerini {@link BudgetObserver} üzerinden bilgilendirir.
 */
public class BudgetAnalysisService {
    private static final BigDecimal TWELVE = new BigDecimal("12");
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
                    suggestedDiscountPercent, Currency.TRY, subscription != null ? subscription.getTitle() : "");
        }
        public BigDecimal currentAnnualCost() { return currentAnnualCostTRY; }
        public BigDecimal discountedAnnualCost() { return discountedAnnualCostTRY; }
        public BigDecimal estimatedAnnualSavings() { return estimatedAnnualSavingsTRY; }
        public BigDecimal currentAnnualCostInBaseCurrency() { return currentAnnualCostTRY; }
        public BigDecimal discountedAnnualCostInBaseCurrency() { return discountedAnnualCostTRY; }
        public BigDecimal estimatedAnnualSavingsInBaseCurrency() { return estimatedAnnualSavingsTRY; }
    }
    public record CategoryOverlapWarning(
            Category category,
            List<Subscription> activeSubscriptions,
            BigDecimal totalCategoryMonthlyCostTRY
    ) {
        public BigDecimal totalCategoryMonthlyCost() { return totalCategoryMonthlyCostTRY; }
        public BigDecimal totalCategoryMonthlyCostInBaseCurrency() { return totalCategoryMonthlyCostTRY; }
    }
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
        public BigDecimal budgetLimit() { return monthlyBudgetLimit; }
        public BigDecimal monthlySpendInBaseCurrency() { return monthlySpend; }
        public BigDecimal budgetLimitInBaseCurrency() { return monthlyBudgetLimit; }
        public BigDecimal remainingBudgetInBaseCurrency() { return remainingBudget; }
        public BigDecimal exceededAmountInBaseCurrency() { return exceededAmount; }
    }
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
        public BigDecimal latestPrice() { return currentPrice; }
        public List<PriceHistoryEntry> history() { return timeline; }
        public Currency originalCurrency() { return currency; }
        public BigDecimal initialRecordedPrice() { return initialPrice; }
        public BigDecimal nominalChangeFromInitial() { return currentPrice.subtract(initialPrice).setScale(2, RoundingMode.HALF_UP); }
        public BigDecimal changeFromInitialPercent() { return totalChangeFromInitialPercent; }
        public boolean isSignificantIncreaseWarning() { return exceedsWarningThreshold; }
    }
    public record CurrencyExposureItem(
            Currency currency,
            BigDecimal originalMonthlyAmount,
            BigDecimal baseCurrencyEquivalentMonthly,
            BigDecimal sharePercent
    ) {
        public BigDecimal convertedMonthlyAmountInBaseCurrency() { return baseCurrencyEquivalentMonthly; }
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
                    BigDecimal orig = originalMonthlyAmounts != null ? originalMonthlyAmounts.getOrDefault(c, BigDecimal.ZERO) : BigDecimal.ZERO;
                    BigDecimal pct = sharePercentByCurrency != null ? sharePercentByCurrency.getOrDefault(c, BigDecimal.ZERO) : BigDecimal.ZERO;
                    list.add(new CurrencyExposureItem(c, orig, conv, pct));
                }
            }
            list.sort(Comparator.comparing(CurrencyExposureItem::baseCurrencyEquivalentMonthly).reversed());
            return list;
        }
        public Map<Currency, BigDecimal> originalMonthlyTotals() { return originalMonthlyAmounts; }
        public Map<Currency, BigDecimal> convertedMonthlyTotalsInBase() { return convertedMonthlyAmountsInBaseCurrency; }
        public Map<Currency, BigDecimal> sharePercents() { return sharePercentByCurrency; }
        public Currency highestForeignCurrency() { return highestForeignExposureCurrency; }
        public BigDecimal highestForeignSharePercent() { return highestForeignExposureSharePercent; }
        public Currency topForeignCurrency() { return highestForeignExposureCurrency; }
        public BigDecimal topForeignCurrencySharePercent() { return highestForeignExposureSharePercent; }
        public BigDecimal totalForeignMonthlyInBaseCurrency() { return foreignCurrencyTotalInBaseCurrency; }
    }
    public record BulkUpdateSpec(
            Category newCategory,
            String newDepartment,
            String newPaymentMethod,
            String newAssociatedEmail,
            Boolean newActiveState,
            Integer newReminderDaysBefore,
            BigDecimal percentagePriceChange,
            BigDecimal fixedNewAmount,
            Currency newCurrency,
            String addMemberEmail,
            String removeMemberEmail
    ) {
        public boolean hasAnyChange() {
            return newCategory != null
                    || (newDepartment != null && !newDepartment.isBlank())
                    || (newPaymentMethod != null && !newPaymentMethod.isBlank())
                    || newAssociatedEmail != null
                    || newActiveState != null
                    || newReminderDaysBefore != null
                    || percentagePriceChange != null
                    || fixedNewAmount != null
                    || newCurrency != null
                    || (addMemberEmail != null && !addMemberEmail.isBlank())
                    || (removeMemberEmail != null && !removeMemberEmail.isBlank());
        }
    }
    private final Repository<FinancialRecord, String> repository;
    private final RepositoryPortAdapter portAdapter;
    private final SubscriptionManagementUseCase subscriptionManagementUseCase;
    private final FinancialAnalyticsUseCase financialAnalyticsUseCase;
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
        this.portAdapter = new RepositoryPortAdapter(this.repository);
        this.subscriptionManagementUseCase = new SubscriptionManagementUseCase(this.portAdapter, this.portAdapter);
        this.financialAnalyticsUseCase = new FinancialAnalyticsUseCase(
                this.portAdapter, this.exchangeRateProvider, this.baseCurrency,
                (monthlyBudgetLimit == null || monthlyBudgetLimit.compareTo(BigDecimal.ZERO) <= 0)
                        ? new BigDecimal("50000.00") : monthlyBudgetLimit
        );
        setMonthlyBudgetLimitTRY(monthlyBudgetLimit);
    }
    public Currency getBaseCurrency() {return baseCurrency; }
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
            this.financialAnalyticsUseCase.setBaseCurrency(target);
            this.financialAnalyticsUseCase.setMonthlyBudgetLimit(this.monthlyBudgetLimitTRY);
            notifyExchangeRatesUpdated();
        }
    }
    public CurrencyConversionService getCurrencyConversionService() {return currencyConversionService; }
    public void addObserver(BudgetObserver observer) {
        if (observer != null && !observers.contains(observer)) {
            observers.add(observer);
        }
    }
    public void removeObserver(BudgetObserver observer) {observers.remove(observer); }
    // ==================== ABONELİK YAŞAM DÖNGÜSÜ (DELEGATED TO SubscriptionManagementUseCase) ====================
    public FinancialRecord addRecord(FinancialRecord record) {
        FinancialRecord saved = subscriptionManagementUseCase.addRecord(record);
        BigDecimal newTotal = calculateTotalMonthlyCostInBaseCurrency();
        for (BudgetObserver observer : observers) {
            observer.onRecordAdded(saved, newTotal);
        }
        notifyIfBudgetExceeded(newTotal);
        return saved;
    }
    public FinancialRecord updateRecord(FinancialRecord record) {
        FinancialRecord saved = subscriptionManagementUseCase.updateRecord(record);
        BigDecimal newTotal = calculateTotalMonthlyCostInBaseCurrency();
        for (BudgetObserver observer : observers) {
            observer.onRecordUpdated(saved, newTotal);
        }
        notifyIfBudgetExceeded(newTotal);
        return saved;
    }
    public int bulkUpdateRecords(Collection<String> recordIds, BulkUpdateSpec spec) {
        int updatedCount = subscriptionManagementUseCase.bulkUpdateRecords(recordIds, spec);
        if (updatedCount > 0) {
            notifyExchangeRatesUpdated();
        }
        return updatedCount;
    }
    public int bulkToggleActiveRecords(Collection<String> recordIds) {
        int changed = subscriptionManagementUseCase.bulkToggleActive(recordIds);
        if (changed > 0) {
            notifyExchangeRatesUpdated();
        }
        return changed;
    }
    public int bulkRemoveRecords(Collection<String> recordIds) {
        int removed = subscriptionManagementUseCase.bulkDeleteRecords(recordIds);
        if (removed > 0) {
            notifyExchangeRatesUpdated();
        }
        return removed;
    }
    public void removeRecord(String id) {
        Optional<FinancialRecord> existing = repository.findById(id);
        subscriptionManagementUseCase.deleteRecord(id);
        BigDecimal newTotal = calculateTotalMonthlyCostInBaseCurrency();
        existing.ifPresent(record -> {
            for (BudgetObserver observer : observers) {
                observer.onRecordRemoved(record, newTotal);
            }
        });
    }
    public void notifyExchangeRatesUpdated() {
        BigDecimal newTotal = calculateTotalMonthlyCostInBaseCurrency();
        for (BudgetObserver observer : observers) {
            observer.onExchangeRatesUpdated(newTotal);
        }
        notifyIfBudgetExceeded(newTotal);
    }
    private void notifyIfBudgetExceeded(BigDecimal currentTotal) {
        if (currentTotal.compareTo(monthlyBudgetLimitTRY) > 0) {
            BudgetExceededException ex = new BudgetExceededException(monthlyBudgetLimitTRY, currentTotal);
            for (BudgetObserver observer : observers) {
                observer.onBudgetExceeded(ex);
            }
        }
    }
    // ==================== FİNANSAL ANALİTİK (DELEGATED TO FinancialAnalyticsUseCase) ====================
    public BigDecimal calculateRecordMonthlyCostInBaseCurrency(FinancialRecord record) {return financialAnalyticsUseCase.calculateRecordMonthlyCost(record, baseCurrency); }
    public BigDecimal calculateRecordMonthlyCost(FinancialRecord record, Currency targetCurrency) {return financialAnalyticsUseCase.calculateRecordMonthlyCost(record, targetCurrency); }
    public BigDecimal calculateTotalMonthlyCostInBaseCurrency() {return financialAnalyticsUseCase.calculateMonthlyBurn(baseCurrency); }
    public BigDecimal calculateTotalMonthlyCost(Currency targetCurrency) {return financialAnalyticsUseCase.calculateMonthlyBurn(targetCurrency); }
    public BigDecimal calculateTotalMonthlyCostInTRY() {return financialAnalyticsUseCase.calculateMonthlyBurn(baseCurrency); }
    public BigDecimal calculateRemainingBudgetInBaseCurrency() {return financialAnalyticsUseCase.calculateRemainingBudget(); }
    public BigDecimal calculateRemainingBudgetInTRY() {return financialAnalyticsUseCase.calculateRemainingBudget(); }
    public BigDecimal calculateAnnualProjectionInBaseCurrency() {return financialAnalyticsUseCase.calculateAnnualForecast(baseCurrency); }
    public BigDecimal calculateAnnualProjection(Currency targetCurrency) {return financialAnalyticsUseCase.calculateAnnualForecast(targetCurrency); }
    public BigDecimal calculateAnnualProjectionInTRY() {return financialAnalyticsUseCase.calculateAnnualForecast(baseCurrency); }
    public long getActiveSubscriptionCount() {return subscriptionManagementUseCase.findActiveSubscriptions().size(); }
    public void verifyBudgetCompliance() throws BudgetExceededException {financialAnalyticsUseCase.verifyBudgetCompliance(); }
    @Deprecated
    public int syncSubscriptionCatalogPrices() {return 0; }
    public List<FinancialRecord> loadOptionalDemoSubscriptions(AccountType accountType, String associatedEmail) {
        List<FinancialRecord> created = subscriptionManagementUseCase.loadOptionalDemoSubscriptions(accountType, associatedEmail);
        if (!created.isEmpty()) {
            notifyExchangeRatesUpdated();
        }
        return created;
    }
    public Map<Category, BigDecimal> getCategoryBreakdownInBaseCurrency() {return financialAnalyticsUseCase.calculateCategoryDistribution(null, baseCurrency, false); }
    public Map<Category, BigDecimal> getCategoryBreakdownInTRY() {return getCategoryBreakdownInBaseCurrency(); }
    public Map<Currency, BigDecimal> getCurrencyExposureInBaseCurrency() {return financialAnalyticsUseCase.analyzeCurrencyExposure().convertedMonthlyTotalsInBase(); }
    public Map<Currency, BigDecimal> getCurrencyExposureInTRY() {return getCurrencyExposureInBaseCurrency(); }
    public CurrencyExposureSummary getCurrencyExposureSummary() {return financialAnalyticsUseCase.analyzeCurrencyExposure(); }
    public BigDecimal getForeignCurrencySharePercent() {return financialAnalyticsUseCase.analyzeCurrencyExposure().foreignCurrencySharePercent(); }
    public Map<String, BigDecimal> getAccountBreakdownInBaseCurrency() {return financialAnalyticsUseCase.calculateAccountBreakdown(); }
    public Map<String, BigDecimal> getAccountBreakdownInTRY() {return getAccountBreakdownInBaseCurrency(); }
    public List<SavingsRecommendation> getAnnualSwitchRecommendations() {return financialAnalyticsUseCase.calculateAnnualSwitchRecommendations(); }
    public List<CategoryOverlapWarning> getDuplicateCategoryWarnings() {return financialAnalyticsUseCase.calculateDuplicateCategoryWarnings(); }
    public Optional<AnnualSubscription> convertMonthlyToAnnualFromCatalog(MonthlySubscription monthly) {
        return ServiceTemplateCatalog.findAnnualPlanMapping(monthly)
                .map(mapping -> convertMonthlyToAnnualWithDiscount(monthly, mapping.calculateRealDiscountPercent()));
    }
    public AnnualSubscription convertMonthlyToAnnualWithDiscount(MonthlySubscription monthly, BigDecimal discountPercent) {
        BigDecimal annualBase = monthly.getBaseAmount().multiply(TWELVE).setScale(2, RoundingMode.HALF_UP);
        AnnualSubscription annual = new AnnualSubscription(
                monthly.getId(), monthly.getTitle(), annualBase, monthly.getCurrency(),
                monthly.getCategory(), monthly.getCreatedAt(), monthly.getBillingStartDate(),
                monthly.isActive(), monthly.getAssociatedEmail(), discountPercent
        );
        annual.copyExtendedMetadataFrom(monthly);
        updateRecord(annual);
        return annual;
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
                    monthly.getId(), monthly.getTitle(), targetAnnualBase, monthly.getCurrency(),
                    monthly.getCategory(), monthly.getCreatedAt(), monthly.getBillingStartDate(),
                    monthly.isActive(), monthly.getAssociatedEmail(), discountPct
            );
            annual.copyExtendedMetadataFrom(monthly);
            updateRecord(annual);
            return annual;
        }
        return convertMonthlyToAnnualWithDiscount(monthly, BigDecimal.ZERO);
    }
    // ==================== FİYAT GEÇMİŞİ, DEPARTMAN BÜTÇESİ VE RAPORLAMA ====================
    public void recordPriceChange(String subscriptionId, String subscriptionTitle, BigDecimal oldPrice,
                                  BigDecimal newPrice, Currency currency, LocalDate effectiveDate, String changeSource) {
        repository.recordPriceChange(subscriptionId, subscriptionTitle, oldPrice, newPrice, currency, effectiveDate, changeSource);
    }
    public List<PriceHistoryEntry> getPriceHistoryForSubscription(String subscriptionId) {return repository.findPriceHistoryBySubscription(subscriptionId); }
    public List<PriceHistoryEntry> getPriceHistory(String subscriptionId) {return repository.findPriceHistoryBySubscription(subscriptionId); }
    public List<PriceHistoryEntry> getAllPriceHistory() {return repository.findAllPriceHistory(); }
    public List<PriceChangeAnalysis> analyzeSubscriptionPriceChanges() {return financialAnalyticsUseCase.analyzePriceChanges(LocalDate.now()); }
    public List<PriceChangeAnalysis> analyzeSubscriptionPriceChanges(LocalDate referenceDate) {return financialAnalyticsUseCase.analyzePriceChanges(referenceDate); }
    public List<PriceChangeAnalysis> getPriceIncreaseAlerts() {
        return analyzeSubscriptionPriceChanges().stream()
                .filter(PriceChangeAnalysis::exceedsWarningThreshold)
                .collect(Collectors.toList());
    }
    public DepartmentBudget setDepartmentBudget(String department, BigDecimal monthlyLimit, Currency currency) {return financialAnalyticsUseCase.setDepartmentBudget(department, monthlyLimit, currency); }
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
    public void removeDepartmentBudget(String department) {repository.deleteDepartmentBudget(department); }
    public List<DepartmentBudget> getDepartmentBudgets() {return repository.findAllDepartmentBudgets(); }
    public List<DepartmentBudgetSummary> getDepartmentBudgetSummaries() {return financialAnalyticsUseCase.analyzeDepartmentBudgets(); }
    public List<Subscription> getPlannedCancellations() {return financialAnalyticsUseCase.findPlannedCancellations(null); }
    public List<Subscription> getPlannedCancellations(List<FinancialRecord> records) {return financialAnalyticsUseCase.findPlannedCancellations(records); }
    public Map<String, BigDecimal> getDepartmentBreakdownInBaseCurrency() {return financialAnalyticsUseCase.calculateDepartmentBreakdown(); }
    public Map<String, BigDecimal> getDepartmentBreakdownInTRY() {return getDepartmentBreakdownInBaseCurrency(); }
    public int getTotalLicenseSeats() {return financialAnalyticsUseCase.calculateLicenseSeatUtilization().totalSeats(); }
    public int getUsedLicenseSeats() {return financialAnalyticsUseCase.calculateLicenseSeatUtilization().usedSeats(); }
    public IdleSeatSummary calculateIdleSeatSummary() {return financialAnalyticsUseCase.calculateIdleSeatSummary(); }
    public ExecutiveReportData buildExecutiveReportData(String companyName, String reportPeriod) {return financialAnalyticsUseCase.buildExecutiveReportData(companyName, reportPeriod); }
    public ExecutiveReportData buildExecutiveReportData(String companyName, LocalDate referenceDate) {
        LocalDate ref = referenceDate == null ? LocalDate.now() : referenceDate;
        String period = YearMonth.from(ref).format(DateTimeFormatter.ofPattern("yyyy-MM"));
        return buildExecutiveReportData(companyName, period);
    }
    public List<Subscription> getUpcomingSubscriptions(LocalDate referenceDate, int withinDays) {return financialAnalyticsUseCase.findUpcomingSubscriptions(referenceDate, withinDays); }
    public List<Subscription> getUpcomingRenewals(List<FinancialRecord> records, int withinDays) {return financialAnalyticsUseCase.findUpcomingSubscriptions(records, LocalDate.now(), withinDays); }
    public List<Subscription> findSubscriptionsByEmail(String emailQuery) {return subscriptionManagementUseCase.findSubscriptionsByEmail(emailQuery); }
    public List<FinancialRecord> searchRecords(String keyword, Category categoryFilter) {return subscriptionManagementUseCase.searchRecords(keyword, categoryFilter, null); }
    public List<FinancialRecord> searchRecords(String keyword, Category categoryFilter, String statusFilter) {return subscriptionManagementUseCase.searchRecords(keyword, categoryFilter, statusFilter); }
    public void sanitizeCompanyStudentRecords(String companyFallbackEmail) {subscriptionManagementUseCase.sanitizeCompanyStudentRecords(companyFallbackEmail); }
    public void ensureCompanyDepartmentsAssigned() {subscriptionManagementUseCase.ensureCompanyDepartmentsAssigned(); }
    public List<FinancialRecord> getAllRecords() {return repository.findAll(); }
    public BigDecimal getMonthlyBudgetLimitInBaseCurrency() {return monthlyBudgetLimitTRY; }
    public BigDecimal getMonthlyBudgetLimitTRY() {return monthlyBudgetLimitTRY; }
    public void setMonthlyBudgetLimitTRY(BigDecimal monthlyBudgetLimitTRY) {
        if (monthlyBudgetLimitTRY == null || monthlyBudgetLimitTRY.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidAmountException("Aylık bütçe limiti sıfırdan büyük olmalıdır", monthlyBudgetLimitTRY);
        }
        this.monthlyBudgetLimitTRY = monthlyBudgetLimitTRY.setScale(2, RoundingMode.HALF_UP);
        this.financialAnalyticsUseCase.setMonthlyBudgetLimit(this.monthlyBudgetLimitTRY);
        BigDecimal currentTotal = calculateTotalMonthlyCostInBaseCurrency();
        for (BudgetObserver observer : observers) {
            observer.onBudgetLimitChanged(this.monthlyBudgetLimitTRY, currentTotal);
        }
        notifyIfBudgetExceeded(currentTotal);
    }
    public ExchangeRateProvider getExchangeRateProvider() {return exchangeRateProvider; }
    public void setExchangeRateProvider(ExchangeRateProvider exchangeRateProvider) {
        this.exchangeRateProvider = Objects.requireNonNull(exchangeRateProvider);
        this.currencyConversionService.setRateProvider(this.exchangeRateProvider);
        this.financialAnalyticsUseCase.setExchangeRateProvider(this.exchangeRateProvider);
    }
    public BigDecimal calculateMonthlyFixedBurnRate(List<FinancialRecord> records) {return financialAnalyticsUseCase.calculateMonthlyBurn(records, baseCurrency); }
    public BigDecimal calculateAnnualizedSubscriptionCost(List<FinancialRecord> records) {return financialAnalyticsUseCase.calculateAnnualForecast(records, baseCurrency); }
    public double calculateMonthlyFixedBurnRateInTRY(List<FinancialRecord> records) {return calculateMonthlyFixedBurnRate(records).doubleValue(); }
    public double calculateAnnualizedSubscriptionCostInTRY(List<FinancialRecord> records) {return calculateAnnualizedSubscriptionCost(records).doubleValue(); }
    public Map<Category, Double> getSpendingBreakdownByCategory(List<FinancialRecord> records) {return getSpendingBreakdownByCategoryInTRY(records); }
    public Map<Category, Double> getSpendingBreakdownByCategoryInTRY(List<FinancialRecord> records) {
        Map<Category, Double> map = new EnumMap<>(Category.class);
        financialAnalyticsUseCase.calculateCategoryDistribution(records, baseCurrency, false)
                .forEach((k, v) -> map.put(k, v.doubleValue()));
        return map;
    }
    public BigDecimal calculateTotalMonthlyCost() { return calculateTotalMonthlyCostInBaseCurrency(); }
    public BigDecimal calculateAnnualProjection() { return calculateAnnualProjectionInBaseCurrency(); }
    public BigDecimal calculateRemainingBudget() { return calculateRemainingBudgetInBaseCurrency(); }
    public BigDecimal getMonthlyBudgetLimit() { return getMonthlyBudgetLimitInBaseCurrency(); }
    public void setMonthlyBudgetLimit(BigDecimal limit) { setMonthlyBudgetLimitTRY(limit); }
    public Map<Category, BigDecimal> getCategoryBreakdown() { return getCategoryBreakdownInBaseCurrency(); }
    // ==================== ÖDEME DEFTERİ (PAYMENT LEDGER) & OFFBOARDING ====================
    public boolean isSubscriptionPaidForCycle(Subscription sub, LocalDate targetDate) {
        if (sub == null) return false;
        LocalDate ref = targetDate == null ? LocalDate.now() : targetDate;
        LocalDate today = LocalDate.now();
        for (PaymentHistoryEntry pe : repository.findPaymentHistoryBySubscription(sub.getId())) {
            LocalDate pDate = pe.getPaymentDate();
            if (pDate == null) continue;
            if (pDate.equals(ref) || pDate.equals(today)) return true;
            long diffDays = Math.abs(java.time.temporal.ChronoUnit.DAYS.between(pDate, ref));
            if (sub.getBillingCycle() == BillingCycle.ANNUAL && diffDays <= 30) return true;
            if (sub.getBillingCycle() == BillingCycle.MONTHLY && diffDays <= 10) return true;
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
            if (!existing.isEmpty()) return existing.get(0);
        }
        BigDecimal inBase = currencyConversionService.convert(sub.getEffectiveBaseAmount(), sub.getCurrency(), baseCurrency);
        PaymentHistoryEntry entry = new PaymentHistoryEntry(
                sub.getWorkspaceId(), sub.getId(), sub.getTitle(), sub.getEffectiveBaseAmount(),
                sub.getCurrency(), inBase, baseCurrency, effectiveDate, sub.getPaymentMethod(), notes
        );
        return recordPayment(entry);
    }
    public void removePaymentHistory(String paymentId) {
        if (paymentId == null || paymentId.isBlank()) return;
        repository.deletePaymentHistory(paymentId);
    }
    public List<PaymentHistoryEntry> getPaymentHistory() { return repository.findAllPaymentHistory(); }
    public List<PaymentHistoryEntry> getPaymentHistoryForSubscription(String subscriptionId) {return repository.findPaymentHistoryBySubscription(subscriptionId); }
    public BigDecimal calculateTotalRealizedPaymentsInBaseCurrency() {return financialAnalyticsUseCase.calculateRealizedPaymentsTotal(); }
    public Map<String, BigDecimal> getSpendingBreakdownByPaymentMethod() {return financialAnalyticsUseCase.calculateSpendingByPaymentMethod(); }
    public List<AuditLogEntry> getAuditLogs() { return repository.findAllAuditLogs(); }
    public List<Subscription> findSubscriptionsByAssignedMember(String memberQuery) {return subscriptionManagementUseCase.findSubscriptionsByAssignedMember(memberQuery); }
    public int offboardMemberFromAllSubscriptions(String memberEmailOrName) {
        int modifiedCount = subscriptionManagementUseCase.offboardMemberFromAllSubscriptions(memberEmailOrName);
        if (modifiedCount > 0) {
            notifyExchangeRatesUpdated();
        }
        return modifiedCount;
    }
    public Repository<FinancialRecord, String> getRepository() { return repository; }
    public SubscriptionManagementUseCase getSubscriptionManagementUseCase() { return subscriptionManagementUseCase; }
    public FinancialAnalyticsUseCase getFinancialAnalyticsUseCase() { return financialAnalyticsUseCase; }
    public InvoiceIngestionUseCase getInvoiceIngestionUseCase() {return new InvoiceIngestionUseCase(portAdapter, portAdapter, portAdapter, exchangeRateProvider, baseCurrency); }
}

