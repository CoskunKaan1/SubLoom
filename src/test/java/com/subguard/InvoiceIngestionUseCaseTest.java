package com.subguard;

import com.subguard.core.usecase.InvoiceIngestionUseCase;
import com.subguard.core.usecase.InvoiceIngestionUseCase.IngestionResult;
import com.subguard.model.BillingCycle;
import com.subguard.model.Category;
import com.subguard.model.Currency;
import com.subguard.model.MonthlySubscription;
import com.subguard.pattern.strategy.FixedExchangeRateProvider;
import com.subguard.repository.InMemoryFinancialRepository;
import com.subguard.scanner.DetectedSubscription;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Faz 4.2: Clean Architecture {@link InvoiceIngestionUseCase} birim testleri.
 */
class InvoiceIngestionUseCaseTest {

    private InMemoryFinancialRepository repository;
    private InvoiceIngestionUseCase ingestionUseCase;

    @BeforeEach
    void setUp() {
        repository = new InMemoryFinancialRepository();
        FixedExchangeRateProvider rates = new FixedExchangeRateProvider();
        ingestionUseCase = new InvoiceIngestionUseCase(repository, rates, Currency.TRY);
    }

    @Test
    @DisplayName("Fatura tarama çıktıları mükerrerlik filtresinden geçirilmeli ve fiyat artışı algılanmalı")
    void shouldIngestDeduplicateAndDetectPriceIncrease() {
        MonthlySubscription existingNetflix = new MonthlySubscription(
                "Netflix", new BigDecimal("149.99"), Currency.TRY,
                Category.STREAMING, LocalDate.of(2026, 9, 15), "user@subloom.io"
        );
        existingNetflix.setWorkspaceId("ws-1");
        repository.save(existingNetflix);

        DetectedSubscription netflixIncreased = new DetectedSubscription(
                "Netflix", new BigDecimal("229.99"), Currency.TRY,
                Category.STREAMING, BillingCycle.MONTHLY,
                LocalDate.of(2026, 10, 15), "user@subloom.io", "E-Posta Fatura"
        );
        DetectedSubscription spotifyNew = new DetectedSubscription(
                "Spotify", new BigDecimal("59.99"), Currency.TRY,
                Category.OTHER, BillingCycle.MONTHLY,
                LocalDate.of(2026, 10, 18), "user@subloom.io", "Kredi Kartı Ekstresi"
        );
        DetectedSubscription spotifyDuplicate = new DetectedSubscription(
                "Spotify", new BigDecimal("59.99"), Currency.TRY,
                Category.STREAMING, BillingCycle.MONTHLY,
                LocalDate.of(2026, 10, 18), "user@subloom.io", "Kredi Kartı Ekstresi"
        );

        IngestionResult result = ingestionUseCase.ingestDetectedSubscriptions(
                List.of(netflixIncreased, spotifyNew, spotifyDuplicate), "ws-1"
        );

        assertEquals(1, result.addedCount());
        assertEquals(1, result.updatedPriceCount());
        assertEquals(1, result.skippedDuplicateCount());
        assertTrue(result.errors().isEmpty());
        assertEquals(2, repository.count());
        assertEquals(new BigDecimal("229.99"), repository.findById(existingNetflix.getId()).orElseThrow().getBaseAmount());
        assertEquals(2, repository.findAllPaymentHistory().size());
    }
}
