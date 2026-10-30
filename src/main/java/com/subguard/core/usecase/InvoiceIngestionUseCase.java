package com.subguard.core.usecase;

import com.subguard.core.port.AuditAndPriceHistoryPort;
import com.subguard.core.port.PaymentLedgerPort;
import com.subguard.core.port.SubscriptionPort;
import com.subguard.model.AnnualSubscription;
import com.subguard.model.Category;
import com.subguard.model.Currency;
import com.subguard.model.FinancialRecord;
import com.subguard.model.PaymentHistoryEntry;
import com.subguard.model.ServicePreset;
import com.subguard.model.Subscription;
import com.subguard.pattern.strategy.ExchangeRateProvider;
import com.subguard.scanner.DetectedSubscription;
import com.subguard.scanner.InvoiceScanException;
import com.subguard.scanner.InvoiceScanner;
import com.subguard.service.CurrencyConversionService;
import com.subguard.service.ServiceTemplateCatalog;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Clean Architecture Use-Case: PDF, CSV, EML ve Gmail OAuth tarayıcılarından
 * ({@link InvoiceScanner}) gelen fatura/ekstre çıktılarını normalize eden,
 * mükerrerlik filtresinden geçiren, hazır SaaS kataloğuyla zenginleştiren ve
 * {@link SubscriptionPort}, {@link PaymentLedgerPort}, {@link AuditAndPriceHistoryPort}
 * portlarına işleyen saf Java iş mantığı sınıfı.
 * Hiçbir JavaFX veya UI paketine bağımlı değildir.
 */
public class InvoiceIngestionUseCase {

    public record IngestionResult(
            int addedCount,
            int updatedPriceCount,
            int skippedDuplicateCount,
            List<FinancialRecord> processedRecords,
            List<String> errors
    ) {
        public int totalAffectedCount() {
            return addedCount + updatedPriceCount;
        }
    }

    private final SubscriptionPort subscriptionPort;
    private final PaymentLedgerPort paymentLedgerPort;
    private final AuditAndPriceHistoryPort auditAndPricePort;
    private final ExchangeRateProvider rateProvider;
    private final Currency baseCurrency;

    public InvoiceIngestionUseCase(SubscriptionPort subscriptionPort,
                                   PaymentLedgerPort paymentLedgerPort,
                                   AuditAndPriceHistoryPort auditAndPricePort,
                                   ExchangeRateProvider rateProvider,
                                   Currency baseCurrency) {
        this.subscriptionPort = Objects.requireNonNull(subscriptionPort, "subscriptionPort boş olamaz");
        this.paymentLedgerPort = Objects.requireNonNull(paymentLedgerPort, "paymentLedgerPort boş olamaz");
        this.auditAndPricePort = Objects.requireNonNull(auditAndPricePort, "auditAndPricePort boş olamaz");
        this.rateProvider = Objects.requireNonNull(rateProvider, "rateProvider boş olamaz");
        this.baseCurrency = baseCurrency == null ? Currency.TRY : baseCurrency;
    }

    public <R extends SubscriptionPort & PaymentLedgerPort & AuditAndPriceHistoryPort>
    InvoiceIngestionUseCase(R repository, ExchangeRateProvider rateProvider, Currency baseCurrency) {
        this(repository, repository, repository, rateProvider, baseCurrency);
    }

    public IngestionResult ingestFromScanner(InvoiceScanner scanner, String workspaceId) throws InvoiceScanException {
        Objects.requireNonNull(scanner, "scanner boş olamaz");
        List<DetectedSubscription> detected = scanner.scanInvoices();
        return ingestDetectedSubscriptions(detected, workspaceId);
    }

    public IngestionResult ingestDetectedSubscriptions(List<DetectedSubscription> detectedSubscriptions,
                                                       String workspaceId) {
        if (detectedSubscriptions == null || detectedSubscriptions.isEmpty()) {
            return new IngestionResult(0, 0, 0, List.of(), List.of());
        }

        String targetWorkspace = (workspaceId == null || workspaceId.isBlank()) ? "default" : workspaceId.trim();
        List<FinancialRecord> existingRecords = new ArrayList<>(subscriptionPort.findAll());
        Set<String> seenBatchFingerprints = new LinkedHashSet<>();

        int addedCount = 0;
        int updatedPriceCount = 0;
        int skippedDuplicateCount = 0;
        List<FinancialRecord> processed = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        CurrencyConversionService conversionService = new CurrencyConversionService(rateProvider, false);

        for (DetectedSubscription rawSuggestion : detectedSubscriptions) {
            if (rawSuggestion == null) continue;
            try {
                DetectedSubscription normalized = enrichWithCatalog(rawSuggestion);
                LocalDate invoiceDate = normalized.invoiceDate() == null ? LocalDate.now() : normalized.invoiceDate();
                String fingerprint = buildFingerprint(normalized, invoiceDate);
                if (!seenBatchFingerprints.add(fingerprint)) {
                    skippedDuplicateCount++;
                    continue;
                }

                Subscription existingMatch = findMatchingSubscription(existingRecords, normalized);
                if (existingMatch != null) {
                    boolean alreadyPaidOnDate = paymentLedgerPort.findPaymentsBySubscription(existingMatch.getId())
                            .stream()
                            .anyMatch(p -> invoiceDate.equals(p.getPaymentDate()));

                    if (existingMatch.getCurrency() == normalized.currency()
                            && existingMatch.getBaseAmount().compareTo(normalized.amount()) != 0) {
                        BigDecimal oldAmount = existingMatch.getBaseAmount();
                        existingMatch.setBaseAmount(normalized.amount());
                        subscriptionPort.save(existingMatch, invoiceDate, "INVOICE_SCAN");
                        auditAndPricePort.logAction(
                                targetWorkspace,
                                "FATURA_FIYAT_GUNCELLEME",
                                existingMatch.getTitle(),
                                String.format("Fatura taramasıyla fiyat güncellendi: %s -> %s %s",
                                        oldAmount.toPlainString(),
                                        normalized.amount().toPlainString(),
                                        normalized.currency().name())
                        );
                        recordLedgerEntry(existingMatch, normalized.amount(), invoiceDate, normalized.sourceDescription(), conversionService);
                        updatedPriceCount++;
                        processed.add(existingMatch);
                    } else if (alreadyPaidOnDate) {
                        skippedDuplicateCount++;
                    } else {
                        recordLedgerEntry(existingMatch, normalized.amount(), invoiceDate, normalized.sourceDescription(), conversionService);
                        processed.add(existingMatch);
                    }
                } else {
                    FinancialRecord created = normalized.toFinancialRecord();
                    created.setWorkspaceId(targetWorkspace);
                    subscriptionPort.save(created, invoiceDate, "INVOICE_SCAN");
                    existingRecords.add(created);

                    if (created instanceof Subscription sub) {
                        recordLedgerEntry(sub, normalized.amount(), invoiceDate, normalized.sourceDescription(), conversionService);
                    }
                    auditAndPricePort.logAction(
                            targetWorkspace,
                            "FATURA_TARAMA_KAYIT",
                            created.getTitle(),
                            String.format("Fatura/ekstre taramasıyla eklendi: %s %s",
                                    normalized.amount().toPlainString(),
                                    normalized.currency().name())
                    );
                    addedCount++;
                    processed.add(created);
                }
            } catch (RuntimeException ex) {
                errors.add(rawSuggestion.serviceName() + ": " + ex.getMessage());
            }
        }

        return new IngestionResult(addedCount, updatedPriceCount, skippedDuplicateCount, processed, errors);
    }

    private DetectedSubscription enrichWithCatalog(DetectedSubscription suggestion) {
        String rawName = suggestion.serviceName() == null ? "" : suggestion.serviceName().trim();
        Optional<ServicePreset> matchedPreset = ServiceTemplateCatalog.getAllPresets().stream()
                .filter(p -> p.getCycle() == suggestion.cycle())
                .filter(p -> p.getServiceName().equalsIgnoreCase(rawName)
                        || p.getFullTitle().equalsIgnoreCase(rawName)
                        || rawName.toLowerCase(Locale.ROOT).contains(p.getServiceName().toLowerCase(Locale.ROOT)))
                .findFirst();

        if (matchedPreset.isPresent()) {
            Category enrichedCategory = suggestion.category() == Category.OTHER
                    ? matchedPreset.get().getCategory()
                    : suggestion.category();
            return new DetectedSubscription(
                    suggestion.serviceName(),
                    suggestion.amount(),
                    suggestion.currency(),
                    enrichedCategory,
                    suggestion.cycle(),
                    suggestion.invoiceDate(),
                    suggestion.accountEmail(),
                    suggestion.sourceDescription()
            );
        }
        return suggestion;
    }

    private Subscription findMatchingSubscription(List<FinancialRecord> existingRecords,
                                                  DetectedSubscription suggestion) {
        String targetName = suggestion.serviceName() == null ? "" : suggestion.serviceName().trim().toLowerCase(Locale.ROOT);
        if (targetName.isEmpty()) return null;

        for (FinancialRecord record : existingRecords) {
            if (record instanceof Subscription sub) {
                String subTitle = sub.getTitle().trim().toLowerCase(Locale.ROOT);
                if (subTitle.equals(targetName)
                        || subTitle.contains(targetName)
                        || targetName.contains(subTitle)) {
                    return sub;
                }
            }
        }
        return null;
    }

    private void recordLedgerEntry(Subscription sub,
                                   BigDecimal amount,
                                   LocalDate paymentDate,
                                   String sourceNotes,
                                   CurrencyConversionService conversionService) {
        BigDecimal effectiveAmount = (sub instanceof AnnualSubscription a && amount == null)
                ? a.getEffectiveAnnualAmount()
                : amount;
        BigDecimal inBase = conversionService.convert(effectiveAmount, sub.getCurrency(), baseCurrency);
        PaymentHistoryEntry entry = new PaymentHistoryEntry(
                sub.getWorkspaceId(),
                sub.getId(),
                sub.getTitle(),
                effectiveAmount,
                sub.getCurrency(),
                inBase,
                baseCurrency,
                paymentDate,
                sub.getPaymentMethod(),
                sourceNotes == null ? "Fatura Tarama" : sourceNotes
        );
        paymentLedgerPort.recordPayment(entry);
    }

    private String buildFingerprint(DetectedSubscription s, LocalDate date) {
        String name = s.serviceName() == null ? "" : s.serviceName().trim().toLowerCase(Locale.ROOT);
        String amt = s.amount() == null ? "0" : s.amount().stripTrailingZeros().toPlainString();
        String cur = s.currency() == null ? "TRY" : s.currency().name();
        String cyc = s.cycle() == null ? "MONTHLY" : s.cycle().name();
        return name + "::" + amt + "::" + cur + "::" + cyc + "::" + date;
    }
}
