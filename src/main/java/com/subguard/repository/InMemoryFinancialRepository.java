package com.subguard.repository;

import com.subguard.core.port.AuditAndPriceHistoryPort;
import com.subguard.core.port.AuditAndPricePort;
import com.subguard.core.port.DepartmentBudgetPort;
import com.subguard.core.port.PaymentLedgerPort;
import com.subguard.core.port.SubscriptionPort;
import com.subguard.exception.EntityNotFoundException;
import com.subguard.model.*;
import com.subguard.model.Currency;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Birim testler ve bellek içi işlemler için kullanılan Repository ve Clean Architecture
 * Port adaptörü sınıfı. Abonelik fiyat geçmişi, departman bütçe limitleri, gerçekleşen
 * ödeme defteri ve kurumsal denetim izini bellek içinde izler.
 */
public class InMemoryFinancialRepository implements
        Repository<FinancialRecord, String>,
        SubscriptionPort,
        PaymentLedgerPort,
        DepartmentBudgetPort,
        AuditAndPriceHistoryPort,
        AuditAndPricePort {

    private final Map<String, FinancialRecord> storage = new LinkedHashMap<>();
    private final List<PriceHistoryEntry> priceHistory = new ArrayList<>();
    private final Map<String, DepartmentBudget> departmentBudgets = new LinkedHashMap<>();
    private final List<PaymentHistoryEntry> paymentHistory = new ArrayList<>();
    private final List<AuditLogEntry> auditLogs = new ArrayList<>();

    @Override
    public FinancialRecord save(FinancialRecord entity) {
        return save(entity, LocalDate.now(), "RECORD_UPDATE");
    }

    @Override
    public FinancialRecord save(FinancialRecord entity, LocalDate priceEffectiveDate, String changeSource) {
        Objects.requireNonNull(entity, "Kaydedilecek nesne boş olamaz");
        FinancialRecord existing = storage.get(entity.getId());
        if (existing instanceof Subscription oldSub && entity instanceof Subscription newSub) {
            if (oldSub.getCurrency() == newSub.getCurrency()
                    && oldSub.getBaseAmount().compareTo(newSub.getBaseAmount()) != 0) {
                recordPriceChange(
                        newSub.getId(),
                        newSub.getTitle(),
                        oldSub.getBaseAmount(),
                        newSub.getBaseAmount(),
                        newSub.getCurrency(),
                        priceEffectiveDate == null ? LocalDate.now() : priceEffectiveDate,
                        changeSource == null ? "RECORD_UPDATE" : changeSource
                );
            }
        }
        storage.put(entity.getId(), cloneRecord(entity));
        return entity;
    }

    private static FinancialRecord cloneRecord(FinancialRecord source) {
        if (source instanceof MonthlySubscription m) {
            MonthlySubscription copy = new MonthlySubscription(
                    m.getId(), m.getTitle(), m.getBaseAmount(), m.getCurrency(),
                    m.getCategory(), m.getCreatedAt(), m.getBillingStartDate(),
                    m.isActive(), m.getAssociatedEmail()
            );
            copy.copyExtendedMetadataFrom(m);
            return copy;
        }
        if (source instanceof AnnualSubscription a) {
            AnnualSubscription copy = new AnnualSubscription(
                    a.getId(), a.getTitle(), a.getBaseAmount(), a.getCurrency(),
                    a.getCategory(), a.getCreatedAt(), a.getBillingStartDate(),
                    a.isActive(), a.getAssociatedEmail(), a.getDiscountPercent()
            );
            copy.copyExtendedMetadataFrom(a);
            return copy;
        }
        if (source instanceof OneTimeExpense o) {
            OneTimeExpense copy = new OneTimeExpense(
                    o.getId(), o.getTitle(), o.getBaseAmount(), o.getCurrency(),
                    o.getCategory(), o.getCreatedAt(), o.getPurchaseDate(), o.getVendor()
            );
            copy.copyTaxAndSeatMetadataFrom(o);
            return copy;
        }
        return source;
    }

    @Override
    public Optional<FinancialRecord> findById(String id) {
        return Optional.ofNullable(storage.get(id)).map(InMemoryFinancialRepository::cloneRecord);
    }

    @Override
    public List<FinancialRecord> findAll() {
        return storage.values().stream()
                .map(InMemoryFinancialRepository::cloneRecord)
                .collect(Collectors.toList());
    }

    @Override
    public void deleteById(String id) {
        if (!storage.containsKey(id)) {
            throw new EntityNotFoundException(id);
        }
        storage.remove(id);
        priceHistory.removeIf(h -> h.getSubscriptionId().equals(id));
        paymentHistory.removeIf(p -> p.getSubscriptionId().equals(id));
    }

    @Override
    public int count() {
        return storage.size();
    }

    @Override
    public void recordPriceChange(String subscriptionId,
                                  String subscriptionTitle,
                                  BigDecimal oldPrice,
                                  BigDecimal newPrice,
                                  Currency currency,
                                  LocalDate effectiveDate,
                                  String changeSource) {
        if (oldPrice == null || newPrice == null || oldPrice.compareTo(newPrice) == 0) {
            return;
        }
        FinancialRecord rec = storage.get(subscriptionId);
        String ws = rec != null ? rec.getWorkspaceId() : "default";
        priceHistory.add(new PriceHistoryEntry(
                ws, subscriptionId, subscriptionTitle, oldPrice, newPrice,
                currency, effectiveDate == null ? LocalDate.now() : effectiveDate, changeSource
        ));
    }

    @Override
    public PriceHistoryEntry savePriceHistoryEntry(PriceHistoryEntry entry) {
        if (entry != null && entry.getOldPrice().compareTo(entry.getNewPrice()) != 0) {
            priceHistory.add(entry);
        }
        return entry;
    }

    @Override
    public List<PriceHistoryEntry> findPriceHistoryBySubscription(String subscriptionId) {
        return priceHistory.stream()
                .filter(h -> h.getSubscriptionId().equals(subscriptionId))
                .sorted(Comparator.comparing(PriceHistoryEntry::getEffectiveDate)
                        .thenComparing(PriceHistoryEntry::getCreatedAt))
                .collect(Collectors.toList());
    }

    @Override
    public List<PriceHistoryEntry> findAllPriceHistory() {
        return priceHistory.stream()
                .sorted(Comparator.comparing(PriceHistoryEntry::getEffectiveDate)
                        .thenComparing(PriceHistoryEntry::getCreatedAt))
                .collect(Collectors.toList());
    }

    @Override
    public DepartmentBudget saveDepartmentBudget(DepartmentBudget budget) {
        Objects.requireNonNull(budget, "Departman bütçesi boş olamaz");
        departmentBudgets.put(budget.getDepartment().toLowerCase(Locale.ROOT), budget);
        return budget;
    }

    @Override
    public Optional<DepartmentBudget> findDepartmentBudget(String department) {
        if (department == null || department.isBlank()) return Optional.empty();
        return Optional.ofNullable(departmentBudgets.get(department.trim().toLowerCase(Locale.ROOT)));
    }

    @Override
    public List<DepartmentBudget> findAllDepartmentBudgets() {
        return new ArrayList<>(departmentBudgets.values());
    }

    @Override
    public void deleteDepartmentBudget(String department) {
        if (department != null) {
            departmentBudgets.remove(department.trim().toLowerCase(Locale.ROOT));
        }
    }

    @Override
    public PaymentHistoryEntry savePaymentHistory(PaymentHistoryEntry entry) {
        if (entry == null) return null;
        for (PaymentHistoryEntry existing : paymentHistory) {
            if (existing.getSubscriptionId().equals(entry.getSubscriptionId())
                    && Objects.equals(existing.getPaymentDate(), entry.getPaymentDate())) {
                return existing;
            }
        }
        paymentHistory.add(entry);
        return entry;
    }

    @Override
    public void deletePaymentHistory(String paymentId) {
        if (paymentId != null) {
            paymentHistory.removeIf(p -> paymentId.equals(p.getId()));
        }
    }

    @Override
    public List<PaymentHistoryEntry> findPaymentHistoryBySubscription(String subscriptionId) {
        return paymentHistory.stream()
                .filter(p -> p.getSubscriptionId().equals(subscriptionId))
                .sorted(Comparator.comparing(PaymentHistoryEntry::getPaymentDate).reversed())
                .collect(Collectors.toList());
    }

    @Override
    public List<PaymentHistoryEntry> findAllPaymentHistory() {
        return paymentHistory.stream()
                .sorted(Comparator.comparing(PaymentHistoryEntry::getPaymentDate).reversed())
                .collect(Collectors.toList());
    }

    @Override
    public AuditLogEntry saveAuditLog(AuditLogEntry entry) {
        if (entry != null) {
            auditLogs.add(0, entry);
        }
        return entry;
    }

    @Override
    public List<AuditLogEntry> findAllAuditLogs() {
        return new ArrayList<>(auditLogs);
    }
}
