package com.subguard.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Gerçekleşen ödeme kaydını (Payment Ledger) temsil eden model.
 * Abonelik yenilendiğinde veya tahsilat onaylandığında o günkü kur ve tutar ile kaydedilir.
 */
public class PaymentHistoryEntry {

    private final String id;
    private final String workspaceId;
    private final String subscriptionId;
    private final String subscriptionTitle;
    private final BigDecimal amount;
    private final Currency currency;
    private final BigDecimal amountInBaseCurrency;
    private final Currency baseCurrency;
    private final LocalDate paymentDate;
    private final String paymentMethod;
    private final String notes;
    private final String createdAt;

    public PaymentHistoryEntry(String id,
                               String workspaceId,
                               String subscriptionId,
                               String subscriptionTitle,
                               BigDecimal amount,
                               Currency currency,
                               BigDecimal amountInBaseCurrency,
                               Currency baseCurrency,
                               LocalDate paymentDate,
                               String paymentMethod,
                               String notes,
                               String createdAt) {
        this.id = (id == null || id.isBlank()) ? UUID.randomUUID().toString() : id.trim();
        this.workspaceId = (workspaceId == null || workspaceId.isBlank()) ? "default" : workspaceId.trim();
        this.subscriptionId = Objects.requireNonNull(subscriptionId, "subscriptionId cannot be null").trim();
        this.subscriptionTitle = (subscriptionTitle == null || subscriptionTitle.isBlank()) ? this.subscriptionId : subscriptionTitle.trim();
        this.amount = (amount == null ? BigDecimal.ZERO : amount).setScale(2, RoundingMode.HALF_UP);
        this.currency = Objects.requireNonNullElse(currency, Currency.TRY);
        this.amountInBaseCurrency = (amountInBaseCurrency == null ? this.amount : amountInBaseCurrency).setScale(2, RoundingMode.HALF_UP);
        this.baseCurrency = Objects.requireNonNullElse(baseCurrency, this.currency);
        this.paymentDate = Objects.requireNonNullElseGet(paymentDate, LocalDate::now);
        this.paymentMethod = (paymentMethod == null || paymentMethod.isBlank()) ? "Kredi Kartı" : paymentMethod.trim();
        this.notes = notes == null ? "" : notes.trim();
        this.createdAt = (createdAt == null || createdAt.isBlank()) ? LocalDateTime.now().toString() : createdAt.trim();
    }

    public PaymentHistoryEntry(String workspaceId,
                               String subscriptionId,
                               String subscriptionTitle,
                               BigDecimal amount,
                               Currency currency,
                               BigDecimal amountInBaseCurrency,
                               Currency baseCurrency,
                               LocalDate paymentDate,
                               String paymentMethod,
                               String notes) {
        this(UUID.randomUUID().toString(), workspaceId, subscriptionId, subscriptionTitle,
                amount, currency, amountInBaseCurrency, baseCurrency,
                paymentDate, paymentMethod, notes, LocalDateTime.now().toString());
    }

    public String getId() {
        return id;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public String getSubscriptionId() {
        return subscriptionId;
    }

    public String getSubscriptionTitle() {
        return subscriptionTitle;
    }

    public String getSubscriptionName() {
        return subscriptionTitle;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public Currency getCurrency() {
        return currency;
    }

    public BigDecimal getAmountInBaseCurrency() {
        return amountInBaseCurrency;
    }

    public Currency getBaseCurrency() {
        return baseCurrency;
    }

    public LocalDate getPaymentDate() {
        return paymentDate;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public String getNotes() {
        return notes;
    }

    public String getCreatedAt() {
        return createdAt;
    }
}
