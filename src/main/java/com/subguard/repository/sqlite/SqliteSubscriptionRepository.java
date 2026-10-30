package com.subguard.repository.sqlite;

import com.subguard.core.port.AuditAndPriceHistoryPort;
import com.subguard.core.port.SubscriptionPort;
import com.subguard.exception.DataPersistenceException;
import com.subguard.exception.EntityNotFoundException;
import com.subguard.model.AnnualSubscription;
import com.subguard.model.Category;
import com.subguard.model.Currency;
import com.subguard.model.FinancialRecord;
import com.subguard.model.MonthlySubscription;
import com.subguard.model.OneTimeExpense;
import com.subguard.model.PriceHistoryEntry;
import com.subguard.model.Subscription;
import com.subguard.repository.DatabaseMigrationManager;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Alt-Repository (Adapter): {@code financial_records} tablosuna ait parametreli JDBC CRUD
 * sorgularını, nesne eşlemesini ({@link #mapRowToFinancialRecord(ResultSet)}), atomik fiyat
 * değişimi kaydını, kurumsal sözleşme ihbar süresini (`contract_notice_days`) ve önbellek yönetimini yürüten sınıf.
 */
public class SqliteSubscriptionRepository implements SubscriptionPort {

    private static final Map<String, List<FinancialRecord>> SHARED_SQLITE_CACHE = new ConcurrentHashMap<>();

    private final String jdbcUrl;
    private final Path fallbackFilePath;
    private boolean sqliteAvailable;
    private String currentWorkspaceId = "default";
    private final Map<String, FinancialRecord> fallbackCache = new LinkedHashMap<>();
    private AuditAndPriceHistoryPort auditAndPricePort;
    private Consumer<String> onRecordDeletedCallback;

    public SqliteSubscriptionRepository(Path dbFilePath, boolean sqliteAvailable) {
        Path normalized = Objects.requireNonNull(dbFilePath, "Veritabanı dosya yolu boş olamaz").toAbsolutePath().normalize();
        this.jdbcUrl = "jdbc:sqlite:" + normalized;
        this.fallbackFilePath = normalized.resolveSibling("subguard_records_backup.tsv");
        this.sqliteAvailable = sqliteAvailable;
        if (!sqliteAvailable) {
            loadFromFallbackFile();
        }
    }

    public SqliteSubscriptionRepository(String jdbcUrl, Path fallbackFilePath, boolean sqliteAvailable) {
        this.jdbcUrl = Objects.requireNonNull(jdbcUrl, "jdbcUrl boş olamaz");
        this.fallbackFilePath = fallbackFilePath;
        this.sqliteAvailable = sqliteAvailable;
        if (!sqliteAvailable && fallbackFilePath != null) {
            loadFromFallbackFile();
        }
    }

    public void setAuditAndPricePort(AuditAndPriceHistoryPort auditAndPricePort) {
        this.auditAndPricePort = auditAndPricePort;
    }

    public void setOnRecordDeletedCallback(Consumer<String> onRecordDeletedCallback) {
        this.onRecordDeletedCallback = onRecordDeletedCallback;
    }

    public void setSqliteAvailable(boolean sqliteAvailable) {
        this.sqliteAvailable = sqliteAvailable;
        if (!sqliteAvailable && fallbackFilePath != null) {
            loadFromFallbackFile();
        }
    }

    public boolean isSqliteAvailable() {
        return sqliteAvailable;
    }

    public String getCurrentWorkspaceId() {
        return currentWorkspaceId;
    }

    public void setCurrentWorkspaceId(String workspaceId) {
        this.currentWorkspaceId = (workspaceId == null || workspaceId.isBlank()) ? "default" : workspaceId.trim();
        invalidateCacheForDatabase();
    }

    private String cacheKey() {
        return cacheKeyForWorkspace(currentWorkspaceId);
    }

    private String cacheKeyForWorkspace(String workspaceId) {
        String ws = (workspaceId == null || workspaceId.isBlank()) ? "default" : workspaceId.trim();
        return jdbcUrl + "::" + ws;
    }

    public void invalidateCacheForDatabase() {
        String prefix = jdbcUrl + "::";
        SHARED_SQLITE_CACHE.keySet().removeIf(k -> k.startsWith(prefix));
    }

    @Override
    public FinancialRecord save(FinancialRecord entity) {
        return save(entity, LocalDate.now(), "RECORD_UPDATE");
    }

    @Override
    public FinancialRecord save(FinancialRecord entity, LocalDate priceEffectiveDate, String changeSource) {
        if (entity.getWorkspaceId() == null || entity.getWorkspaceId().isBlank() || "default".equals(entity.getWorkspaceId())) {
            entity.setWorkspaceId(currentWorkspaceId);
        }
        if (!currentWorkspaceId.equals(entity.getWorkspaceId())) {
            throw new DataPersistenceException("Başka çalışma alanına kayıt yazılamaz.");
        }
        if (!sqliteAvailable) {
            loadFromFallbackFile();
            FinancialRecord existing = fallbackCache.get(entity.getId());
            if (existing != null && !currentWorkspaceId.equals(existing.getWorkspaceId())) {
                throw new DataPersistenceException("Kayıt ID başka çalışma alanında kullanılıyor.");
            }
            if (existing instanceof Subscription oldSub && entity instanceof Subscription newSub) {
                if (oldSub.getCurrency() == newSub.getCurrency()
                        && oldSub.getBaseAmount().compareTo(newSub.getBaseAmount()) != 0
                        && auditAndPricePort != null) {
                    auditAndPricePort.savePriceHistoryEntry(new PriceHistoryEntry(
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
                 payment_method, assigned_members,
                 vat_rate, reverse_charge_vat, withholding_rate, price_per_seat, vendor_tax_id, contract_notice_days)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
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
                assigned_members = excluded.assigned_members,
                vat_rate = excluded.vat_rate,
                reverse_charge_vat = excluded.reverse_charge_vat,
                withholding_rate = excluded.withholding_rate,
                price_per_seat = excluded.price_per_seat,
                vendor_tax_id = excluded.vendor_tax_id,
                contract_notice_days = excluded.contract_notice_days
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
                    bindFinancialRecordParameters(ps, entity);
                    if (ps.executeUpdate() == 0) {
                        throw new DataPersistenceException("Kayıt ID başka çalışma alanında kullanılıyor.");
                    }
                }

                if (wasSubscription && entity instanceof Subscription sub
                        && previousPrice != null && previousCurrency == sub.getCurrency()
                        && previousPrice.compareTo(sub.getBaseAmount()) != 0) {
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

    private void bindFinancialRecordParameters(PreparedStatement ps, FinancialRecord entity) throws SQLException {
        ps.setString(1, entity.getId());
        ps.setString(2, resolveTypeCode(entity));
        ps.setString(3, entity.getTitle());
        ps.setString(4, entity.getBaseAmount().toPlainString());
        ps.setString(5, entity.getCurrency().name());
        ps.setString(6, entity.getCategory().name());
        ps.setString(7, entity.getCreatedAt().toString());

        int noticeDays = 0;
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
            noticeDays = sub.getContractNoticeDays();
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

        ps.setString(22, entity.getVatRate().toPlainString());
        ps.setInt(23, entity.isReverseChargeVat() ? 1 : 0);
        ps.setString(24, entity.getWithholdingRate().toPlainString());
        ps.setInt(25, entity.isPricePerSeat() ? 1 : 0);
        ps.setString(26, entity.getVendorTaxId());
        ps.setInt(27, noticeDays);
    }

    @Override
    public Optional<FinancialRecord> findById(String id) {
        if (!sqliteAvailable) {
            loadFromFallbackFile();
            FinancialRecord rec = fallbackCache.get(id);
            if (rec != null && rec.getWorkspaceId().equals(currentWorkspaceId)) {
                return Optional.of(copyRecord(rec));
            }
            return Optional.empty();
        }
        List<FinancialRecord> cached = SHARED_SQLITE_CACHE.get(cacheKey());
        if (cached != null) {
            return cached.stream().filter(r -> r.getId().equals(id)).findFirst().map(SqliteSubscriptionRepository::copyRecord);
        }
        String sql = "SELECT * FROM financial_records WHERE id = ? AND workspace_id = ?";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setString(2, currentWorkspaceId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRowToFinancialRecord(rs));
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new DataPersistenceException("SQLite okuma hatası: " + e.getMessage(), e);
        }
    }

    @Override
    public List<FinancialRecord> findAll() {
        return findByWorkspace(currentWorkspaceId);
    }

    @Override
    public List<FinancialRecord> findByWorkspace(String workspaceId) {
        String targetWorkspace = (workspaceId == null || workspaceId.isBlank()) ? currentWorkspaceId : workspaceId.trim();
        if (!sqliteAvailable) {
            loadFromFallbackFile();
            return fallbackCache.values().stream()
                    .filter(r -> targetWorkspace.equals(r.getWorkspaceId()))
                    .map(SqliteSubscriptionRepository::copyRecord)
                    .collect(Collectors.toList());
        }
        String key = cacheKeyForWorkspace(targetWorkspace);
        List<FinancialRecord> cached = SHARED_SQLITE_CACHE.get(key);
        if (cached != null) {
            return cached.stream().map(SqliteSubscriptionRepository::copyRecord).collect(Collectors.toList());
        }
        List<FinancialRecord> list = new ArrayList<>();
        String sql = "SELECT * FROM financial_records WHERE workspace_id = ? ORDER BY created_at DESC, title ASC";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, targetWorkspace);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRowToFinancialRecord(rs));
                }
            }
            SHARED_SQLITE_CACHE.put(key, list.stream().map(SqliteSubscriptionRepository::copyRecord).toList());
            return list;
        } catch (SQLException e) {
            throw new DataPersistenceException("SQLite çalışma alanı listeleme hatası: " + e.getMessage(), e);
        }
    }

    @Override
    public void deleteById(String id) {
        if (!sqliteAvailable) {
            loadFromFallbackFile();
            FinancialRecord existing = fallbackCache.get(id);
            if (existing == null || !existing.getWorkspaceId().equals(currentWorkspaceId)) {
                throw new EntityNotFoundException(id);
            }
            fallbackCache.remove(id);
            if (onRecordDeletedCallback != null) {
                onRecordDeletedCallback.accept(id);
            }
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
            if (onRecordDeletedCallback != null) {
                onRecordDeletedCallback.accept(id);
            }
        } catch (SQLException e) {
            throw new DataPersistenceException("SQLite silme hatası: " + e.getMessage(), e);
        }
    }

    @Override
    public int count() {
        if (!sqliteAvailable) {
            loadFromFallbackFile();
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

    public FinancialRecord mapRowToFinancialRecord(ResultSet rs) throws SQLException {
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
        try {
            String vatRateStr = rs.getString("vat_rate");
            if (vatRateStr != null && !vatRateStr.isBlank()) {
                rec.setVatRate(new BigDecimal(vatRateStr));
            }
            rec.setReverseChargeVat(rs.getInt("reverse_charge_vat") == 1);
            String withholdingStr = rs.getString("withholding_rate");
            if (withholdingStr != null && !withholdingStr.isBlank()) {
                rec.setWithholdingRate(new BigDecimal(withholdingStr));
            }
            rec.setPricePerSeat(rs.getInt("price_per_seat") == 1);
            String vkn = rs.getString("vendor_tax_id");
            if (vkn != null) {
                rec.setVendorTaxId(vkn);
            }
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
            try {
                sub.setContractNoticeDays(rs.getInt("contract_notice_days"));
            } catch (SQLException ignored) {
            }
        }
        return rec;
    }

    public static FinancialRecord copyRecord(FinancialRecord source) {
        if (source instanceof MonthlySubscription m) {
            MonthlySubscription sub = new MonthlySubscription(
                    m.getId(), m.getTitle(), m.getBaseAmount(), m.getCurrency(),
                    m.getCategory(), m.getCreatedAt(), m.getBillingStartDate(),
                    m.isActive(), m.getAssociatedEmail()
            );
            sub.copyExtendedMetadataFrom(m);
            return sub;
        }
        if (source instanceof AnnualSubscription a) {
            AnnualSubscription sub = new AnnualSubscription(
                    a.getId(), a.getTitle(), a.getBaseAmount(), a.getCurrency(),
                    a.getCategory(), a.getCreatedAt(), a.getBillingStartDate(),
                    a.isActive(), a.getAssociatedEmail(), a.getDiscountPercent()
            );
            sub.copyExtendedMetadataFrom(a);
            return sub;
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

    private String resolveTypeCode(FinancialRecord record) {
        if (record instanceof MonthlySubscription) {
            return "MONTHLY";
        } else if (record instanceof AnnualSubscription) {
            return "ANNUAL";
        }
        return "ONE_TIME";
    }

    private void loadFromFallbackFile() {
        fallbackCache.clear();
        if (fallbackFilePath == null || !Files.exists(fallbackFilePath)) {
            return;
        }
        try {
            String rawContent = Files.readString(fallbackFilePath, StandardCharsets.UTF_8);
            if (rawContent.trim().startsWith("SUBLOOM_ENC_V")) {
                rawContent = com.subguard.service.AccountSecurityService.decryptInBackground(rawContent.trim());
            }
            List<String> lines = List.of(rawContent.split("\r?\n"));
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
                if (parts.length >= 26) {
                    rec.setVatRate(new BigDecimal(parts[21]));
                    rec.setReverseChargeVat(Boolean.parseBoolean(parts[22]));
                    rec.setWithholdingRate(new BigDecimal(parts[23]));
                    rec.setPricePerSeat(Boolean.parseBoolean(parts[24]));
                    rec.setVendorTaxId(parts[25]);
                }
                if (rec instanceof Subscription sub && parts.length >= 27 && !parts[26].isBlank()) {
                    sub.setContractNoticeDays(Integer.parseInt(parts[26]));
                }
                fallbackCache.put(id, rec);
            }
        } catch (Exception ignored) {
        }
    }

    private void saveToFallbackFile() {
        if (fallbackFilePath == null) return;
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
            String noticeDays = "0";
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
                noticeDays = Integer.toString(sub.getContractNoticeDays());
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
                    assignedMembers,
                    entity.getVatRate().toPlainString(),
                    Boolean.toString(entity.isReverseChargeVat()),
                    entity.getWithholdingRate().toPlainString(),
                    Boolean.toString(entity.isPricePerSeat()),
                    entity.getVendorTaxId().replace("\t", " "),
                    noticeDays
            ));
        }
        try {
            String plainTsv = String.join("\n", lines);
            String encryptedTsv = com.subguard.service.AccountSecurityService.encryptInBackground(plainTsv);
            Files.writeString(fallbackFilePath, encryptedTsv, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }
}
