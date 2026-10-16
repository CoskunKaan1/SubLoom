package com.subguard.pattern.singleton;

import com.subguard.model.Currency;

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
 * kullanıcının aylık bütçe limitini, tema tercihini ve son çekilen TCMB döviz kurlarını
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
            properties.store(out, "SubGuard Kisisel Butce ve Abonelik Analizcisi Ayarlari");
        } catch (IOException ignored) {
        }
    }

    public Path getAppDataDir() {
        return appDataDir;
    }

    public Path getDatabaseFilePath() {
        return databaseFilePath;
    }

    public BigDecimal getSavedMonthlyBudgetLimit() {
        String val = properties.getProperty("monthly.budget.limit", "1500.00");
        try {
            return new BigDecimal(val);
        } catch (NumberFormatException e) {
            return new BigDecimal("1500.00");
        }
    }

    public void setSavedMonthlyBudgetLimit(BigDecimal limit) {
        properties.setProperty("monthly.budget.limit", limit.toPlainString());
        saveConfig();
    }

    public boolean isDarkThemePreferred() {
        return Boolean.parseBoolean(properties.getProperty("ui.theme.dark", "true"));
    }

    public void setDarkThemePreferred(boolean dark) {
        properties.setProperty("ui.theme.dark", String.valueOf(dark));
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
}
