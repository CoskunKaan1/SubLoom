package com.subguard.scanner;

import com.subguard.model.BillingCycle;
import com.subguard.model.Category;
import com.subguard.model.Currency;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * E-posta konu/gövde metinlerinden ve banka ekstresi satırlarından Regex ile servis adı,
 * tutar, para birimi ve ödeme periyodunu çıkaran ortak ayrıştırıcı.
 */
public final class InvoiceTextParser {

    private static final Locale TR_LOCALE = Locale.forLanguageTag("tr-TR");

    /** Fatura/sipariş/üyelik makbuzu olduğunu gösteren anahtar kelimeler (normalize edilmiş metin üzerinde). */
    private static final Pattern INVOICE_KEYWORDS = Pattern.compile(
            "(fatura|makbuz|odeme|oden|abonelik|uyelik|uyeliginiz|yenilen|siparis|satin alma|tahsilat|planiniz|toplam|tutar"
                    + "|receipt|invoice|payment|subscription|membership|renew|ekstre|order|purchase|billing|charged)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** Sembol/kod tutardan önce: "$20.00", "USD 20,00", "₺719,99", "TL 59.99", "CHF 15.00", "$9.9" */
    private static final Pattern AMOUNT_PREFIX = Pattern.compile(
            "(₺|TL|TRY|\\$|USD|€|EUR|£|GBP|CHF|C\\$|CAD|A\\$|AUD|¥|JPY|CNY|SAR|SEK|₽|RUB)\\s*(\\d{1,3}(?:[.,]\\d{3})*(?:[.,]\\d{1,2})|\\d+(?:[.,]\\d{1,2})?)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** Sembol/kod tutardan sonra: "719,99 TL", "1.649,00 ₺", "120.00 EUR", "19.5 TL", "719,99/ay" */
    private static final Pattern AMOUNT_SUFFIX = Pattern.compile(
            "(\\d{1,3}(?:[.,]\\d{3})*(?:[.,]\\d{1,2})|\\d+(?:[.,]\\d{1,2})?)\\s*(₺|TL|TRY|\\$|USD|€|EUR|£|GBP|CHF|CAD|AUD|JPY|CNY|SAR|SEK|RUB)(?![a-zA-Z])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** Toplam / ücret satırına öncelik vermek için kullanılan anahtar kelimeler */
    private static final Pattern TOTAL_LINE_HINT = Pattern.compile(
            "(toplam|total|tutar|ödeme|odeme|ücret|ucret|fiyat|price|amount|charged|/ay|/yıl|/yil|/mo|/month|/year|aylık|aylik|yıllık|yillik)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** Açıkça aylık olduğunu belirten ifadeler */
    private static final Pattern EXPLICIT_MONTHLY_HINT = Pattern.compile(
            "(fatura dönemi:\\s*aylık|aylık abonelik|aylık plan|monthly subscription|per month|/ay|/mo|aylık üyelik|her ay)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** Yıllık abonelik ipuçları */
    private static final Pattern ANNUAL_HINT = Pattern.compile(
            "(yıllık abonelik|yıllık plan|yıllık üyelik|yıllık fatura|annual|yearly|/yıl|/yil|per year|her yıl)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** Tanıtım/reklam cümlelerinde geçen yanıltıcı yıllık ifadeleri filtrelemek için */
    private static final Pattern PROMO_LINE_FILTER = Pattern.compile(
            "(tasarruf|geçerek|indirim fırsatı|sabit fiyat garantisi|kampanya)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** E-posta konusunda reklam, kampanya, bülten veya güvenlik bildirimi geçtiğinde e-postayı tamamen elemek için */
    private static final Pattern AD_OR_PROMO_SUBJECT_FILTER = Pattern.compile(
            "(indirim|kampanya|firsat|kupon|hediye|teklif|ucretsiz dene|deneme|kesfet|ne izlemeli|oneriler|yeni gelenler"
                    + "|kacirma|son gun|son sans|bulten|newsletter|special offer|discount|promo|free trial|upgrade now|sale"
                    + "|%[0-9]+|guvenlik uyarisi|security alert|dogrulama kodu|verification code|sifre sifirlama|password reset"
                    + "|hos geldiniz|welcome to|iptal edildi|cancelled)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** Pazarlama / bülten gönderici adreslerini elemek için */
    private static final Pattern PROMO_SENDER_FILTER = Pattern.compile(
            "(bulten@|newsletter@|marketing@|promo@|promotions@|campaign@|offers@|deals@|reklam@)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** E-posta konusunda gerçek bir fatura/makbuz/tahsilat belgesi olduğunu doğrulayan zorunlu anahtar kelimeler */
    private static final Pattern STRICT_RECEIPT_SUBJECT = Pattern.compile(
            "(fatura|faturaniz|makbuz|makbuzunuz|odeme onayi|odeme makbuzu|odeme bildirimi|google play siparis"
                    + "|siparis ozeti|tahsilat|abonelik yenileme|aboneliginiz yenilendi|uyeliginiz yenilendi"
                    + "|receipt|invoice|payment confirmation|billing|order receipt)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** Kargo, yemek siparişi, taksi/yolculuk veya tek seferlik ödeme bildirimlerini elemek için */
    private static final Pattern NON_SUBSCRIPTION_ORDER_FILTER = Pattern.compile(
            "(kargo takip|kargoya verildi|teslimat adresi|teslim edildi|kurye|yolculuk|surucu|taksi|bkm express|uber|marti|getir|bitaksi)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** Gövde içinde yalnızca resmi fatura toplayıcılarından geldiğinde ürün adı aranabilecek sağlayıcılar */
    private static final Pattern OFFICIAL_BILLING_AGGREGATOR_FROM = Pattern.compile(
            "(google\\.com|apple\\.com|itunes\\.com|microsoft\\.com|openai\\.com|jetbrains\\.com|spotify\\.com|netflix\\.com|disney|adobe\\.com|github\\.com|anthropic\\.com|stripe\\.com|paddle\\.com)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** Bilinen servis anahtar kelimeleri → (görünen ad, kategori). Sıra önemlidir (özelden genele). */
    private static final Map<String, Object[]> KNOWN_SERVICES = new LinkedHashMap<>();

    static {
        // Google Pro / Google AI Pro / Gemini / Google One (özelden genele sıralı)
        KNOWN_SERVICES.put("google ai pro", new Object[]{"Google AI Pro", Category.CLOUD});
        KNOWN_SERVICES.put("google one ai", new Object[]{"Google AI Pro", Category.CLOUD});
        KNOWN_SERVICES.put("google pro", new Object[]{"Google AI Pro", Category.CLOUD});
        KNOWN_SERVICES.put("gemini advanced", new Object[]{"Google AI Pro (Gemini Advanced)", Category.SOFTWARE});
        KNOWN_SERVICES.put("gemini pro", new Object[]{"Google Gemini Pro", Category.SOFTWARE});
        KNOWN_SERVICES.put("google workspace", new Object[]{"Google Workspace", Category.CLOUD});
        KNOWN_SERVICES.put("google one", new Object[]{"Google One", Category.CLOUD});
        KNOWN_SERVICES.put("googleone", new Object[]{"Google One", Category.CLOUD});
        KNOWN_SERVICES.put("google depolama", new Object[]{"Google One", Category.CLOUD});
        KNOWN_SERVICES.put("google storage", new Object[]{"Google One", Category.CLOUD});

        // Dijital Yayın & Medya
        KNOWN_SERVICES.put("netflix", new Object[]{"Netflix", Category.STREAMING});
        KNOWN_SERVICES.put("spotify", new Object[]{"Spotify", Category.STREAMING});
        KNOWN_SERVICES.put("youtube premium", new Object[]{"YouTube Premium", Category.STREAMING});
        KNOWN_SERVICES.put("youtube music", new Object[]{"YouTube Premium", Category.STREAMING});
        KNOWN_SERVICES.put("youtube", new Object[]{"YouTube Premium", Category.STREAMING});
        KNOWN_SERVICES.put("disney", new Object[]{"Disney+", Category.STREAMING});
        KNOWN_SERVICES.put("amazon prime", new Object[]{"Amazon Prime", Category.STREAMING});
        KNOWN_SERVICES.put("prime video", new Object[]{"Amazon Prime", Category.STREAMING});
        KNOWN_SERVICES.put("blutv", new Object[]{"BluTV", Category.STREAMING});
        KNOWN_SERVICES.put("exxen", new Object[]{"Exxen", Category.STREAMING});
        KNOWN_SERVICES.put("tod ", new Object[]{"TOD", Category.STREAMING});
        KNOWN_SERVICES.put("bein connect", new Object[]{"beIN Connect", Category.STREAMING});
        KNOWN_SERVICES.put("mubi", new Object[]{"MUBI", Category.STREAMING});
        KNOWN_SERVICES.put("crunchyroll", new Object[]{"Crunchyroll", Category.STREAMING});
        KNOWN_SERVICES.put("apple music", new Object[]{"Apple Music", Category.STREAMING});
        KNOWN_SERVICES.put("apple tv", new Object[]{"Apple TV+", Category.STREAMING});
        KNOWN_SERVICES.put("apple one", new Object[]{"Apple One", Category.STREAMING});

        // Yazılım & Yapay Zeka
        KNOWN_SERVICES.put("openai", new Object[]{"ChatGPT Plus", Category.SOFTWARE});
        KNOWN_SERVICES.put("chatgpt", new Object[]{"ChatGPT Plus", Category.SOFTWARE});
        KNOWN_SERVICES.put("claude", new Object[]{"Claude Pro", Category.SOFTWARE});
        KNOWN_SERVICES.put("anthropic", new Object[]{"Claude Pro", Category.SOFTWARE});
        KNOWN_SERVICES.put("cursor", new Object[]{"Cursor Pro", Category.SOFTWARE});
        KNOWN_SERVICES.put("perplexity", new Object[]{"Perplexity Pro", Category.SOFTWARE});
        KNOWN_SERVICES.put("midjourney", new Object[]{"Midjourney", Category.SOFTWARE});
        KNOWN_SERVICES.put("github", new Object[]{"GitHub Copilot", Category.SOFTWARE});
        KNOWN_SERVICES.put("jetbrains", new Object[]{"JetBrains", Category.SOFTWARE});
        KNOWN_SERVICES.put("adobe", new Object[]{"Adobe Creative Cloud", Category.SOFTWARE});
        KNOWN_SERVICES.put("figma", new Object[]{"Figma", Category.SOFTWARE});
        KNOWN_SERVICES.put("canva", new Object[]{"Canva Pro", Category.SOFTWARE});
        KNOWN_SERVICES.put("notion", new Object[]{"Notion", Category.SOFTWARE});
        KNOWN_SERVICES.put("slack", new Object[]{"Slack", Category.SOFTWARE});
        KNOWN_SERVICES.put("zoom", new Object[]{"Zoom", Category.SOFTWARE});
        KNOWN_SERVICES.put("microsoft 365", new Object[]{"Microsoft 365", Category.SOFTWARE});
        KNOWN_SERVICES.put("office 365", new Object[]{"Microsoft 365", Category.SOFTWARE});
        KNOWN_SERVICES.put("linkedin premium", new Object[]{"LinkedIn Premium", Category.SOFTWARE});

        // Bulut Depolama
        KNOWN_SERVICES.put("icloud", new Object[]{"Apple iCloud+", Category.CLOUD});
        KNOWN_SERVICES.put("apple.com/bill", new Object[]{"Apple iCloud+", Category.CLOUD});
        KNOWN_SERVICES.put("dropbox", new Object[]{"Dropbox", Category.CLOUD});
        KNOWN_SERVICES.put("digitalocean", new Object[]{"DigitalOcean", Category.CLOUD});

        // Oyun
        KNOWN_SERVICES.put("xbox", new Object[]{"Xbox Game Pass", Category.GAMING});
        KNOWN_SERVICES.put("playstation", new Object[]{"PlayStation Plus", Category.GAMING});
        KNOWN_SERVICES.put("discord nitro", new Object[]{"Discord Nitro", Category.GAMING});
        KNOWN_SERVICES.put("discord", new Object[]{"Discord Nitro", Category.GAMING});

        // Eğitim
        KNOWN_SERVICES.put("coursera", new Object[]{"Coursera", Category.EDUCATION});
        KNOWN_SERVICES.put("duolingo", new Object[]{"Duolingo Super", Category.EDUCATION});
        KNOWN_SERVICES.put("udemy", new Object[]{"Udemy", Category.EDUCATION});

        // Alışveriş Üyelikleri (Yalnızca Premium/Pass/Club abonelikleri)
        KNOWN_SERVICES.put("hepsiburada premium", new Object[]{"Hepsiburada Premium", Category.UTILITY});
        KNOWN_SERVICES.put("trendyol pass", new Object[]{"Trendyol Pass", Category.UTILITY});
        KNOWN_SERVICES.put("yemeksepeti club", new Object[]{"Yemeksepeti Club", Category.UTILITY});

        // Genel Google Play / Google Payments (daha spesifik bir servis eşleşmediyse en sonda yakalar)
        KNOWN_SERVICES.put("google play", new Object[]{"Google Play Aboneliği", Category.CLOUD});
    }

    private InvoiceTextParser() {
    }

    /**
     * HTML gövdelerini (style/script blokları, etiketler, HTML entity'ler ve kırılmaz boşluklar dahil)
     * temiz düz metne dönüştürür.
     */
    public static String cleanHtmlToText(String html) {
        if (html == null || html.isEmpty()) {
            return "";
        }
        String s = html
                .replaceAll("(?is)<style[^>]*>.*?</style>", " ")
                .replaceAll("(?is)<script[^>]*>.*?</script>", " ")
                .replaceAll("(?i)<(br|/p|/div|/tr|/td|/li|/h[1-6])[^>]*>", "\n")
                .replaceAll("<[^>]+>", " ");
        return decodeHtmlEntitiesAndSpaces(s);
    }

    /**
     * HTML entity'lerini (&#8378;, &nbsp; vb.) ve Unicode kırılmaz boşlukları (\u00A0, \u202F) çözer.
     */
    public static String decodeHtmlEntitiesAndSpaces(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        return input
                .replace("&nbsp;", " ")
                .replace("&#160;", " ")
                .replace("&#xa0;", " ")
                .replace("&#xA0;", " ")
                .replace("&#8378;", "₺")
                .replace("&#x20ba;", "₺")
                .replace("&#x20BA;", "₺")
                .replace("&euro;", "€")
                .replace("&#8364;", "€")
                .replace("&pound;", "£")
                .replace("&#163;", "£")
                .replace("&#36;", "$")
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replaceAll("[\\u00A0\\u2007\\u202F\\u2009\\u200B\\t]+", " ");
    }

    /**
     * Türkçe büyük İ/I harflerini ASCII/Türkçe uyumlu küçük harfe dönüştürür ("İCLOUD" -> "icloud").
     */
    public static String normalizeForSearch(String input) {
        if (input == null) {
            return "";
        }
        return decodeHtmlEntitiesAndSpaces(input)
                .replace('İ', 'i')
                .replace('I', 'i')
                .replace('ı', 'i')
                .replace('Ö', 'o')
                .replace('ö', 'o')
                .replace('Ü', 'u')
                .replace('ü', 'u')
                .replace('Ş', 's')
                .replace('ş', 's')
                .replace('Ç', 'c')
                .replace('ç', 'c')
                .replace('Ğ', 'g')
                .replace('ğ', 'g')
                .toLowerCase(TR_LOCALE)
                .replace("i\u0307", "i");
    }

    /**
     * E-posta altbilgilerinde yer alan sosyal medya / uygulama mağazası bağlantılarını temizler
     * ("Bizi YouTube'da takip edin", "Google Play'den indirin" vb. yanıltıcı eşleşmeleri önler).
     */
    private static String stripFooterSocialAndStoreLinks(String text) {
        if (text == null || text.isEmpty()) return "";
        return text
                .replaceAll("(?i)https?://\\S+", " ")
                .replaceAll("(?i)(youtube\\.com|youtu\\.be|discord\\.gg|linkedin\\.com|play\\.google\\.com|apps\\.apple\\.com)\\S*", " ")
                .replaceAll("(?i)(google play'den indirin|get it on google play|download on the app store|bizi takip edin|follow us on)\\s*\\w*", " ");
    }

    /**
     * Bilinen bir dijital abonelik servisiyle eşleşip eşleşmediğini döndürür.
     */
    public static Optional<Object[]> matchKnownService(String text) {
        String normalized = normalizeForSearch(stripFooterSocialAndStoreLinks(text));
        for (Map.Entry<String, Object[]> e : KNOWN_SERVICES.entrySet()) {
            String key = normalizeForSearch(e.getKey());
            if (normalized.contains(key)) {
                // Google Play e-postasında içerikte "pro", "ai", "gemini" veya "one" geçiyorsa Google AI Pro / Google One olarak adlandır
                if ("google play".equals(key)) {
                    if (normalized.contains("ai pro") || normalized.contains("google pro") || normalized.contains("gemini") || normalized.contains("2 tb")) {
                        return Optional.of(new Object[]{"Google AI Pro", Category.CLOUD});
                    }
                    if (normalized.contains("google one") || normalized.contains("100 gb") || normalized.contains("200 gb")) {
                        return Optional.of(new Object[]{"Google One", Category.CLOUD});
                    }
                }
                return Optional.of(e.getValue());
            }
        }
        return Optional.empty();
    }

    public static Optional<DetectedSubscription> parse(String from, String subject, String body,
                                                       LocalDate date, String accountMail, String source) {
        String safeFrom = decodeHtmlEntitiesAndSpaces(from == null ? "" : from);
        String safeSubject = decodeHtmlEntitiesAndSpaces(subject == null ? "" : subject);
        String safeBody = decodeHtmlEntitiesAndSpaces(body == null ? "" : body);

        String normFrom = normalizeForSearch(safeFrom);
        String normSubject = normalizeForSearch(safeSubject);
        String normBody = normalizeForSearch(safeBody);
        String normalizedSubAndBody = normSubject + " " + normBody;

        // 1. Reklam, kampanya, indirim bülteni veya güvenlik bildirimi ise kesin olarak ele
        if (AD_OR_PROMO_SUBJECT_FILTER.matcher(normSubject).find()
                || PROMO_SENDER_FILTER.matcher(normFrom).find()) {
            return Optional.empty();
        }

        // 2. Kargo, yemek siparişi, taksi/yolculuk (Uber, BKM Express, Getir vb.) ise kesin olarak ele
        if (NON_SUBSCRIPTION_ORDER_FILTER.matcher(normFrom + " " + normalizedSubAndBody).find()) {
            return Optional.empty();
        }

        // 3. E-posta taramalarında (gönderici alanı doluysa) konuda mutlaka gerçek fatura/makbuz ifadesi bulunmalı
        if (!safeFrom.isBlank() && !STRICT_RECEIPT_SUBJECT.matcher(normSubject).find()) {
            return Optional.empty();
        }

        if (!INVOICE_KEYWORDS.matcher(normalizedSubAndBody).find()) {
            return Optional.empty();
        }

        // 4. Yalnızca bilinen abonelik servislerini yakala (Rastgele gönderici adlarını abonelik sanma!)
        Optional<Object[]> matched = matchKnownService(safeFrom + "\n" + safeSubject);
        if (matched.isEmpty() || "Google Play Aboneliği".equals(matched.get()[0])) {
            if (safeFrom.isBlank() || OFFICIAL_BILLING_AGGREGATOR_FROM.matcher(safeFrom).find()) {
                Optional<Object[]> bodyMatched = matchKnownService(safeFrom + "\n" + safeSubject + "\n" + safeBody);
                if (bodyMatched.isPresent()) {
                    matched = bodyMatched;
                }
            }
        }

        if (matched.isEmpty()) {
            return Optional.empty();
        }

        String serviceName = (String) matched.get()[0];
        Category category = (Category) matched.get()[1];

        // Önce konu, sonra gövde aranır
        Object[] amountInfo = findAmount(safeSubject);
        if (amountInfo == null) {
            amountInfo = findAmount(safeBody);
        }
        if (amountInfo == null) {
            return Optional.empty();
        }

        BillingCycle cycle = detectBillingCycle(safeSubject, safeBody);

        return Optional.of(new DetectedSubscription(
                serviceName,
                (BigDecimal) amountInfo[0],
                (Currency) amountInfo[1],
                category,
                cycle,
                date == null ? LocalDate.now() : date,
                accountMail,
                source
        ));
    }

    static BillingCycle detectBillingCycle(String subject, String body) {
        if (ANNUAL_HINT.matcher(subject).find()
                || normalizeForSearch(subject).contains("yillik")
                || normalizeForSearch(subject).contains("annual")) {
            return BillingCycle.ANNUAL;
        }
        if (EXPLICIT_MONTHLY_HINT.matcher(subject + "\n" + body).find()) {
            return BillingCycle.MONTHLY;
        }
        for (String line : body.split("\r?\n")) {
            if (PROMO_LINE_FILTER.matcher(line).find()) {
                continue;
            }
            if (ANNUAL_HINT.matcher(line).find()) {
                return BillingCycle.ANNUAL;
            }
        }
        return BillingCycle.MONTHLY;
    }

    /**
     * Metin içindeki para birimi ve tutarı bulur.
     * "0,00 TL" gibi vergi/indirim satırlarını atlar (`while (m.find())`) ve
     * "Toplam / Tutar / /ay" satırlarındaki pozitif tutarlara öncelik verir.
     *
     * @return [BigDecimal tutar, Currency birim] veya null
     */
    public static Object[] findAmount(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String cleaned = decodeHtmlEntitiesAndSpaces(text);

        // 1. Öncelik: "Toplam", "Tutar", "/ay", "Ücret" gibi anahtar kelimelerin bulunduğu satırlardaki pozitif tutarlar
        for (String line : cleaned.split("\r?\n")) {
            if (TOTAL_LINE_HINT.matcher(line).find()) {
                Object[] fromLine = matchPositiveAmountInSegment(line);
                if (fromLine != null) {
                    return fromLine;
                }
            }
        }

        // 2. Genel tarama: tüm metin içinde 0'dan büyük ilk geçerli tutarı bul
        return matchPositiveAmountInSegment(cleaned);
    }

    private static Object[] matchPositiveAmountInSegment(String segment) {
        Matcher m = AMOUNT_PREFIX.matcher(segment);
        while (m.find()) {
            BigDecimal amt = normalizeAmount(m.group(2));
            if (amt != null) {
                return new Object[]{amt, mapCurrency(m.group(1))};
            }
        }
        m = AMOUNT_SUFFIX.matcher(segment);
        while (m.find()) {
            BigDecimal amt = normalizeAmount(m.group(1));
            if (amt != null) {
                return new Object[]{amt, mapCurrency(m.group(2))};
            }
        }
        return null;
    }

    /** "1.649,00" → 1649.00 ; "1,649.00" → 1649.00 ; "229,99" → 229.99 ; "19.5" → 19.50 */
    public static BigDecimal normalizeAmount(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String s = raw.trim();
        int lastComma = s.lastIndexOf(',');
        int lastDot = s.lastIndexOf('.');
        int decimalSep = Math.max(lastComma, lastDot);
        String normalized;
        if (decimalSep >= 0) {
            int digitsAfter = s.length() - decimalSep - 1;
            if (digitsAfter == 1 || digitsAfter == 2) {
                String intPart = s.substring(0, decimalSep).replace(".", "").replace(",", "");
                String fracPart = s.substring(decimalSep + 1);
                if (digitsAfter == 1) {
                    fracPart = fracPart + "0";
                }
                normalized = intPart + "." + fracPart;
            } else {
                normalized = s.replace(".", "").replace(",", "");
            }
        } else {
            normalized = s.replace(".", "").replace(",", "");
        }
        try {
            BigDecimal v = new BigDecimal(normalized);
            return v.compareTo(BigDecimal.ZERO) > 0 ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static Currency mapCurrency(String token) {
        return switch (token.trim().toUpperCase(Locale.ROOT)) {
            case "$", "USD" -> Currency.USD;
            case "€", "EUR" -> Currency.EUR;
            case "£", "GBP" -> Currency.GBP;
            case "CHF" -> Currency.CHF;
            case "C$", "CAD" -> Currency.CAD;
            case "A$", "AUD" -> Currency.AUD;
            case "¥", "JPY" -> Currency.JPY;
            case "CNY" -> Currency.CNY;
            case "SAR" -> Currency.SAR;
            case "SEK" -> Currency.SEK;
            case "₽", "RUB" -> Currency.RUB;
            default -> Currency.TRY;
        };
    }

    /** "Netflix <info@mailer.netflix.com>" → "Netflix" */
    private static String extractSenderName(String from) {
        String name = from.replaceAll("<.*?>", "").replace("\"", "").trim();
        return name.isBlank() ? null : name;
    }
}
