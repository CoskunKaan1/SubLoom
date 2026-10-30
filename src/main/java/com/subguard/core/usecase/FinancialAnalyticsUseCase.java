package com.subguard.core.usecase;

import com.subguard.core.port.AuditAndPriceHistoryPort;
import com.subguard.core.port.DepartmentBudgetPort;
import com.subguard.core.port.PaymentLedgerPort;
import com.subguard.core.port.SubscriptionPort;
import com.subguard.exception.BudgetExceededException;
import com.subguard.exception.InvalidAmountException;
import com.subguard.model.AnnualSubscription;
import com.subguard.model.Category;
import com.subguard.model.Currency;
import com.subguard.model.DepartmentBudget;
import com.subguard.model.ExecutiveReportData;
import com.subguard.model.ExecutiveReportData.IdleSeatSummary;
import com.subguard.model.ExecutiveReportData.PlannedCancellationItem;
import com.subguard.model.ExecutiveReportData.UpcomingRenewalItem;
import com.subguard.model.FinancialRecord;
import com.subguard.model.MonthlySubscription;
import com.subguard.model.OneTimeExpense;
import com.subguard.model.PaymentHistoryEntry;
import com.subguard.model.PriceHistoryEntry;
import com.subguard.model.Subscription;
import com.subguard.pattern.strategy.ExchangeRateProvider;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.BudgetAnalysisService.CategoryOverlapWarning;
import com.subguard.service.BudgetAnalysisService.CurrencyExposureSummary;
import com.subguard.service.BudgetAnalysisService.DepartmentBudgetStatus;
import com.subguard.service.BudgetAnalysisService.DepartmentBudgetSummary;
import com.subguard.service.BudgetAnalysisService.PriceChangeAnalysis;
import com.subguard.service.BudgetAnalysisService.SavingsRecommendation;
import com.subguard.service.CurrencyConversionService;
import com.subguard.service.ServiceTemplateCatalog;
import com.subguard.service.ServiceTemplateCatalog.AnnualPlanMapping;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Clean Architecture Use-Case: Aylık yakım (monthly burn), yıllıklaştırılmış maliyet tahmini,
 * departman tavan bütçe analizi, döviz kur riski maruziyeti, yıllık plana geçiş tasarruf önerileri,
 * fiyat artış geçmişi analizi ve lisans koltuk doluluk oranlarını hesaplayan saf Java analitik iş mantığı sınıfı.
 * Hiçbir JavaFX veya UI paketine bağımlı değildir.
 */
public class FinancialAnalyticsUseCase {

    private static final BigDecimal TWELVE = new BigDecimal("12");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    public record LicenseSeatUtilization(
            int totalSeats,
            int usedSeats,
            int idleSeats,
            BigDecimal utilizationPercent,
            BigDecimal estimatedMonthlyIdleCostInBaseCurrency
    ) {}

    private final SubscriptionPort subscriptionPort;
    private final PaymentLedgerPort paymentLedgerPort;
    private final DepartmentBudgetPort departmentBudgetPort;
    private final AuditAndPriceHistoryPort auditAndPricePort;
    private ExchangeRateProvider rateProvider;
    private Currency baseCurrency;
    private BigDecimal monthlyBudgetLimit;

    public FinancialAnalyticsUseCase(SubscriptionPort subscriptionPort,
                                     PaymentLedgerPort paymentLedgerPort,
                                     DepartmentBudgetPort departmentBudgetPort,
                                     AuditAndPriceHistoryPort auditAndPricePort,
                                     ExchangeRateProvider rateProvider,
                                     Currency baseCurrency,
                                     BigDecimal monthlyBudgetLimit) {
        this.subscriptionPort = Objects.requireNonNull(subscriptionPort, "subscriptionPort boş olamaz");
        this.paymentLedgerPort = Objects.requireNonNull(paymentLedgerPort, "paymentLedgerPort boş olamaz");
        this.departmentBudgetPort = Objects.requireNonNull(departmentBudgetPort, "departmentBudgetPort boş olamaz");
        this.auditAndPricePort = auditAndPricePort;
        this.rateProvider = Objects.requireNonNull(rateProvider, "rateProvider boş olamaz");
        this.baseCurrency = baseCurrency == null ? Currency.TRY : baseCurrency;
        this.monthlyBudgetLimit = (monthlyBudgetLimit == null || monthlyBudgetLimit.compareTo(BigDecimal.ZERO) <= 0)
                ? new BigDecimal("25000.00")
                : monthlyBudgetLimit.setScale(2, RoundingMode.HALF_UP);
    }

    public <R extends SubscriptionPort & PaymentLedgerPort & DepartmentBudgetPort & AuditAndPriceHistoryPort>
    FinancialAnalyticsUseCase(R repository,
                              ExchangeRateProvider rateProvider,
                              Currency baseCurrency,
                              BigDecimal monthlyBudgetLimit) {
        this(repository, repository, repository, repository, rateProvider, baseCurrency, monthlyBudgetLimit);
    }

    public <R extends SubscriptionPort & PaymentLedgerPort & DepartmentBudgetPort & AuditAndPriceHistoryPort>
    FinancialAnalyticsUseCase(R repository, ExchangeRateProvider rateProvider) {
        this(repository, repository, repository, repository, rateProvider, Currency.TRY, new BigDecimal("25000.00"));
    }

    public Currency getBaseCurrency() {
        return baseCurrency;
    }

    public void setBaseCurrency(Currency newBaseCurrency) {
        Currency target = Objects.requireNonNull(newBaseCurrency, "Baz para birimi boş olamaz");
        if (this.baseCurrency != target) {
            this.monthlyBudgetLimit = getCurrencyConversionService()
                    .convert(this.monthlyBudgetLimit, this.baseCurrency, target);
            this.baseCurrency = target;
        }
    }

    public BigDecimal getMonthlyBudgetLimit() {
        return monthlyBudgetLimit;
    }

    public void setMonthlyBudgetLimit(BigDecimal limit) {
        if (limit == null || limit.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidAmountException("Aylık bütçe limiti sıfırdan büyük olmalıdır.", limit);
        }
        this.monthlyBudgetLimit = limit.setScale(2, RoundingMode.HALF_UP);
    }

    public ExchangeRateProvider getExchangeRateProvider() {
        return rateProvider;
    }

    public void setExchangeRateProvider(ExchangeRateProvider rateProvider) {
        this.rateProvider = Objects.requireNonNull(rateProvider, "rateProvider boş olamaz");
    }

    public CurrencyConversionService getCurrencyConversionService() {
        return new CurrencyConversionService(rateProvider, true);
    }

    public BigDecimal calculateRecordMonthlyCost(FinancialRecord record, Currency targetCurrency) {
        if (record == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        Currency target = targetCurrency == null ? baseCurrency : targetCurrency;
        CurrencyConversionService conv = getCurrencyConversionService();
        if (record instanceof MonthlySubscription m) {
            if (!m.isActive()) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            return conv.convert(m.getEffectiveBaseAmount(), m.getCurrency(), target);
        }
        if (record instanceof AnnualSubscription a) {
            if (!a.isActive()) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal annualInTarget = conv.convert(a.getEffectiveAnnualAmount(), a.getCurrency(), target);
            return annualInTarget.divide(TWELVE, 2, RoundingMode.HALF_UP);
        }
        if (record instanceof OneTimeExpense o) {
            if (YearMonth.from(o.getPurchaseDate()).equals(YearMonth.now())) {
                return conv.convert(o.getBaseAmount(), o.getCurrency(), target);
            }
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return record.calculateMonthlyCost(rateProvider, target);
    }

    public BigDecimal calculateMonthlyBurn() {
        return calculateMonthlyBurn(baseCurrency);
    }

    public BigDecimal calculateMonthlyBurn(Currency targetCurrency) {
        return calculateMonthlyBurn(subscriptionPort.findAll(), targetCurrency);
    }

    public BigDecimal calculateMonthlyBurn(List<FinancialRecord> records, Currency targetCurrency) {
        Currency target = targetCurrency == null ? baseCurrency : targetCurrency;
        List<FinancialRecord> source = records == null ? subscriptionPort.findAll() : records;
        BigDecimal total = BigDecimal.ZERO;
        for (FinancialRecord record : source) {
            total = total.add(calculateRecordMonthlyCost(record, target));
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal calculateAnnualForecast() {
        return calculateAnnualForecast(baseCurrency);
    }

    public BigDecimal calculateAnnualForecast(Currency targetCurrency) {
        return calculateAnnualForecast(subscriptionPort.findAll(), targetCurrency);
    }

    public BigDecimal calculateAnnualForecast(List<FinancialRecord> records, Currency targetCurrency) {
        Currency target = targetCurrency == null ? baseCurrency : targetCurrency;
        CurrencyConversionService conv = getCurrencyConversionService();
        List<FinancialRecord> source = records == null ? subscriptionPort.findAll() : records;
        BigDecimal total = BigDecimal.ZERO;
        for (FinancialRecord record : source) {
            if (record instanceof AnnualSubscription a) {
                if (a.isActive()) {
                    total = total.add(conv.convert(a.getEffectiveAnnualAmount(), a.getCurrency(), target));
                }
            } else {
                BigDecimal monthly = calculateRecordMonthlyCost(record, target);
                total = total.add(record instanceof Subscription ? monthly.multiply(TWELVE) : monthly);
            }
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal calculateRemainingBudget() {
        return monthlyBudgetLimit.subtract(calculateMonthlyBurn()).setScale(2, RoundingMode.HALF_UP);
    }

    public void verifyBudgetCompliance() throws BudgetExceededException {
        BigDecimal currentTotal = calculateMonthlyBurn();
        if (currentTotal.compareTo(monthlyBudgetLimit) > 0) {
            throw new BudgetExceededException(monthlyBudgetLimit, currentTotal);
        }
    }

    public Map<Category, BigDecimal> calculateCategoryDistribution() {
        return calculateCategoryDistribution(baseCurrency);
    }

    public Map<Category, BigDecimal> calculateCategoryDistribution(Currency targetCurrency) {
        return calculateCategoryDistribution(subscriptionPort.findAll(), targetCurrency, true);
    }

    public Map<Category, BigDecimal> calculateCategoryDistribution(List<FinancialRecord> records,
                                                                   Currency targetCurrency,
                                                                   boolean includeZeroCategories) {
        Currency target = targetCurrency == null ? baseCurrency : targetCurrency;
        Map<Category, BigDecimal> map = new EnumMap<>(Category.class);
        if (includeZeroCategories) {
            for (Category cat : Category.values()) {
                map.put(cat, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            }
        }
        List<FinancialRecord> source = records == null ? subscriptionPort.findAll() : records;
        for (FinancialRecord record : source) {
            BigDecimal cost = calculateRecordMonthlyCost(record, target);
            if (cost.compareTo(BigDecimal.ZERO) > 0) {
                map.merge(record.getCategory(), cost, BigDecimal::add);
            }
        }
        return map;
    }

    public Map<String, BigDecimal> calculateDepartmentBreakdown() {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        for (FinancialRecord record : subscriptionPort.findAll()) {
            BigDecimal cost = calculateRecordMonthlyCost(record, baseCurrency);
            if (cost.compareTo(BigDecimal.ZERO) > 0) {
                String dept = (record.getDepartment() == null || record.getDepartment().isBlank())
                        ? "Genel"
                        : record.getDepartment().trim();
                map.merge(dept, cost, BigDecimal::add);
            }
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

    public Map<String, BigDecimal> calculateAccountBreakdown() {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        for (FinancialRecord record : subscriptionPort.findAll()) {
            BigDecimal monthlyCost = calculateRecordMonthlyCost(record, baseCurrency);
            if (monthlyCost.compareTo(BigDecimal.ZERO) <= 0) continue;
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

    public Map<String, BigDecimal> calculateSpendingByPaymentMethod() {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        for (FinancialRecord record : subscriptionPort.findAll()) {
            BigDecimal monthlyCost = calculateRecordMonthlyCost(record, baseCurrency);
            if (monthlyCost.compareTo(BigDecimal.ZERO) <= 0) continue;
            String method = (record.getPaymentMethod() == null || record.getPaymentMethod().isBlank())
                    ? "Kredi Kartı" : record.getPaymentMethod();
            map.merge(method, monthlyCost, BigDecimal::add);
        }
        return map;
    }

    public List<SavingsRecommendation> calculateAnnualSwitchRecommendations() {
        List<SavingsRecommendation> list = new ArrayList<>();
        CurrencyConversionService conv = getCurrencyConversionService();

        for (FinancialRecord record : subscriptionPort.findAll()) {
            if (!(record instanceof MonthlySubscription monthly) || !monthly.isActive()) {
                continue;
            }
            Optional<AnnualPlanMapping> optMapping = ServiceTemplateCatalog.findAnnualPlanMapping(monthly);
            if (optMapping.isEmpty()) continue;
            AnnualPlanMapping mapping = optMapping.get();

            BigDecimal monthlyInBase = calculateRecordMonthlyCost(monthly, baseCurrency);
            BigDecimal currentAnnualInBase = monthlyInBase.multiply(TWELVE).setScale(2, RoundingMode.HALF_UP);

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

            BigDecimal discountedAnnualInBase = conv.convert(catalogAnnualInSubCurrency, monthly.getCurrency(), baseCurrency);
            BigDecimal savingsInBase = currentAnnualInBase.subtract(discountedAnnualInBase).setScale(2, RoundingMode.HALF_UP);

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

    public List<CategoryOverlapWarning> calculateDuplicateCategoryWarnings() {
        Map<Category, List<Subscription>> grouped = new EnumMap<>(Category.class);
        for (FinancialRecord record : subscriptionPort.findAll()) {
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

    public DepartmentBudget setDepartmentBudget(String department, BigDecimal monthlyLimit, Currency currency) {
        Currency targetCur = currency == null ? baseCurrency : currency;
        return departmentBudgetPort.saveDepartmentBudget(new DepartmentBudget("default", department, monthlyLimit, targetCur));
    }

    public List<DepartmentBudgetSummary> analyzeDepartmentBudgets() {
        Map<String, DepartmentBudget> configuredBudgets = new LinkedHashMap<>();
        for (DepartmentBudget b : departmentBudgetPort.findAllDepartmentBudgets()) {
            configuredBudgets.put(b.getDepartment().trim().toLowerCase(Locale.ROOT), b);
        }

        Map<String, List<FinancialRecord>> recordsByDept = new LinkedHashMap<>();
        Map<String, String> canonicalDeptNames = new LinkedHashMap<>();

        for (FinancialRecord record : subscriptionPort.findAll()) {
            String dept = (record.getDepartment() == null || record.getDepartment().isBlank())
                    ? "Genel" : record.getDepartment().trim();
            String key = dept.toLowerCase(Locale.ROOT);
            canonicalDeptNames.putIfAbsent(key, dept);
            recordsByDept.computeIfAbsent(key, k -> new ArrayList<>()).add(record);
        }
        for (DepartmentBudget b : configuredBudgets.values()) {
            String key = b.getDepartment().trim().toLowerCase(Locale.ROOT);
            canonicalDeptNames.putIfAbsent(key, b.getDepartment().trim());
            recordsByDept.putIfAbsent(key, List.of());
        }
        for (String corpDept : ServiceTemplateCatalog.CORPORATE_DEPARTMENTS) {
            if ("Genel".equalsIgnoreCase(corpDept)) continue;
            String key = corpDept.toLowerCase(Locale.ROOT);
            canonicalDeptNames.putIfAbsent(key, corpDept);
            recordsByDept.putIfAbsent(key, List.of());
        }

        CurrencyConversionService conv = getCurrencyConversionService();
        List<DepartmentBudgetSummary> summaries = new ArrayList<>();
        for (Map.Entry<String, List<FinancialRecord>> entry : recordsByDept.entrySet()) {
            String key = entry.getKey();
            String deptName = canonicalDeptNames.getOrDefault(key, key);
            DepartmentBudget budget = configuredBudgets.get(key);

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
                BigDecimal limit = conv.convert(budget.getMonthlyBudgetLimit(), budget.getBudgetCurrency(), baseCurrency);
                BigDecimal usagePct = limit.compareTo(BigDecimal.ZERO) > 0
                        ? spend.multiply(HUNDRED).divide(limit, 2, RoundingMode.HALF_UP)
                        : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                BigDecimal remaining = limit.subtract(spend).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
                BigDecimal exceeded = spend.subtract(limit).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

                DepartmentBudgetStatus status;
                if (usagePct.compareTo(BudgetAnalysisService.DEPT_BUDGET_EXCEEDED_THRESHOLD_PERCENT) > 0
                        || spend.compareTo(limit) > 0) {
                    status = DepartmentBudgetStatus.EXCEEDED;
                } else if (usagePct.compareTo(BudgetAnalysisService.DEPT_BUDGET_WARNING_THRESHOLD_PERCENT) >= 0) {
                    status = DepartmentBudgetStatus.WARNING;
                } else {
                    status = DepartmentBudgetStatus.NORMAL;
                }

                summaries.add(new DepartmentBudgetSummary(
                        deptName,
                        baseCurrency,
                        spend,
                        limit,
                        usagePct,
                        remaining,
                        exceeded,
                        status
                ));
            }
        }

        summaries.sort(Comparator.comparing(DepartmentBudgetSummary::monthlySpend).reversed());
        return summaries;
    }

    public CurrencyExposureSummary analyzeCurrencyExposure() {
        Map<Currency, BigDecimal> originalTotals = new EnumMap<>(Currency.class);
        Map<Currency, BigDecimal> baseTotals = new EnumMap<>(Currency.class);
        Map<Currency, BigDecimal> sharePercents = new EnumMap<>(Currency.class);

        for (FinancialRecord record : subscriptionPort.findAll()) {
            BigDecimal monthlyInBase = calculateRecordMonthlyCost(record, baseCurrency);
            if (monthlyInBase.compareTo(BigDecimal.ZERO) <= 0) continue;

            BigDecimal monthlyOriginal;
            if (record instanceof AnnualSubscription a) {
                monthlyOriginal = a.getEffectiveAnnualAmount().divide(TWELVE, 2, RoundingMode.HALF_UP);
            } else {
                monthlyOriginal = record.getEffectiveBaseAmount().setScale(2, RoundingMode.HALF_UP);
            }
            originalTotals.merge(record.getCurrency(), monthlyOriginal, BigDecimal::add);
            baseTotals.merge(record.getCurrency(), monthlyInBase, BigDecimal::add);
        }

        BigDecimal grandTotalBase = baseTotals.values().stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal domesticBase = baseTotals.getOrDefault(baseCurrency, BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal foreignBase = grandTotalBase.subtract(domesticBase).setScale(2, RoundingMode.HALF_UP);

        Currency topForeignCurrency = null;
        BigDecimal topForeignShare = BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);

        for (Map.Entry<Currency, BigDecimal> entry : baseTotals.entrySet()) {
            Currency cur = entry.getKey();
            BigDecimal inBase = entry.getValue().setScale(2, RoundingMode.HALF_UP);
            BigDecimal sharePct = grandTotalBase.compareTo(BigDecimal.ZERO) > 0
                    ? inBase.multiply(HUNDRED).divide(grandTotalBase, 1, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
            sharePercents.put(cur, sharePct);

            if (cur != baseCurrency && sharePct.compareTo(topForeignShare) > 0) {
                topForeignShare = sharePct;
                topForeignCurrency = cur;
            }
        }

        BigDecimal foreignSharePct = grandTotalBase.compareTo(BigDecimal.ZERO) > 0
                ? foreignBase.multiply(HUNDRED).divide(grandTotalBase, 1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);

        return new CurrencyExposureSummary(
                baseCurrency,
                originalTotals,
                baseTotals,
                sharePercents,
                grandTotalBase,
                foreignBase,
                foreignSharePct,
                topForeignCurrency,
                topForeignShare
        );
    }

    public LicenseSeatUtilization calculateLicenseSeatUtilization() {
        int totalSeats = 0;
        int usedSeats = 0;
        BigDecimal idleMonthlyCost = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        for (Subscription sub : subscriptionPort.findActiveSubscriptions()) {
            int subTotal = Math.max(1, sub.getLicenseTotalSeats());
            int subUsed = Math.max(0, Math.min(subTotal, sub.getLicenseUsedSeats()));
            int subIdle = Math.max(0, subTotal - subUsed);

            totalSeats += subTotal;
            usedSeats += subUsed;

            if (subIdle > 0) {
                BigDecimal subMonthlyBase = calculateRecordMonthlyCost(sub, baseCurrency);
                BigDecimal idleCost = subMonthlyBase
                        .multiply(BigDecimal.valueOf(subIdle))
                        .divide(BigDecimal.valueOf(subTotal), 2, RoundingMode.HALF_UP);
                idleMonthlyCost = idleMonthlyCost.add(idleCost).setScale(2, RoundingMode.HALF_UP);
            }
        }

        int idleSeats = Math.max(0, totalSeats - usedSeats);
        BigDecimal utilizationPct = totalSeats > 0
                ? BigDecimal.valueOf(usedSeats).multiply(HUNDRED).divide(BigDecimal.valueOf(totalSeats), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        return new LicenseSeatUtilization(
                totalSeats,
                usedSeats,
                idleSeats,
                utilizationPct,
                idleMonthlyCost
        );
    }

    public IdleSeatSummary calculateIdleSeatSummary() {
        LicenseSeatUtilization util = calculateLicenseSeatUtilization();
        return new IdleSeatSummary(
                util.totalSeats(),
                util.usedSeats(),
                util.idleSeats(),
                util.estimatedMonthlyIdleCostInBaseCurrency(),
                util.totalSeats() > 0
        );
    }

    public List<Subscription> findUpcomingSubscriptions(LocalDate referenceDate, int withinDays) {
        return findUpcomingSubscriptions(subscriptionPort.findAll(), referenceDate, withinDays);
    }

    public List<Subscription> findUpcomingSubscriptions(List<FinancialRecord> records, LocalDate referenceDate, int withinDays) {
        LocalDate ref = referenceDate == null ? LocalDate.now() : referenceDate;
        List<FinancialRecord> source = records == null ? subscriptionPort.findAll() : records;
        return source.stream()
                .filter(Subscription.class::isInstance)
                .map(Subscription.class::cast)
                .filter(Subscription::isActive)
                .filter(sub -> sub.isDueWithinDays(ref, withinDays))
                .sorted(Comparator.comparing(sub -> sub.getNextBillingDate(ref)))
                .collect(Collectors.toList());
    }

    public List<Subscription> findPlannedCancellations(List<FinancialRecord> records) {
        List<FinancialRecord> source = records == null ? subscriptionPort.findAll() : records;
        return source.stream()
                .filter(Subscription.class::isInstance)
                .map(Subscription.class::cast)
                .filter(Subscription::isCancellationPlanned)
                .sorted(Comparator.comparing(sub ->
                        sub.getPlannedCancellationDate() != null
                                ? sub.getPlannedCancellationDate()
                                : sub.getNextBillingDate(LocalDate.now())))
                .collect(Collectors.toList());
    }

    public Optional<Subscription> findNextUpcomingPayment(LocalDate referenceDate, int withinDays) {
        return findUpcomingSubscriptions(referenceDate, withinDays).stream().findFirst();
    }

    public List<PriceChangeAnalysis> analyzePriceChanges(LocalDate referenceDate) {
        if (auditAndPricePort == null) {
            return List.of();
        }
        LocalDate refDate = referenceDate == null ? LocalDate.now() : referenceDate;
        Map<String, FinancialRecord> recordsById = subscriptionPort.findAll().stream()
                .collect(Collectors.toMap(FinancialRecord::getId, r -> r, (a, b) -> a, LinkedHashMap::new));

        Map<String, List<PriceHistoryEntry>> grouped = new LinkedHashMap<>();
        for (PriceHistoryEntry entry : auditAndPricePort.findAllPriceHistory()) {
            grouped.computeIfAbsent(entry.getSubscriptionId(), k -> new ArrayList<>()).add(entry);
        }

        List<PriceChangeAnalysis> results = new ArrayList<>();
        for (Map.Entry<String, List<PriceHistoryEntry>> mapEntry : grouped.entrySet()) {
            String subId = mapEntry.getKey();
            FinancialRecord currentRec = recordsById.get(subId);
            List<PriceHistoryEntry> rawList = mapEntry.getValue();
            if (rawList.isEmpty()) continue;

            Currency targetCur = currentRec != null ? currentRec.getCurrency() : rawList.get(rawList.size() - 1).getCurrency();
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
            BigDecimal pct3m = computePeriodPercentChange(timeline, currentPrice, refDate.minusMonths(3));
            BigDecimal pct6m = computePeriodPercentChange(timeline, currentPrice, refDate.minusMonths(6));
            BigDecimal pct12m = computePeriodPercentChange(timeline, currentPrice, refDate.minusMonths(12));

            boolean warning = latestPct.compareTo(BudgetAnalysisService.PRICE_INCREASE_WARNING_THRESHOLD) > 0
                    || pct12m.compareTo(BudgetAnalysisService.PRICE_INCREASE_WARNING_THRESHOLD) > 0;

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

    private static BigDecimal calculatePercentChange(BigDecimal baseline, BigDecimal current) {
        if (baseline == null || baseline.compareTo(BigDecimal.ZERO) <= 0 || current == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return current.subtract(baseline)
                .multiply(HUNDRED)
                .divide(baseline, 2, RoundingMode.HALF_UP);
    }

    private BigDecimal computePeriodPercentChange(List<PriceHistoryEntry> timeline,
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

    public ExecutiveReportData buildExecutiveReportData(String companyName, String reportPeriod) {
        LocalDate today = LocalDate.now();
        String resolvedCompany = (companyName == null || companyName.isBlank())
                ? "Kurumsal Çalışma Alanı" : companyName.trim();
        String resolvedPeriod = (reportPeriod == null || reportPeriod.isBlank())
                ? YearMonth.from(today).format(DateTimeFormatter.ofPattern("yyyy-MM"))
                : reportPeriod.trim();

        List<UpcomingRenewalItem> renewals = findUpcomingSubscriptions(today, 30).stream()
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

        List<PlannedCancellationItem> cancellations = findPlannedCancellations(null).stream()
                .map(sub -> new PlannedCancellationItem(
                        sub.getTitle(),
                        sub.getDepartment(),
                        sub.getPlannedCancellationDate() != null ? sub.getPlannedCancellationDate() : sub.getNextBillingDate(today),
                        sub.getCancellationReason(),
                        calculateRecordMonthlyCost(sub, baseCurrency)
                ))
                .toList();

        List<PriceChangeAnalysis> alerts = analyzePriceChanges(today).stream()
                .filter(PriceChangeAnalysis::exceedsWarningThreshold)
                .collect(Collectors.toList());

        return new ExecutiveReportData(
                resolvedCompany,
                resolvedPeriod,
                today,
                baseCurrency,
                calculateMonthlyBurn(),
                calculateAnnualForecast(),
                monthlyBudgetLimit,
                calculateRemainingBudget(),
                subscriptionPort.findActiveSubscriptions().size(),
                renewals,
                cancellations,
                analyzeDepartmentBudgets(),
                analyzeCurrencyExposure(),
                alerts,
                calculateIdleSeatSummary()
        );
    }

    public BigDecimal calculateRealizedPaymentsTotal() {
        CurrencyConversionService conv = getCurrencyConversionService();
        BigDecimal total = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (PaymentHistoryEntry entry : paymentLedgerPort.findAllPaymentHistory()) {
            BigDecimal converted = entry.getCurrency() == baseCurrency
                    ? entry.getAmount()
                    : conv.convert(entry.getAmount(), entry.getCurrency(), baseCurrency);
            total = total.add(converted).setScale(2, RoundingMode.HALF_UP);
        }
        return total;
    }

    public PaymentHistoryEntry recordSubscriptionPayment(Subscription sub, LocalDate paymentDate, String notes) {
        Objects.requireNonNull(sub, "Abonelik boş olamaz");
        LocalDate date = paymentDate == null ? LocalDate.now() : paymentDate;
        BigDecimal amount = (sub instanceof AnnualSubscription a)
                ? a.getEffectiveAnnualAmount()
                : sub.getEffectiveBaseAmount();
        BigDecimal inBase = getCurrencyConversionService().convert(amount, sub.getCurrency(), baseCurrency);

        PaymentHistoryEntry entry = new PaymentHistoryEntry(
                sub.getWorkspaceId(),
                sub.getId(),
                sub.getTitle(),
                amount,
                sub.getCurrency(),
                inBase,
                baseCurrency,
                date,
                sub.getPaymentMethod(),
                notes
        );
        PaymentHistoryEntry saved = paymentLedgerPort.recordPayment(entry);
        if (auditAndPricePort != null) {
            auditAndPricePort.logAction(
                    sub.getWorkspaceId(),
                    "ODEME_KAYDEDILDI",
                    sub.getTitle(),
                    String.format("%s %s (%s)", amount.toPlainString(), sub.getCurrency().name(), date)
            );
        }
        return saved;
    }
}
