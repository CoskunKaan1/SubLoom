package com.subguard.core.port;

import com.subguard.model.FinancialRecord;
import com.subguard.model.Subscription;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Clean Architecture Domain Portu: Abonelik ve finansal kayıtların (financial_records)
 * kalıcılık katmanından bağımsız CRUD ve sorgulama sözleşmesi.
 * Saf Java ile tanımlanmıştır; hiçbir UI veya JavaFX bağımlılığı içermez.
 */
public interface SubscriptionPort {

    FinancialRecord save(FinancialRecord entity);

    default FinancialRecord save(FinancialRecord entity, LocalDate priceEffectiveDate, String changeSource) {
        return save(entity);
    }

    default FinancialRecord update(FinancialRecord entity) {
        return save(entity, LocalDate.now(), "RECORD_UPDATE");
    }

    default void delete(String id) {
        deleteById(id);
    }

    void deleteById(String id);

    Optional<FinancialRecord> findById(String id);

    List<FinancialRecord> findAll();

    default List<FinancialRecord> findByWorkspace(String workspaceId) {
        String target = (workspaceId == null || workspaceId.isBlank()) ? "default" : workspaceId.trim();
        return findAll().stream()
                .filter(r -> target.equals(r.getWorkspaceId()))
                .collect(Collectors.toList());
    }

    default List<Subscription> findActiveSubscriptions() {
        return findAll().stream()
                .filter(Subscription.class::isInstance)
                .map(Subscription.class::cast)
                .filter(Subscription::isActive)
                .collect(Collectors.toList());
    }

    default List<Subscription> findActiveSubscriptions(String workspaceId) {
        return findByWorkspace(workspaceId).stream()
                .filter(Subscription.class::isInstance)
                .map(Subscription.class::cast)
                .filter(Subscription::isActive)
                .collect(Collectors.toList());
    }

    int count();
}
