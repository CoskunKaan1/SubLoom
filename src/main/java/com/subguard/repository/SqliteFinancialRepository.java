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
import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.repository.sqlite.SqliteAuditAndPriceHistoryRepository;
import com.subguard.repository.sqlite.SqliteDepartmentBudgetRepository;
import com.subguard.repository.sqlite.SqlitePaymentLedgerRepository;
import com.subguard.repository.sqlite.SqliteSubscriptionRepository;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Geriye Dönük Uyumluluk Facade / Delegator Sınıfı (Strangler Fig Kalıbı).
 * Sorumlulukları 4 odaklanmış alt-repository sınıfına delege eder:
 * <ul>
 *   <li>{@link SqliteSubscriptionRepository} ({@code financial_records})</li>
 *   <li>{@link SqlitePaymentLedgerRepository} ({@code payment_history})</li>
 *   <li>{@link SqliteDepartmentBudgetRepository} ({@code department_budget})</li>
 *   <li>{@link SqliteAuditAndPriceHistoryRepository} ({@code subscription_price_history} & {@code audit_log})</li>
 * </ul>
 */
public class SqliteFinancialRepository implements
        Repository<FinancialRecord, String>,
        SubscriptionPort,
        PaymentLedgerPort,
        DepartmentBudgetPort,
        AuditAndPriceHistoryPort,
        AuditAndPricePort {

    private final String jdbcUrl;
    private boolean sqliteAvailable = false;
    private String currentWorkspaceId = "default";

    private final SqliteSubscriptionRepository subscriptionRepository;
    private final SqlitePaymentLedgerRepository paymentLedgerRepository;
    private final SqliteDepartmentBudgetRepository departmentBudgetRepository;
    private final SqliteAuditAndPriceHistoryRepository auditAndPriceHistoryRepository;

    public SqliteFinancialRepository() {
        this(AppConfigManager.getInstance().getDatabaseFilePath());
    }

    public SqliteFinancialRepository(Path dbFilePath) {
        Path normalized = Objects.requireNonNull(dbFilePath, "Veritabanı dosya yolu boş olamaz").toAbsolutePath().normalize();
        this.jdbcUrl = "jdbc:sqlite:" + normalized;
        Path fallbackFilePath = normalized.resolveSibling("subguard_records_backup.tsv");

        try {
            new DatabaseMigrationManager(jdbcUrl).migrate();
            this.sqliteAvailable = true;
        } catch (RuntimeException ex) {
            this.sqliteAvailable = false;
        }

        this.subscriptionRepository = new SqliteSubscriptionRepository(jdbcUrl, fallbackFilePath, sqliteAvailable);
        this.paymentLedgerRepository = new SqlitePaymentLedgerRepository(jdbcUrl, sqliteAvailable);
        this.departmentBudgetRepository = new SqliteDepartmentBudgetRepository(jdbcUrl, sqliteAvailable);
        this.auditAndPriceHistoryRepository = new SqliteAuditAndPriceHistoryRepository(jdbcUrl, sqliteAvailable);

        this.subscriptionRepository.setAuditAndPricePort(this.auditAndPriceHistoryRepository);
        this.subscriptionRepository.setOnRecordDeletedCallback(deletedId -> {
            this.auditAndPriceHistoryRepository.removeFallbackPriceHistoryForSubscription(deletedId);
            this.paymentLedgerRepository.removeFallbackPaymentsForSubscription(deletedId);
        });
        this.auditAndPriceHistoryRepository.setSubscriptionTitleResolver(
                subId -> findById(subId).map(FinancialRecord::getTitle).orElse(subId)
        );
        this.subscriptionRepository.invalidateCacheForDatabase();
    }

    public SqliteSubscriptionRepository getSubscriptionRepository() {
        return subscriptionRepository;
    }

    public SqlitePaymentLedgerRepository getPaymentLedgerRepository() {
        return paymentLedgerRepository;
    }

    public SqliteDepartmentBudgetRepository getDepartmentBudgetRepository() {
        return departmentBudgetRepository;
    }

    public SqliteAuditAndPriceHistoryRepository getAuditAndPriceHistoryRepository() {
        return auditAndPriceHistoryRepository;
    }

    public String getCurrentWorkspaceId() {
        return currentWorkspaceId;
    }

    public void setCurrentWorkspaceId(String workspaceId) {
        this.currentWorkspaceId = (workspaceId == null || workspaceId.isBlank()) ? "default" : workspaceId.trim();
        this.subscriptionRepository.setCurrentWorkspaceId(this.currentWorkspaceId);
        this.paymentLedgerRepository.setCurrentWorkspaceId(this.currentWorkspaceId);
        this.departmentBudgetRepository.setCurrentWorkspaceId(this.currentWorkspaceId);
        this.auditAndPriceHistoryRepository.setCurrentWorkspaceId(this.currentWorkspaceId);
    }

    public boolean isSqliteActive() {
        return sqliteAvailable;
    }

    // ==================== SubscriptionPort Delegasyonları ====================

    @Override
    public FinancialRecord save(FinancialRecord entity) {
        return subscriptionRepository.save(entity);
    }

    @Override
    public FinancialRecord save(FinancialRecord entity, LocalDate priceEffectiveDate, String changeSource) {
        return subscriptionRepository.save(entity, priceEffectiveDate, changeSource);
    }

    @Override
    public Optional<FinancialRecord> findById(String id) {
        return subscriptionRepository.findById(id);
    }

    @Override
    public List<FinancialRecord> findAll() {
        return subscriptionRepository.findAll();
    }

    @Override
    public List<FinancialRecord> findByWorkspace(String workspaceId) {
        return subscriptionRepository.findByWorkspace(workspaceId);
    }

    @Override
    public void deleteById(String id) {
        subscriptionRepository.deleteById(id);
    }

    @Override
    public int count() {
        return subscriptionRepository.count();
    }

    // ==================== AuditAndPriceHistoryPort Delegasyonları ====================

    @Override
    public void recordPriceChange(String subscriptionId,
                                  String subscriptionTitle,
                                  BigDecimal oldPrice,
                                  BigDecimal newPrice,
                                  Currency currency,
                                  LocalDate effectiveDate,
                                  String changeSource) {
        auditAndPriceHistoryRepository.recordPriceChange(
                subscriptionId, subscriptionTitle, oldPrice, newPrice, currency, effectiveDate, changeSource
        );
    }

    @Override
    public PriceHistoryEntry savePriceHistoryEntry(PriceHistoryEntry entry) {
        return auditAndPriceHistoryRepository.savePriceHistoryEntry(entry);
    }

    @Override
    public List<PriceHistoryEntry> findPriceHistoryBySubscription(String subscriptionId) {
        return auditAndPriceHistoryRepository.findPriceHistoryBySubscription(subscriptionId);
    }

    @Override
    public List<PriceHistoryEntry> findAllPriceHistory() {
        return auditAndPriceHistoryRepository.findAllPriceHistory();
    }

    @Override
    public AuditLogEntry saveAuditLog(AuditLogEntry entry) {
        return auditAndPriceHistoryRepository.saveAuditLog(entry);
    }

    @Override
    public List<AuditLogEntry> findAllAuditLogs() {
        return auditAndPriceHistoryRepository.findAllAuditLogs();
    }

    // ==================== DepartmentBudgetPort Delegasyonları ====================

    @Override
    public DepartmentBudget saveDepartmentBudget(DepartmentBudget budget) {
        return departmentBudgetRepository.saveDepartmentBudget(budget);
    }

    @Override
    public Optional<DepartmentBudget> findDepartmentBudget(String department) {
        return departmentBudgetRepository.findDepartmentBudget(department);
    }

    @Override
    public List<DepartmentBudget> findAllDepartmentBudgets() {
        return departmentBudgetRepository.findAllDepartmentBudgets();
    }

    @Override
    public void deleteDepartmentBudget(String department) {
        departmentBudgetRepository.deleteDepartmentBudget(department);
    }

    // ==================== PaymentLedgerPort Delegasyonları ====================

    @Override
    public PaymentHistoryEntry savePaymentHistory(PaymentHistoryEntry entry) {
        return paymentLedgerRepository.savePaymentHistory(entry);
    }

    @Override
    public void deletePaymentHistory(String paymentId) {
        paymentLedgerRepository.deletePaymentHistory(paymentId);
    }

    @Override
    public List<PaymentHistoryEntry> findPaymentHistoryBySubscription(String subscriptionId) {
        return paymentLedgerRepository.findPaymentHistoryBySubscription(subscriptionId);
    }

    @Override
    public List<PaymentHistoryEntry> findAllPaymentHistory() {
        return paymentLedgerRepository.findAllPaymentHistory();
    }
}
