package com.subguard.repository;

import com.subguard.exception.DataPersistenceException;
import com.subguard.exception.EntityNotFoundException;
import com.subguard.model.*;
import com.subguard.model.Currency;
import com.subguard.pattern.singleton.AppConfigManager;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Verileri kullanıcının yerel SQLite veritabanında kalıcı olarak saklayan,
 * çalışma alanı (workspaceId) bazında veri izolasyonu sağlayan,
 * DatabaseMigrationManager ile deterministik şema yönetimi yapan,
 * abonelik fiyat değişimlerini (subscription_price_history) atomik transaction içinde kaydeden,
 * departman bütçe limitlerini (department_budget), gerçekleşen tahsilatları (payment_history)
 * ve denetim izlerini (audit_log) yöneten Repository sınıfı.
 */
public class SqliteFinancialRepository implements Repository<FinancialRecord, String> {

    private static final Map<String, List<FinancialRecord>> SHARED_SQLITE_CACHE = new ConcurrentHashMap<>();

    private final String jdbcUrl;
    private final Path fallbackFilePath;
    private boolean sqliteAvailable = false;
    private final Map<String, FinancialRecord> fallbackCache = new LinkedHashMap<>();
    private final List<PriceHistoryEntry> fallbackPriceHistory = new ArrayList<>();
    private final Map<String, DepartmentBudget> fallbackDeptBudgets = new LinkedHashMap<>();
    private final List<PaymentHistoryEntry> fallbackPaymentHistory = new ArrayList<>();
    private final List<AuditLogEntry> fallbackAuditLogs = new ArrayList<>();
    private String currentWorkspaceId = "default";

    public SqliteFinancialRepository() {
        this(AppConfigManager.getInstance().getDatabaseFilePath());
    }

    public SqliteFinancialRepository(Path dbFilePath) {
        Path normalized = Objects.requireNonNull(dbFilePath, "Veritabanı dosya yolu boş olamaz").toAbsolutePath().normalize();
        this.jdbcUrl = "jdbc:sqlite:" + normalized;
        this.fallbackFilePath = normalized.resolveSibling("subguard_records_backup.tsv");
        initializeDatabase();
    }

    public String getCurrentWorkspaceId() {
        return currentWorkspaceId;
    }

    public void setCurrentWorkspaceId(String workspaceId) {
        this.currentWorkspaceId = (workspaceId == null || workspaceId.isBlank()) ? "default" : workspaceId.trim();
        invalidateCacheForDatabase();
    }

    private String cacheKey() {
        return jdbcUrl + "::" + currentWorkspaceId;
    }

    private void invalidateCacheForDatabase() {
        String prefix = jdbcUrl + "::";
        SHARED_SQLITE_CACHE.keySet().removeIf(k -> k.startsWith(prefix));
    }

    private void initializeDatabase() {
        try {
            new DatabaseMigrationManager(jdbcUrl).migrate();
            sqliteAvailable = true;
            invalidateCacheForDatabase();
        } catch (RuntimeException ex) {
            sqliteAvailable = false;
            loadFromFallbackFile();
        }
    }

    @Override
    public FinancialRecord save(FinancialRecord entity) {
        return save(entity, LocalDate.now(), "RECORD_UPDATE");
    }

    public FinancialRecord save(FinancialRecord entity, LocalDate priceEffectiveDate, String changeSource) {
        if (entity.getWorkspaceId() == null || entity.getWorkspaceId().isBlank() || "default".equals(entity.getWorkspaceId())) {
            entity.setWorkspaceId(currentWorkspaceId);
        }
        if (!currentWorkspaceId.equals(entity.getWorkspaceId())) {
            throw new DataPersistenceException("Başka çalışma alanına kayıt yazılamaz.");
        }
        if (!sqliteAvailable) {
            FinancialRecord existing = fallbackCache.get(entity.getId());
            if (existing != null && !currentWorkspaceId.equals(existing.getWorkspaceId())) {
                throw new DataPersistenceException("Kayıt ID başka çalışma alanında kullanılıyor.");
            }
            if (existing instanceof Subscription oldSub && entity instanceof Subscription newSub) {
                if (oldSub.getCurrency() == newSub.getCurrency()
                        && oldSub.getBaseAmount().compareTo(newSub.getBaseAmount()) != 0) {
                    fallbackPriceHistory.add(new PriceHistoryEntry(
                            currentWorkspaceId, newSub.getId(), newSub.getTitle(),
                            oldSub.getBaseAmount(), newSub.getBaseAmount(), newSub.getCurrency(),
                            priceEffectiveDate == null ? LocalDate.now() : priceEffectiveDate,
                            changeSource
                    ));
                }
            }
            fallbackCache.put(entity.getId(), copyRecord(entity));
            saveToFallbackFile();
            return entity;
        }

        String selectExistingSql = "SELECT workspace_id, record_type, base_amount, currency FROM financial_records WHERE id = ?";
        String upsertSql = """
                INSERT INTO financial_records
                (id, record_type, title, base_amount, currency, category, created_at, event_date,
                 active, email_or_vendor, discount_percent, workspace_id, department,
                 cancellation_planned, planned_cancellation_date, cancellation_reason,
                 reminder_days_before, license_total_seats, license_used_seats,
                 payment_method, assigned_members)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                record_type = excluded.record_type,
                title = excluded.title,
                base_amount = excluded.base_amount,
                currency = excluded.currency,
                category = excluded.category,
                created_at = excluded.created_at,
                event_date = excluded.event_date,
                active = excluded.active,
                email_or_vendor = excluded.email_or_vendor,
                discount_percent = excluded.discount_percent,
                department = excluded.department,
                cancellation_planned = excluded.cancellation_planned,
                planned_cancellation_date = excluded.planned_cancellation_date,
                cancellation_reason = excluded.cancellation_reason,
                reminder_days_before = excluded.reminder_days_before,
                license_total_seats = excluded.license_total_seats,
                license_used_seats = excluded.license_used_seats,
                payment_method = excluded.payment_method,
                assigned_members = excluded.assigned_members
                WHERE financial_records.workspace_id = excluded.workspace_id
                """;
        String insertHistorySql = """
                INSERT INTO subscription_price_history
                (id, workspace_id, subscription_id, subscription_title, old_price, new_price, currency, effective_date, created_at, change_source)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl)) {
            conn.setAutoCommit(false);
            try {
                BigDecimal previousPrice = null;
                Currency previousCurrency = null;
                boolean wasSubscription = false;

                try (PreparedStatement selPs = conn.prepareStatement(selectExistingSql)) {
                    selPs.setString(1, entity.getId());
                    try (ResultSet rs = selPs.executeQuery()) {
                        if (rs.next()) {
                            String ownerWorkspace = rs.getString("workspace_id");
                            if (!currentWorkspaceId.equals(ownerWorkspace)) {
                                throw new DataPersistenceException("Kayıt ID başka çalışma alanında kullanılıyor.");
                            }
                            String prevType = rs.getString("record_type");
                            wasSubscription = "MONTHLY".equals(prevType) || "ANNUAL".equals(prevType);
                            previousPrice = new BigDecimal(rs.getString("base_amount"));
                            previousCurrency = Currency.valueOf(rs.getString("currency"));
                        }
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(upsertSql)) {
                    ps.setString(1, entity.getId());
                    ps.setString(2, resolveTypeCode(entity));
                    ps.setString(3, entity.getTitle());
                    ps.setString(4, entity.getBaseAmount().toPlainString());
                    ps.setString(5, entity.getCurrency().name());
                    ps.setString(6, entity.getCategory().name());
                    ps.setString(7, entity.getCreatedAt().toString());

                    if (entity instanceof Subscription sub) {
                        ps.setString(8, sub.getBillingStartDate().toString());
                        ps.setInt(9, sub.isActive() ? 1 : 0);
                        ps.setString(10, sub.getAssociatedEmail());
                        if (sub instanceof AnnualSubscription annual) {
                            ps.setString(11, annual.getDiscountPercent().toPlainString());
                        } else {
                            ps.setString(11, "0");
                        }
                        ps.setString(12, entity.getWorkspaceId());
                        ps.setString(13, entity.getDepartment());
                        ps.setInt(14, sub.isCancellationPlanned() ? 1 : 0);
                        ps.setString(15, sub.getPlannedCancellationDate() == null ? "" : sub.getPlannedCancellationDate().toString());
                        ps.setString(16, sub.getCancellationReason());
                        ps.setInt(17, sub.getReminderDaysBefore());
                        ps.setInt(18, sub.getLicenseTotalSeats());
                        ps.setInt(19, sub.getLicenseUsedSeats());
                        ps.setString(20, entity.getPaymentMethod());
                        ps.setString(21, sub.getAssignedMembers());
                    } else if (entity instanceof OneTimeExpense exp) {
                        ps.setString(8, exp.getPurchaseDate().toString());
                        ps.setInt(9, 1);
                        ps.setString(10, exp.getVendor());
                        ps.setString(11, "0");
                        ps.setString(12, entity.getWorkspaceId());
                        ps.setString(13, entity.getDepartment());
                        ps.setInt(14, 0);
                        ps.setString(15, "");
                        ps.setString(16, "");
                        ps.setInt(17, 3);
                        ps.setInt(18, 1);
                        ps.setInt(19, 1);
                        ps.setString(20, entity.getPaymentMethod());
                        ps.setString(21, "");
                    }

                    if (ps.executeUpdate() == 0) {
                        throw new DataPersistenceException("Kayıt ID başka çalışma alanında kullanılıyor.");
                    }
                }

                // Fiyat değişikliği algılandıysa aynı transaction içinde subscription_price_history kaydı oluştur
                if (wasSubscription && entity instanceof Subscription sub
                        && previousPrice != null && previousCurrency == sub.getCurrency()
                        && previousPrice.compareTo(sub.getBaseAmount()) != 0) {
                    // Eğer aynı abonelik için en son kaydedilen new_price zaten bu değere eşitse duplicate ekleme
                    boolean alreadyRecorded = false;
                    try (PreparedStatement chkPs = conn.prepareStatement(
                            "SELECT new_price FROM subscription_price_history WHERE subscription_id = ? ORDER BY effective_date DESC, created_at DESC LIMIT 1")) {
                        chkPs.setString(1, sub.getId());
                        try (ResultSet chkRs = chkPs.executeQuery()) {
                            if (chkRs.next()) {
                                BigDecimal lastNew = new BigDecimal(chkRs.getString("new_price"));
                                if (lastNew.compareTo(sub.getBaseAmount()) == 0) {
                                    alreadyRecorded = true;
                                }
                            }
                        }
                    }

                    if (!alreadyRecorded) {
                        PriceHistoryEntry entry = new PriceHistoryEntry(
                                currentWorkspaceId,
                                sub.getId(),
                                sub.getTitle(),
                                previousPrice,
                                sub.getBaseAmount(),
                                sub.getCurrency(),
                                priceEffectiveDate == null ? LocalDate.now() : priceEffectiveDate,
                                changeSource == null ? "RECORD_UPDATE" : changeSource
                        );
                        try (PreparedStatement hPs = conn.prepareStatement(insertHistorySql)) {
                            hPs.setString(1, entry.getId());
                            hPs.setString(2, entry.getWorkspaceId());
                            hPs.setString(3, entry.getSubscriptionId());
                            hPs.setString(4, entry.getSubscriptionTitle());
                            hPs.setString(5, entry.getOldPrice().toPlainString());
                            hPs.setString(6, entry.getNewPrice().toPlainString());
                            hPs.setString(7, entry.getCurrency().name());
                            hPs.setString(8, entry.getEffectiveDate().toString());
                            hPs.setString(9, entry.getCreatedAt());
                            hPs.setString(10, entry.getChangeSource());
                            hPs.executeUpdate();
                        }
                    }
                }

                conn.commit();
                invalidateCacheForDatabase();
                return entity;
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                if (ex instanceof DataPersistenceException dpe) {
                    throw dpe;
                }
                throw new DataPersistenceException("SQLite kayıt hatası: " + ex.getMessage(), ex);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new DataPersistenceException("SQLite kayıt hatası: " + e.getMessage(), e);
        }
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
        String title = subscriptionTitle;
        if (title == null || title.isBlank() || title.equals(subscriptionId)) {
            title = findById(subscriptionId).map(FinancialRecord::getTitle).orElse(subscriptionId);
        }
        PriceHistoryEntry entry = new PriceHistoryEntry(
                currentWorkspaceId,
                subscriptionId,
                title,
                oldPrice,
                newPrice,
                currency,
                effectiveDate == null ? LocalDate.now() : effectiveDate,
                changeSource
        );
        savePriceHistoryEntry(entry);
    }

    @Override
    public PriceHistoryEntry savePriceHistoryEntry(PriceHistoryEntry entry) {
        if (entry == null || entry.getOldPrice().compareTo(entry.getNewPrice()) == 0) {
            return entry;
        }
        String resolvedTitle = entry.getSubscriptionTitle();
        if (resolvedTitle == null || resolvedTitle.isBlank() || resolvedTitle.equals(entry.getSubscriptionId())) {
            resolvedTitle = findById(entry.getSubscriptionId()).map(FinancialRecord::getTitle).orElse(entry.getSubscriptionId());
        }
        PriceHistoryEntry bound = new PriceHistoryEntry(
                entry.getId(),
                currentWorkspaceId,
                entry.getSubscriptionId(),
                resolvedTitle,
                entry.getOldPrice(),
                entry.getNewPrice(),
                entry.getCurrency(),
                entry.getEffectiveDate(),
                entry.getCreatedAt(),
                entry.getChangeSource()
        );
        if (!sqliteAvailable) {
            fallbackPriceHistory.add(bound);
            return bound;
        }
        String sql = """
                INSERT INTO subscription_price_history
                (id, workspace_id, subscription_id, subscription_title, old_price, new_price, currency, effective_date, created_at, change_source)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, bound.getId());
            ps.setString(2, bound.getWorkspaceId());
            ps.setString(3, bound.getSubscriptionId());
            ps.setString(4, bound.getSubscriptionTitle());
            ps.setString(5, bound.getOldPrice().toPlainString());
            ps.setString(6, bound.getNewPrice().toPlainString());
            ps.setString(7, bound.getCurrency().name());
            ps.setString(8, bound.getEffectiveDate().toString());
            ps.setString(9, bound.getCreatedAt());
            ps.setString(10, bound.getChangeSource());
            ps.executeUpdate();
            return bound;
        } catch (SQLException e) {
            throw new DataPersistenceException("Fiyat geçmişi kaydedilemedi: " + e.getMessage(), e);
        }
    }

    @Override
    public List<PriceHistoryEntry> findPriceHistoryBySubscription(String subscriptionId) {
        if (subscriptionId == null || subscriptionId.isBlank()) {
            return Collections.emptyList();
        }
        if (!sqliteAvailable) {
            return fallbackPriceHistory.stream()
                    .filter(h -> h.getWorkspaceId().equals(currentWorkspaceId) && h.getSubscriptionId().equals(subscriptionId))
                    .sorted(Comparator.comparing(PriceHistoryEntry::getEffectiveDate)
                            .thenComparing(PriceHistoryEntry::getCreatedAt))
                    .collect(Collectors.toList());
        }
        List<PriceHistoryEntry> list = new ArrayList<>();
        String sql = """
                SELECT * FROM subscription_price_history
                WHERE workspace_id = ? AND subscription_id = ?
                ORDER BY effective_date ASC, created_at ASC
                """;
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, currentWorkspaceId);
            ps.setString(2, subscriptionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRowToPriceHistory(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataPersistenceException("Fiyat geçmişi okunamadı: " + e.getMessage(), e);
        }
    }

    @Override
    public List<PriceHistoryEntry> findAllPriceHistory() {
        if (!sqliteAvailable) {
            return fallbackPriceHistory.stream()
                    .filter(h -> h.getWorkspaceId().equals(currentWorkspaceId))
                    .sorted(Comparator.comparing(PriceHistoryEntry::getEffectiveDate)
                            .thenComparing(PriceHistoryEntry::getCreatedAt))
                    .collect(Collectors.toList());
        }
        List<PriceHistoryEntry> list = new ArrayList<>();
        String sql = """
                SELECT * FROM subscription_price_history
                WHERE workspace_id = ?
                ORDER BY effective_date ASC, created_at ASC
                """;
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, currentWorkspaceId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRowToPriceHistory(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataPersistenceException("Çalışma alanı fiyat geçmişi okunamadı: " + e.getMessage(), e);
        }
    }

    @Override
    public DepartmentBudget saveDepartmentBudget(DepartmentBudget budget) {
        Objects.requireNonNull(budget, "Departman bütçesi boş olamaz");
        DepartmentBudget bound = new DepartmentBudget(
                budget.getId(),
                currentWorkspaceId,
                budget.getDepartment(),
                budget.getMonthlyBudgetLimit(),
                budget.getBudgetCurrency(),
                LocalDateTime.now().toString()
        );
        if (!sqliteAvailable) {
            fallbackDeptBudgets.put(currentWorkspaceId + "::" + bound.getDepartment().toLowerCase(Locale.ROOT), bound);
            return bound;
        }
        String sql = """
                INSERT INTO department_budget (id, workspace_id, department, monthly_budget_limit, budget_currency, updated_at)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT(workspace_id, department) DO UPDATE SET
                monthly_budget_limit = excluded.monthly_budget_limit,
                budget_currency = excluded.budget_currency,
                updated_at = excluded.updated_at
                """;
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, bound.getId());
            ps.setString(2, bound.getWorkspaceId());
            ps.setString(3, bound.getDepartment());
            ps.setString(4, bound.getMonthlyBudgetLimit().toPlainString());
            ps.setString(5, bound.getBudgetCurrency().name());
            ps.setString(6, bound.getUpdatedAt());
            ps.executeUpdate();
            return bound;
        } catch (SQLException e) {
            throw new DataPersistenceException("Departman bütçesi kaydedilemedi: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<DepartmentBudget> findDepartmentBudget(String department) {
        if (department == null || department.isBlank()) {
            return Optional.empty();
        }
        String cleanDept = department.trim();
        if (!sqliteAvailable) {
            return Optional.ofNullable(fallbackDeptBudgets.get(currentWorkspaceId + "::" + cleanDept.toLowerCase(Locale.ROOT)));
        }
        String sql = "SELECT * FROM department_budget WHERE workspace_id = ? AND lower(department) = lower(?)";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, currentWorkspaceId);
            ps.setString(2, cleanDept);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRowToDepartmentBudget(rs));
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new DataPersistenceException("Departman bütçesi okunamadı: " + e.getMessage(), e);
        }
    }

    @Override
    public List<DepartmentBudget> findAllDepartmentBudgets() {
        if (!sqliteAvailable) {
            String prefix = currentWorkspaceId + "::";
            return fallbackDeptBudgets.entrySet().stream()
                    .filter(e -> e.getKey().startsWith(prefix))
                    .map(Map.Entry::getValue)
                    .collect(Collectors.toList());
        }
        List<DepartmentBudget> list = new ArrayList<>();
        String sql = "SELECT * FROM department_budget WHERE workspace_id = ? ORDER BY department ASC";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, currentWorkspaceId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRowToDepartmentBudget(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataPersistenceException("Departman bütçeleri listelenemedi: " + e.getMessage(), e);
        }
    }

    @Override
    public void deleteDepartmentBudget(String department) {
        if (department == null || department.isBlank()) return;
        String cleanDept = department.trim();
        if (!sqliteAvailable) {
            fallbackDeptBudgets.remove(currentWorkspaceId + "::" + cleanDept.toLowerCase(Locale.ROOT));
            return;
        }
        String sql = "DELETE FROM department_budget WHERE workspace_id = ? AND lower(department) = lower(?)";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, currentWorkspaceId);
            ps.setString(2, cleanDept);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataPersistenceException("Departman bütçesi silinemedi: " + e.getMessage(), e);
        }
    }

    @Override
    public PaymentHistoryEntry savePaymentHistory(PaymentHistoryEntry entry) {
        if (entry == null) return null;
        PaymentHistoryEntry bound = new PaymentHistoryEntry(
                entry.getId(),
                currentWorkspaceId,
                entry.getSubscriptionId(),
                entry.getSubscriptionTitle(),
                entry.getAmount(),
                entry.getCurrency(),
                entry.getAmountInBaseCurrency(),
                entry.getBaseCurrency(),
                entry.getPaymentDate(),
                entry.getPaymentMethod(),
                entry.getNotes(),
                entry.getCreatedAt()
        );
        if (!sqliteAvailable) {
            for (PaymentHistoryEntry ex : fallbackPaymentHistory) {
                if (ex.getWorkspaceId().equals(currentWorkspaceId)
                        && ex.getSubscriptionId().equals(bound.getSubscriptionId())
                        && ex.getPaymentDate().equals(bound.getPaymentDate())) {
                    return ex;
                }
            }
            fallbackPaymentHistory.add(bound);
            return bound;
        }
        String checkSql = "SELECT * FROM payment_history WHERE workspace_id = ? AND subscription_id = ? AND payment_date = ? LIMIT 1";
        String sql = """
                INSERT OR IGNORE INTO payment_history
                (id, workspace_id, subscription_id, subscription_title, amount, currency, amount_in_base_currency, base_currency, payment_date, payment_method, notes, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl)) {
            try (PreparedStatement chk = conn.prepareStatement(checkSql)) {
                chk.setString(1, currentWorkspaceId);
                chk.setString(2, bound.getSubscriptionId());
                chk.setString(3, bound.getPaymentDate().toString());
                try (ResultSet rs = chk.executeQuery()) {
                    if (rs.next()) {
                        return mapRowToPaymentHistory(rs);
                    }
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, bound.getId());
            ps.setString(2, bound.getWorkspaceId());
            ps.setString(3, bound.getSubscriptionId());
            ps.setString(4, bound.getSubscriptionTitle());
            ps.setString(5, bound.getAmount().toPlainString());
            ps.setString(6, bound.getCurrency().name());
            ps.setString(7, bound.getAmountInBaseCurrency().toPlainString());
            ps.setString(8, bound.getBaseCurrency().name());
            ps.setString(9, bound.getPaymentDate().toString());
            ps.setString(10, bound.getPaymentMethod());
            ps.setString(11, bound.getNotes());
            ps.setString(12, bound.getCreatedAt());
                ps.executeUpdate();
                return bound;
            }
        } catch (SQLException e) {
            throw new DataPersistenceException("Ödeme geçmişi kaydedilemedi: " + e.getMessage(), e);
        }
    }

    @Override
    public void deletePaymentHistory(String paymentId) {
        if (paymentId == null || paymentId.isBlank()) return;
        if (!sqliteAvailable) {
            fallbackPaymentHistory.removeIf(p -> p.getWorkspaceId().equals(currentWorkspaceId) && p.getId().equals(paymentId));
            return;
        }
        String sql = "DELETE FROM payment_history WHERE id = ? AND workspace_id = ?";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, paymentId);
            ps.setString(2, currentWorkspaceId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataPersistenceException("Ödeme kaydı silinemedi: " + e.getMessage(), e);
        }
    }

    @Override
    public List<PaymentHistoryEntry> findPaymentHistoryBySubscription(String subscriptionId) {
        if (subscriptionId == null || subscriptionId.isBlank()) return Collections.emptyList();
        if (!sqliteAvailable) {
            return fallbackPaymentHistory.stream()
                    .filter(p -> p.getWorkspaceId().equals(currentWorkspaceId) && p.getSubscriptionId().equals(subscriptionId))
                    .sorted(Comparator.comparing(PaymentHistoryEntry::getPaymentDate).reversed())
                    .collect(Collectors.toList());
        }
        List<PaymentHistoryEntry> list = new ArrayList<>();
        String sql = "SELECT * FROM payment_history WHERE workspace_id = ? AND subscription_id = ? ORDER BY payment_date DESC, created_at DESC";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, currentWorkspaceId);
            ps.setString(2, subscriptionId);
            try (ResultSet rs = ps.executeQuery()) {
                Set<String> seenCycleKeys = new LinkedHashSet<>();
                while (rs.next()) {
                    PaymentHistoryEntry pe = mapRowToPaymentHistory(rs);
                    String cycleKey = pe.getSubscriptionId() + "::" + pe.getPaymentDate();
                    if (seenCycleKeys.add(cycleKey)) {
                        list.add(pe);
                    }
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataPersistenceException("Ödeme geçmişi okunamadı: " + e.getMessage(), e);
        }
    }

    @Override
    public List<PaymentHistoryEntry> findAllPaymentHistory() {
        if (!sqliteAvailable) {
            return fallbackPaymentHistory.stream()
                    .filter(p -> p.getWorkspaceId().equals(currentWorkspaceId))
                    .sorted(Comparator.comparing(PaymentHistoryEntry::getPaymentDate).reversed())
                    .collect(Collectors.toList());
        }
        List<PaymentHistoryEntry> list = new ArrayList<>();
        String sql = "SELECT * FROM payment_history WHERE workspace_id = ? ORDER BY payment_date DESC, created_at DESC";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, currentWorkspaceId);
            try (ResultSet rs = ps.executeQuery()) {
                Set<String> seenCycleKeys = new LinkedHashSet<>();
                while (rs.next()) {
                    PaymentHistoryEntry pe = mapRowToPaymentHistory(rs);
                    String cycleKey = pe.getSubscriptionId() + "::" + pe.getPaymentDate();
                    if (seenCycleKeys.add(cycleKey)) {
                        list.add(pe);
                    }
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataPersistenceException("Ödeme geçmişi okunamadı: " + e.getMessage(), e);
        }
    }

    @Override
    public AuditLogEntry saveAuditLog(AuditLogEntry entry) {
        if (entry == null) return null;
        AuditLogEntry bound = new AuditLogEntry(
                entry.getId(),
                currentWorkspaceId,
                entry.getActionType(),
                entry.getTargetEntity(),
                entry.getDetails(),
                entry.getTimestamp()
        );
        if (!sqliteAvailable) {
            fallbackAuditLogs.add(0, bound);
            return bound;
        }
        String sql = "INSERT INTO audit_log (id, workspace_id, action_type, target_entity, details, timestamp) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, bound.getId());
            ps.setString(2, bound.getWorkspaceId());
            ps.setString(3, bound.getActionType());
            ps.setString(4, bound.getTargetEntity());
            ps.setString(5, bound.getDetails());
            ps.setString(6, bound.getTimestamp());
            ps.executeUpdate();
            return bound;
        } catch (SQLException e) {
            throw new DataPersistenceException("Denetim kaydı yazılamadı: " + e.getMessage(), e);
        }
    }

    @Override
    public List<AuditLogEntry> findAllAuditLogs() {
        if (!sqliteAvailable) {
            return fallbackAuditLogs.stream()
                    .filter(a -> a.getWorkspaceId().equals(currentWorkspaceId))
                    .collect(Collectors.toList());
        }
        List<AuditLogEntry> list = new ArrayList<>();
        String sql = "SELECT * FROM audit_log WHERE workspace_id = ? ORDER BY timestamp DESC LIMIT 250";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, currentWorkspaceId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new AuditLogEntry(
                            rs.getString("id"),
                            rs.getString("workspace_id"),
                            rs.getString("action_type"),
                            rs.getString("target_entity"),
                            rs.getString("details"),
                            rs.getString("timestamp")
                    ));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataPersistenceException("Denetim kayıtları okunamadı: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<FinancialRecord> findById(String id) {
        if (!sqliteAvailable) {
            FinancialRecord rec = fallbackCache.get(id);
            if (rec != null && rec.getWorkspaceId().equals(currentWorkspaceId)) {
                return Optional.of(copyRecord(rec));
            }
            return Optional.empty();
        }
        List<FinancialRecord> cached = SHARED_SQLITE_CACHE.get(cacheKey());
        if (cached != null) {
            return cached.stream().filter(r -> r.getId().equals(id)).findFirst().map(SqliteFinancialRepository::copyRecord);
        }
        String sql = "SELECT * FROM financial_records WHERE id = ? AND workspace_id = ?";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setString(2, currentWorkspaceId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRowToRecord(rs));
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new DataPersistenceException("SQLite okuma hatası: " + e.getMessage(), e);
        }
    }

    @Override
    public List<FinancialRecord> findAll() {
        if (!sqliteAvailable) {
            return fallbackCache.values().stream()
                    .filter(r -> r.getWorkspaceId().equals(currentWorkspaceId))
                    .map(SqliteFinancialRepository::copyRecord)
                    .collect(Collectors.toList());
        }
        List<FinancialRecord> cached = SHARED_SQLITE_CACHE.get(cacheKey());
        if (cached != null) {
            return cached.stream().map(SqliteFinancialRepository::copyRecord).collect(Collectors.toList());
        }
        List<FinancialRecord> list = new ArrayList<>();
        String sql = "SELECT * FROM financial_records WHERE workspace_id = ? ORDER BY created_at DESC, title ASC";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, currentWorkspaceId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRowToRecord(rs));
                }
            }
            SHARED_SQLITE_CACHE.put(cacheKey(), list.stream().map(SqliteFinancialRepository::copyRecord).toList());
            return list;
        } catch (SQLException e) {
            throw new DataPersistenceException("SQLite listeleme hatası: " + e.getMessage(), e);
        }
    }

    @Override
    public void deleteById(String id) {
        if (!sqliteAvailable) {
            FinancialRecord existing = fallbackCache.get(id);
            if (existing == null || !existing.getWorkspaceId().equals(currentWorkspaceId)) {
                throw new EntityNotFoundException(id);
            }
            fallbackCache.remove(id);
            fallbackPriceHistory.removeIf(h -> h.getSubscriptionId().equals(id));
            fallbackPaymentHistory.removeIf(p -> p.getSubscriptionId().equals(id));
            saveToFallbackFile();
            return;
        }
        String sql = "DELETE FROM financial_records WHERE id = ? AND workspace_id = ?";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setString(2, currentWorkspaceId);
            int affected = ps.executeUpdate();
            invalidateCacheForDatabase();
            if (affected == 0) {
                throw new EntityNotFoundException(id);
            }
        } catch (SQLException e) {
            throw new DataPersistenceException("SQLite silme hatası: " + e.getMessage(), e);
        }
    }

    @Override
    public int count() {
        if (!sqliteAvailable) {
            return (int) fallbackCache.values().stream()
                    .filter(r -> r.getWorkspaceId().equals(currentWorkspaceId))
                    .count();
        }
        List<FinancialRecord> cached = SHARED_SQLITE_CACHE.get(cacheKey());
        if (cached != null) {
            return cached.size();
        }
        String sql = "SELECT COUNT(*) FROM financial_records WHERE workspace_id = ?";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, currentWorkspaceId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            return 0;
        }
    }

    public boolean isSqliteActive() {
        return sqliteAvailable;
    }

    private PriceHistoryEntry mapRowToPriceHistory(ResultSet rs) throws SQLException {
        return new PriceHistoryEntry(
                rs.getString("id"),
                rs.getString("workspace_id"),
                rs.getString("subscription_id"),
                rs.getString("subscription_title"),
                new BigDecimal(rs.getString("old_price")),
                new BigDecimal(rs.getString("new_price")),
                Currency.valueOf(rs.getString("currency")),
                LocalDate.parse(rs.getString("effective_date")),
                rs.getString("created_at"),
                rs.getString("change_source")
        );
    }

    private DepartmentBudget mapRowToDepartmentBudget(ResultSet rs) throws SQLException {
        return new DepartmentBudget(
                rs.getString("id"),
                rs.getString("workspace_id"),
                rs.getString("department"),
                new BigDecimal(rs.getString("monthly_budget_limit")),
                Currency.valueOf(rs.getString("budget_currency")),
                rs.getString("updated_at")
        );
    }

    private PaymentHistoryEntry mapRowToPaymentHistory(ResultSet rs) throws SQLException {
        return new PaymentHistoryEntry(
                rs.getString("id"),
                rs.getString("workspace_id"),
                rs.getString("subscription_id"),
                rs.getString("subscription_title"),
                new BigDecimal(rs.getString("amount")),
                Currency.valueOf(rs.getString("currency")),
                new BigDecimal(rs.getString("amount_in_base_currency")),
                Currency.valueOf(rs.getString("base_currency")),
                LocalDate.parse(rs.getString("payment_date")),
                rs.getString("payment_method"),
                rs.getString("notes"),
                rs.getString("created_at")
        );
    }

    private static FinancialRecord copyRecord(FinancialRecord source) {
        FinancialRecord copy;
        if (source instanceof MonthlySubscription m) {
            MonthlySubscription sub = new MonthlySubscription(
                    m.getId(), m.getTitle(), m.getBaseAmount(), m.getCurrency(),
                    m.getCategory(), m.getCreatedAt(), m.getBillingStartDate(),
                    m.isActive(), m.getAssociatedEmail()
            );
            sub.copyExtendedMetadataFrom(m);
            copy = sub;
        } else if (source instanceof AnnualSubscription a) {
            AnnualSubscription sub = new AnnualSubscription(
                    a.getId(), a.getTitle(), a.getBaseAmount(), a.getCurrency(),
                    a.getCategory(), a.getCreatedAt(), a.getBillingStartDate(),
                    a.isActive(), a.getAssociatedEmail(), a.getDiscountPercent()
            );
            sub.copyExtendedMetadataFrom(a);
            copy = sub;
        } else if (source instanceof OneTimeExpense o) {
            copy = new OneTimeExpense(
                    o.getId(), o.getTitle(), o.getBaseAmount(), o.getCurrency(),
                    o.getCategory(), o.getCreatedAt(), o.getPurchaseDate(), o.getVendor()
            );
            copy.setWorkspaceId(o.getWorkspaceId());
            copy.setDepartment(o.getDepartment());
            copy.setPaymentMethod(o.getPaymentMethod());
        } else {
            return source;
        }
        return copy;
    }

    private String resolveTypeCode(FinancialRecord record) {
        if (record instanceof MonthlySubscription) {
            return "MONTHLY";
        } else if (record instanceof AnnualSubscription) {
            return "ANNUAL";
        }
        return "ONE_TIME";
    }

    private FinancialRecord mapRowToRecord(ResultSet rs) throws SQLException {
        String id = rs.getString("id");
        String type = rs.getString("record_type");
        String title = rs.getString("title");
        BigDecimal amount = new BigDecimal(rs.getString("base_amount"));
        Currency currency = Currency.valueOf(rs.getString("currency"));
        Category category = Category.valueOf(rs.getString("category"));
        LocalDate createdAt = LocalDate.parse(rs.getString("created_at"));
        LocalDate eventDate = LocalDate.parse(rs.getString("event_date"));
        boolean active = rs.getInt("active") == 1;
        String emailOrVendor = rs.getString("email_or_vendor");
        BigDecimal discount = new BigDecimal(rs.getString("discount_percent"));

        FinancialRecord rec = switch (type) {
            case "MONTHLY" -> new MonthlySubscription(id, title, amount, currency, category, createdAt, eventDate, active, emailOrVendor);
            case "ANNUAL" -> new AnnualSubscription(id, title, amount, currency, category, createdAt, eventDate, active, emailOrVendor, discount);
            default -> new OneTimeExpense(id, title, amount, currency, category, createdAt, eventDate, emailOrVendor);
        };

        rec.setWorkspaceId(rs.getString("workspace_id"));
        rec.setDepartment(rs.getString("department"));
        try {
            rec.setPaymentMethod(rs.getString("payment_method"));
        } catch (SQLException ignored) {
        }
        if (rec instanceof Subscription sub) {
            sub.setCancellationPlanned(rs.getInt("cancellation_planned") == 1);
            String cancelDateStr = rs.getString("planned_cancellation_date");
            if (cancelDateStr != null && !cancelDateStr.isBlank()) {
                sub.setPlannedCancellationDate(LocalDate.parse(cancelDateStr));
            }
            sub.setCancellationReason(rs.getString("cancellation_reason"));
            sub.setReminderDaysBefore(rs.getInt("reminder_days_before"));
            sub.setLicenseTotalSeats(rs.getInt("license_total_seats"));
            sub.setLicenseUsedSeats(rs.getInt("license_used_seats"));
            try {
                sub.setAssignedMembers(rs.getString("assigned_members"));
            } catch (SQLException ignored) {
            }
        }

        return rec;
    }

    private void loadFromFallbackFile() {
        if (!Files.exists(fallbackFilePath)) {
            return;
        }
        try {
            List<String> lines = Files.readAllLines(fallbackFilePath, StandardCharsets.UTF_8);
            for (String line : lines) {
                if (line.isBlank()) continue;
                String[] parts = line.split("\t", -1);
                if (parts.length < 11) continue;
                String id = parts[0];
                String type = parts[1];
                String title = parts[2];
                BigDecimal amount = new BigDecimal(parts[3]);
                Currency currency = Currency.valueOf(parts[4]);
                Category category = Category.valueOf(parts[5]);
                LocalDate createdAt = LocalDate.parse(parts[6]);
                LocalDate eventDate = LocalDate.parse(parts[7]);
                boolean active = Boolean.parseBoolean(parts[8]);
                String emailOrVendor = parts[9];
                BigDecimal discount = new BigDecimal(parts[10]);

                FinancialRecord rec = switch (type) {
                    case "MONTHLY" -> new MonthlySubscription(id, title, amount, currency, category, createdAt, eventDate, active, emailOrVendor);
                    case "ANNUAL" -> new AnnualSubscription(id, title, amount, currency, category, createdAt, eventDate, active, emailOrVendor, discount);
                    default -> new OneTimeExpense(id, title, amount, currency, category, createdAt, eventDate, emailOrVendor);
                };
                if (parts.length >= 12) rec.setWorkspaceId(parts[11]);
                if (parts.length >= 13) rec.setDepartment(parts[12]);
                if (rec instanceof Subscription sub && parts.length >= 19) {
                    sub.setCancellationPlanned(Boolean.parseBoolean(parts[13]));
                    sub.setPlannedCancellationDate(parts[14].isBlank() ? null : LocalDate.parse(parts[14]));
                    sub.setCancellationReason(parts[15]);
                    sub.setReminderDaysBefore(Integer.parseInt(parts[16]));
                    sub.setLicenseTotalSeats(Integer.parseInt(parts[17]));
                    sub.setLicenseUsedSeats(Integer.parseInt(parts[18]));
                }
                if (parts.length >= 20) rec.setPaymentMethod(parts[19]);
                if (rec instanceof Subscription sub && parts.length >= 21) {
                    sub.setAssignedMembers(parts[20]);
                }
                fallbackCache.put(id, rec);
            }
        } catch (Exception ignored) {
        }
    }

    private void saveToFallbackFile() {
        List<String> lines = new ArrayList<>();
        for (FinancialRecord entity : fallbackCache.values()) {
            String eventDate = LocalDate.now().toString();
            boolean active = true;
            String emailOrVendor = "Belirtilmedi";
            String discount = "0";
            String cancelPlanned = "false";
            String cancelDate = "";
            String cancelReason = "";
            String reminderDays = "3";
            String totalSeats = "1";
            String usedSeats = "1";
            String assignedMembers = "";
            if (entity instanceof Subscription sub) {
                eventDate = sub.getBillingStartDate().toString();
                active = sub.isActive();
                emailOrVendor = sub.getAssociatedEmail();
                if (sub instanceof AnnualSubscription annual) {
                    discount = annual.getDiscountPercent().toPlainString();
                }
                cancelPlanned = Boolean.toString(sub.isCancellationPlanned());
                cancelDate = sub.getPlannedCancellationDate() == null ? "" : sub.getPlannedCancellationDate().toString();
                cancelReason = sub.getCancellationReason() == null ? "" : sub.getCancellationReason().replace("\t", " ").replace("\n", " ");
                reminderDays = Integer.toString(sub.getReminderDaysBefore());
                totalSeats = Integer.toString(sub.getLicenseTotalSeats());
                usedSeats = Integer.toString(sub.getLicenseUsedSeats());
                assignedMembers = sub.getAssignedMembers() == null ? "" : sub.getAssignedMembers().replace("\t", " ");
            } else if (entity instanceof OneTimeExpense exp) {
                eventDate = exp.getPurchaseDate().toString();
                emailOrVendor = exp.getVendor();
            }
            lines.add(String.join("\t",
                    entity.getId(),
                    resolveTypeCode(entity),
                    entity.getTitle().replace("\t", " "),
                    entity.getBaseAmount().toPlainString(),
                    entity.getCurrency().name(),
                    entity.getCategory().name(),
                    entity.getCreatedAt().toString(),
                    eventDate,
                    Boolean.toString(active),
                    emailOrVendor.replace("\t", " "),
                    discount,
                    entity.getWorkspaceId(),
                    entity.getDepartment().replace("\t", " "),
                    cancelPlanned,
                    cancelDate,
                    cancelReason,
                    reminderDays,
                    totalSeats,
                    usedSeats,
                    entity.getPaymentMethod().replace("\t", " "),
                    assignedMembers
            ));
        }
        try {
            Files.write(fallbackFilePath, lines, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }
}
