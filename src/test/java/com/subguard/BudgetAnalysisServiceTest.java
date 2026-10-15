package com.subguard;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import com.subguard.exception.BudgetExceededException;
import com.subguard.exception.InvalidAmountException;
import com.subguard.model.*;
import com.subguard.pattern.factory.FinancialRecordFactory;
import com.subguard.pattern.strategy.FixedExchangeRateProvider;
import com.subguard.repository.InMemoryFinancialRepository;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.ServiceTemplateCatalog;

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
                Currency.USD, Category.SOFTWARE, LocalDate.now(), "ali@example.com"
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
        Subscription created = firstPreset.createSubscriptionInstance(LocalDate.now(), "kullanici@example.com");

        assertNotNull(created.getId());
        assertEquals(firstPreset.getDefaultAmount(), created.getBaseAmount());
        assertEquals("kullanici@example.com", created.getAssociatedEmail());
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
