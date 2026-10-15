package tr.edu.marmara.blm2005.subguard;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tr.edu.marmara.blm2005.subguard.exception.BudgetExceededException;
import tr.edu.marmara.blm2005.subguard.exception.InvalidAmountException;
import tr.edu.marmara.blm2005.subguard.model.*;
import tr.edu.marmara.blm2005.subguard.pattern.factory.FinancialRecordFactory;
import tr.edu.marmara.blm2005.subguard.pattern.strategy.FixedExchangeRateProvider;
import tr.edu.marmara.blm2005.subguard.repository.InMemoryFinancialRepository;
import tr.edu.marmara.blm2005.subguard.service.BudgetAnalysisService;
import tr.edu.marmara.blm2005.subguard.service.ServiceTemplateCatalog;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Adım 1 - Adım 4 Çekirdek OOP, Hazır Katalog ve İş Mantığı JUnit 5 Birim Testleri.
 */
class BudgetAnalysisServiceTest {

    private BudgetAnalysisService service;
    private FixedExchangeRateProvider rateProvider;

    @BeforeEach
    void setUp() {
        InMemoryFinancialRepository repo = new InMemoryFinancialRepository();
        rateProvider = new FixedExchangeRateProvider();
        rateProvider.updateRate(Currency.USD, new BigDecimal("35.00"));
        service = new BudgetAnalysisService(repo, rateProvider, new BigDecimal("1000.00"));
    }

    @Test
    @DisplayName("Çok biçimli (Polymorphic) aylık maliyet hesaplaması doğru çalışmalı")
    void shouldCalculatePolymorphicMonthlyCostCorrectly() {
        Subscription monthly = FinancialRecordFactory.createSubscription(
                BillingCycle.MONTHLY, "Spotify", new BigDecimal("100.00"),
                Currency.TRY, Category.STREAMING, LocalDate.now(), "ali@gmail.com"
        );

        Subscription annualUsd = FinancialRecordFactory.createSubscription(
                BillingCycle.ANNUAL, "GitHub Copilot", new BigDecimal("120.00"),
                Currency.USD, Category.SOFTWARE, LocalDate.now(), "ali@marun.edu.tr"
        );

        service.addRecord(monthly);
        service.addRecord(annualUsd);

        assertEquals(new BigDecimal("450.00"), service.calculateTotalMonthlyCostInTRY());
    }

    @Test
    @DisplayName("Hazır Servis Şablonu Kataloğu (Prototype) abonelik nesnesini doğru üretmeli")
    void shouldCreateSubscriptionFromPresetCatalog() {
        List<ServicePreset> presets = ServiceTemplateCatalog.getAllPresets();
        assertFalse(presets.isEmpty());

        ServicePreset firstPreset = presets.get(0).clone();
        Subscription created = firstPreset.createSubscriptionInstance(LocalDate.now(), "ogrenci@marun.edu.tr");

        assertNotNull(created.getId());
        assertEquals(firstPreset.getDefaultAmount(), created.getBaseAmount());
        assertEquals("ogrenci@marun.edu.tr", created.getAssociatedEmail());
    }

    @Test
    @DisplayName("Negatif veya sıfır tutar girildiğinde InvalidAmountException fırlatılmalı")
    void shouldThrowInvalidAmountExceptionForNegativeAmount() {
        assertThrows(InvalidAmountException.class, () ->
                FinancialRecordFactory.createSubscription(
                        BillingCycle.MONTHLY, "Geçersiz", new BigDecimal("-10.00"),
                        Currency.TRY, Category.OTHER, LocalDate.now(), "test@gmail.com"
                )
        );
    }

    @Test
    @DisplayName("Aylık bütçe limiti aşıldığında BudgetExceededException fırlatılmalı")
    void shouldThrowBudgetExceededExceptionWhenLimitExceeded() {
        Subscription expensiveSub = FinancialRecordFactory.createSubscription(
                BillingCycle.MONTHLY, "Bulut Sunucu", new BigDecimal("40.00"),
                Currency.USD, Category.CLOUD, LocalDate.now(), "devops@gmail.com"
        );

        service.addRecord(expensiveSub);

        BudgetExceededException exception = assertThrows(
                BudgetExceededException.class,
                () -> service.verifyBudgetCompliance()
        );
        assertEquals(new BigDecimal("400.00"), exception.getExceededAmount());
    }
}
