package com.subguard;

import com.subguard.core.usecase.FinancialAnalyticsUseCase;
import com.subguard.core.usecase.FinancialAnalyticsUseCase.LicenseSeatUtilization;
import com.subguard.exception.BudgetExceededException;
import com.subguard.model.AnnualSubscription;
import com.subguard.model.Category;
import com.subguard.model.Currency;
import com.subguard.model.MonthlySubscription;
import com.subguard.model.OneTimeExpense;
import com.subguard.model.PaymentHistoryEntry;
import com.subguard.pattern.strategy.FixedExchangeRateProvider;
import com.subguard.repository.InMemoryFinancialRepository;
import com.subguard.service.BudgetAnalysisService.CurrencyExposureSummary;
import com.subguard.service.BudgetAnalysisService.DepartmentBudgetStatus;
import com.subguard.service.BudgetAnalysisService.DepartmentBudgetSummary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Faz 4.2: Clean Architecture {@link FinancialAnalyticsUseCase} birim testleri.
 * Bellek içi port adaptörü ile aylık yakım, yıllık tahmin, departman tavan bütçe analizi,
 * kur riski maruziyeti ve lisans koltuk doluluk hesaplamalarını doğrular.
 */
class FinancialAnalyticsUseCaseTest {

    private InMemoryFinancialRepository repository;
    private FixedExchangeRateProvider rateProvider;
    private FinancialAnalyticsUseCase analyticsUseCase;

    @BeforeEach
    void setUp() {
        repository = new InMemoryFinancialRepository();
        rateProvider = new FixedExchangeRateProvider();
        rateProvider.updateRate(Currency.USD, new BigDecimal("35.00"));
        rateProvider.updateRate(Currency.EUR, new BigDecimal("38.00"));
        analyticsUseCase = new FinancialAnalyticsUseCase(
                repository, rateProvider, Currency.TRY, new BigDecimal("5000.00")
        );
    }

    @Test
    @DisplayName("Aylık yakım (monthly burn) ve yıllıklaştırılmış maliyet tahmini (annual forecast) doğru hesaplanmalı")
    void shouldCalculateMonthlyBurnAndAnnualForecastAccurately() {
        MonthlySubscription spotify = new MonthlySubscription(
                "Spotify", new BigDecimal("100.00"), Currency.TRY,
                Category.STREAMING, LocalDate.now(), "user@subloom.io"
        );
        AnnualSubscription github = new AnnualSubscription(
                "GitHub Copilot", new BigDecimal("120.00"), Currency.USD,
                Category.SOFTWARE, LocalDate.now(), "dev@subloom.io", BigDecimal.ZERO
        );
        OneTimeExpense domain = new OneTimeExpense(
                "Domain Kaydı", new BigDecimal("500.00"), Currency.TRY,
                Category.UTILITY, LocalDate.now(), "Cloudflare"
        );

        repository.save(spotify);
        repository.save(github);
        repository.save(domain);

        // Aylık: 100 TRY + (120 USD * 35 / 12 = 350 TRY) + 500 TRY (bu ayki tek seferlik) = 950.00 TRY
        assertEquals(new BigDecimal("950.00"), analyticsUseCase.calculateMonthlyBurn());

        // Yıllık: (100 * 12 = 1200 TRY) + (120 * 35 = 4200 TRY) + 500 TRY (tek seferlik 1 kez) = 5900.00 TRY
        assertEquals(new BigDecimal("5900.00"), analyticsUseCase.calculateAnnualForecast());
        assertEquals(new BigDecimal("4050.00"), analyticsUseCase.calculateRemainingBudget());
    }

    @Test
    @DisplayName("Departman bütçe tavanı analizi NORMAL, WARNING ve EXCEEDED durumlarını doğru tespit etmeli")
    void shouldAnalyzeDepartmentBudgetsCorrectly() {
        MonthlySubscription engSub = new MonthlySubscription(
                "AWS Cloud", new BigDecimal("100.00"), Currency.USD,
                Category.CLOUD, LocalDate.now(), "devops@subloom.io"
        );
        engSub.setDepartment("Mühendislik");
        repository.save(engSub); // 3500 TRY

        analyticsUseCase.setDepartmentBudget("Mühendislik", new BigDecimal("3000.00"), Currency.TRY);

        List<DepartmentBudgetSummary> summaries = analyticsUseCase.analyzeDepartmentBudgets();
        assertEquals(1, summaries.size());
        DepartmentBudgetSummary engSummary = summaries.get(0);
        assertEquals(DepartmentBudgetStatus.EXCEEDED, engSummary.status());
        assertEquals(new BigDecimal("3500.00"), engSummary.monthlySpend());
        assertEquals(new BigDecimal("500.00"), engSummary.exceededAmount());
    }

    @Test
    @DisplayName("Döviz kur riski maruziyeti ve lisans koltuk doluluk oranları doğru hesaplanmalı")
    void shouldCalculateCurrencyExposureAndSeatUtilization() {
        MonthlySubscription localSub = new MonthlySubscription(
                "Turkcell Fiber", new BigDecimal("700.00"), Currency.TRY,
                Category.UTILITY, LocalDate.now().plusDays(5), "it@subloom.io"
        );
        localSub.setLicenseTotalSeats(10);
        localSub.setLicenseUsedSeats(8);

        MonthlySubscription usdSub = new MonthlySubscription(
                "Slack Business", new BigDecimal("20.00"), Currency.USD,
                Category.SOFTWARE, LocalDate.now().plusDays(2), "it@subloom.io"
        ); // 700 TRY
        usdSub.setLicenseTotalSeats(10);
        usdSub.setLicenseUsedSeats(6);

        repository.save(localSub);
        repository.save(usdSub);

        CurrencyExposureSummary exposure = analyticsUseCase.analyzeCurrencyExposure();
        assertEquals(new BigDecimal("1400.00"), exposure.totalMonthlyInBaseCurrency());
        assertEquals(new BigDecimal("50.00"), exposure.foreignCurrencySharePercent());
        assertEquals(Currency.USD, exposure.highestForeignCurrency());

        LicenseSeatUtilization seatUtil = analyticsUseCase.calculateLicenseSeatUtilization();
        assertEquals(20, seatUtil.totalSeats());
        assertEquals(14, seatUtil.usedSeats());
        assertEquals(6, seatUtil.idleSeats());
        assertEquals(new BigDecimal("70.00"), seatUtil.utilizationPercent());
        // localSub 2 boş koltuk (700/10 * 2 = 140) + usdSub 4 boş koltuk (700/10 * 4 = 280) = 420.00 TRY
        assertEquals(new BigDecimal("420.00"), seatUtil.estimatedMonthlyIdleCostInBaseCurrency());

        Map<Category, BigDecimal> catDist = analyticsUseCase.calculateCategoryDistribution();
        assertEquals(new BigDecimal("700.00"), catDist.get(Category.SOFTWARE));
        assertEquals(new BigDecimal("700.00"), catDist.get(Category.UTILITY));
    }

    @Test
    @DisplayName("Gerçekleşen ödeme kaydı ve kurumsal bütçe aşımı kontrolü doğru çalışmalı")
    void shouldRecordRealizedPaymentAndCheckBudgetCompliance() {
        MonthlySubscription sub = new MonthlySubscription(
                "Enterprise SaaS", new BigDecimal("200.00"), Currency.USD,
                Category.SOFTWARE, LocalDate.now(), "ops@subloom.io"
        ); // 7000 TRY > 5000 TRY limit
        repository.save(sub);

        assertThrows(BudgetExceededException.class, () -> analyticsUseCase.verifyBudgetCompliance());

        PaymentHistoryEntry payment = analyticsUseCase.recordSubscriptionPayment(sub, LocalDate.of(2026, 10, 20), "Ekim faturası");
        assertNotNull(payment);
        assertEquals(new BigDecimal("7000.00"), analyticsUseCase.calculateRealizedPaymentsTotal());
    }
}
