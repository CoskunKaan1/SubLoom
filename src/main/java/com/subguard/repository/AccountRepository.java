package com.subguard.repository;

import com.subguard.exception.DataPersistenceException;
import com.subguard.model.AccountType;
import com.subguard.model.AgreementAcceptance;
import com.subguard.model.Currency;
import com.subguard.model.UserAccount;
import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.service.AccountSecurityService;
import com.subguard.service.WorkspaceCredentialStore;
import com.subguard.service.FileReminderDeliveryStore;
import com.subguard.service.LegalContractService;
import com.subguard.service.LegalContractService.ContractDocument;

import java.nio.file.Path;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Kullanıcı hesaplarını (Kişisel ve Şirket çalışma alanlarını) ve sözleşme onay kayıtlarını
 * SQLite veritabanında atomik ve güvenli biçimde yöneten Repository sınıfı.
 * DatabaseMigrationManager üzerinden deterministik şema kurulumu yapar.
 */
public class AccountRepository {

    public static final String LEGACY_COMPANY_WORKSPACE_ID = "legacy-company";

    private final String jdbcUrl;
    private final Path appDataDir;
    private boolean sqliteAvailable = false;
    private final Map<String, UserAccount> fallbackAccounts = new LinkedHashMap<>();
    private final List<AgreementAcceptance> fallbackAcceptances = new ArrayList<>();

    public AccountRepository() {
        this(AppConfigManager.getInstance().getDatabaseFilePath());
    }

    public AccountRepository(Path dbFilePath) {
        Path normalized = Objects.requireNonNull(dbFilePath, "Veritabanı yolu boş olamaz").toAbsolutePath().normalize();
        this.jdbcUrl = "jdbc:sqlite:" + normalized;
        this.appDataDir = normalized.getParent();
        initializeTablesAndMigrate();
    }

    private void initializeTablesAndMigrate() {
        try {
            new DatabaseMigrationManager(jdbcUrl).migrate();
            sqliteAvailable = true;
            migrateLegacyRecordsIfNeeded();
        } catch (RuntimeException ex) {
            sqliteAvailable = false;
        }
    }

    private void migrateLegacyRecordsIfNeeded() {
        if (!sqliteAvailable) return;
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             Statement stmt = conn.createStatement()) {

            int accountCount = 0;
            try (ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM user_accounts")) {
                if (rs.next()) accountCount = rs.getInt(1);
            }

            int recordCount = 0;
            try (ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM financial_records")) {
                if (rs.next()) recordCount = rs.getInt(1);
            } catch (SQLException ignored) {
            }

            if (accountCount == 0 && recordCount > 0) {
                String salt = AccountSecurityService.generateSalt();
                String generatedPwd = AccountSecurityService.generateCompliantPassword();
                String hash = AccountSecurityService.hashPassword(generatedPwd, salt);
                UserAccount legacyAccount = new UserAccount(
                        LEGACY_COMPANY_WORKSPACE_ID,
                        AccountType.COMPANY,
                        "Mevcut Kullanıcı",
                        "yonetici@subguard.local",
                        "Varsayılan Çalışma Alanı (Mevcut Veriler)",
                        hash,
                        salt,
                        Currency.TRY,
                        "Europe/Istanbul",
                        true,
                        LocalDateTime.now().toString()
                );

                List<AgreementAcceptance> migratedAcceptances = new ArrayList<>();
                for (ContractDocument doc : LegalContractService.getContractsForAccountType(AccountType.COMPANY)) {
                    if (doc.mandatory()) {
                        migratedAcceptances.add(new AgreementAcceptance(
                                LEGACY_COMPANY_WORKSPACE_ID, doc.code(), doc.title(), doc.version(), true, true
                        ));
                    }
                }
                registerAccountWithAgreements(legacyAccount, migratedAcceptances);

                try {
                    stmt.executeUpdate("UPDATE financial_records SET workspace_id = '" + LEGACY_COMPANY_WORKSPACE_ID
                            + "' WHERE workspace_id IS NULL OR workspace_id = '' OR workspace_id = 'default'");
                } catch (SQLException ignored) {
                }
            }
        } catch (SQLException ignored) {
        }
    }

    public UserAccount registerAccountWithAgreements(UserAccount account, List<AgreementAcceptance> acceptances) {
        Objects.requireNonNull(account, "Hesap bilgisi boş olamaz");
        if (account.getDisplayName() == null || account.getDisplayName().isBlank()) {
            throw new IllegalArgumentException("Ad veya görüntüleme adı zorunludur.");
        }
        if (account.getEmail() == null || !account.getEmail().contains("@")) {
            throw new IllegalArgumentException("Geçerli bir e-posta adresi girilmelidir.");
        }
        if (account.getAccountType() == AccountType.COMPANY
                && (account.getWorkspaceName() == null || account.getWorkspaceName().isBlank())) {
            throw new IllegalArgumentException("Şirket veya çalışma alanı adı zorunludur.");
        }

        List<ContractDocument> requiredDocs = LegalContractService.getContractsForAccountType(account.getAccountType());
        for (ContractDocument req : requiredDocs) {
            if (req.mandatory()) {
                boolean approved = acceptances != null && acceptances.stream()
                        .anyMatch(a -> req.code().equals(a.getContractCode())
                                && req.version().equals(a.getContractVersion())
                                && a.isAccepted());
                if (!approved) {
                    throw new IllegalArgumentException("Zorunlu sözleşme onaylanmadan hesap oluşturulamaz: " + req.title());
                }
            }
        }

        if (!sqliteAvailable) {
            fallbackAccounts.put(account.getId(), account);
            if (acceptances != null) {
                fallbackAcceptances.addAll(acceptances);
            }
            return account;
        }

        String insertAcc = """
                INSERT OR REPLACE INTO user_accounts
                (id, account_type, display_name, email, workspace_name, password_hash, password_salt,
                 default_currency, time_zone, tutorial_completed, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        String insertAgr = """
                INSERT OR REPLACE INTO agreement_acceptances
                (id, account_id, contract_code, contract_title, contract_version, accepted_at, mandatory, accepted)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl)) {
            conn.setAutoCommit(false);
            try (PreparedStatement psAcc = conn.prepareStatement(insertAcc);
                 PreparedStatement psAgr = conn.prepareStatement(insertAgr)) {

                psAcc.setString(1, account.getId());
                psAcc.setString(2, account.getAccountType().name());
                psAcc.setString(3, account.getDisplayName());
                psAcc.setString(4, account.getEmail());
                psAcc.setString(5, account.getWorkspaceName());
                psAcc.setString(6, account.getPasswordHash());
                psAcc.setString(7, account.getPasswordSalt());
                psAcc.setString(8, account.getDefaultCurrency().name());
                psAcc.setString(9, account.getTimeZone());
                psAcc.setInt(10, account.isTutorialCompleted() ? 1 : 0);
                psAcc.setString(11, account.getCreatedAt());
                psAcc.executeUpdate();

                if (acceptances != null) {
                    for (AgreementAcceptance a : acceptances) {
                        psAgr.setString(1, a.getId());
                        psAgr.setString(2, account.getId());
                        psAgr.setString(3, a.getContractCode());
                        psAgr.setString(4, a.getContractTitle());
                        psAgr.setString(5, a.getContractVersion());
                        psAgr.setString(6, a.getAcceptedAt());
                        psAgr.setInt(7, a.isMandatory() ? 1 : 0);
                        psAgr.setInt(8, a.isAccepted() ? 1 : 0);
                        psAgr.addBatch();
                    }
                    psAgr.executeBatch();
                }

                conn.commit();
                return account;
            } catch (SQLException ex) {
                conn.rollback();
                throw new DataPersistenceException("Hesap ve sözleşme kaydı oluşturulamadı: " + ex.getMessage(), ex);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new DataPersistenceException("Veritabanı bağlantı hatası: " + e.getMessage(), e);
        }
    }

    public void updateAccount(UserAccount account) {
        if (!sqliteAvailable) {
            fallbackAccounts.put(account.getId(), account);
            return;
        }
        String sql = """
                UPDATE user_accounts
                SET account_type = ?, display_name = ?, email = ?, workspace_name = ?,
                    default_currency = ?, time_zone = ?, tutorial_completed = ?
                WHERE id = ?
                """;
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, account.getAccountType().name());
            ps.setString(2, account.getDisplayName());
            ps.setString(3, account.getEmail());
            ps.setString(4, account.getWorkspaceName());
            ps.setString(5, account.getDefaultCurrency().name());
            ps.setString(6, account.getTimeZone());
            ps.setInt(7, account.isTutorialCompleted() ? 1 : 0);
            ps.setString(8, account.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataPersistenceException("Hesap güncellenemedi: " + e.getMessage(), e);
        }
    }

    public Optional<UserAccount> findById(String id) {
        if (id == null || id.isBlank()) return Optional.empty();
        if (!sqliteAvailable) {
            return Optional.ofNullable(fallbackAccounts.get(id));
        }
        String sql = "SELECT * FROM user_accounts WHERE id = ?";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapAccount(rs));
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            return Optional.empty();
        }
    }

    public List<UserAccount> findAll() {
        if (!sqliteAvailable) {
            return new ArrayList<>(fallbackAccounts.values());
        }
        List<UserAccount> list = new ArrayList<>();
        String sql = "SELECT * FROM user_accounts ORDER BY created_at ASC";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(mapAccount(rs));
            }
        } catch (SQLException ignored) {
        }
        return list;
    }

    public List<UserAccount> findAllAccounts() {
        return findAll();
    }

    public Optional<UserAccount> findByEmail(String email) {
        if (email == null || email.isBlank()) return Optional.empty();
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        return findAll().stream()
                .filter(a -> a.getEmail().equalsIgnoreCase(normalized))
                .findFirst();
    }

    public UserAccount registerAccount(AccountType accountType,
                                       String fullName,
                                       String email,
                                       String rawPassword,
                                       String workspaceName,
                                       String defaultCurrencyCode,
                                       String timeZone,
                                       List<AgreementAcceptance> rawAcceptances) {
        AccountSecurityService.validatePasswordStrength(rawPassword);
        String salt = AccountSecurityService.generateSalt();
        String hash = AccountSecurityService.hashPassword(rawPassword, salt);
        Currency currency = Currency.TRY;
        try {
            if (defaultCurrencyCode != null && !defaultCurrencyCode.isBlank()) {
                currency = Currency.valueOf(defaultCurrencyCode.trim().toUpperCase(Locale.ROOT));
            }
        } catch (IllegalArgumentException ignored) {
        }

        UserAccount account = new UserAccount(
                accountType, fullName, email, workspaceName, hash, salt, currency, timeZone
        );

        List<AgreementAcceptance> boundAcceptances = new ArrayList<>();
        if (rawAcceptances != null) {
            for (AgreementAcceptance a : rawAcceptances) {
                boundAcceptances.add(new AgreementAcceptance(
                        a.getId(),
                        account.getId(),
                        a.getContractCode(),
                        a.getContractTitle(),
                        a.getContractVersion(),
                        a.getAcceptedAt(),
                        a.isMandatory(),
                        a.isAccepted()
                ));
            }
        }
        return registerAccountWithAgreements(account, boundAcceptances);
    }

    public Optional<UserAccount> authenticate(String accountIdOrEmail, String rawPassword) {
        if (accountIdOrEmail == null || accountIdOrEmail.isBlank()) return Optional.empty();
        Optional<UserAccount> opt = findById(accountIdOrEmail);
        if (opt.isPresent()) {
            UserAccount acc = opt.get();
            if (AccountSecurityService.verifyPassword(rawPassword, acc.getPasswordHash(), acc.getPasswordSalt())) {
                return Optional.of(acc);
            }
            return Optional.empty();
        }

        String normalized = accountIdOrEmail.trim().toLowerCase(Locale.ROOT);
        List<UserAccount> matching = findAll().stream()
                .filter(a -> a.getEmail().equalsIgnoreCase(normalized))
                .toList();

        for (UserAccount acc : matching) {
            if (AccountSecurityService.verifyPassword(rawPassword, acc.getPasswordHash(), acc.getPasswordSalt())) {
                return Optional.of(acc);
            }
        }

        return Optional.empty();
    }

    public List<AgreementAcceptance> findAcceptancesByAccount(String accountId) {
        if (!sqliteAvailable) {
            List<AgreementAcceptance> res = new ArrayList<>();
            for (AgreementAcceptance a : fallbackAcceptances) {
                if (a.getAccountId().equals(accountId)) res.add(a);
            }
            return res;
        }
        List<AgreementAcceptance> list = new ArrayList<>();
        String sql = "SELECT * FROM agreement_acceptances WHERE account_id = ? ORDER BY accepted_at ASC";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, accountId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new AgreementAcceptance(
                            rs.getString("id"),
                            rs.getString("account_id"),
                            rs.getString("contract_code"),
                            rs.getString("contract_title"),
                            rs.getString("contract_version"),
                            rs.getString("accepted_at"),
                            rs.getInt("mandatory") == 1,
                            rs.getInt("accepted") == 1
                    ));
                }
            }
        } catch (SQLException ignored) {
        }
        return list;
    }

    public void deleteAccountAndData(String accountId) {
        try {
            WorkspaceCredentialStore.deleteGmailCredential(appDataDir, accountId);
            java.nio.file.Files.deleteIfExists(FileReminderDeliveryStore.fileFor(appDataDir, accountId));
        } catch (java.io.IOException ex) {
            throw new DataPersistenceException("Yerel oturum veya hatırlatıcı verileri silinemedi; hesap silme durduruldu.", ex);
        }
        if (!sqliteAvailable) {
            fallbackAccounts.remove(accountId);
            fallbackAcceptances.removeIf(a -> a.getAccountId().equals(accountId));
            return;
        }
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl)) {
            conn.setAutoCommit(false);
            try (PreparedStatement ps0 = conn.prepareStatement("DELETE FROM subscription_price_history WHERE workspace_id = ?");
                 PreparedStatement psDept = conn.prepareStatement("DELETE FROM department_budget WHERE workspace_id = ?");
                 PreparedStatement ps1 = conn.prepareStatement("DELETE FROM financial_records WHERE workspace_id = ?");
                 PreparedStatement ps2 = conn.prepareStatement("DELETE FROM agreement_acceptances WHERE account_id = ?");
                 PreparedStatement ps3 = conn.prepareStatement("DELETE FROM user_accounts WHERE id = ?")) {
                ps0.setString(1, accountId);
                ps0.executeUpdate();
                psDept.setString(1, accountId);
                psDept.executeUpdate();
                ps1.setString(1, accountId);
                ps1.executeUpdate();
                ps2.setString(1, accountId);
                ps2.executeUpdate();
                ps3.setString(1, accountId);
                ps3.executeUpdate();
                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
                throw new DataPersistenceException("Hesap silinemedi: " + ex.getMessage(), ex);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new DataPersistenceException("Hesap silme bağlantı hatası: " + e.getMessage(), e);
        }
    }

    private UserAccount mapAccount(ResultSet rs) throws SQLException {
        return new UserAccount(
                rs.getString("id"),
                AccountType.valueOf(rs.getString("account_type")),
                rs.getString("display_name"),
                rs.getString("email"),
                rs.getString("workspace_name"),
                rs.getString("password_hash"),
                rs.getString("password_salt"),
                Currency.valueOf(rs.getString("default_currency")),
                rs.getString("time_zone"),
                rs.getInt("tutorial_completed") == 1,
                rs.getString("created_at")
        );
    }

    /**
     * Bireysel kullanıcılar için parola girme sürtünmesi olmadan arka planda
     * standart politikaya uygun (büyük/küçük harf, rakam, özel karakter, 16 karakter)
     * kriptografik parolayla şifrelenmiş hızlı kişisel çalışma alanı oluşturur.
     */
    public UserAccount createOrGetQuickStartPersonalAccount() {
        Optional<UserAccount> existing = findAll().stream()
                .filter(UserAccount::isPersonalAccount)
                .findFirst();
        if (existing.isPresent()) {
            return existing.get();
        }
        String autoPassword = AccountSecurityService.generateCompliantPassword();
        List<AgreementAcceptance> acceptances = new ArrayList<>();
        for (ContractDocument doc : LegalContractService.getContractsForAccountType(AccountType.PERSONAL)) {
            acceptances.add(new AgreementAcceptance(null, doc.code(), doc.version(), doc.mandatory()));
        }
        return registerAccount(
                AccountType.PERSONAL,
                "Kişisel Kullanıcı",
                "kisisel@subloom.local",
                autoPassword,
                "Kişisel Çalışma Alanım",
                Currency.TRY.name(),
                "Europe/Istanbul",
                acceptances
        );
    }
}
