package com.subguard.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Bir aboneliğin fiyat değişim geçmişini (eski fiyat, yeni fiyat, değişim tarihi ve kaynağı)
 * temsil eden veri modeli.
 */
public class PriceHistoryEntry {

    private final String id;
    private final String workspaceId;
    private final String subscriptionId;
    private final String subscriptionTitle;
    private final BigDecimal oldPrice;
    private final BigDecimal newPrice;
    private final Currency currency;
    private final LocalDate effectiveDate;
    private final String createdAt;
    private final String changeSource;

    public PriceHistoryEntry(String id,
                             String workspaceId,
                             String subscriptionId,
                             String subscriptionTitle,
                             BigDecimal oldPrice,
                             BigDecimal newPrice,
                             Currency currency,
                             LocalDate effectiveDate,
                             String createdAt,
                             String changeSource) {
        this.id = (id == null || id.isBlank()) ? UUID.randomUUID().toString() : id.trim();
        this.workspaceId = (workspaceId == null || workspaceId.isBlank()) ? "default" : workspaceId.trim();
        this.subscriptionId = Objects.requireNonNull(subscriptionId, "subscriptionId cannot be null").trim();
        this.subscriptionTitle = (subscriptionTitle == null || subscriptionTitle.isBlank()) ? this.subscriptionId : subscriptionTitle.trim();
        this.oldPrice = (oldPrice == null ? BigDecimal.ZERO : oldPrice).setScale(2, RoundingMode.HALF_UP);
        this.newPrice = (newPrice == null ? BigDecimal.ZERO : newPrice).setScale(2, RoundingMode.HALF_UP);
        this.currency = Objects.requireNonNullElse(currency, Currency.TRY);
        this.effectiveDate = Objects.requireNonNullElseGet(effectiveDate, LocalDate::now);
        this.createdAt = (createdAt == null || createdAt.isBlank()) ? LocalDateTime.now().toString() : createdAt.trim();
        this.changeSource = (changeSource == null || changeSource.isBlank()) ? "MANUAL" : changeSource.trim();
    }

    public PriceHistoryEntry(String workspaceId,
                             String subscriptionId,
                             String subscriptionTitle,
                             BigDecimal oldPrice,
                             BigDecimal newPrice,
                             Currency currency,
                             LocalDate effectiveDate,
                             String changeSource) {
        this(UUID.randomUUID().toString(), workspaceId, subscriptionId, subscriptionTitle,
                oldPrice, newPrice, currency, effectiveDate, LocalDateTime.now().toString(), changeSource);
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

    public BigDecimal getOldPrice() {
        return oldPrice;
    }

    public BigDecimal getNewPrice() {
        return newPrice;
    }

    public BigDecimal getOldAmount() {
        return oldPrice;
    }

    public BigDecimal getNewAmount() {
        return newPrice;
    }

    public Currency getCurrency() {
        return currency;
    }

    public LocalDate getEffectiveDate() {
        return effectiveDate;
    }

    public LocalDate getChangedAt() {
        return effectiveDate;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public String getChangeSource() {
        return changeSource;
    }

    public String getReason() {
        return changeSource;
    }

    public BigDecimal getPercentageChange() {
        if (oldPrice.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return newPrice.subtract(oldPrice)
                .multiply(BigDecimal.valueOf(100))
                .divide(oldPrice, 2, RoundingMode.HALF_UP);
    }

    public double getChangePercent() {
        return getPercentageChange().doubleValue();
    }

    public boolean isPriceIncrease() {
        return newPrice.compareTo(oldPrice) > 0;
    }
}
