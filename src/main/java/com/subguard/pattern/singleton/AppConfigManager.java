package com.subguard.pattern.singleton;

import com.subguard.model.Currency;

import java.awt.*;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;
import java.util.Properties;

/**
 * Singleton Tasarım Deseni: Uygulama veri dizinini (AppData/Local/SubGuard),
 * kullanıcının aylık bütçe limitini, tema tercihini
 * (DARK / DARK_OBSIDIAN / DARK_EMERALD / LIGHT / LIGHT_WARM / LIGHT_NORDIC / SYSTEM),
 * dil tercihini (TR / EN / DE / FR / ES / RU), aktif çalışma alanı oturumunu ve TCMB döviz kurlarını
 * tek bir örnek üzerinden yerel diskte yönetir.
 */
public final class AppConfigManager {

    private static volatile AppConfigManager instance;

    private final Path appDataDir;
    private final Path configFilePath;
    private final Path databaseFilePath;
    private final Properties properties;

    private AppConfigManager() {
        String localAppData = System.getenv("LOCALAPPDATA");
        if (localAppData != null && !localAppData.isBlank()) {
            this.appDataDir = Paths.get(localAppData, "SubGuard");
        } else {
            this.appDataDir = Paths.get(System.getProperty("user.home"), ".subguard");
        }

        try {
            Files.createDirectories(this.appDataDir);
        } catch (IOException ignored) {
        }

        this.configFilePath = this.appDataDir.resolve("subguard_config.properties");
        this.databaseFilePath = this.appDataDir.resolve("subguard.db");
        this.properties = new Properties();
        loadConfig();
    }

    public static AppConfigManager getInstance() {
        if (instance == null) {
            synchronized (AppConfigManager.class) {
                if (instance == null) {
                    instance = new AppConfigManager();
                }
            }
        }
        return instance;
    }

    private void loadConfig() {
        if (Files.exists(configFilePath)) {
            try (InputStream in = Files.newInputStream(configFilePath)) {
                properties.load(in);
            } catch (IOException ignored) {
            }
        }
    }

    public void saveConfig() {
        try (OutputStream out = Files.newOutputStream(configFilePath)) {
            properties.store(out, "SubGuard Abonelik Yonetim Platformu Ayarlari");
        } catch (IOException ignored) {
        }
    }

    public Path getAppDataDir() {
        return appDataDir;
    }

    public Path getDatabaseFilePath() {
        return databaseFilePath;
    }

    private static String normalizeWorkspaceKey(String workspaceId) {
        return (workspaceId == null || workspaceId.isBlank()) ? "default" : workspaceId.trim();
    }

    public boolean hasSavedMonthlyBudgetLimitForWorkspace(String workspaceId) {
        String key = "monthly.budget.limit." + normalizeWorkspaceKey(workspaceId);
        String raw = properties.getProperty(key);
        if (raw == null || raw.isBlank()) {
            return false;
        }
        try {
            return new BigDecimal(raw.trim()).compareTo(BigDecimal.ZERO) > 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public BigDecimal getSavedMonthlyBudgetLimit() {
        String activeId = getActiveAccountId().orElse("default");
        return getSavedMonthlyBudgetLimitForWorkspace(activeId);
    }

    public BigDecimal getSavedMonthlyBudgetLimitForWorkspace(String workspaceId) {
        return getSavedMonthlyBudgetLimitForWorkspace(workspaceId, new BigDecimal("2500.00"));
    }

    public BigDecimal getSavedMonthlyBudgetLimitForWorkspace(String workspaceId, BigDecimal defaultLimit) {
        BigDecimal fallback = (defaultLimit != null && defaultLimit.compareTo(BigDecimal.ZERO) > 0)
                ? defaultLimit
                : new BigDecimal("2500.00");
        String normalizedId = normalizeWorkspaceKey(workspaceId);
        String key = "monthly.budget.limit." + normalizedId;
        String val = properties.getProperty(key);
        if ((val == null || val.isBlank()) && "default".equals(normalizedId)) {
            val = properties.getProperty("monthly.budget.limit");
        }
        if (val == null || val.isBlank()) {
            return fallback;
        }
        try {
            BigDecimal parsed = new BigDecimal(val.trim());
            return parsed.compareTo(BigDecimal.ZERO) > 0 ? parsed : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public void setSavedMonthlyBudgetLimit(BigDecimal limit) {
        String activeId = getActiveAccountId().orElse("default");
        setSavedMonthlyBudgetLimitForWorkspace(activeId, limit);
    }

    public void setSavedMonthlyBudgetLimitForWorkspace(String workspaceId, BigDecimal limit) {
        if (limit != null && limit.compareTo(BigDecimal.ZERO) > 0) {
            String normalizedId = normalizeWorkspaceKey(workspaceId);
            String key = "monthly.budget.limit." + normalizedId;
            properties.setProperty(key, limit.toPlainString());
            if ("default".equals(normalizedId)) {
                properties.setProperty("monthly.budget.limit", limit.toPlainString());
            }
            saveConfig();
        }
    }

    public String getThemeMode() {
        return properties.getProperty("ui.theme.mode",
                Boolean.parseBoolean(properties.getProperty("ui.theme.dark", "true")) ? "DARK" : "LIGHT");
    }

    public void setThemeMode(String mode) {
        if (mode == null || mode.isBlank()) mode = "DARK";
        String normalized = mode.trim().toUpperCase(java.util.Locale.ROOT);
        properties.setProperty("ui.theme.mode", normalized);
        boolean resolvedDark = resolveDarkFromMode(normalized);
        properties.setProperty("ui.theme.dark", String.valueOf(resolvedDark));
        saveConfig();
    }

    private boolean resolveDarkFromMode(String mode) {
        if (mode == null || mode.isBlank()) {
            return true;
        }
        String normalized = mode.trim().toUpperCase(java.util.Locale.ROOT);
        if (normalized.startsWith("LIGHT")) {
            return false;
        }
        if (normalized.startsWith("DARK")) {
            return true;
        }
        if ("SYSTEM".equalsIgnoreCase(normalized)) {
            return detectSystemDarkMode();
        }
        return true;
    }

    private boolean detectSystemDarkMode() {
        try {
            String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
            if (os.contains("win")) {
                Process process = new ProcessBuilder(
                        "reg", "query",
                        "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
                        "/v", "AppsUseLightTheme"
                ).redirectErrorStream(true).start();
                String output = new String(process.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                process.waitFor(2, java.util.concurrent.TimeUnit.SECONDS);
                if (output.contains("0x0")) {
                    return true;
                }
                if (output.contains("0x1")) {
                    return false;
                }
            }
            Object winDark = Toolkit.getDefaultToolkit().getDesktopProperty("win.darkMode");
            if (winDark instanceof Boolean b) {
                return b;
            }
        } catch (Exception ignored) {
        }
        return true;
    }

    public boolean isDarkThemePreferred() {
        String mode = properties.getProperty("ui.theme.mode");
        if (mode != null && !mode.isBlank()) {
            return resolveDarkFromMode(mode);
        }
        return Boolean.parseBoolean(properties.getProperty("ui.theme.dark", "true"));
    }

    public void setDarkThemePreferred(boolean dark) {
        properties.setProperty("ui.theme.mode", dark ? "DARK" : "LIGHT");
        properties.setProperty("ui.theme.dark", String.valueOf(dark));
        saveConfig();
    }

    public String getLanguageCode() {
        return properties.getProperty("ui.language", "tr");
    }

    public void setLanguageCode(String langCode) {
        if (langCode == null || langCode.isBlank()) {
            langCode = "tr";
        }
        String lc = langCode.trim().toLowerCase(java.util.Locale.ROOT);
        String normalized = switch (lc) {
            case "en", "de", "fr", "es", "ru" -> lc;
            default -> "tr";
        };
        properties.setProperty("ui.language", normalized);
        saveConfig();
    }

    public Optional<String> getActiveAccountId() {
        String id = properties.getProperty("session.active_account_id");
        return (id == null || id.isBlank()) ? Optional.empty() : Optional.of(id.trim());
    }

    public void setActiveAccountId(String accountId) {
        if (accountId == null || accountId.isBlank()) {
            properties.remove("session.active_account_id");
        } else {
            properties.setProperty("session.active_account_id", accountId.trim());
        }
        saveConfig();
    }

    public boolean isRememberSession() {
        return Boolean.parseBoolean(properties.getProperty("session.remember", "true"));
    }

    public void setRememberSession(boolean remember) {
        properties.setProperty("session.remember", String.valueOf(remember));
        saveConfig();
    }

    public void clearActiveSession() {
        properties.remove("session.active_account_id");
        saveConfig();
    }

    public void saveCachedExchangeRate(Currency currency, BigDecimal rate) {
        if (currency != null && rate != null && rate.compareTo(BigDecimal.ZERO) > 0) {
            properties.setProperty("exchange.rate." + currency.name(), rate.toPlainString());
            saveConfig();
        }
    }

    public Optional<BigDecimal> getCachedExchangeRate(Currency currency) {
        if (currency == null) {
            return Optional.empty();
        }
        String raw = properties.getProperty("exchange.rate." + currency.name());
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        try {
            BigDecimal val = new BigDecimal(raw.trim());
            return val.compareTo(BigDecimal.ZERO) > 0 ? Optional.of(val) : Optional.empty();
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    public BigDecimal getSavedExchangeRate(String currencyCode, BigDecimal defaultRate) {
        String val = properties.getProperty("exchange.rate." + currencyCode);
        if (val == null || val.isBlank()) {
            return defaultRate;
        }
        try {
            return new BigDecimal(val);
        } catch (NumberFormatException e) {
            return defaultRate;
        }
    }

    public void setSavedExchangeRate(String currencyCode, BigDecimal rate) {
        if (rate != null && rate.compareTo(BigDecimal.ZERO) > 0) {
            properties.setProperty("exchange.rate." + currencyCode, rate.toPlainString());
            saveConfig();
        }
    }

    public void saveLastRateUpdateTimestamp(String timestamp) {
        if (timestamp != null && !timestamp.isBlank()) {
            properties.setProperty("exchange.rate.updated_at", timestamp);
            saveConfig();
        }
    }

    public Optional<String> getLastRateUpdateTimestamp() {
        String ts = properties.getProperty("exchange.rate.updated_at");
        if (ts == null || ts.isBlank()) {
            ts = properties.getProperty("exchange.rate.last_updated");
        }
        return (ts == null || ts.isBlank()) ? Optional.empty() : Optional.of(ts);
    }

    public java.time.LocalDate getReferenceDate() {
        return java.time.LocalDate.now();
    }

    public double getMonthlyBudgetLimitInTRY() {
        return getSavedMonthlyBudgetLimit().doubleValue();
    }

    public void setLanguagePreference(String langCode) {
        setLanguageCode(langCode);
    }

    public String getLanguagePreference() {
        return getLanguageCode();
    }

    public void setThemePreference(String mode) {
        setThemeMode(mode);
    }

    public String getThemePreference() {
        return getThemeMode();
    }
}
