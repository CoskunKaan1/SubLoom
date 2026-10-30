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
import java.util.ArrayList;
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
    private static final Map<String, Map<String, String>> DYNAMIC_FRAGMENTS = new HashMap<>();

    public static final List<LanguageOption> SUPPORTED_LANGUAGES;

    static {
        ResourceBundle trBundle = getBundleForLanguage("tr");
        ResourceBundle enBundle = getBundleForLanguage("en");
        List<String> orderedTokens = new ArrayList<>();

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
                    PHRASE_TEXT_TO_KEY.putIfAbsent(enVal.trim(), key);
                }
                if (trVal != null && !trVal.isEmpty()) {
                    PHRASE_TEXT_TO_KEY.putIfAbsent(trVal, key);
                    PHRASE_TEXT_TO_KEY.putIfAbsent(trVal.trim(), key);
                }
            }
        }
        Collections.sort(orderedTokens);
        TOKEN_KEYS = Collections.unmodifiableList(orderedTokens);
        initDynamicFragments();

        SUPPORTED_LANGUAGES = List.of(
                new LanguageOption("tr", "Türkçe (TR)", getFromBundle(trBundle, "lang.subtitle.tr")),
                new LanguageOption("en", "English (EN)", getFromBundle(enBundle, "lang.subtitle.en")),
                new LanguageOption("de", "Deutsch (DE)", getFromBundle(getBundleForLanguage("de"), "lang.subtitle.de")),
                new LanguageOption("fr", "Français (FR)", getFromBundle(getBundleForLanguage("fr"), "lang.subtitle.fr")),
                new LanguageOption("es", "Español (ES)", getFromBundle(getBundleForLanguage("es"), "lang.subtitle.es")),
                new LanguageOption("ru", "Русский (RU)", getFromBundle(getBundleForLanguage("ru"), "lang.subtitle.ru"))
        );
    }

    private static void initDynamicFragments() {
        Map<String, String> de = new LinkedHashMap<>();
        Map<String, String> fr = new LinkedHashMap<>();
        Map<String, String> es = new LinkedHashMap<>();
        Map<String, String> ru = new LinkedHashMap<>();

        Object[][] rows = {
                {"All active subscriptions are billed in your base currency (",
                        "Alle aktiven Abonnements werden in Ihrer Basiswährung abgerechnet (",
                        "Tous les abonnements actifs sont facturés dans votre devise de base (",
                        "Todas las suscripciones activas se facturan en su moneda base (",
                        "Все активные подписки оплачиваются в базовой валюте ("},
                {"of monthly subscription costs are ",
                        "der monatlichen Abokosten sind ",
                        "des coûts mensuels d'abonnement sont en ",
                        "de los costos mensuales de suscripción están en ",
                        "ежемесячных расходов на подписки в "},
                {"-based. Total foreign currency spend: ",
                        "-basiert. Fremdwährungsausgaben gesamt: ",
                        ". Dépenses totales en devises : ",
                        ". Gasto total en moneda extranjera: ",
                        ". Общий расход в иностранной валюте: "},
                {"changed by ", "änderte sich um ", "a varié de ", "cambió un ", "изменилась на "},
                {" over the last 12 months (", " in den letzten 12 Monaten (", " sur les 12 derniers mois (", " en los últimos 12 meses (", " за последние 12 месяцев ("},
                {" price changed by ", " Preis änderte sich um ", " prix modifié de ", " cambió de precio un ", " цена изменилась на "},
                {"Total Change: ", "Gesamtänderung: ", "Variation totale : ", "Cambio total: ", "Общее изменение: "},
                {"Bulk Edit Subscriptions (", "Abonnements massenweise bearbeiten (", "Modification groupée d'abonnements (", "Edición masiva de suscripciones (", "Массовое редактирование подписок ("},
                {"Bulk Edit for ", "Massenbearbeitung für ", "Modification groupée pour ", "Edición masiva para ", "Массовое редактирование для "},
                {"Apply Bulk Changes (", "Änderungen anwenden (", "Appliquer les modifications (", "Aplicar cambios (", "Применить изменения ("},
                {"Bulk Edit (", "Massenbearbeitung (", "Modification groupée (", "Edición masiva (", "Массовое изменение ("},
                {"Bulk Toggle Active (", "Aktivstatus umschalten (", "Basculer l'état actif (", "Alternar estado activo (", "Переключить статус ("},
                {"Delete Selected (", "Ausgewählte löschen (", "Supprimer la sélection (", "Eliminar seleccionados (", "Удалить выбранные ("},
                {"Delete (", "Löschen (", "Supprimer (", "Eliminar (", "Удалить ("},
                {"Switch to Annual (", "Auf Jahresabo wechseln (", "Passer à l'annuel (", "Cambiar a anual (", "Перейти на годовой ("},
                {"Monthly Cost (", "Monatliche Kosten (", "Coût mensuel (", "Costo mensual (", "Ежемесячная стоимость ("},
                {"Corporate Monthly Budget Limit (", "Monatliches Unternehmensbudget (", "Limite budgétaire mensuelle (", "Límite de presupuesto mensual (", "Корпоративный месячный лимит ("},
                {"Enter new corporate monthly budget limit (", "Neues monatliches Unternehmensbudget eingeben (", "Saisir la nouvelle limite budgétaire mensuelle (", "Ingrese el nuevo límite presupuestario mensual (", "Введите новый месячный лимит бюджета ("},
                {"PLANNED CANCELLATIONS & REMINDERS (", "GEPLANTE KÜNDIGUNGEN & ERINNERUNGEN (", "RÉSILIATIONS PLANIFIÉES & RAPPELS (", "CANCELACIONES PLANIFICADAS Y RECORDATORIOS (", "ЗАПЛАНИРОВАННЫЕ ОТМЕНЫ И НАПОМИНАНИЯ ("},
                {"Realized Payment Ledger: ", "Zahlungsbuch: ", "Journal des paiements : ", "Libro de pagos realizados: ", "Журнал выполненных платежей: "},
                {" Entries • Total Cash Outflow: ", " Einträge • Gesamter Mittelabfluss: ", " entrées • Sortie de trésorerie totale : ", " registros • Salida total de efectivo: ", " записей • Общий отток средств: "},
                {"Current Annual: ", "Aktuell jährlich: ", "Annuel actuel : ", "Anual actual: ", "Текущий годовой: "},
                {"Annual Plan: ", "Jahresplan: ", "Forfait annuel : ", "Plan anual: ", "Годовой план: "},
                {"Net Savings: ", "Nettoersparnis: ", "Économie nette : ", "Ahorro neto: ", "Чистая экономия: "},
                {"Total Seats: ", "Gesamtsitze: ", "Sièges totaux : ", "Asientos totales: ", "Всего мест: "},
                {"Used: ", "Genutzt: ", "Utilisés : ", "Usados: ", "Занято: "},
                {"Idle: ", "Frei: ", "Inactifs : ", "Inactivos: ", "Свободно: "},
                {"Est. Idle Cost: ", "Geschätzte Leerlaufkosten: ", "Coût inactif est. : ", "Costo inactivo est.: ", "Оценка простоя: "},
                {"Utilization: ", "Auslastung: ", "Utilisation : ", "Utilización: ", "Заполняемость: "},
                {"Cost/Seat: ", "Kosten/Sitz: ", "Coût/siège : ", "Costo/asiento: ", "Цена/место: "},
                {"Budget: ", "Budget: ", "Budget : ", "Presupuesto: ", "Бюджет: "},
                {"Usage: ", "Nutzung: ", "Utilisation : ", "Uso: ", "Использование: "},
                {"Exceeded: ", "Überschritten: ", "Dépassé : ", "Excedido: ", "Превышение: "},
                {"Remaining: ", "Verbleibend: ", "Restant : ", "Restante: ", "Остаток: "},
                {"Estimated Annual Spend: ", "Geschätzte Jahresausgaben: ", "Dépenses annuelles estimées : ", "Gasto anual estimado: ", "Ожидаемый годовой расход: "},
                {"FX Exposure: ", "Währungsrisiko: ", "Risque de change : ", "Riesgo cambiario: ", "Валютный риск: "},
                {"Foreign Currency", "Fremdwährung", "Devises étrangères", "Moneda extranjera", "Иностранная валюта"},
                {"Foreign (Top: ", "Fremdwährung (Max: ", "Devises (Max : ", "Divisas (Máx: ", "Валюта (Макс: "},
                {"⚡ Price Update: ", "⚡ Preisänderung: ", "⚡ Mise à jour du prix : ", "⚡ Cambio de precio: ", "⚡ Изменение цены: "},
                {" subscriptions updated in bulk.", " Abonnements massenweise aktualisiert.", " abonnements mis à jour en masse.", " suscripciones actualizadas en bloque.", " подписок обновлено массово."},
                {"Cancellation plan and reminder updated: ", "Kündigungsplan und Erinnerung aktualisiert: ", "Plan de résiliation et rappel mis à jour : ", "Plan de cancelación y recordatorio actualizados: ", "План отмены и напоминание обновлены: "},
                {"Toggled active status for ", "Aktivstatus umgeschaltet für ", "État actif basculé pour ", "Estado activo alternado para ", "Статус активности изменен для "},
                {"converted to annual plan with ", "auf Jahresplan umgestellt mit ", "converti au forfait annuel avec ", "convertido a plan anual con ", "переведена на годовой план со скидкой "},
                {"% catalog discount.", "% Katalograbatt.", "% de remise catalogue.", "% de descuento de catálogo.", "% по каталогу."},
                {" records deleted in bulk.", " Einträge massenweise gelöscht.", " enregistrements supprimés en masse.", " registros eliminados en bloque.", " записей удалено массово."},
                {"Scan Invoices & Statements: ", "Rechnungen & Auszüge scannen: ", "Scanner factures & relevés : ", "Escanear facturas y extractos: ", "Сканирование счетов и выписок: "},
                {" records processed.", " Einträge verarbeitet.", " enregistrements traités.", " registros procesados.", " записей обработано."},
                {"Remind ", "Erinnerung ", "Rappeler ", "Recordar ", "Напомнить за "},
                {" days before | Note: ", " Tage vorher | Notiz: ", " jours avant | Note : ", " días antes | Nota: ", " дн. до | Прим.: "},
                {"Are you sure you want to permanently delete '", "Möchten Sie '", "Voulez-vous vraiment supprimer définitivement '", "¿Está seguro de que desea eliminar permanentemente '", "Вы уверены, что хотите навсегда удалить '"},
                {"Are you sure you want to permanently remove '", "Möchten Sie '", "Voulez-vous vraiment supprimer définitivement '", "¿Está seguro de que desea eliminar permanentemente '", "Вы уверены, что хотите навсегда удалить '"},
                {"' and all its subscription data?", "' und alle zugehörigen Abodaten dauerhaft löschen?", "' et toutes ses données d'abonnement ?", "' y todos sus datos de suscripción?", "' и все данные о подписках?"},
                {"Generate a corporate Executive Summary PDF report in your base currency (",
                        "Erstellen Sie einen Executive-Summary-PDF-Bericht in Ihrer Basiswährung (",
                        "Générez un rapport PDF de synthèse exécutive dans votre devise de base (",
                        "Genere un informe PDF de resumen ejecutivo en su moneda base (",
                        "Создайте корпоративный PDF-отчет для руководства в базовой валюте ("},
                {") covering KPIs, department budgets, FX exposure, and idle seat costs.",
                        ") mit KPIs, Abteilungsbudgets, Währungsrisiko und Leerlaufkosten.",
                        ") couvrant les KPI, budgets par département, risque de change et sièges inactifs.",
                        ") con KPI, presupuestos por departamento, riesgo cambiario y asientos inactivos.",
                        ") с KPI, бюджетами отделов, валютным риском и стоимостью незанятых лицензий."},
                {"No licenses matching '", "Keine Lizenzen gefunden für '", "Aucune licence correspondant à '", "No hay licencias que coincidan con '", "Не найдено лицензий для '"},
                {"Removed '", "'", "Suppression de '", "Se eliminó a '", "Пользователь '"},
                {"' from ", "' wurde aus ", "' de ", "' de ", "' удален из "},
                {" subscriptions and updated seat counts.", " Abonnements entfernt und Sitzanzahl aktualisiert.", " abonnements et nombre de sièges mis à jour.", " suscripciones y se actualizaron los asientos.", " подписок, количество мест обновлено."},
                {" Subscriptions", " Abonnements", " Abonnements", " Suscripciones", " подписок"},
                {" subscriptions.", " Abonnements.", " abonnements.", " suscripciones.", " подписок."},
                {" Records)", " Einträge)", " Enregistrements)", " Registros)", " записей)"},
                {" Seats", " Sitze", " Sièges", " Asientos", " мест"},
                {"/mo", "/Monat", "/mois", "/mes", "/мес."},
                {"/yr", "/Jahr", "/an", "/año", "/год"}
        };

        for (Object[] r : rows) {
            String en = (String) r[0];
            de.put(en, (String) r[1]);
            fr.put(en, (String) r[2]);
            es.put(en, (String) r[3]);
            ru.put(en, (String) r[4]);
        }
        DYNAMIC_FRAGMENTS.put("de", de);
        DYNAMIC_FRAGMENTS.put("fr", fr);
        DYNAMIC_FRAGMENTS.put("es", es);
        DYNAMIC_FRAGMENTS.put("ru", ru);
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

    public static String getLocalizedSubtitle(LanguageOption opt) {
        if (opt == null) return "";
        String key = "lang.subtitle." + opt.code();
        String val = getFromBundle(getActiveBundle(), key);
        return val != null ? val : opt.subtitle();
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
        String refText = enText != null ? enText : trText;
        String leadingWs = extractLeadingWhitespace(refText);
        String trailingWs = extractTrailingWhitespace(refText);

        String key = enText != null ? PHRASE_TEXT_TO_KEY.get(enText) : null;
        if (key == null && enText != null) {
            key = PHRASE_TEXT_TO_KEY.get(enText.trim());
        }
        if (key == null && trText != null) {
            key = PHRASE_TEXT_TO_KEY.get(trText);
        }
        if (key == null && trText != null) {
            key = PHRASE_TEXT_TO_KEY.get(trText.trim());
        }
        if (key != null) {
            String exact = getFromBundle(active, key);
            if (exact != null) {
                return leadingWs + exact.trim() + trailingWs;
            }
        }
        if (enText == null) {
            return trText != null ? trText : "";
        }

        String translated = enText;
        Map<String, String> dynamicMap = DYNAMIC_FRAGMENTS.get(lang);
        if (dynamicMap != null) {
            for (Map.Entry<String, String> entry : dynamicMap.entrySet()) {
                if (translated.contains(entry.getKey())) {
                    translated = translated.replace(entry.getKey(), entry.getValue());
                }
            }
        }

        ResourceBundle enBundle = getBundleForLanguage("en");
        for (String tokenKey : TOKEN_KEYS) {
            String srcToken = getFromBundle(enBundle, tokenKey);
            String dstToken = getFromBundle(active, tokenKey);
            if (srcToken != null && dstToken != null && !srcToken.isEmpty() && translated.contains(srcToken)) {
                translated = translated.replace(srcToken, dstToken);
            }
        }
        return translated;
    }

    private static String extractLeadingWhitespace(String s) {
        if (s == null || s.isEmpty()) return "";
        int i = 0;
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
            i++;
        }
        return s.substring(0, i);
    }

    private static String extractTrailingWhitespace(String s) {
        if (s == null || s.isEmpty()) return "";
        int i = s.length();
        while (i > 0 && Character.isWhitespace(s.charAt(i - 1))) {
            i--;
        }
        if (i == 0) return "";
        return s.substring(i);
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

    /**
     * Veritabanında Türkçe veya başka bir dilde kayıtlı olan standart departman adlarını
     * aktif arayüz diline çevirir (alttaki iş mantığı değerini bozmadan görsel katmanda kullanılır).
     */
    public static String translateDepartment(String dept) {
        if (dept == null || dept.isBlank()) {
            return trEn("Genel", "General");
        }
        String trimmed = dept.trim();
        return switch (trimmed) {
            case "Genel", "General", "Allgemein", "Général", "Общий" -> trEn("Genel", "General");
            case "Kişisel", "Personal", "Privat", "Personnel", "Личный" -> trEn("Kişisel", "Personal");
            case "Mühendislik", "Engineering", "Ingenieurwesen", "Ingénierie", "Ingeniería", "Инженерия" -> trEn("Mühendislik", "Engineering");
            case "Ar-Ge & Yapay Zeka", "R&D & AI", "F&E & KI", "R&D & IA", "I+D e IA", "НИОКР и ИИ" -> trEn("Ar-Ge & Yapay Zeka", "R&D & AI");
            case "Tasarım & Ürün", "Design & Product", "Design & Produkt", "Design & Produit", "Diseño y Producto", "Дизайн и продукт" -> trEn("Tasarım & Ürün", "Design & Product");
            case "BT & Bulut Altyapı", "IT & Cloud Infrastructure", "IT & Cloud-Infrastruktur", "IT & Infrastructure Cloud", "TI e Infraestructura Cloud", "ИТ и облачная инфраструктура" -> trEn("BT & Bulut Altyapı", "IT & Cloud Infrastructure");
            case "Pazarlama & Satış", "Marketing & Sales", "Marketing & Vertrieb", "Marketing & Ventes", "Marketing y Ventas", "Маркетинг и продажи" -> trEn("Pazarlama & Satış", "Marketing & Sales");
            case "Finans & Muhasebe", "Finance & Accounting", "Finanzen & Buchhaltung", "Finance & Comptabilité", "Finanzas y Contabilidad", "Финансы и бухгалтерия" -> trEn("Finans & Muhasebe", "Finance & Accounting");
            case "Operasyon & İdari", "Operations & Admin", "Betrieb & Verwaltung", "Opérations & Admin", "Operaciones y Admin", "Операции и администрирование" -> trEn("Operasyon & İdari", "Operations & Admin");
            case "İK & Eğitim", "HR & Training", "HR & Schulung", "RH & Formation", "RR. HH. y Formación", "HR и обучение" -> trEn("İK & Eğitim", "HR & Training");
            case "Genel Yönetim", "Executive Management", "Geschäftsführung", "Direction Générale", "Dirección General", "Руководство" -> trEn("Genel Yönetim", "Executive Management");
            default -> trimmed;
        };
    }

    /**
     * Veritabanında Türkçe veya başka bir dilde kayıtlı olan standart ödeme yöntemlerini
     * aktif arayüz diline çevirir.
     */
    public static String translatePaymentMethod(String method) {
        if (method == null || method.isBlank()) {
            return trEn("Kredi Kartı", "Credit Card");
        }
        String trimmed = method.trim();
        return switch (trimmed) {
            case "Kredi Kartı", "Credit Card", "Kreditkarte", "Carte de crédit", "Tarjeta de crédito", "Кредитная карта" -> trEn("Kredi Kartı", "Credit Card");
            case "Sanal Kart", "Virtual Card", "Virtuelle Karte", "Carte virtuelle", "Tarjeta virtual", "Виртуальная карта" -> trEn("Sanal Kart", "Virtual Card");
            case "Kurumsal Ticari Kart", "Corporate Commercial Card", "Firmenkreditkarte", "Carte d'entreprise", "Tarjeta corporativa", "Корпоративная карта" -> trEn("Kurumsal Ticari Kart", "Corporate Commercial Card");
            case "Banka / Otomatik Ödeme", "Bank / Direct Debit", "Bank / Lastschrift", "Banque / Prélèvement", "Banco / Domiciliación", "Банк / Автоплатеж" -> trEn("Banka / Otomatik Ödeme", "Bank / Direct Debit");
            case "App Store / Google Play" -> "App Store / Google Play";
            default -> trimmed;
        };
    }

    /**
     * Çalışma alanı adında varsayılan Türkçe/İngilizce sonek varsa aktif dile çevirir.
     */
    public static String translateWorkspaceName(String workspaceName) {
        if (workspaceName == null || workspaceName.isBlank()) {
            return "";
        }
        String[] personalSuffixes = {" — Bireysel", " — Personal", " — Privat", " — Personnel", " — Личный"};
        for (String suffix : personalSuffixes) {
            if (workspaceName.endsWith(suffix)) {
                return workspaceName.substring(0, workspaceName.length() - suffix.length())
                        + " — " + trEn("Bireysel", "Personal");
            }
        }
        if ("Kişisel Çalışma Alanım".equals(workspaceName) || "My Personal Workspace".equals(workspaceName)) {
            return trEn("Kişisel Çalışma Alanım", "My Personal Workspace");
        }
        if ("Varsayılan Çalışma Alanı".equals(workspaceName) || "Default Workspace".equals(workspaceName)) {
            return trEn("Varsayılan Çalışma Alanı", "Default Workspace");
        }
        if ("Varsayılan Çalışma Alanı (Mevcut Veriler)".equals(workspaceName)
                || "Default Workspace (Migrated Data)".equals(workspaceName)) {
            return trEn("Varsayılan Çalışma Alanı (Mevcut Veriler)", "Default Workspace (Migrated Data)");
        }
        return workspaceName;
    }
}
