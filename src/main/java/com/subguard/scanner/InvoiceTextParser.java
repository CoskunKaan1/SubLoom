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

    /** Fatura olduğunu gösteren anahtar kelimeler (TR + EN). */
    private static final Pattern INVOICE_KEYWORDS = Pattern.compile(
            "(fatura|makbuz|ödeme|odeme|abonelik|yenilen|receipt|invoice|payment|subscription|renew|ekstre)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** Sembol/kod tutardan önce: "$20.00", "USD 20,00", "₺229,99", "TL 59.99" */
    private static final Pattern AMOUNT_PREFIX = Pattern.compile(
            "(₺|TL|TRY|\\$|USD|€|EUR|£|GBP)\\s?(\\d{1,3}(?:[.,]\\d{3})*(?:[.,]\\d{2})|\\d+(?:[.,]\\d{2})?)",
            Pattern.CASE_INSENSITIVE);

    /** Sembol/kod tutardan sonra: "229,99 TL", "1.649,00 ₺", "120.00 EUR" */
    private static final Pattern AMOUNT_SUFFIX = Pattern.compile(
            "(\\d{1,3}(?:[.,]\\d{3})*(?:[.,]\\d{2})|\\d+(?:[.,]\\d{2})?)\\s?(₺|TL|TRY|\\$|USD|€|EUR|£|GBP)",
            Pattern.CASE_INSENSITIVE);

    /** Açıkça aylık olduğunu belirten ifadeler */
    private static final Pattern EXPLICIT_MONTHLY_HINT = Pattern.compile(
            "(fatura dönemi:\\s*aylık|aylık abonelik|aylık plan|monthly subscription|per month|/ay|aylık üyelik)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** Yıllık abonelik ipuçları */
    private static final Pattern ANNUAL_HINT = Pattern.compile(
            "(yıllık abonelik|yıllık plan|yıllık üyelik|yıllık fatura|annual|yearly|/yıl|per year)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** Tanıtım/reklam cümlelerinde geçen yanıltıcı yıllık ifadeleri filtrelemek için */
    private static final Pattern PROMO_LINE_FILTER = Pattern.compile(
            "(tasarruf|geçerek|indirim fırsatı|sabit fiyat garantisi|kampanya)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** Bilinen servis anahtar kelimeleri → (görünen ad, kategori). Sıra önemlidir. */
    private static final Map<String, Object[]> KNOWN_SERVICES = new LinkedHashMap<>();

    static {
        KNOWN_SERVICES.put("netflix", new Object[]{"Netflix", Category.STREAMING});
        KNOWN_SERVICES.put("spotify", new Object[]{"Spotify", Category.STREAMING});
        KNOWN_SERVICES.put("youtube", new Object[]{"YouTube Premium", Category.STREAMING});
        KNOWN_SERVICES.put("disney", new Object[]{"Disney+", Category.STREAMING});
        KNOWN_SERVICES.put("amazon prime", new Object[]{"Amazon Prime", Category.STREAMING});
        KNOWN_SERVICES.put("prime video", new Object[]{"Amazon Prime", Category.STREAMING});
        KNOWN_SERVICES.put("blutv", new Object[]{"BluTV", Category.STREAMING});
        KNOWN_SERVICES.put("exxen", new Object[]{"Exxen", Category.STREAMING});
        KNOWN_SERVICES.put("openai", new Object[]{"ChatGPT Plus", Category.SOFTWARE});
        KNOWN_SERVICES.put("chatgpt", new Object[]{"ChatGPT Plus", Category.SOFTWARE});
        KNOWN_SERVICES.put("github", new Object[]{"GitHub Copilot", Category.SOFTWARE});
        KNOWN_SERVICES.put("jetbrains", new Object[]{"JetBrains", Category.SOFTWARE});
        KNOWN_SERVICES.put("adobe", new Object[]{"Adobe Creative Cloud", Category.SOFTWARE});
        KNOWN_SERVICES.put("icloud", new Object[]{"Apple iCloud+", Category.CLOUD});
        KNOWN_SERVICES.put("apple.com/bill", new Object[]{"Apple iCloud+", Category.CLOUD});
        KNOWN_SERVICES.put("google one", new Object[]{"Google One", Category.CLOUD});
        KNOWN_SERVICES.put("dropbox", new Object[]{"Dropbox", Category.CLOUD});
        KNOWN_SERVICES.put("xbox", new Object[]{"Xbox Game Pass", Category.GAMING});
        KNOWN_SERVICES.put("playstation", new Object[]{"PlayStation Plus", Category.GAMING});
        KNOWN_SERVICES.put("discord", new Object[]{"Discord Nitro", Category.GAMING});
        KNOWN_SERVICES.put("steam", new Object[]{"Steam", Category.GAMING});
        KNOWN_SERVICES.put("udemy", new Object[]{"Udemy", Category.EDUCATION});
        KNOWN_SERVICES.put("coursera", new Object[]{"Coursera", Category.EDUCATION});
        KNOWN_SERVICES.put("hepsiburada", new Object[]{"Hepsiburada Premium", Category.UTILITY});
        KNOWN_SERVICES.put("turkcell", new Object[]{"Turkcell", Category.UTILITY});
    }

    private InvoiceTextParser() {
    }

    /**
     * Türkçe büyük İ/I harflerini ASCII/Türkçe uyumlu küçük harfe dönüştürür ("İCLOUD" -> "icloud").
     */
    public static String normalizeForSearch(String input) {
        if (input == null) {
            return "";
        }
        return input
                .replace('İ', 'i')
                .replace('I', 'i')
                .replace('ı', 'i')
                .toLowerCase(TR_LOCALE)
                .replace("i\u0307", "i");
    }

    /**
     * Bilinen bir dijital abonelik servisiyle eşleşip eşleşmediğini döndürür.
     */
    public static Optional<Object[]> matchKnownService(String text) {
        String normalized = normalizeForSearch(text);
        for (Map.Entry<String, Object[]> e : KNOWN_SERVICES.entrySet()) {
            if (normalized.contains(e.getKey())) {
                return Optional.of(e.getValue());
            }
        }
        return Optional.empty();
    }

    public static Optional<DetectedSubscription> parse(String from, String subject, String body,
                                                       LocalDate date, String accountMail, String source) {
        String safeFrom = from == null ? "" : from;
        String safeSubject = subject == null ? "" : subject;
        String safeBody = body == null ? "" : body;
        String all = safeFrom + "\n" + safeSubject + "\n" + safeBody;

        if (!INVOICE_KEYWORDS.matcher(safeSubject + " " + safeBody).find()) {
            return Optional.empty();
        }

        String serviceName = null;
        Category category = Category.OTHER;
        Optional<Object[]> matched = matchKnownService(all);
        if (matched.isPresent()) {
            serviceName = (String) matched.get()[0];
            category = (Category) matched.get()[1];
        } else {
            serviceName = extractSenderName(safeFrom);
            if (serviceName == null) {
                return Optional.empty();
            }
        }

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

    /** @return [BigDecimal tutar, Currency birim] veya null */
    public static Object[] findAmount(String text) {
        Matcher m = AMOUNT_PREFIX.matcher(text);
        if (m.find()) {
            BigDecimal amt = normalizeAmount(m.group(2));
            if (amt != null) return new Object[]{amt, mapCurrency(m.group(1))};
        }
        m = AMOUNT_SUFFIX.matcher(text);
        if (m.find()) {
            BigDecimal amt = normalizeAmount(m.group(1));
            if (amt != null) return new Object[]{amt, mapCurrency(m.group(2))};
        }
        return null;
    }

    /** "1.649,00" → 1649.00 ; "1,649.00" → 1649.00 ; "229,99" → 229.99 */
    public static BigDecimal normalizeAmount(String raw) {
        String s = raw.trim();
        int lastComma = s.lastIndexOf(',');
        int lastDot = s.lastIndexOf('.');
        int decimalSep = Math.max(lastComma, lastDot);
        String normalized;
        if (decimalSep >= 0 && s.length() - decimalSep - 1 == 2) {
            String intPart = s.substring(0, decimalSep).replace(".", "").replace(",", "");
            normalized = intPart + "." + s.substring(decimalSep + 1);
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
        return switch (token.toUpperCase(Locale.ROOT)) {
            case "$", "USD" -> Currency.USD;
            case "€", "EUR" -> Currency.EUR;
            case "£", "GBP" -> Currency.GBP;
            default -> Currency.TRY;
        };
    }

    /** "Netflix <info@mailer.netflix.com>" → "Netflix" */
    private static String extractSenderName(String from) {
        String name = from.replaceAll("<.*?>", "").replace("\"", "").trim();
        return name.isBlank() ? null : name;
    }
}
