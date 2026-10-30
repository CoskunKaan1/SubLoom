package com.subguard.repository;

import com.subguard.exception.DataPersistenceException;
import org.sqlite.SQLiteConfig;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * SQLite veritabanı şema versiyonlamasını, eşzamanlı WAL bağlantı havuzu ayarlarını
 * ve kademeli migrasyonlarını (V1..V8+) yöneten kurumsal migrasyon yöneticisi.
 */
public final class DatabaseMigrationManager {

    private static final Logger LOGGER = Logger.getLogger(DatabaseMigrationManager.class.getName());
    public static final int LATEST_VERSION = 8;
    private static final Set<String> WAL_INITIALIZED_URLS = ConcurrentHashMap.newKeySet();
    private static final Properties SQLITE_CONN_PROPS = buildSqliteConnectionProperties();

    private final String jdbcUrl;

    public DatabaseMigrationManager(String jdbcUrl) {
        this.jdbcUrl = Objects.requireNonNull(jdbcUrl, "jdbcUrl boş olamaz");
    }

    private static Properties buildSqliteConnectionProperties() {
        try {
            SQLiteConfig config = new SQLiteConfig();
            config.enforceForeignKeys(true);
            config.setBusyTimeout(5000);
            config.setJournalMode(SQLiteConfig.JournalMode.WAL);
            config.setSynchronous(SQLiteConfig.SynchronousMode.NORMAL);
            config.setTempStore(SQLiteConfig.TempStore.MEMORY);
            config.setCacheSize(-8000);
            return config.toProperties();
        } catch (Throwable ignored) {
            return new Properties();
        }
    }

    /**
     * WAL modu, 5000ms busy_timeout ve Foreign Keys aktif edilmiş eşzamanlılığa dayanıklı SQLite bağlantısı açar.
     */
    public static Connection openConnection(String jdbcUrl) throws SQLException {
        Connection conn = SQLITE_CONN_PROPS.isEmpty()
                ? DriverManager.getConnection(jdbcUrl)
                : DriverManager.getConnection(jdbcUrl, SQLITE_CONN_PROPS);
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON;");
            stmt.execute("PRAGMA busy_timeout = 5000;");
            if (WAL_INITIALIZED_URLS.add(jdbcUrl)) {
                stmt.execute("PRAGMA journal_mode = WAL;");
                stmt.execute("PRAGMA synchronous = NORMAL;");
            }
        }
        return conn;
    }

    public void migrate() {
        synchronized (DatabaseMigrationManager.class) {
            try (Connection conn = openConnection(jdbcUrl)) {
                migrate(conn);
            } catch (SQLException ex) {
                throw new DataPersistenceException("Veritabanı şema migrasyonu başarısız oldu: " + ex.getMessage(), ex);
            }
        }
    }

    public static void migrate(Connection conn) throws SQLException {
        ensureSchemaVersionTable(conn);
        int currentVersion = getCurrentVersion(conn);

        if (currentVersion < 1) {
            applyV1CoreTables(conn);
            recordVersion(conn, 1, "Initial user_accounts, agreement_acceptances, and financial_records tables");
        }
        if (currentVersion < 2) {
            applyV2EnterpriseColumns(conn);
            recordVersion(conn, 2, "Enterprise workspace, department, cancellation, and license seat columns");
        }
        if (currentVersion < 3) {
            applyV3PriceHistoryTable(conn);
            recordVersion(conn, 3, "Subscription price history tracking table");
        }
        if (currentVersion < 4) {
            applyV4DepartmentBudgetTable(conn);
            recordVersion(conn, 4, "Department monthly budget limits table");
        }
        if (currentVersion < 5) {
            applyV5PerformanceIndexes(conn);
            recordVersion(conn, 5, "Composite indexes for workspace, price history, and department queries");
        }
        if (currentVersion < 6) {
            applyV6PaymentLedgerAuditAndMembers(conn);
            recordVersion(conn, 6, "Payment history ledger, audit log, payment method and assigned members");
        }
        if (currentVersion < 7) {
            applyV7DeduplicatePaymentsAndSmartDepartments(conn);
            recordVersion(conn, 7, "Deduplicate payment_history and assign smart corporate departments");
        }
        if (currentVersion < 8) {
            applyV8TaxAndSeatMultiplierColumns(conn);
            recordVersion(conn, 8, "Corporate tax realism (KDV, KDV-2, Stopaj, VKN), seat multiplier, and contract notice period");
        }
        // Her açılışta idempotent sütun ve mükerrer kayıt temizliklerini çalıştır
        applyV7DeduplicatePaymentsAndSmartDepartments(conn);
        applyV8TaxAndSeatMultiplierColumns(conn);
    }

    private static void ensureSchemaVersionTable(Connection conn) throws SQLException {
        String sql = """
                CREATE TABLE IF NOT EXISTS schema_version (
                    version INTEGER PRIMARY KEY,
                    description TEXT NOT NULL,
                    applied_at TEXT NOT NULL
                );
                """;
        try (Statement stmt = conn.createStatement()) {
            stmt.execute(sql);
        }
    }

    public static int getCurrentVersion(Connection conn) throws SQLException {
        String sql = "SELECT COALESCE(MAX(version), 0) AS max_ver FROM schema_version";
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) {
                return rs.getInt("max_ver");
            }
            return 0;
        }
    }

    private static void recordVersion(Connection conn, int version, String description) throws SQLException {
        String sql = "INSERT OR REPLACE INTO schema_version (version, description, applied_at) VALUES (?, ?, ?)";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, version);
            pstmt.setString(2, description);
            pstmt.setString(3, LocalDateTime.now().toString());
            pstmt.executeUpdate();
        }
        LOGGER.info("Veritabanı şeması V" + version + " seviyesine yükseltildi: " + description);
    }

    private static void applyV1CoreTables(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS user_accounts (
                        id TEXT PRIMARY KEY,
                        account_type TEXT NOT NULL,
                        display_name TEXT NOT NULL,
                        email TEXT NOT NULL,
                        workspace_name TEXT NOT NULL,
                        password_hash TEXT NOT NULL,
                        password_salt TEXT NOT NULL,
                        default_currency TEXT NOT NULL DEFAULT 'TRY',
                        time_zone TEXT NOT NULL DEFAULT 'Europe/Istanbul',
                        tutorial_completed INTEGER NOT NULL DEFAULT 0,
                        created_at TEXT NOT NULL
                    );
                    """);
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS agreement_acceptances (
                        id TEXT PRIMARY KEY,
                        account_id TEXT NOT NULL,
                        contract_code TEXT NOT NULL,
                        contract_title TEXT NOT NULL,
                        contract_version TEXT NOT NULL,
                        accepted_at TEXT NOT NULL,
                        mandatory INTEGER NOT NULL DEFAULT 1,
                        accepted INTEGER NOT NULL DEFAULT 1
                    );
                    """);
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
                        active INTEGER NOT NULL DEFAULT 1,
                        email_or_vendor TEXT DEFAULT '',
                        discount_percent TEXT DEFAULT '0',
                        workspace_id TEXT NOT NULL DEFAULT 'default',
                        department TEXT DEFAULT 'Genel',
                        cancellation_planned INTEGER NOT NULL DEFAULT 0,
                        planned_cancellation_date TEXT DEFAULT '',
                        cancellation_reason TEXT DEFAULT '',
                        reminder_days_before INTEGER NOT NULL DEFAULT 3,
                        license_total_seats INTEGER NOT NULL DEFAULT 1,
                        license_used_seats INTEGER NOT NULL DEFAULT 1,
                        payment_method TEXT DEFAULT 'Kredi Kartı',
                        assigned_members TEXT DEFAULT '',
                        vat_rate TEXT NOT NULL DEFAULT '0',
                        reverse_charge_vat INTEGER NOT NULL DEFAULT 0,
                        withholding_rate TEXT NOT NULL DEFAULT '0',
                        price_per_seat INTEGER NOT NULL DEFAULT 0,
                        vendor_tax_id TEXT NOT NULL DEFAULT '',
                        contract_notice_days INTEGER NOT NULL DEFAULT 0
                    );
                    """);
        }
    }

    private static void applyV2EnterpriseColumns(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            addColumnSafely(stmt, "ALTER TABLE financial_records ADD COLUMN workspace_id TEXT NOT NULL DEFAULT 'default';");
            addColumnSafely(stmt, "ALTER TABLE financial_records ADD COLUMN department TEXT DEFAULT 'Genel';");
            addColumnSafely(stmt, "ALTER TABLE financial_records ADD COLUMN cancellation_planned INTEGER NOT NULL DEFAULT 0;");
            addColumnSafely(stmt, "ALTER TABLE financial_records ADD COLUMN planned_cancellation_date TEXT DEFAULT '';");
            addColumnSafely(stmt, "ALTER TABLE financial_records ADD COLUMN cancellation_reason TEXT DEFAULT '';");
            addColumnSafely(stmt, "ALTER TABLE financial_records ADD COLUMN reminder_days_before INTEGER NOT NULL DEFAULT 3;");
            addColumnSafely(stmt, "ALTER TABLE financial_records ADD COLUMN license_total_seats INTEGER NOT NULL DEFAULT 1;");
            addColumnSafely(stmt, "ALTER TABLE financial_records ADD COLUMN license_used_seats INTEGER NOT NULL DEFAULT 1;");
        }
    }

    private static void applyV3PriceHistoryTable(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS subscription_price_history (
                        id TEXT PRIMARY KEY,
                        workspace_id TEXT NOT NULL DEFAULT 'default',
                        subscription_id TEXT NOT NULL,
                        subscription_title TEXT NOT NULL,
                        old_price TEXT NOT NULL,
                        new_price TEXT NOT NULL,
                        currency TEXT NOT NULL,
                        effective_date TEXT NOT NULL,
                        created_at TEXT NOT NULL,
                        change_source TEXT DEFAULT 'MANUAL'
                    );
                    """);
        }
    }

    private static void applyV4DepartmentBudgetTable(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS department_budget (
                        id TEXT PRIMARY KEY,
                        workspace_id TEXT NOT NULL DEFAULT 'default',
                        department TEXT NOT NULL,
                        monthly_budget_limit TEXT NOT NULL,
                        budget_currency TEXT NOT NULL,
                        updated_at TEXT NOT NULL,
                        UNIQUE(workspace_id, department)
                    );
                    """);
        }
    }

    private static void applyV5PerformanceIndexes(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_records_ws_active ON financial_records(workspace_id, active);");
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_records_ws_dept ON financial_records(workspace_id, department);");
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_price_history_ws_sub ON subscription_price_history(workspace_id, subscription_id, effective_date);");
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_dept_budget_ws ON department_budget(workspace_id, department);");
        }
    }

    private static void applyV6PaymentLedgerAuditAndMembers(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            addColumnSafely(stmt, "ALTER TABLE financial_records ADD COLUMN payment_method TEXT DEFAULT 'Kredi Kartı';");
            addColumnSafely(stmt, "ALTER TABLE financial_records ADD COLUMN assigned_members TEXT DEFAULT '';");

            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS payment_history (
                        id TEXT PRIMARY KEY,
                        workspace_id TEXT NOT NULL DEFAULT 'default',
                        subscription_id TEXT NOT NULL,
                        subscription_title TEXT NOT NULL,
                        amount TEXT NOT NULL,
                        currency TEXT NOT NULL,
                        amount_in_base_currency TEXT NOT NULL,
                        base_currency TEXT NOT NULL,
                        payment_date TEXT NOT NULL,
                        payment_method TEXT DEFAULT 'Kredi Kartı',
                        notes TEXT DEFAULT '',
                        created_at TEXT NOT NULL
                    );
                    """);
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_payment_history_ws_date ON payment_history(workspace_id, payment_date DESC);");

            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS audit_log (
                        id TEXT PRIMARY KEY,
                        workspace_id TEXT NOT NULL DEFAULT 'default',
                        action_type TEXT NOT NULL,
                        target_entity TEXT NOT NULL,
                        details TEXT DEFAULT '',
                        timestamp TEXT NOT NULL
                    );
                    """);
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_audit_log_ws_time ON audit_log(workspace_id, timestamp DESC);");
        }
    }

    private static void applyV7DeduplicatePaymentsAndSmartDepartments(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            addColumnSafely(stmt, "ALTER TABLE user_accounts ADD COLUMN default_currency TEXT NOT NULL DEFAULT 'TRY';");
            addColumnSafely(stmt, "ALTER TABLE user_accounts ADD COLUMN time_zone TEXT NOT NULL DEFAULT 'Europe/Istanbul';");
            addColumnSafely(stmt, "ALTER TABLE user_accounts ADD COLUMN tutorial_completed INTEGER NOT NULL DEFAULT 0;");
            addColumnSafely(stmt, "ALTER TABLE agreement_acceptances ADD COLUMN contract_code TEXT NOT NULL DEFAULT '';");
            addColumnSafely(stmt, "ALTER TABLE agreement_acceptances ADD COLUMN contract_title TEXT NOT NULL DEFAULT '';");
            addColumnSafely(stmt, "ALTER TABLE agreement_acceptances ADD COLUMN mandatory INTEGER NOT NULL DEFAULT 1;");
            addColumnSafely(stmt, "ALTER TABLE agreement_acceptances ADD COLUMN accepted INTEGER NOT NULL DEFAULT 1;");
            stmt.execute("""
                    DELETE FROM payment_history
                    WHERE rowid NOT IN (
                        SELECT MIN(rowid)
                        FROM payment_history
                        GROUP BY workspace_id, subscription_id, payment_date
                    );
                    """);
            stmt.execute("CREATE UNIQUE INDEX IF NOT EXISTS idx_payment_history_unique_cycle ON payment_history(workspace_id, subscription_id, payment_date);");
        }
    }

    private static void applyV8TaxAndSeatMultiplierColumns(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            addColumnSafely(stmt, "ALTER TABLE financial_records ADD COLUMN vat_rate TEXT NOT NULL DEFAULT '0';");
            addColumnSafely(stmt, "ALTER TABLE financial_records ADD COLUMN reverse_charge_vat INTEGER NOT NULL DEFAULT 0;");
            addColumnSafely(stmt, "ALTER TABLE financial_records ADD COLUMN withholding_rate TEXT NOT NULL DEFAULT '0';");
            addColumnSafely(stmt, "ALTER TABLE financial_records ADD COLUMN price_per_seat INTEGER NOT NULL DEFAULT 0;");
            addColumnSafely(stmt, "ALTER TABLE financial_records ADD COLUMN vendor_tax_id TEXT NOT NULL DEFAULT '';");
            addColumnSafely(stmt, "ALTER TABLE financial_records ADD COLUMN contract_notice_days INTEGER NOT NULL DEFAULT 0;");
        }
    }

    private static void addColumnSafely(Statement stmt, String alterSql) {
        try {
            stmt.execute(alterSql);
        } catch (SQLException ignored) {
        }
    }
}
