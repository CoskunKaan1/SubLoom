package com.subguard.ui.viewmodel;

import com.subguard.core.usecase.FinancialAnalyticsUseCase;
import com.subguard.exception.CurrencyConversionException;
import com.subguard.model.AccountType;
import com.subguard.model.Category;
import com.subguard.model.Currency;
import com.subguard.model.Subscription;
import com.subguard.repository.RepositoryPortAdapter;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.BudgetAnalysisService.CurrencyExposureSummary;
import com.subguard.util.I18n;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ReadOnlyListProperty;
import javafx.beans.property.ReadOnlyListWrapper;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * MVVM Katmanı: Gösterge paneli KPI özet kartlarını (aylık toplam yakım, yıllık tahmini harcama,
 * kurumsal bütçe sağlığı, döviz kur riski, sıradaki ödeme ve kategori dağılımı) reaktif
 * JavaFX {@code Property} nesneleriyle yöneten ViewModel sınıfı.
 */
public class DashboardKpiViewModel {

    /**
     * Saf veri taşıyıcı dilim modeli: ViewModel katmanının {@code javafx.scene.chart.PieChart}
     * UI bileşenine doğrudan bağımlı olmasını önler.
     */
    public record CategorySlice(String label, double value) {
    }

    private final BudgetAnalysisService budgetService;
    private final FinancialAnalyticsUseCase financialAnalyticsUseCase;
    private final AccountType accountType;

    private final StringProperty monthlyTotalFormatted = new SimpleStringProperty("");
    private final StringProperty monthlySubtitle = new SimpleStringProperty("");

    private final StringProperty annualForecastFormatted = new SimpleStringProperty("");
    private final StringProperty annualOrBudgetMain = new SimpleStringProperty("");
    private final StringProperty annualOrBudgetSubtitle = new SimpleStringProperty("");
    private final DoubleProperty companyBudgetProgress = new SimpleDoubleProperty(0.0);

    private final StringProperty fxRiskMain = new SimpleStringProperty("");
    private final StringProperty fxRiskSubtitle = new SimpleStringProperty("");

    private final StringProperty nextPaymentDueFormatted = new SimpleStringProperty("");
    private final StringProperty nextPaymentSubtitle = new SimpleStringProperty("");

    private final ReadOnlyListWrapper<CategorySlice> categoryDistribution =
            new ReadOnlyListWrapper<>(FXCollections.observableArrayList());

    public DashboardKpiViewModel(BudgetAnalysisService budgetService, AccountType accountType) {
        this.budgetService = Objects.requireNonNull(budgetService, "budgetService boş olamaz");
        this.accountType = accountType == null ? AccountType.COMPANY : accountType;
        RepositoryPortAdapter adapter = new RepositoryPortAdapter(budgetService.getRepository());
        this.financialAnalyticsUseCase = new FinancialAnalyticsUseCase(
                adapter,
                budgetService.getExchangeRateProvider(),
                budgetService.getBaseCurrency(),
                budgetService.getMonthlyBudgetLimit()
        );
        refreshKpis();
    }

    public DashboardKpiViewModel(BudgetAnalysisService budgetService,
                                 FinancialAnalyticsUseCase financialAnalyticsUseCase,
                                 AccountType accountType) {
        this.budgetService = Objects.requireNonNull(budgetService, "budgetService boş olamaz");
        this.financialAnalyticsUseCase = Objects.requireNonNull(financialAnalyticsUseCase, "financialAnalyticsUseCase boş olamaz");
        this.accountType = accountType == null ? AccountType.COMPANY : accountType;
        refreshKpis();
    }

    public StringProperty monthlyTotalFormattedProperty() {
        return monthlyTotalFormatted;
    }

    public StringProperty monthlySubtitleProperty() {
        return monthlySubtitle;
    }

    public StringProperty annualForecastFormattedProperty() {
        return annualForecastFormatted;
    }

    public StringProperty annualOrBudgetMainProperty() {
        return annualOrBudgetMain;
    }

    public StringProperty annualOrBudgetSubtitleProperty() {
        return annualOrBudgetSubtitle;
    }

    public DoubleProperty companyBudgetProgressProperty() {
        return companyBudgetProgress;
    }

    public StringProperty fxRiskMainProperty() {
        return fxRiskMain;
    }

    public StringProperty fxRiskSubtitleProperty() {
        return fxRiskSubtitle;
    }

    public StringProperty nextPaymentDueFormattedProperty() {
        return nextPaymentDueFormatted;
    }

    public StringProperty nextPaymentSubtitleProperty() {
        return nextPaymentSubtitle;
    }

    public ReadOnlyListProperty<CategorySlice> categoryDistributionProperty() {
        return categoryDistribution.getReadOnlyProperty();
    }

    public FinancialAnalyticsUseCase getFinancialAnalyticsUseCase() {
        return financialAnalyticsUseCase;
    }

    public final void refreshKpis() {
        Currency baseCurrency = budgetService.getBaseCurrency();
        String baseSym = baseCurrency.getSymbol();
        financialAnalyticsUseCase.setExchangeRateProvider(budgetService.getExchangeRateProvider());
        financialAnalyticsUseCase.setBaseCurrency(baseCurrency);
        if (budgetService.getMonthlyBudgetLimit() != null && budgetService.getMonthlyBudgetLimit().compareTo(BigDecimal.ZERO) > 0) {
            financialAnalyticsUseCase.setMonthlyBudgetLimit(budgetService.getMonthlyBudgetLimit());
        }

        try {
            BigDecimal monthlyTotal = budgetService.calculateTotalMonthlyCost();
            BigDecimal annualTotal = budgetService.calculateAnnualProjection();
            long activeCount = budgetService.getActiveSubscriptionCount();
            int totalCount = budgetService.getAllRecords().size();

            String formattedMonthly = I18n.formatAmount(monthlyTotal, baseSym);
            String formattedAnnual = I18n.formatAmount(annualTotal, baseSym);
            monthlyTotalFormatted.set(formattedMonthly);
            annualForecastFormatted.set(formattedAnnual);

            if (accountType == AccountType.PERSONAL) {
                monthlySubtitle.set(String.format(
                        I18n.trEn("%d aktif abonelik üzerinden aylık toplam (%s)",
                                "Monthly total across %d active subscriptions (%s)"),
                        activeCount, baseCurrency.name()));

                annualOrBudgetMain.set(formattedAnnual);
                annualOrBudgetSubtitle.set(I18n.trEn("12 aylık tahmini harcama toplamı", "12-month projected spending total"));
            } else {
                monthlySubtitle.set(I18n.trEn("Yıllık Projeksiyon: ", "Annual Projection: ") + formattedAnnual);

                BigDecimal limit = budgetService.getMonthlyBudgetLimit();
                BigDecimal remaining = budgetService.calculateRemainingBudget();
                double percent = limit.compareTo(BigDecimal.ZERO) > 0
                        ? monthlyTotal.divide(limit, 4, RoundingMode.HALF_UP).doubleValue() * 100.0
                        : 0.0;
                long roundedPct = Math.round(percent);

                if (remaining.compareTo(BigDecimal.ZERO) >= 0) {
                    annualOrBudgetMain.set(I18n.formatAmount(remaining, baseSym)
                            + " " + I18n.trEn("Kalan", "Remaining"));
                } else {
                    annualOrBudgetMain.set("-" + I18n.formatAmount(remaining.abs(), baseSym)
                            + " " + I18n.trEn("Aşım!", "Over!"));
                }
                annualOrBudgetSubtitle.set(I18n.trEn(
                        String.format("Limit: %s  •  Kullanım: %%%d", I18n.formatAmount(limit, baseSym), roundedPct),
                        String.format("Limit: %s  •  Usage: %d%%", I18n.formatAmount(limit, baseSym), roundedPct)
                ));
                companyBudgetProgress.set(Math.min(1.0, Math.max(0.0, percent / 100.0)));

                CurrencyExposureSummary exposure = budgetService.getCurrencyExposureSummary();
                BigDecimal fxShare = exposure.foreignCurrencySharePercent();
                fxRiskMain.set(String.format(I18n.trEn("%d Aktif / %d Kayıt", "%d Active / %d Records"), activeCount, totalCount));
                if (exposure.highestForeignCurrency() != null && fxShare.compareTo(BigDecimal.ZERO) > 0) {
                    fxRiskSubtitle.set(I18n.trEn(
                            String.format("Kur Riski: %%%s Döviz (En yüksek: %s %%%s)",
                                    fxShare.toPlainString(),
                                    exposure.highestForeignCurrency().name(),
                                    exposure.highestForeignSharePercent().toPlainString()),
                            String.format("FX Exposure: %s%% Foreign (Top: %s %s%%)",
                                    fxShare.toPlainString(),
                                    exposure.highestForeignCurrency().name(),
                                    exposure.highestForeignSharePercent().toPlainString())
                    ));
                } else {
                    fxRiskSubtitle.set(I18n.trEn(
                            String.format("Kur Riski: %%%s Döviz Maruziyeti", fxShare.toPlainString()),
                            String.format("FX Exposure: %s%% Foreign Currency", fxShare.toPlainString())
                    ));
                }
            }

            Map<Category, BigDecimal> catBreakdown = budgetService.getCategoryBreakdownInBaseCurrency();
            List<CategorySlice> slices = new ArrayList<>();
            for (Map.Entry<Category, BigDecimal> entry : catBreakdown.entrySet()) {
                if (entry.getValue() != null && entry.getValue().compareTo(BigDecimal.ZERO) > 0) {
                    slices.add(new CategorySlice(entry.getKey().getDisplayName(), entry.getValue().doubleValue()));
                }
            }
            categoryDistribution.setAll(slices);
        } catch (CurrencyConversionException ex) {
            monthlyTotalFormatted.set(I18n.trEn("Kur Eksik", "Rate Missing"));
            monthlySubtitle.set(ex.getMessage());
        }

        List<Subscription> upcoming = budgetService.getUpcomingSubscriptions(LocalDate.now(), 30);
        if (upcoming.isEmpty()) {
            nextPaymentDueFormatted.set(I18n.trEn("Ödeme Yok", "No Bills"));
            nextPaymentSubtitle.set(I18n.trEn("30 gün içinde tahsilat bulunmuyor", "No billing due within 30 days"));
        } else {
            Subscription nearest = upcoming.get(0);
            long days = nearest.getDaysUntilNextBilling(LocalDate.now());
            String when = days == 0 ? I18n.trEn("Bugün", "Today") : (days + I18n.trEn(" gün sonra", " days left"));
            nextPaymentDueFormatted.set(nearest.getTitle());
            nextPaymentSubtitle.set(when + " • " + I18n.formatAmount(nearest.getBaseAmount(), nearest.getCurrency().getSymbol()));
        }
    }
}
