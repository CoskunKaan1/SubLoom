package com.subguard.service;

import com.subguard.exception.DataPersistenceException;
import com.subguard.model.*;
import com.subguard.pattern.strategy.ExchangeRateProvider;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Exportable arayüzünü kullanarak tüm abonelik ve harcamaları CSV veya JSON dosyasına aktaran
 * ve yedek dosyalarından (CSV / JSON) geri yükleme (Import) yapan servis.
 */
public class ReportExportService {

    public void exportToCsv(List<FinancialRecord> records, ExchangeRateProvider rateProvider, Path targetPath) {
        List<String> lines = new ArrayList<>();
        lines.add("ID,Baslik,Tur,Kategori,OrijinalTutar,ParaBirimi,AylikTLKarsiligi,PeriyotKodu,Tarih,EpostaVeyaSatici,Aktif,IndirimYuzdesi");
        for (FinancialRecord record : records) {
            String baseRow = record.toCsvRow() + "," + record.calculateMonthlyCostInTRY(rateProvider).toPlainString();
            String extra;
            if (record instanceof AnnualSubscription annual) {
                String escapedEmail = "\"" + annual.getAssociatedEmail().replace("\"", "\"\"") + "\"";
                extra = String.join(",",
                        BillingCycle.ANNUAL.name(),
                        annual.getBillingStartDate().toString(),
                        escapedEmail,
                        String.valueOf(annual.isActive()),
                        annual.getDiscountPercent().toPlainString()
                );
            } else if (record instanceof MonthlySubscription monthly) {
                String escapedEmail = "\"" + monthly.getAssociatedEmail().replace("\"", "\"\"") + "\"";
                extra = String.join(",",
                        BillingCycle.MONTHLY.name(),
                        monthly.getBillingStartDate().toString(),
                        escapedEmail,
                        String.valueOf(monthly.isActive()),
                        "0"
                );
            } else if (record instanceof OneTimeExpense exp) {
                String escapedVendor = "\"" + exp.getVendor().replace("\"", "\"\"") + "\"";
                extra = String.join(",",
                        BillingCycle.ONE_TIME.name(),
                        exp.getPurchaseDate().toString(),
                        escapedVendor,
                        "true",
                        "0"
                );
            } else {
                extra = "MONTHLY," + LocalDate.now() + ",\"Belirtilmedi\",true,0";
            }
            lines.add(baseRow + "," + extra);
        }
        try {
            Files.write(targetPath, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new DataPersistenceException("CSV dışa aktarma hatası: " + e.getMessage(), e);
        }
    }

    public void exportToJson(List<FinancialRecord> records, ExchangeRateProvider rateProvider, Path targetPath) {
        StringBuilder sb = new StringBuilder();
        sb.append("[\n");
        for (int i = 0; i < records.size(); i++) {
            FinancialRecord r = records.get(i);
            String baseJson = r.toJsonString();
            String cycleCode = "MONTHLY";
            String dateStr = LocalDate.now().toString();
            String emailOrVendor = "Belirtilmedi";
            boolean active = true;
            BigDecimal discount = BigDecimal.ZERO;

            if (r instanceof AnnualSubscription annual) {
                cycleCode = BillingCycle.ANNUAL.name();
                dateStr = annual.getBillingStartDate().toString();
                emailOrVendor = annual.getAssociatedEmail();
                active = annual.isActive();
                discount = annual.getDiscountPercent();
            } else if (r instanceof MonthlySubscription monthly) {
                cycleCode = BillingCycle.MONTHLY.name();
                dateStr = monthly.getBillingStartDate().toString();
                emailOrVendor = monthly.getAssociatedEmail();
                active = monthly.isActive();
            } else if (r instanceof OneTimeExpense exp) {
                cycleCode = BillingCycle.ONE_TIME.name();
                dateStr = exp.getPurchaseDate().toString();
                emailOrVendor = exp.getVendor();
            }

            String enriched = baseJson.substring(0, baseJson.length() - 1)
                    + ",\"monthlyCostTRY\":" + r.calculateMonthlyCostInTRY(rateProvider).toPlainString()
                    + ",\"cycle\":\"" + cycleCode + "\""
                    + ",\"date\":\"" + dateStr + "\""
                    + ",\"emailOrVendor\":\"" + emailOrVendor.replace("\"", "\\\"") + "\""
                    + ",\"active\":" + active
                    + ",\"discountPercent\":" + discount.toPlainString()
                    + "}";
            sb.append("  ").append(enriched);
            if (i < records.size() - 1) {
                sb.append(",");
            }
            sb.append("\n");
        }
        sb.append("]\n");
        try {
            Files.writeString(targetPath, sb.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new DataPersistenceException("JSON dışa aktarma hatası: " + e.getMessage(), e);
        }
    }

    /**
     * Dışa aktarılmış bir SubGuard CSV yedek dosyasından finansal kayıtları geri yükler.
     */
    public List<FinancialRecord> importFromCsv(Path sourcePath) {
        List<FinancialRecord> imported = new ArrayList<>();
        try {
            List<String> lines = Files.readAllLines(sourcePath, StandardCharsets.UTF_8);
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i).trim();
                if (line.isEmpty() || (i == 0 && line.toLowerCase( java.util.Locale.ROOT).startsWith("id,"))) {
                    continue;
                }
                List<String> cols = splitCsvRow(line);
                if (cols.size() < 6) {
                    continue;
                }
                String id = cols.get(0).trim();
                String title = cols.get(1).trim();
                String typeLabel = cols.get(2).trim();
                Category category = parseCategorySafe(cols.get(3).trim());
                BigDecimal amount = new BigDecimal(cols.get(4).trim());
                Currency currency = parseCurrencySafe(cols.get(5).trim());

                BillingCycle cycle = parseCycleFromCodeOrLabel(
                        cols.size() >= 8 ? cols.get(7).trim() : "", typeLabel);
                LocalDate date = cols.size() >= 9 ? parseDateSafe(cols.get(8).trim()) : LocalDate.now();
                String emailOrVendor = cols.size() >= 10 ? cols.get(9).trim() : "Belirtilmedi";
                boolean active = cols.size() < 11 || Boolean.parseBoolean(cols.get(10).trim());
                BigDecimal discount = cols.size() >= 12 ? parseBigDecimalSafe(cols.get(11).trim()) : BigDecimal.ZERO;

                imported.add(buildRecord(id, title, amount, currency, category, cycle, date, active, emailOrVendor, discount));
            }
        } catch (Exception e) {
            throw new DataPersistenceException("CSV yedek dosyası içe aktarılamadı: " + e.getMessage(), e);
        }
        return imported;
    }

    /**
     * Dışa aktarılmış bir SubGuard JSON yedek dosyasından finansal kayıtları geri yükler.
     */
    public List<FinancialRecord> importFromJson(Path sourcePath) {
        List<FinancialRecord> imported = new ArrayList<>();
        try {
            String content = Files.readString(sourcePath, StandardCharsets.UTF_8);
            Matcher objMatcher = Pattern.compile("\\{([^}]+)}").matcher(content);
            while (objMatcher.find()) {
                String body = objMatcher.group(1);
                String id = extractJsonString(body, "id", UUIDFromNow());
                String title = extractJsonString(body, "title", "");
                if (title.isBlank()) {
                    continue;
                }
                String typeLabel = extractJsonString(body, "type", "Aylık Abonelik");
                String cycleCode = extractJsonString(body, "cycle", "");
                Category category = parseCategorySafe(extractJsonString(body, "category", "OTHER"));
                Currency currency = parseCurrencySafe(extractJsonString(body, "currency", "TRY"));
                BigDecimal amount = parseBigDecimalSafe(extractJsonNumber(body, "amount", "0"));
                if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                LocalDate date = parseDateSafe(extractJsonString(body, "date", LocalDate.now().toString()));
                String emailOrVendor = extractJsonString(body, "emailOrVendor", "Belirtilmedi");
                boolean active = Boolean.parseBoolean(extractJsonNumber(body, "active", "true"));
                BigDecimal discount = parseBigDecimalSafe(extractJsonNumber(body, "discountPercent", "0"));
                BillingCycle cycle = parseCycleFromCodeOrLabel(cycleCode, typeLabel);

                imported.add(buildRecord(id, title, amount, currency, category, cycle, date, active, emailOrVendor, discount));
            }
        } catch (Exception e) {
            throw new DataPersistenceException("JSON yedek dosyası içe aktarılamadı: " + e.getMessage(), e);
        }
        return imported;
    }

    private FinancialRecord buildRecord(String id, String title, BigDecimal amount, Currency currency,
                                        Category category, BillingCycle cycle, LocalDate date,
                                        boolean active, String emailOrVendor, BigDecimal discount) {
        String safeId = (id == null || id.isBlank()) ? UUIDFromNow() : id;
        return switch (cycle) {
            case MONTHLY -> new MonthlySubscription(
                    safeId, title, amount, currency, category, LocalDate.now(), date, active, emailOrVendor);
            case ANNUAL -> new AnnualSubscription(
                    safeId, title, amount, currency, category, LocalDate.now(), date, active, emailOrVendor, discount);
            case ONE_TIME -> new OneTimeExpense(
                    safeId, title, amount, currency, category, LocalDate.now(), date, emailOrVendor);
        };
    }

    private static List<String> splitCsvRow(String line) {
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (ch == ',' && !inQuotes) {
                result.add(current.toString());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        result.add(current.toString());
        return result;
    }

    private static String extractJsonString(String objBody, String key, String defaultVal) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\"").matcher(objBody);
        if (m.find()) {
            return m.group(1).replace("\\\"", "\"");
        }
        return defaultVal;
    }

    private static String extractJsonNumber(String objBody, String key, String defaultVal) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*([^,\\s}]+)").matcher(objBody);
        if (m.find()) {
            return m.group(1).replace("\"", "").trim();
        }
        return defaultVal;
    }

    private static Category parseCategorySafe(String raw) {
        try {
            return Category.valueOf(raw.toUpperCase(java.util.Locale.ROOT));
        } catch (Exception e) {
            return Category.OTHER;
        }
    }

    private static Currency parseCurrencySafe(String raw) {
        try {
            return Currency.valueOf(raw.toUpperCase(java.util.Locale.ROOT));
        } catch (Exception e) {
            return Currency.TRY;
        }
    }

    private static BillingCycle parseCycleFromCodeOrLabel(String code, String label) {
        if (code != null && !code.isBlank()) {
            try {
                return BillingCycle.valueOf(code.toUpperCase(java.util.Locale.ROOT));
            } catch (Exception ignored) {
            }
        }
        String lower = label == null ? "" : label.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains("yıllık") || lower.contains("yillik") || lower.contains("annual")) {
            return BillingCycle.ANNUAL;
        }
        if (lower.contains("tek") || lower.contains("one")) {
            return BillingCycle.ONE_TIME;
        }
        return BillingCycle.MONTHLY;
    }

    private static LocalDate parseDateSafe(String raw) {
        try {
            return LocalDate.parse(raw);
        } catch (Exception e) {
            return LocalDate.now();
        }
    }

    private static BigDecimal parseBigDecimalSafe(String raw) {
        try {
            return new BigDecimal(raw);
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }

    private static String UUIDFromNow() {
        return java.util.UUID.randomUUID().toString().substring(0, 8);
    }
}
