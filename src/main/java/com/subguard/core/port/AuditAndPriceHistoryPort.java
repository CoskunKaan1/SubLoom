package com.subguard.core.port;

import com.subguard.model.AuditLogEntry;
import com.subguard.model.Currency;
import com.subguard.model.PriceHistoryEntry;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Clean Architecture Domain Portu: Abonelik fiyat değişim geçmişi (subscription_price_history)
 * ve kurumsal denetim izi (audit_log) kayıtlarının yönetim sözleşmesi.
 */
public interface AuditAndPriceHistoryPort {

    void recordPriceChange(String subscriptionId,
                           String subscriptionTitle,
                           BigDecimal oldPrice,
                           BigDecimal newPrice,
                           Currency currency,
                           LocalDate effectiveDate,
                           String changeSource);

    PriceHistoryEntry savePriceHistoryEntry(PriceHistoryEntry entry);

    default List<PriceHistoryEntry> getPriceHistory(String subscriptionId) {
        return findPriceHistoryBySubscription(subscriptionId);
    }

    List<PriceHistoryEntry> findPriceHistoryBySubscription(String subscriptionId);

    List<PriceHistoryEntry> findAllPriceHistory();

    default AuditLogEntry logAction(String workspaceId, String actionType, String targetEntity, String details) {
        return saveAuditLog(new AuditLogEntry(workspaceId, actionType, targetEntity, details));
    }

    default AuditLogEntry logAction(String actionType, String targetEntity, String details) {
        return saveAuditLog(new AuditLogEntry("default", actionType, targetEntity, details));
    }

    AuditLogEntry saveAuditLog(AuditLogEntry entry);

    default List<AuditLogEntry> getAuditLogs() {
        return findAllAuditLogs();
    }

    List<AuditLogEntry> findAllAuditLogs();
}
