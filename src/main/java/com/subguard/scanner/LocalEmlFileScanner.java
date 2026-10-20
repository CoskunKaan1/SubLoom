package com.subguard.scanner;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Adım 5 Strategy (Çevrimdışı / Sunum Modu): Yerel bir klasördeki .eml fatura dosyalarını
 * harici kütüphane olmadan (saf JDK) ayrıştırır. İnternet veya Google yetkisi gerekmez;
 * jüri/hoca demosunda uygulamanın takılmamasını garanti eder.
 */
public class LocalEmlFileScanner implements InvoiceScanner {

    /** Jar içine gömülü demo faturalar (src/main/resources/demo_invoices). */
    public static final List<String> BUNDLED_DEMO_FILES = List.of(
            "netflix_fatura.eml",
            "spotify_makbuz.eml",
            "chatgpt_receipt.eml",
            "jetbrains_annual_invoice.eml",
            "icloud_odeme.eml",
            "kampanya_reklam.eml"
    );

    private static final Pattern ENCODED_WORD = Pattern.compile("=\\?([^?]+)\\?([BbQq])\\?([^?]*)\\?=");
    private static final Pattern EMAIL_IN_HEADER = Pattern.compile("[\\w.+-]+@[\\w.-]+");

    private final Path emlFolder;

    public LocalEmlFileScanner(Path emlFolder) {
        this.emlFolder = Objects.requireNonNull(emlFolder, "Klasör boş olamaz");
    }

    /**
     * Gömülü demo .eml dosyalarını hedef klasöre çıkarır ve o klasörü döndürür.
     */
    public static Path extractBundledDemoInvoices(Path targetDir) throws IOException {
        Files.createDirectories(targetDir);
        for (String name : BUNDLED_DEMO_FILES) {
            try (InputStream in = LocalEmlFileScanner.class.getResourceAsStream("/demo_invoices/" + name)) {
                if (in != null) {
                    Files.copy(in, targetDir.resolve(name), StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
        return targetDir;
    }

    @Override
    public List<DetectedSubscription> scanInvoices() throws InvoiceScanException {
        if (!Files.isDirectory(emlFolder)) {
            throw new InvoiceScanException("Klasör bulunamadı: " + emlFolder);
        }
        List<DetectedSubscription> results = new ArrayList<>();
        try (Stream<Path> files = Files.list(emlFolder)) {
            List<Path> emlFiles = files
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".eml"))
                    .sorted()
                    .toList();
            for (Path file : emlFiles) {
                parseEmlFile(file).ifPresent(results::add);
            }
        } catch (IOException e) {
            throw new InvoiceScanException("EML klasörü okunamadı: " + e.getMessage(), e);
        }
        return results;
    }

    Optional<DetectedSubscription> parseEmlFile(Path file) throws IOException {
        String raw = new String(Files.readAllBytes(file), StandardCharsets.UTF_8).replace("\r\n", "\n");
        int split = raw.indexOf("\n\n");
        String headerBlock = split >= 0 ? raw.substring(0, split) : raw;
        String bodyBlock = split >= 0 ? raw.substring(split + 2) : "";

        Map<String, String> headers = parseHeaders(headerBlock);
        String body = extractPlainBody(headers, bodyBlock);

        String to = headers.getOrDefault("to", "");
        Matcher em = EMAIL_IN_HEADER.matcher(to);
        String account = em.find() ? em.group() : "Belirtilmedi";

        return InvoiceTextParser.parse(
                headers.get("from"),
                headers.get("subject"),
                body,
                parseDate(headers.get("date")),
                account,
                "EML: " + file.getFileName()
        );
    }

    /** Katlanmış (folded) başlıkları birleştirir, RFC 2047 kodlu kelimeleri çözer. */
    static Map<String, String> parseHeaders(String block) {
        Map<String, String> headers = new HashMap<>();
        String unfolded = block.replaceAll("\n[ \t]+", " ");
        for (String line : unfolded.split("\n")) {
            int colon = line.indexOf(':');
            if (colon > 0) {
                String key = line.substring(0, colon).trim().toLowerCase(Locale.ROOT);
                headers.putIfAbsent(key, decodeEncodedWords(line.substring(colon + 1).trim()));
            }
        }
        return headers;
    }

    static String decodeEncodedWords(String value) {
        Matcher m = ENCODED_WORD.matcher(value);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            Charset cs = safeCharset(m.group(1));
            String decoded = m.group(2).equalsIgnoreCase("B")
                    ? new String(Base64.getMimeDecoder().decode(m.group(3)), cs)
                    : decodeQuotedPrintable(m.group(3).replace('_', ' '), cs);
            m.appendReplacement(sb, Matcher.quoteReplacement(decoded));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /** Multipart desteği: hem text/plain hem text/html bölümlerini birleştirip temiz metin olarak döndürür. */
    private String extractPlainBody(Map<String, String> headers, String body) {
        String contentType = headers.getOrDefault("content-type", "text/plain");
        Matcher bm = Pattern.compile("boundary=\"?([^\";]+)\"?", Pattern.CASE_INSENSITIVE).matcher(contentType);
        if (contentType.toLowerCase(Locale.ROOT).startsWith("multipart") && bm.find()) {
            String boundary = "--" + bm.group(1);
            StringBuilder combined = new StringBuilder();
            for (String part : body.split(Pattern.quote(boundary))) {
                int sep = part.indexOf("\n\n");
                if (sep < 0) continue;
                Map<String, String> ph = parseHeaders(part.substring(0, sep).trim());
                String pType = ph.getOrDefault("content-type", "text/plain").toLowerCase(Locale.ROOT);
                String decoded = decodeTransfer(ph, part.substring(sep + 2));
                if (pType.startsWith("text/plain")) {
                    combined.append(decoded).append('\n');
                } else if (pType.startsWith("text/html")) {
                    combined.append(InvoiceTextParser.cleanHtmlToText(decoded)).append('\n');
                }
            }
            return combined.toString();
        }
        String decoded = decodeTransfer(headers, body);
        return contentType.toLowerCase(Locale.ROOT).startsWith("text/html")
                ? InvoiceTextParser.cleanHtmlToText(decoded) : decoded;
    }

    private static String decodeTransfer(Map<String, String> headers, String content) {
        String enc = headers.getOrDefault("content-transfer-encoding", "").toLowerCase(Locale.ROOT);
        Matcher cm = Pattern.compile("charset=\"?([\\w-]+)", Pattern.CASE_INSENSITIVE)
                .matcher(headers.getOrDefault("content-type", ""));
        Charset cs = cm.find() ? safeCharset(cm.group(1)) : StandardCharsets.UTF_8;
        try {
            if (enc.contains("base64")) {
                return new String(Base64.getMimeDecoder().decode(content.trim()), cs);
            }
            if (enc.contains("quoted-printable")) {
                return decodeQuotedPrintable(content.replace("=\n", ""), cs);
            }
        } catch (IllegalArgumentException ignored) {
        }
        return content;
    }

    static String decodeQuotedPrintable(String s, Charset cs) {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] bytes = s.getBytes(StandardCharsets.ISO_8859_1);
        for (int i = 0; i < bytes.length; i++) {
            if (bytes[i] == '=' && i + 2 < bytes.length) {
                int hi = Character.digit(bytes[i + 1], 16);
                int lo = Character.digit(bytes[i + 2], 16);
                if (hi >= 0 && lo >= 0) {
                    out.write((hi << 4) + lo);
                    i += 2;
                    continue;
                }
            }
            out.write(bytes[i]);
        }
        return out.toString(cs);
    }

    private static Charset safeCharset(String name) {
        try {
            return Charset.forName(name);
        } catch (Exception e) {
            return StandardCharsets.UTF_8;
        }
    }

    private static LocalDate parseDate(String dateHeader) {
        if (dateHeader == null) return LocalDate.now();
        try {
            String cleaned = dateHeader.replaceAll("\\s*\\(.*\\)$", "").trim();
            return ZonedDateTime.parse(cleaned, DateTimeFormatter.RFC_1123_DATE_TIME).toLocalDate();
        } catch (Exception e) {
            return LocalDate.now();
        }
    }

    @Override
    public String getProviderName() {
        return "Yerel EML Klasörü (" + emlFolder.getFileName() + ")";
    }
}
