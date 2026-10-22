package com.subguard.repository;

import com.subguard.model.AuditLogEntry;
import com.subguard.model.Currency;
import com.subguard.model.DepartmentBudget;
import com.subguard.model.PaymentHistoryEntry;
import com.subguard.model.PriceHistoryEntry;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Generics (Jenerik Yapılar) kullanılan temel CRUD veri erişim arayüzü.
 * Ayrıca abonelik fiyat geçmişi, departman bütçe limitleri, gerçekleşen ödeme defteri (payment_history)
 * ve kurumsal denetim izi (audit_log) için genişletme noktaları sunar.
 */
public interface Repository<T, ID> {
    T save(T entity);

    Optional<T> findById(ID id);

    List<T> findAll();

    void deleteById(ID id);

    int count();

    default void recordPriceChange(String subscriptionId,
                                   String subscriptionTitle,
                                   BigDecimal oldPrice,
                                   BigDecimal newPrice,
                                   Currency currency,
                                   LocalDate effectiveDate,
                                   String changeSource) {
    }

    default PriceHistoryEntry savePriceHistoryEntry(PriceHistoryEntry entry) {
        if (entry != null) {
            recordPriceChange(
                    entry.getSubscriptionId(),
                    entry.getSubscriptionTitle(),
                    entry.getOldPrice(),
                    entry.getNewPrice(),
                    entry.getCurrency(),
                    entry.getEffectiveDate(),
                    entry.getChangeSource()
            );
        }
        return entry;
    }

    default List<PriceHistoryEntry> findPriceHistoryBySubscription(String subscriptionId) {
        return Collections.emptyList();
    }

    default List<PriceHistoryEntry> findAllPriceHistory() {
        return Collections.emptyList();
    }

    default DepartmentBudget saveDepartmentBudget(DepartmentBudget budget) {
        return budget;
    }

    default Optional<DepartmentBudget> findDepartmentBudget(String department) {
        return Optional.empty();
    }

    default List<DepartmentBudget> findAllDepartmentBudgets() {
        return Collections.emptyList();
    }

    default void deleteDepartmentBudget(String department) {
    }

    default PaymentHistoryEntry savePaymentHistory(PaymentHistoryEntry entry) {
        return entry;
    }

    default List<PaymentHistoryEntry> findPaymentHistoryBySubscription(String subscriptionId) {
        return Collections.emptyList();
    }

    default List<PaymentHistoryEntry> findAllPaymentHistory() {
        return Collections.emptyList();
    }

    default void deletePaymentHistory(String paymentId) {
    }

    default AuditLogEntry saveAuditLog(AuditLogEntry entry) {
        return entry;
    }

    default List<AuditLogEntry> findAllAuditLogs() {
        return Collections.emptyList();
    }
}
