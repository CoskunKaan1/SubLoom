package com.subguard.model;

import com.subguard.service.BudgetAnalysisService.CurrencyExposureSummary;
import com.subguard.service.BudgetAnalysisService.DepartmentBudgetSummary;
import com.subguard.service.BudgetAnalysisService.PriceChangeAnalysis;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

/**
 * Yönetici Özeti (Executive Summary) PDF raporu ve kurumsal ekranlar için
 * tüm finansal KPI, departman bütçe durumu, döviz dağılımı, fiyat artışları ve
 * atıl koltuk analizini taşıyan veri modeli.
 */
public record ExecutiveReportData(
        String companyName,
        String reportPeriod,
        LocalDate generatedDate,
        Currency baseCurrency,
        BigDecimal totalMonthlyCost,
        BigDecimal totalAnnualCost,
        BigDecimal companyBudgetLimit,
        BigDecimal remainingCompanyBudget,
        int activeSubscriptionCount,
        List<UpcomingRenewalItem> upcomingRenewals,
        List<PlannedCancellationItem> plannedCancellations,
        List<DepartmentBudgetSummary> departmentSummaries,
        CurrencyExposureSummary currencyExposure,
        List<PriceChangeAnalysis> priceIncreaseAlerts,
        IdleSeatSummary idleSeatSummary
) {

    public ExecutiveReportData {
        companyName = (companyName == null || companyName.isBlank()) ? "SubLoom Enterprise" : companyName.trim();
        reportPeriod = (reportPeriod == null || reportPeriod.isBlank()) ? LocalDate.now().toString().substring(0, 7) : reportPeriod.trim();
        generatedDate = generatedDate == null ? LocalDate.now() : generatedDate;
        baseCurrency = baseCurrency == null ? Currency.TRY : baseCurrency;
        totalMonthlyCost = totalMonthlyCost == null ? BigDecimal.ZERO : totalMonthlyCost;
        totalAnnualCost = totalAnnualCost == null ? BigDecimal.ZERO : totalAnnualCost;
        companyBudgetLimit = companyBudgetLimit == null ? BigDecimal.ZERO : companyBudgetLimit;
        remainingCompanyBudget = remainingCompanyBudget == null ? BigDecimal.ZERO : remainingCompanyBudget;
        upcomingRenewals = upcomingRenewals == null ? Collections.emptyList() : List.copyOf(upcomingRenewals);
        plannedCancellations = plannedCancellations == null ? Collections.emptyList() : List.copyOf(plannedCancellations);
        departmentSummaries = departmentSummaries == null ? Collections.emptyList() : List.copyOf(departmentSummaries);
        priceIncreaseAlerts = priceIncreaseAlerts == null ? Collections.emptyList() : List.copyOf(priceIncreaseAlerts);
    }

    public String getOrganizationName() {
        return companyName;
    }

    public record UpcomingRenewalItem(
            String title,
            String department,
            LocalDate renewalDate,
            long daysRemaining,
            BigDecimal originalAmount,
            Currency originalCurrency,
            BigDecimal monthlyCostInBaseCurrency
    ) {}

    public record PlannedCancellationItem(
            String title,
            String department,
            LocalDate targetCancellationDate,
            String reason,
            BigDecimal monthlyCostInBaseCurrency
    ) {}

    public record IdleSeatSummary(
            int totalPurchasedSeats,
            int totalUsedSeats,
            int idleSeats,
            BigDecimal estimatedMonthlyIdleCostInBaseCurrency,
            boolean seatDataAvailable
    ) {
        public int totalIdleSeats() {
            return idleSeats;
        }
    }
}
