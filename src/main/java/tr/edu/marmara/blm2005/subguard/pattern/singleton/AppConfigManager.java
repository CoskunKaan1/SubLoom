package tr.edu.marmara.blm2005.subguard.pattern.singleton;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Adım 4 Singleton Tasarım Deseni: Uygulama veri dizinini (AppData/Local/SubGuard),
 * kullanıcının aylık bütçe limitini ve tema tercihini tek bir örnek üzerinden yönetir.
 */
public final class AppConfigManager {

    private static AppConfigManager instance;
    private final Path appDataDir;
    private final Path configFilePath;
    private final Properties properties = new Properties();

    private AppConfigManager() {
        String userHome = System.getProperty("user.home", ".");
        this.appDataDir = Paths.get(userHome, "AppData", "Local", "SubGuard");
        try {
            Files.createDirectories(appDataDir);
        } catch (IOException ignored) {
        }
        this.configFilePath = appDataDir.resolve("subguard_config.properties");
        loadConfig();
    }

    public static synchronized AppConfigManager getInstance() {
        if (instance == null) {
            instance = new AppConfigManager();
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
            properties.store(out, "SubGuard Application Configuration");
        } catch (IOException ignored) {
        }
    }

    public Path getAppDataDir() {
        return appDataDir;
    }

    public Path getDatabaseFilePath() {
        return appDataDir.resolve("subguard.db");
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
        if (limit != null) {
            properties.setProperty("monthly.budget.limit", limit.toPlainString());
            saveConfig();
        }
    }

    public boolean isDarkThemePreferred() {
        return Boolean.parseBoolean(properties.getProperty("ui.theme.dark", "true"));
    }

    public void setDarkThemePreferred(boolean dark) {
        properties.setProperty("ui.theme.dark", Boolean.toString(dark));
        saveConfig();
    }
}
