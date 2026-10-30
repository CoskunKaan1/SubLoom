package com.subguard.repository;

import com.subguard.core.port.AuditAndPriceHistoryPort;
import com.subguard.core.port.AuditAndPricePort;
import com.subguard.core.port.DepartmentBudgetPort;
import com.subguard.core.port.PaymentLedgerPort;
import com.subguard.core.port.SubscriptionPort;
import com.subguard.model.AuditLogEntry;
import com.subguard.model.Currency;
import com.subguard.model.DepartmentBudget;
import com.subguard.model.FinancialRecord;
import com.subguard.model.PaymentHistoryEntry;
import com.subguard.model.PriceHistoryEntry;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Herhangi bir {@link Repository}&lt;{@link FinancialRecord}, String&gt; örneğini
 * Clean Architecture domain portlarına ({@link SubscriptionPort}, {@link PaymentLedgerPort},
 * {@link DepartmentBudgetPort}, {@link AuditAndPriceHistoryPort}) uyarlayan adaptör sınıfı.
 */
public class RepositoryPortAdapter implements
        SubscriptionPort,
        PaymentLedgerPort,
        DepartmentBudgetPort,
        AuditAndPriceHistoryPort,
        AuditAndPricePort {

    private final Repository<FinancialRecord, String> delegate;

    public RepositoryPortAdapter(Repository<FinancialRecord, String> delegate) {
        this.delegate = Objects.requireNonNull(delegate, "delegate repository boş olamaz");
    }

    public Repository<FinancialRecord, String> getDelegate() {
        return delegate;
    }

    @Override
    public FinancialRecord save(FinancialRecord entity) {
        return delegate.save(entity);
    }

    @Override
    public FinancialRecord save(FinancialRecord entity, LocalDate priceEffectiveDate, String changeSource) {
        if (delegate instanceof SubscriptionPort sp) {
            return sp.save(entity, priceEffectiveDate, changeSource);
        }
        return delegate.save(entity);
    }

    @Override
    public Optional<FinancialRecord> findById(String id) {
        return delegate.findById(id);
    }

    @Override
    public List<FinancialRecord> findAll() {
        return delegate.findAll();
    }

    @Override
    public void deleteById(String id) {
        delegate.deleteById(id);
    }

    @Override
    public int count() {
        return delegate.count();
    }

    @Override
    public void recordPriceChange(String subscriptionId,
                                  String subscriptionTitle,
                                  BigDecimal oldPrice,
                                  BigDecimal newPrice,
                                  Currency currency,
                                  LocalDate effectiveDate,
                                  String changeSource) {
        delegate.recordPriceChange(subscriptionId, subscriptionTitle, oldPrice, newPrice, currency, effectiveDate, changeSource);
    }

    @Override
    public PriceHistoryEntry savePriceHistoryEntry(PriceHistoryEntry entry) {
        return delegate.savePriceHistoryEntry(entry);
    }

    @Override
    public List<PriceHistoryEntry> findPriceHistoryBySubscription(String subscriptionId) {
        return delegate.findPriceHistoryBySubscription(subscriptionId);
    }

    @Override
    public List<PriceHistoryEntry> findAllPriceHistory() {
        return delegate.findAllPriceHistory();
    }

    @Override
    public AuditLogEntry saveAuditLog(AuditLogEntry entry) {
        return delegate.saveAuditLog(entry);
    }

    @Override
    public List<AuditLogEntry> findAllAuditLogs() {
        return delegate.findAllAuditLogs();
    }

    @Override
    public DepartmentBudget saveDepartmentBudget(DepartmentBudget budget) {
        return delegate.saveDepartmentBudget(budget);
    }

    @Override
    public Optional<DepartmentBudget> findDepartmentBudget(String department) {
        return delegate.findDepartmentBudget(department);
    }

    @Override
    public List<DepartmentBudget> findAllDepartmentBudgets() {
        return delegate.findAllDepartmentBudgets();
    }

    @Override
    public void deleteDepartmentBudget(String department) {
        delegate.deleteDepartmentBudget(department);
    }

    @Override
    public PaymentHistoryEntry savePaymentHistory(PaymentHistoryEntry entry) {
        return delegate.savePaymentHistory(entry);
    }

    @Override
    public List<PaymentHistoryEntry> findPaymentHistoryBySubscription(String subscriptionId) {
        return delegate.findPaymentHistoryBySubscription(subscriptionId);
    }

    @Override
    public List<PaymentHistoryEntry> findAllPaymentHistory() {
        return delegate.findAllPaymentHistory();
    }

    @Override
    public void deletePaymentHistory(String paymentId) {
        delegate.deletePaymentHistory(paymentId);
    }
}
