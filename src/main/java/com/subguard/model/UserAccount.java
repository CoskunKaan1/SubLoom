package com.subguard.model;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Kullanıcı hesabı ve çalışma alanı (Workspace) modeli.
 * Hem Kişisel Kullanım hem de Şirket Yönetimi hesaplarını güvenli kimlik doğrulama
 * ve tutorial durumu ile birlikte temsil eder.
 */
public class UserAccount {
    private final String id;
    private AccountType accountType;
    private String displayName;
    private String email;
    private String workspaceName;
    private String passwordHash;
    private String passwordSalt;
    private Currency defaultCurrency;
    private String timeZone;
    private boolean tutorialCompleted;
    private final String createdAt;

    public UserAccount(AccountType accountType, String displayName, String email,
                       String workspaceName, String passwordHash, String passwordSalt,
                       Currency defaultCurrency, String timeZone) {
        this(UUID.randomUUID().toString().substring(0, 12),
                accountType, displayName, email, workspaceName,
                passwordHash, passwordSalt, defaultCurrency, timeZone,
                false, LocalDateTime.now().toString());
    }

    public UserAccount(String id, AccountType accountType, String displayName, String email,
                       String workspaceName, String passwordHash, String passwordSalt,
                       Currency defaultCurrency, String timeZone,
                       boolean tutorialCompleted, String createdAt) {
        this.id = Objects.requireNonNull(id, "Hesap ID boş olamaz");
        this.accountType = Objects.requireNonNull(accountType, "Hesap türü boş olamaz");
        this.displayName = Objects.requireNonNull(displayName, "Ad boş olamaz").trim();
        this.email = Objects.requireNonNull(email, "E-posta boş olamaz").trim().toLowerCase();
        this.workspaceName = (workspaceName == null || workspaceName.isBlank())
                ? this.displayName
                : workspaceName.trim();
        this.passwordHash = Objects.requireNonNull(passwordHash, "Parola özeti boş olamaz");
        this.passwordSalt = Objects.requireNonNull(passwordSalt, "Parola tuzu boş olamaz");
        this.defaultCurrency = defaultCurrency == null ? Currency.TRY : defaultCurrency;
        this.timeZone = (timeZone == null || timeZone.isBlank()) ? "Europe/Istanbul" : timeZone.trim();
        this.tutorialCompleted = tutorialCompleted;
        this.createdAt = (createdAt == null || createdAt.isBlank()) ? LocalDateTime.now().toString() : createdAt;
    }

    public String getId() {
        return id;
    }

    public AccountType getAccountType() {
        return accountType;
    }

    public void setAccountType(AccountType accountType) {
        this.accountType = Objects.requireNonNull(accountType);
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        if (displayName == null || displayName.isBlank()) {
            throw new IllegalArgumentException("Ad boş bırakılamaz.");
        }
        this.displayName = displayName.trim();
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        if (email == null || email.isBlank() || !email.contains("@")) {
            throw new IllegalArgumentException("Geçerli bir e-posta adresi girilmelidir.");
        }
        this.email = email.trim().toLowerCase();
    }

    public String getWorkspaceName() {
        return workspaceName;
    }

    public void setWorkspaceName(String workspaceName) {
        this.workspaceName = (workspaceName == null || workspaceName.isBlank())
                ? this.displayName
                : workspaceName.trim();
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = Objects.requireNonNull(passwordHash);
    }

    public String getPasswordSalt() {
        return passwordSalt;
    }

    public void setPasswordSalt(String passwordSalt) {
        this.passwordSalt = Objects.requireNonNull(passwordSalt);
    }

    public Currency getDefaultCurrency() {
        return defaultCurrency;
    }

    public void setDefaultCurrency(Currency defaultCurrency) {
        this.defaultCurrency = Objects.requireNonNull(defaultCurrency);
    }

    public String getTimeZone() {
        return timeZone;
    }

    public void setTimeZone(String timeZone) {
        this.timeZone = (timeZone == null || timeZone.isBlank()) ? "Europe/Istanbul" : timeZone.trim();
    }

    public boolean isTutorialCompleted() {
        return tutorialCompleted;
    }

    public void setTutorialCompleted(boolean tutorialCompleted) {
        this.tutorialCompleted = tutorialCompleted;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public boolean isCompanyAccount() {
        return accountType == AccountType.COMPANY;
    }

    public boolean isCompanyMode() {
        return isCompanyAccount();
    }

    public boolean isPersonalAccount() {
        return accountType == AccountType.PERSONAL;
    }

    @Override
    public String toString() {
        return workspaceName + " (" + accountType.getDisplayName() + " • " + email + ")";
    }
}
