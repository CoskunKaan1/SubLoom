package tr.edu.marmara.blm2005.subguard.repository;

import tr.edu.marmara.blm2005.subguard.exception.DataPersistenceException;
import tr.edu.marmara.blm2005.subguard.exception.EntityNotFoundException;
import tr.edu.marmara.blm2005.subguard.model.*;
import tr.edu.marmara.blm2005.subguard.pattern.singleton.AppConfigManager;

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

/**
 * Adım 3: Verileri kullanıcının yerel AppData/Local/SubGuard/subguard.db SQLite veritabanında
 * kalıcı olarak saklayan Repository sınıfı.
 * Eğer SQLite sürücüsü henüz yüklenmemişse otomatik olarak yerel dosya yedeklemesine geçer.
 */
public class SqliteFinancialRepository implements Repository<FinancialRecord, String> {

    private final String jdbcUrl;
    private final Path fallbackFilePath;
    private boolean sqliteAvailable = false;
    private final Map<String, FinancialRecord> fallbackCache = new LinkedHashMap<>();

    public SqliteFinancialRepository() {
        this(AppConfigManager.getInstance().getDatabaseFilePath());
    }

    public SqliteFinancialRepository(Path dbFilePath) {
        this.jdbcUrl = "jdbc:sqlite:" + dbFilePath.toAbsolutePath();
        this.fallbackFilePath = dbFilePath.resolveSibling("subguard_records_backup.tsv");
        initializeDatabase();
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
                            discount_percent TEXT NOT NULL
                        )
                        """);
                sqliteAvailable = true;
            }
        } catch (ClassNotFoundException | SQLException ex) {
            sqliteAvailable = false;
            loadFromFallbackFile();
        }
    }

    @Override
    public FinancialRecord save(FinancialRecord entity) {
        if (!sqliteAvailable) {
            fallbackCache.put(entity.getId(), entity);
            saveToFallbackFile();
            return entity;
        }

        String sql = """
                INSERT OR REPLACE INTO financial_records
                (id, record_type, title, base_amount, currency, category, created_at, event_date, active, email_or_vendor, discount_percent)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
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
            } else if (entity instanceof OneTimeExpense exp) {
                ps.setString(8, exp.getPurchaseDate().toString());
                ps.setInt(9, 1);
                ps.setString(10, exp.getVendor());
                ps.setString(11, "0");
            }

            ps.executeUpdate();
            return entity;
        } catch (SQLException e) {
            throw new DataPersistenceException("SQLite kayıt hatası: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<FinancialRecord> findById(String id) {
        if (!sqliteAvailable) {
            return Optional.ofNullable(fallbackCache.get(id));
        }
        String sql = "SELECT * FROM financial_records WHERE id = ?";
        try (Connection conn = DriverManager.getConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id);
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
            return new ArrayList<>(fallbackCache.values());
        }
        List<FinancialRecord> list = new ArrayList<>();
        String sql = "SELECT * FROM financial_records ORDER BY created_at DESC, title ASC";
        try (Connection conn = DriverManager.getConnection(jdbcUrl);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(mapRowToRecord(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataPersistenceException("SQLite listeleme hatası: " + e.getMessage(), e);
        }
    }

    @Override
    public void deleteById(String id) {
        if (!sqliteAvailable) {
            if (!fallbackCache.containsKey(id)) {
                throw new EntityNotFoundException(id);
            }
            fallbackCache.remove(id);
            saveToFallbackFile();
            return;
        }
        String sql = "DELETE FROM financial_records WHERE id = ?";
        try (Connection conn = DriverManager.getConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id);
            int affected = ps.executeUpdate();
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
            return fallbackCache.size();
        }
        String sql = "SELECT COUNT(*) FROM financial_records";
        try (Connection conn = DriverManager.getConnection(jdbcUrl);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getInt(1) : 0;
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

        return switch (type) {
            case "MONTHLY" -> new MonthlySubscription(id, title, amount, currency, category, createdAt, eventDate, active, emailOrVendor);
            case "ANNUAL" -> new AnnualSubscription(id, title, amount, currency, category, createdAt, eventDate, active, emailOrVendor, discount);
            default -> new OneTimeExpense(id, title, amount, currency, category, createdAt, eventDate, emailOrVendor);
        };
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
                    discount
            ));
        }
        try {
            Files.write(fallbackFilePath, lines, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }
}
