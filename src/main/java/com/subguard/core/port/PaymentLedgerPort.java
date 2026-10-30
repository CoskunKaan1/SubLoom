package com.subguard.core.port;

import com.subguard.model.PaymentHistoryEntry;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Clean Architecture Domain Portu: Gerçekleşen ödeme defteri (payment_history)
 * kayıtlarının okuma, yazma ve silme sözleşmesi.
 */
public interface PaymentLedgerPort {

    default PaymentHistoryEntry recordPayment(PaymentHistoryEntry entry) {
        return savePaymentHistory(entry);
    }

    PaymentHistoryEntry savePaymentHistory(PaymentHistoryEntry entry);

    default List<PaymentHistoryEntry> findPaymentsByWorkspace(String workspaceId) {
        String target = (workspaceId == null || workspaceId.isBlank()) ? "default" : workspaceId.trim();
        return findAllPaymentHistory().stream()
                .filter(p -> target.equals(p.getWorkspaceId()))
                .collect(Collectors.toList());
    }

    default List<PaymentHistoryEntry> findPaymentsBySubscription(String subscriptionId) {
        return findPaymentHistoryBySubscription(subscriptionId);
    }

    List<PaymentHistoryEntry> findPaymentHistoryBySubscription(String subscriptionId);

    List<PaymentHistoryEntry> findAllPaymentHistory();

    void deletePaymentHistory(String paymentId);
}
