package com.subguard.repository;

import com.subguard.exception.DataPersistenceException;
import com.subguard.exception.EntityNotFoundException;
import com.subguard.model.*;
import com.subguard.pattern.singleton.AppConfigManager;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Verileri kullanıcının yerel AppData/Local/SubGuard/subguard.db SQLite veritabanında
 * kalıcı olarak saklayan ve çalışma alanı (workspaceId) bazında veri izolasyonu sağlayan Repository sınıfı.
 * Eski veritabanı şemalarını güvenli ALTER TABLE migration adımlarıyla otomatik günceller.
 */
public class SqliteFinancialRepository implements Repository<FinancialRecord, String> {

    private final String jdbcUrl;
    private final Path fallbackFilePath;
    private boolean sqliteAvailable = false;
    private final Map<String, FinancialRecord> fallbackCache = new LinkedHashMap<>();
    private final Map<String, List<FinancialRecord>> sqliteMemoryCache = new java.util.concurrent.ConcurrentHashMap<>();
    private String currentWorkspaceId = "default";

    public SqliteFinancialRepository() {
        this(AppConfigManager.getInstance().getDatabaseFilePath());
    }

    public SqliteFinancialRepository(Path dbFilePath) {
        this.jdbcUrl = "jdbc:sqlite:" + dbFilePath.toAbsolutePath();
        this.fallbackFilePath = dbFilePath.resolveSibling("subguard_records_backup.tsv");
        initializeDatabase();
    }

    public String getCurrentWorkspaceId() {
        return currentWorkspaceId;
    }

    public void setCurrentWorkspaceId(String workspaceId) {
        this.currentWorkspaceId = (workspaceId == null || workspaceId.isBlank()) ? "default" : workspaceId.trim();
        this.sqliteMemoryCache.remove(this.currentWorkspaceId);
    }

    private void initializeDatabase() {
        try {
            Class.forName("org.sqlite.JDBC");
            try (Connection conn = DriverManager.getConnection(jdbcUrl);
                 Statement stmt = conn.createStatement()) {
                stmt.execute("""
                        CREATE TABLE IF NOT EXISTS financial_records (
                            id TEXT PRIMARY KEY,
                            record_type TEXT NOT NULL,
                            title TEXT NOT NULL,
                            base_amount TEXT NOT NULL,
                            currency TEXT NOT NULL,
                            category TEXT NOT NULL,
                            created_at TEXT NOT NULL,
                            event_date TEXT NOT NULL,
                            active INTEGER NOT NULL,
                            email_or_vendor TEXT NOT NULL,
                            discount_percent TEXT NOT NULL,
                            workspace_id TEXT NOT NULL DEFAULT 'default',
                            department TEXT NOT NULL DEFAULT 'Genel',
                            cancellation_planned INTEGER NOT NULL DEFAULT 0,
                            planned_cancellation_date TEXT NOT NULL DEFAULT '',
                            cancellation_reason TEXT NOT NULL DEFAULT '',
                            reminder_days_before INTEGER NOT NULL DEFAULT 3,
                            license_total_seats INTEGER NOT NULL DEFAULT 1,
                            license_used_seats INTEGER NOT NULL DEFAULT 1
                        )
                        """);

                // Güvenli Migration: Mevcut kurulumlardaki tablolara eksik sütunları ekle
                addColumnIfMissing(stmt, "workspace_id", "TEXT NOT NULL DEFAULT 'legacy-company'");
                addColumnIfMissing(stmt, "department", "TEXT NOT NULL DEFAULT 'Genel'");
                addColumnIfMissing(stmt, "cancellation_planned", "INTEGER NOT NULL DEFAULT 0");
                addColumnIfMissing(stmt, "planned_cancellation_date", "TEXT NOT NULL DEFAULT ''");
                addColumnIfMissing(stmt, "cancellation_reason", "TEXT NOT NULL DEFAULT ''");
                addColumnIfMissing(stmt, "reminder_days_before", "INTEGER NOT NULL DEFAULT 3");
                addColumnIfMissing(stmt, "license_total_seats", "INTEGER NOT NULL DEFAULT 1");
                addColumnIfMissing(stmt, "license_used_seats", "INTEGER NOT NULL DEFAULT 1");

                sqliteAvailable = true;
            }
        } catch (ClassNotFoundException | SQLException ex) {
            sqliteAvailable = false;
            loadFromFallbackFile();
        }
    }

    private void addColumnIfMissing(Statement stmt, String columnName, String definition) {
        try {
            stmt.execute("ALTER TABLE financial_records ADD COLUMN " + columnName + " " + definition);
        } catch (SQLException ignored) {
            // Sütun zaten mevcutsa hata yoksayılır
        }
    }

    @Override
    public FinancialRecord save(FinancialRecord entity) {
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
            fallbackCache.put(entity.getId(), entity);
            saveToFallbackFile();
            return entity;
        }

        String sql = """
                INSERT INTO financial_records
                (id, record_type, title, base_amount, currency, category, created_at, event_date,
                 active, email_or_vendor, discount_percent, workspace_id, department,
                 cancellation_planned, planned_cancellation_date, cancellation_reason,
                 reminder_days_before, license_total_seats, license_used_seats)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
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
                license_used_seats = excluded.license_used_seats
                WHERE financial_records.workspace_id = excluded.workspace_id
                """;
        try (Connection conn = DriverManager.getConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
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
            }

            if (ps.executeUpdate() == 0) {
                throw new DataPersistenceException("Kayıt ID başka çalışma alanında kullanılıyor.");
            }
            return entity;
        } catch (SQLException e) {
            throw new DataPersistenceException("SQLite kayıt hatası: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<FinancialRecord> findById(String id) {
        if (!sqliteAvailable) {
            FinancialRecord rec = fallbackCache.get(id);
            if (rec != null && rec.getWorkspaceId().equals(currentWorkspaceId)) {
                return Optional.of(rec);
            }
            return Optional.empty();
        }
        List<FinancialRecord> cached = sqliteMemoryCache.get(currentWorkspaceId);
        if (cached != null) {
            return cached.stream().filter(r -> r.getId().equals(id)).findFirst();
        }
        String sql = "SELECT * FROM financial_records WHERE id = ? AND workspace_id = ?";
        try (Connection conn = DriverManager.getConnection(jdbcUrl);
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
                    .collect(Collectors.toList());
        }
        List<FinancialRecord> cached = sqliteMemoryCache.get(currentWorkspaceId);
        if (cached != null) {
            return new ArrayList<>(cached);
        }
        List<FinancialRecord> list = new ArrayList<>();
        String sql = "SELECT * FROM financial_records WHERE workspace_id = ? ORDER BY created_at DESC, title ASC";
        try (Connection conn = DriverManager.getConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, currentWorkspaceId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRowToRecord(rs));
                }
            }
            sqliteMemoryCache.put(currentWorkspaceId, new ArrayList<>(list));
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
            saveToFallbackFile();
            return;
        }
        String sql = "DELETE FROM financial_records WHERE id = ? AND workspace_id = ?";
        try (Connection conn = DriverManager.getConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setString(2, currentWorkspaceId);
            int affected = ps.executeUpdate();
            sqliteMemoryCache.remove(currentWorkspaceId);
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
        List<FinancialRecord> cached = sqliteMemoryCache.get(currentWorkspaceId);
        if (cached != null) {
            return cached.size();
        }
        String sql = "SELECT COUNT(*) FROM financial_records WHERE workspace_id = ?";
        try (Connection conn = DriverManager.getConnection(jdbcUrl);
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

        try {
            rec.setWorkspaceId(rs.getString("workspace_id"));
            rec.setDepartment(rs.getString("department"));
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
            }
        } catch (Exception ignored) {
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
                String[] parts = line.split("\t");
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
            if (entity instanceof Subscription sub) {
                eventDate = sub.getBillingStartDate().toString();
                active = sub.isActive();
                emailOrVendor = sub.getAssociatedEmail();
                if (sub instanceof AnnualSubscription annual) {
                    discount = annual.getDiscountPercent().toPlainString();
                }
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
                    entity.getWorkspaceId()
            ));
        }
        try {
            Files.write(fallbackFilePath, lines, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }
}
