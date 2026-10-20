package com.subguard.service;

import com.google.gson.*;
import com.subguard.exception.DataPersistenceException;
import com.subguard.model.*;
import com.subguard.pattern.strategy.ExchangeRateProvider;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Versioned, lossless financial-record backups; reads legacy CSV and JSON backups too. */
public class ReportExportService {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting()
            .setStrictness(Strictness.STRICT).create();
    private static final String[] KEYS = {"id", "title", "type", "category", "amount", "currency",
            "monthlyCostTRY", "cycle", "date", "emailOrVendor", "active", "discountPercent",
            "createdAt", "workspaceId", "department", "cancellationPlanned", "plannedCancellationDate",
            "cancellationReason", "reminderDaysBefore", "licenseTotalSeats", "licenseUsedSeats", "schemaVersion"};
    private static final String HEADER = "ID,Baslik,Tur,Kategori,OrijinalTutar,ParaBirimi,AylikTLKarsiligi,PeriyotKodu,Tarih,EpostaVeyaSatici,Aktif,IndirimYuzdesi,OlusturulmaTarihi,CalismaAlani,Departman,IptalPlanlandi,IptalTarihi,IptalNedeni,HatirlatmaGun,LisansToplam,LisansKullanilan,Surum";

    public void exportToCsv(List<FinancialRecord> records, ExchangeRateProvider rates, Path path) {
        StringBuilder csv = new StringBuilder(HEADER).append('\n');
        for (FinancialRecord record : records) {
            JsonObject object = toJson(record, rates);
            for (int i = 0; i < KEYS.length; i++) {
                if (i > 0) csv.append(',');
                csv.append('"').append(object.get(KEYS[i]).getAsString().replace("\"", "\"\""))
                        .append('"');
            }
            csv.append('\n');
        }
        writeBackup(path, csv.toString());
    }

    public void exportToJson(List<FinancialRecord> records, ExchangeRateProvider rates, Path path) {
        JsonArray array = new JsonArray();
        records.forEach(record -> array.add(toJson(record, rates)));
        writeBackup(path, JSON.toJson(array));
    }

    private JsonObject toJson(FinancialRecord record, ExchangeRateProvider rates) {
        JsonObject o = new JsonObject();
        o.addProperty("schemaVersion", 2);
        o.addProperty("id", record.getId());
        o.addProperty("title", record.getTitle());
        o.addProperty("type", record.getRecordTypeLabel());
        o.addProperty("category", record.getCategory().name());
        o.addProperty("amount", record.getBaseAmount());
        o.addProperty("currency", record.getCurrency().name());
        o.addProperty("monthlyCostTRY", record.calculateMonthlyCostInTRY(rates));
        o.addProperty("createdAt", record.getCreatedAt().toString());
        o.addProperty("workspaceId", record.getWorkspaceId());
        o.addProperty("department", record.getDepartment());
        Subscription sub = record instanceof Subscription s ? s : null;
        o.addProperty("cycle", sub == null ? "ONE_TIME" : sub.getBillingCycle().name());
        o.addProperty("date", (sub == null ? ((OneTimeExpense) record).getPurchaseDate()
                : sub.getBillingStartDate()).toString());
        o.addProperty("emailOrVendor", sub == null ? ((OneTimeExpense) record).getVendor() : sub.getAssociatedEmail());
        o.addProperty("active", sub == null || sub.isActive());
        o.addProperty("discountPercent", record instanceof AnnualSubscription a ? a.getDiscountPercent() : BigDecimal.ZERO);
        o.addProperty("cancellationPlanned", sub != null && sub.isCancellationPlanned());
        o.addProperty("plannedCancellationDate", sub == null || sub.getPlannedCancellationDate() == null
                ? "" : sub.getPlannedCancellationDate().toString());
        o.addProperty("cancellationReason", sub == null ? "" : sub.getCancellationReason());
        o.addProperty("reminderDaysBefore", sub == null ? 3 : sub.getReminderDaysBefore());
        o.addProperty("licenseTotalSeats", sub == null ? 1 : sub.getLicenseTotalSeats());
        o.addProperty("licenseUsedSeats", sub == null ? 1 : sub.getLicenseUsedSeats());
        return o;
    }

    public List<FinancialRecord> importFromJson(Path path) {
        try {
            JsonElement root = JSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), JsonElement.class);
            if (root == null || !root.isJsonArray()) throw new IllegalArgumentException("JSON dizi olmalıdır.");
            List<FinancialRecord> result = new ArrayList<>();
            for (JsonElement item : root.getAsJsonArray()) result.add(fromJson(item.getAsJsonObject()));
            validateUniqueIds(result);
            return result;
        } catch (Exception e) {
            throw new DataPersistenceException("JSON yedek dosyası içe aktarılamadı: " + e.getMessage(), e);
        }
    }

    public List<FinancialRecord> importFromCsv(Path path) {
        try {
            String content = Files.readString(path, StandardCharsets.UTF_8);
            if (content.startsWith("\uFEFF")) content = content.substring(1);
            List<List<String>> rows = parseCsv(content);
            List<FinancialRecord> result = new ArrayList<>();
            for (int index = 0; index < rows.size(); index++) {
                List<String> row = rows.get(index);
                if (index == 0 && row.get(0).equalsIgnoreCase("ID")) continue;
                if (row.size() < 6 || row.size() > KEYS.length) {
                    throw new IllegalArgumentException("Geçersiz CSV sütun sayısı, kayıt: " + (index + 1));
                }
                JsonObject object = new JsonObject();
                for (int i = 0; i < row.size(); i++) object.addProperty(KEYS[i], row.get(i));
                result.add(fromJson(object));
            }
            validateUniqueIds(result);
            return result;
        } catch (Exception e) {
            throw new DataPersistenceException("CSV yedek dosyası içe aktarılamadı: " + e.getMessage(), e);
        }
    }

    private FinancialRecord fromJson(JsonObject o) {
        int version = integer(o, "schemaVersion", 1);
        if (version < 1 || version > 2) throw new IllegalArgumentException("Desteklenmeyen yedek sürümü: " + version);
        if (version == 2) {
            for (String key : KEYS) {
                if (!o.has(key) || o.get(key).isJsonNull()) throw new IllegalArgumentException("Eksik alan: " + key);
            }
        }
        String id = value(o, "id", UUID.randomUUID().toString());
        if (id.isBlank()) throw new IllegalArgumentException("Boş kayıt ID.");
        String title = value(o, "title", "");
        BigDecimal amount = new BigDecimal(value(o, "amount", "0"));
        Currency currency = Currency.valueOf(value(o, "currency", "TRY"));
        Category category = Category.valueOf(value(o, "category", "OTHER"));
        String cycleValue = value(o, "cycle", "");
        BillingCycle cycle = cycleValue.isBlank() ? legacyCycle(value(o, "type", "")) : BillingCycle.valueOf(cycleValue);
        LocalDate date = LocalDate.parse(value(o, "date", LocalDate.now().toString()));
        LocalDate created = LocalDate.parse(value(o, "createdAt", date.toString()));
        String email = value(o, "emailOrVendor", "Belirtilmedi");
        boolean active = bool(o, "active", true);
        BigDecimal discount = new BigDecimal(value(o, "discountPercent", "0"));
        if (discount.signum() < 0 || discount.compareTo(new BigDecimal("100")) >= 0) {
            throw new IllegalArgumentException("Geçersiz indirim oranı.");
        }
        FinancialRecord record = switch (cycle) {
            case MONTHLY -> new MonthlySubscription(id, title, amount, currency, category, created, date, active, email);
            case ANNUAL -> new AnnualSubscription(id, title, amount, currency, category, created, date, active, email, discount);
            case ONE_TIME -> new OneTimeExpense(id, title, amount, currency, category, created, date, email);
        };
        record.setWorkspaceId(value(o, "workspaceId", "default"));
        record.setDepartment(value(o, "department", "Genel"));
        if (record instanceof Subscription sub) {
            sub.setCancellationPlanned(bool(o, "cancellationPlanned", false));
            String cancellationDate = value(o, "plannedCancellationDate", "");
            sub.setPlannedCancellationDate(cancellationDate.isBlank() ? null : LocalDate.parse(cancellationDate));
            sub.setCancellationReason(value(o, "cancellationReason", ""));
            int days = integer(o, "reminderDaysBefore", 3);
            int total = integer(o, "licenseTotalSeats", 1);
            int used = integer(o, "licenseUsedSeats", 1);
            if (days < 0 || days > 60 || total < 1 || used < 0 || used > total) {
                throw new IllegalArgumentException("Geçersiz hatırlatıcı veya lisans bilgisi.");
            }
            sub.setReminderDaysBefore(days);
            sub.setLicenseTotalSeats(total);
            sub.setLicenseUsedSeats(used);
        }
        return record;
    }

    private static String value(JsonObject o, String key, String fallback) {
        return !o.has(key) || o.get(key).isJsonNull() ? fallback : o.get(key).getAsString();
    }

    private static int integer(JsonObject o, String key, int fallback) {
        return Integer.parseInt(value(o, key, Integer.toString(fallback)));
    }

    private static boolean bool(JsonObject o, String key, boolean fallback) {
        String raw = value(o, key, Boolean.toString(fallback));
        if (!raw.equalsIgnoreCase("true") && !raw.equalsIgnoreCase("false")) {
            throw new IllegalArgumentException("Geçersiz boolean alanı: " + key);
        }
        return Boolean.parseBoolean(raw);
    }

    private static BillingCycle legacyCycle(String label) {
        String lower = label.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains("yıllık") || lower.contains("yillik") || lower.contains("annual")) return BillingCycle.ANNUAL;
        if (lower.contains("tek") || lower.contains("one")) return BillingCycle.ONE_TIME;
        return BillingCycle.MONTHLY;
    }

    private static void validateUniqueIds(List<FinancialRecord> records) {
        var ids = new java.util.HashSet<String>();
        for (FinancialRecord record : records) {
            if (!ids.add(record.getId())) throw new IllegalArgumentException("Yinelenen kayıt ID: " + record.getId());
        }
    }

    /** RFC-style quoted fields, including embedded newlines, commas and doubled quotes. */
    private static List<List<String>> parseCsv(String text) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        boolean closedQuote = false;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (quoted) {
                if (ch == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') { field.append('"'); i++; }
                    else { quoted = false; closedQuote = true; }
                } else field.append(ch);
            } else if (ch == ',' || ch == '\n' || ch == '\r') {
                row.add(field.toString()); field.setLength(0); closedQuote = false;
                if (ch != ',') {
                    if (!(row.size() == 1 && row.get(0).isBlank())) rows.add(row);
                    row = new ArrayList<>();
                    if (ch == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') i++;
                }
            } else if (ch == '"' && field.length() == 0 && !closedQuote) {
                quoted = true;
            } else {
                if (closedQuote || ch == '"') throw new IllegalArgumentException("Geçersiz CSV tırnakları.");
                field.append(ch);
            }
        }
        if (quoted) throw new IllegalArgumentException("Kapatılmamış CSV tırnağı.");
        if (!row.isEmpty() || field.length() > 0 || closedQuote) {
            row.add(field.toString()); rows.add(row);
        }
        return rows;
    }

    private static void writeBackup(Path path, String content) {
        Path temporary = null;
        try {
            Path target = path.toAbsolutePath();
            temporary = Files.createTempFile(target.getParent(), ".subguard-backup-", ".tmp");
            Files.writeString(temporary, content, StandardCharsets.UTF_8);
            try { Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException e) { Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING); }
        } catch (Exception e) {
            throw new DataPersistenceException("Yedek dosyası yazılamadı: " + e.getMessage(), e);
        } finally {
            if (temporary != null) {
                try { Files.deleteIfExists(temporary); } catch (java.io.IOException ignored) { }
            }
        }
    }
}
