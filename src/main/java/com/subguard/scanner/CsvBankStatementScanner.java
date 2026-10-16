package com.subguard.scanner;

import com.subguard.model.BillingCycle;
import com.subguard.model.Category;
import com.subguard.model.Currency;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Strategy Deseni (Ekstre Modu): Kredi kartı veya banka hesabı ekstresi (.csv) dosyalarını
 * tarayarak tekrarlayan dijital abonelik harcamalarını otomatik yakalayan sınıf.
 * Market, akaryakıt, restoran gibi abonelik dışı günlük harcamaları otomatik eler.
 */
public class CsvBankStatementScanner implements InvoiceScanner {

    public static final String BUNDLED_DEMO_CSV = "ornek_kredi_karti_ekstresi.csv";

    private static final List<DateTimeFormatter> DATE_FORMATTERS = List.of(
            DateTimeFormatter.ofPattern("yyyy-MM-dd"),
            DateTimeFormatter.ofPattern("dd.MM.yyyy"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy")
    );

    private final Path csvFile;

    public CsvBankStatementScanner(Path csvFile) {
        this.csvFile = Objects.requireNonNull(csvFile, "CSV dosya yolu boş olamaz");
    }

    /**
     * Jar içine gömülü örnek kredi kartı ekstresini hedef dizine çıkarır.
     */
    public static Path extractBundledDemoCsv(Path targetDir) throws IOException {
        Files.createDirectories(targetDir);
        Path targetFile = targetDir.resolve(BUNDLED_DEMO_CSV);
        try (InputStream in = CsvBankStatementScanner.class.getResourceAsStream("/demo_invoices/" + BUNDLED_DEMO_CSV)) {
            if (in != null) {
                Files.copy(in, targetFile, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        return targetFile;
    }

    @Override
    public List<DetectedSubscription> scanInvoices() throws InvoiceScanException {
        if (!Files.isRegularFile(csvFile)) {
            throw new InvoiceScanException("CSV ekstre dosyası bulunamadı: " + csvFile);
        }

        Map<String, DetectedSubscription> deduplicated = new LinkedHashMap<>();
        try {
            List<String> lines = Files.readAllLines(csvFile, StandardCharsets.UTF_8);
            for (String rawLine : lines) {
                String line = rawLine.trim();
                if (line.isEmpty() || isHeaderLine(line)) {
                    continue;
                }
                parseStatementRow(line).ifPresent(detected ->
                        deduplicated.merge(detected.serviceName(), detected,
                                (oldVal, newVal) -> newVal.invoiceDate().isAfter(oldVal.invoiceDate()) ? newVal : oldVal)
                );
            }
        } catch (IOException e) {
            throw new InvoiceScanException("CSV ekstresi okunamadı: " + e.getMessage(), e);
        }
        return new ArrayList<>(deduplicated.values());
    }

    private boolean isHeaderLine(String line) {
        String lower = InvoiceTextParser.normalizeForSearch(line);
        return lower.startsWith("tarih") || lower.startsWith("date") || lower.startsWith("islem tarihi");
    }

    Optional<DetectedSubscription> parseStatementRow(String line) {
        char delimiter = line.contains(";") ? ';' : ',';
        List<String> cols = splitCsvLine(line, delimiter);
        if (cols.size() < 3) {
            return Optional.empty();
        }

        LocalDate txDate = parseFlexibleDate(cols.get(0).trim());
        String description = cols.get(1).trim();
        String amountCol = cols.get(2).trim();
        String currencyCol = cols.size() >= 4 ? cols.get(3).trim() : "";
        String cardOrAccount = cols.size() >= 5 ? cols.get(4).trim() : "Kredi Kartı Ekstresi";

        // Yalnızca bilinen abonelik servislerini yakala (market/kafe harcamalarını atla)
        Optional<Object[]> matchedService = InvoiceTextParser.matchKnownService(description);
        if (matchedService.isEmpty()) {
            return Optional.empty();
        }

        String serviceName = (String) matchedService.get()[0];
        Category category = (Category) matchedService.get()[1];

        BigDecimal amount = null;
        Currency currency = Currency.TRY;

        Object[] parsedWithSymbol = InvoiceTextParser.findAmount(amountCol + " " + currencyCol);
        if (parsedWithSymbol != null) {
            amount = (BigDecimal) parsedWithSymbol[0];
            currency = (Currency) parsedWithSymbol[1];
        } else {
            amount = InvoiceTextParser.normalizeAmount(amountCol.replace("-", ""));
            if (!currencyCol.isBlank()) {
                currency = InvoiceTextParser.mapCurrency(currencyCol);
            }
        }

        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return Optional.empty();
        }

        BillingCycle cycle = InvoiceTextParser.detectBillingCycle(description, "");

        return Optional.of(new DetectedSubscription(
                serviceName,
                amount,
                currency,
                category,
                cycle,
                txDate,
                cardOrAccount.isBlank() ? "Kredi Kartı Ekstresi" : cardOrAccount,
                "CSV Ekstre: " + csvFile.getFileName()
        ));
    }

    /**
     * Tırnak içerisindeki ayırıcı karakterleri (ör. virgüllü CSV'de "1.450,00") bölmeden sütunları ayrıştırır.
     */
    static List<String> splitCsvLine(String line, char delimiter) {
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                inQuotes = !inQuotes;
            } else if (ch == delimiter && !inQuotes) {
                result.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        result.add(current.toString().trim());
        return result;
    }

    private LocalDate parseFlexibleDate(String text) {
        for (DateTimeFormatter fmt : DATE_FORMATTERS) {
            try {
                return LocalDate.parse(text, fmt);
            } catch (Exception ignored) {
            }
        }
        return LocalDate.now();
    }

    @Override
    public String getProviderName() {
        return "Banka Ekstresi CSV (" + csvFile.getFileName() + ")";
    }
}
