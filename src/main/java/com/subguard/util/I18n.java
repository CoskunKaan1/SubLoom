package com.subguard.util;

import com.subguard.pattern.singleton.AppConfigManager;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.MessageFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.MissingResourceException;
import java.util.PropertyResourceBundle;
import java.util.ResourceBundle;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Standart Java {@link ResourceBundle} tabanlı çok dilli (Türkçe, English, Deutsch, Français, Español, Русский)
 * yerelleştirme, parametrik mesaj biçimlendirme, tarih ve parasal değer formatlama cephesi (Facade).
 * Çeviri metinleri {@code src/main/resources/i18n/messages_*.properties} dosyalarından UTF-8 olarak yüklenir.
 */
public final class I18n {

    public static final String BUNDLE_BASE_NAME = "i18n.messages";

    public record LanguageOption(String code, String nativeName, String subtitle) {}

    private static final ResourceBundle.Control UTF8_CONTROL = new ResourceBundle.Control() {
        @Override
        public List<String> getFormats(String baseName) {
            return ResourceBundle.Control.FORMAT_PROPERTIES;
        }

        @Override
        public Locale getFallbackLocale(String baseName, Locale locale) {
            return null;
        }

        @Override
        public ResourceBundle newBundle(String baseName,
                                        Locale locale,
                                        String format,
                                        ClassLoader loader,
                                        boolean reload) throws IOException {
            String bundleName = toBundleName(baseName, locale);
            String resourceName = toResourceName(bundleName, "properties");
            try (InputStream stream = loader.getResourceAsStream(resourceName)) {
                if (stream == null) {
                    return null;
                }
                return new PropertyResourceBundle(new InputStreamReader(stream, StandardCharsets.UTF_8));
            }
        }
    };

    private static final Map<String, ResourceBundle> BUNDLE_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, String> PHRASE_TEXT_TO_KEY = new HashMap<>();
    private static final List<String> TOKEN_KEYS;

    public static final List<LanguageOption> SUPPORTED_LANGUAGES;

    static {
        ResourceBundle trBundle = getBundleForLanguage("tr");
        ResourceBundle enBundle = getBundleForLanguage("en");
        List<String> orderedTokens = new java.util.ArrayList<>();

        Enumeration<String> keys = enBundle.getKeys();
        while (keys.hasMoreElements()) {
            String key = keys.nextElement();
            if (key.startsWith("token.")) {
                orderedTokens.add(key);
            } else {
                String enVal = getFromBundle(enBundle, key);
                String trVal = getFromBundle(trBundle, key);
                if (enVal != null && !enVal.isEmpty()) {
                    PHRASE_TEXT_TO_KEY.putIfAbsent(enVal, key);
                }
                if (trVal != null && !trVal.isEmpty()) {
                    PHRASE_TEXT_TO_KEY.putIfAbsent(trVal, key);
                }
            }
        }
        Collections.sort(orderedTokens);
        TOKEN_KEYS = Collections.unmodifiableList(orderedTokens);

        SUPPORTED_LANGUAGES = List.of(
                new LanguageOption("tr", "Türkçe (TR)", getFromBundle(trBundle, "lang.subtitle.tr")),
                new LanguageOption("en", "English (EN)", getFromBundle(enBundle, "lang.subtitle.en")),
                new LanguageOption("de", "Deutsch (DE)", getFromBundle(getBundleForLanguage("de"), "lang.subtitle.de")),
                new LanguageOption("fr", "Français (FR)", getFromBundle(getBundleForLanguage("fr"), "lang.subtitle.fr")),
                new LanguageOption("es", "Español (ES)", getFromBundle(getBundleForLanguage("es"), "lang.subtitle.es")),
                new LanguageOption("ru", "Русский (RU)", getFromBundle(getBundleForLanguage("ru"), "lang.subtitle.ru"))
        );
    }

    private I18n() {
    }

    public static ResourceBundle getBundleForLanguage(String langCode) {
        String normalized = normalizeLanguageCode(langCode);
        return BUNDLE_CACHE.computeIfAbsent(normalized, code -> {
            Locale locale = localeForCode(code);
            return ResourceBundle.getBundle(BUNDLE_BASE_NAME, locale, I18n.class.getClassLoader(), UTF8_CONTROL);
        });
    }

    public static ResourceBundle getActiveBundle() {
        return getBundleForLanguage(getLanguageCode());
    }

    private static String getFromBundle(ResourceBundle bundle, String key) {
        if (bundle == null || key == null) {
            return null;
        }
        try {
            if (bundle.containsKey(key)) {
                return bundle.getString(key);
            }
        } catch (MissingResourceException ignored) {
        }
        return null;
    }

    private static String normalizeLanguageCode(String code) {
        if (code == null || code.isBlank()) {
            return "tr";
        }
        String lc = code.trim().toLowerCase(Locale.ROOT);
        return switch (lc) {
            case "en", "de", "fr", "es", "ru" -> lc;
            default -> "tr";
        };
    }

    private static Locale localeForCode(String code) {
        return switch (normalizeLanguageCode(code)) {
            case "en" -> Locale.US;
            case "de" -> Locale.GERMANY;
            case "fr" -> Locale.FRANCE;
            case "es" -> new Locale("es", "ES");
            case "ru" -> new Locale("ru", "RU");
            default -> new Locale("tr", "TR");
        };
    }

    public static String getLanguageCode() {
        String code = AppConfigManager.getInstance().getLanguageCode();
        return normalizeLanguageCode(code);
    }

    public static boolean isTurkish() {
        return "tr".equalsIgnoreCase(getLanguageCode());
    }

    public static boolean isEnglish() {
        return !isTurkish();
    }

    public static Locale getLocale() {
        return localeForCode(getLanguageCode());
    }

    public static String getLanguageBadgeLabel() {
        return switch (getLanguageCode()) {
            case "en" -> "EN • English";
            case "de" -> "DE • Deutsch";
            case "fr" -> "FR • Français";
            case "es" -> "ES • Español";
            case "ru" -> "RU • Русский";
            default -> "TR • Türkçe";
        };
    }

    /**
     * Anahtar tabanlı ResourceBundle çevirisi döner. Anahtar bulunamazsa eksik anahtar fallback'i olarak
     * önce İngilizce bundle'a bakar, orada da yoksa {@code key} değerini güvenli biçimde döner.
     */
    public static String get(String key) {
        if (key == null || key.isBlank()) {
            return "";
        }
        ResourceBundle active = getActiveBundle();
        String value = getFromBundle(active, key);
        if (value != null) {
            return value;
        }
        String enFallback = getFromBundle(getBundleForLanguage("en"), key);
        return enFallback != null ? enFallback : key;
    }

    /**
     * Parametrik mesaj formatlama desteği ({@link MessageFormat} veya {@code String.format}).
     */
    public static String get(String key, Object... args) {
        String pattern = get(key);
        if (args == null || args.length == 0) {
            return pattern;
        }
        try {
            if (pattern.contains("{0}")) {
                MessageFormat mf = new MessageFormat(pattern, getLocale());
                return mf.format(args);
            }
            return String.format(getLocale(), pattern, args);
        } catch (Exception e) {
            return pattern;
        }
    }

    public static boolean hasKey(String key) {
        return key != null && getActiveBundle().containsKey(key);
    }

    public static String t(String keyOrTr, String fallbackOrEn) {
        if (keyOrTr == null) {
            return fallbackOrEn != null ? fallbackOrEn : "";
        }
        ResourceBundle active = getActiveBundle();
        if (active.containsKey(keyOrTr)) {
            String val = getFromBundle(active, keyOrTr);
            if (val != null) {
                return val;
            }
        }
        return trEn(keyOrTr, fallbackOrEn);
    }

    public static String trEn(String trText, String enText) {
        String lang = getLanguageCode();
        if ("tr".equals(lang)) {
            return trText;
        }
        if ("en".equals(lang)) {
            return enText;
        }
        ResourceBundle active = getBundleForLanguage(lang);
        String key = enText != null ? PHRASE_TEXT_TO_KEY.get(enText) : null;
        if (key == null && trText != null) {
            key = PHRASE_TEXT_TO_KEY.get(trText);
        }
        if (key != null) {
            String exact = getFromBundle(active, key);
            if (exact != null) {
                return exact;
            }
        }
        if (enText == null) {
            return trText != null ? trText : "";
        }
        ResourceBundle enBundle = getBundleForLanguage("en");
        String translated = enText;
        for (String tokenKey : TOKEN_KEYS) {
            String srcToken = getFromBundle(enBundle, tokenKey);
            String dstToken = getFromBundle(active, tokenKey);
            if (srcToken != null && dstToken != null && !srcToken.isEmpty() && translated.contains(srcToken)) {
                translated = translated.replace(srcToken, dstToken);
            }
        }
        return translated;
    }

    public static String formatDate(LocalDate date) {
        if (date == null) {
            return "-";
        }
        DateTimeFormatter fmt = "en".equals(getLanguageCode())
                ? DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.US)
                : DateTimeFormatter.ofPattern("dd.MM.yyyy", getLocale());
        return date.format(fmt);
    }

    public static String formatAmount(BigDecimal amount, String symbol) {
        if (amount == null) {
            return "0.00 " + (symbol != null ? symbol : "");
        }
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(getLocale());
        DecimalFormat df = new DecimalFormat("#,##0.00", symbols);
        return symbol == null || symbol.isBlank()
                ? df.format(amount)
                : df.format(amount) + " " + symbol;
    }

    public static String formatCurrency(double amount, String symbol) {
        return formatAmount(BigDecimal.valueOf(amount), symbol);
    }
}
