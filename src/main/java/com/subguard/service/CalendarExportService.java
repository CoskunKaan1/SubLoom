package com.subguard.service;

import com.subguard.model.FinancialRecord;
import com.subguard.model.Subscription;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Aboneliklerin yaklaşan yenileme tarihlerini ve planlanan iptal takvimini
 * evrensel RFC 5545 iCalendar standardında (.ics) dışa aktaran servis.
 * Google Calendar, Apple Calendar, Microsoft Outlook ve Thunderbird ile tam uyumludur.
 */
public final class CalendarExportService {

    private static final DateTimeFormatter ICS_DATE = DateTimeFormatter.BASIC_ISO_DATE; // YYYYMMDD
    private static final String PROD_ID = "-//SubLoom//SubLoom Desktop v2.6//TR";

    private CalendarExportService() {
    }

    /**
     * Aktif abonelik koleksiyonunu RFC 5545 standart iCalendar (.ics) metnine dönüştürür.
     */
    public static String generateIcsCalendar(Collection<? extends FinancialRecord> records, LocalDate referenceDate) {
        LocalDate ref = referenceDate == null ? LocalDate.now() : referenceDate;
        StringBuilder sb = new StringBuilder();
        sb.append("BEGIN:VCALENDAR\r\n");
        sb.append("VERSION:2.0\r\n");
        sb.append("PRODID:").append(PROD_ID).append("\r\n");
        sb.append("CALSCALE:GREGORIAN\r\n");
        sb.append("METHOD:PUBLISH\r\n");
        sb.append("X-WR-CALNAME:SubLoom Abonelik ve Yenileme Takvimi\r\n");
        sb.append("X-WR-TIMEZONE:Europe/Istanbul\r\n");

        if (records != null) {
            for (FinancialRecord rec : records) {
                if (rec instanceof Subscription sub && sub.isActive()) {
                    appendSubscriptionEvents(sb, sub, ref);
                }
            }
        }

        sb.append("END:VCALENDAR\r\n");
        return sb.toString();
    }

    private static void appendSubscriptionEvents(StringBuilder sb, Subscription sub, LocalDate ref) {
        LocalDate nextRenewal = sub.getNextBillingDate(ref);
        int reminderDays = Math.max(1, sub.getReminderDaysBefore());

        // 1. Yaklaşan Yenileme Etkinliği
        sb.append("BEGIN:VEVENT\r\n");
        sb.append("UID:subloom-renewal-").append(sub.getId()).append("-").append(nextRenewal.format(ICS_DATE)).append("@subloom.app\r\n");
        sb.append("DTSTAMP:").append(LocalDate.now().format(ICS_DATE)).append("T000000Z\r\n");
        sb.append("DTSTART;VALUE=DATE:").append(nextRenewal.format(ICS_DATE)).append("\r\n");
        sb.append("DTEND;VALUE=DATE:").append(nextRenewal.plusDays(1).format(ICS_DATE)).append("\r\n");
        sb.append("SUMMARY:").append(escapeIcs("💳 [Yenileme] " + sub.getTitle())).append("\r\n");

        StringBuilder desc = new StringBuilder();
        desc.append("Abonelik: ").append(sub.getTitle()).append("\\n");
        desc.append("Tutar: ").append(sub.getBaseAmount().toPlainString()).append(" ").append(sub.getCurrency().name()).append("\\n");
        desc.append("Periyot: ").append(sub.getBillingCycle().getLabel()).append("\\n");
        desc.append("Departman: ").append(sub.getDepartment()).append("\\n");
        if (sub.isPricePerSeat()) {
            desc.append("Koltuk Başına Fiyatlandırma: Toplam ").append(sub.getLicenseTotalSeats()).append(" Lisans\\n");
        }
        if (sub.getAssignedMembers() != null && !sub.getAssignedMembers().isBlank()) {
            desc.append("Atanan Üyeler: ").append(sub.getAssignedMembers()).append("\\n");
        }
        sb.append("DESCRIPTION:").append(desc).append("\r\n");

        // VALARM Hatırlatıcı (Yenilemeden X gün önce)
        sb.append("BEGIN:VALARM\r\n");
        sb.append("TRIGGER:-P").append(reminderDays).append("D\r\n");
        sb.append("ACTION:DISPLAY\r\n");
        sb.append("DESCRIPTION:").append(escapeIcs(sub.getTitle() + " aboneliğiniz " + reminderDays + " gün sonra yenilenecektir.")).append("\r\n");
        sb.append("END:VALARM\r\n");
        sb.append("END:VEVENT\r\n");

        // 2. Planlanan İptal Etkinliği (Eğer aktif bir iptal planı varsa)
        if (sub.isCancellationPlanned() && sub.getPlannedCancellationDate() != null) {
            LocalDate cancelDate = sub.getPlannedCancellationDate();
            sb.append("BEGIN:VEVENT\r\n");
            sb.append("UID:subloom-cancel-").append(sub.getId()).append("-").append(cancelDate.format(ICS_DATE)).append("@subloom.app\r\n");
            sb.append("DTSTAMP:").append(LocalDate.now().format(ICS_DATE)).append("T000000Z\r\n");
            sb.append("DTSTART;VALUE=DATE:").append(cancelDate.format(ICS_DATE)).append("\r\n");
            sb.append("DTEND;VALUE=DATE:").append(cancelDate.plusDays(1).format(ICS_DATE)).append("\r\n");
            sb.append("SUMMARY:").append(escapeIcs("⚠️ [İptal Planı] " + sub.getTitle())).append("\r\n");

            StringBuilder cancelDesc = new StringBuilder();
            cancelDesc.append("İptal Edilecek Abonelik: ").append(sub.getTitle()).append("\\n");
            cancelDesc.append("Planlanan İptal Tarihi: ").append(cancelDate).append("\\n");
            if (sub.getCancellationReason() != null && !sub.getCancellationReason().isBlank()) {
                cancelDesc.append("İptal Nedeni: ").append(sub.getCancellationReason()).append("\\n");
            }
            sb.append("DESCRIPTION:").append(cancelDesc).append("\r\n");

            sb.append("BEGIN:VALARM\r\n");
            sb.append("TRIGGER:-P").append(reminderDays).append("D\r\n");
            sb.append("ACTION:DISPLAY\r\n");
            sb.append("DESCRIPTION:").append(escapeIcs("Hatırlatma: " + sub.getTitle() + " aboneliğini iptal etmeyi planlamıştınız.")).append("\r\n");
            sb.append("END:VALARM\r\n");
            sb.append("END:VEVENT\r\n");
        }
    }

    /**
     * Takvim verisini belirtilen hedef .ics dosyasına UTF-8 olarak kaydeder.
     */
    public static Path exportToFile(Collection<? extends FinancialRecord> records, Path destinationFile) throws IOException {
        Objects.requireNonNull(destinationFile, "destinationFile boş olamaz");
        if (destinationFile.getParent() != null) {
            Files.createDirectories(destinationFile.getParent());
        }
        String icsContent = generateIcsCalendar(records, LocalDate.now());
        Files.writeString(destinationFile, icsContent, StandardCharsets.UTF_8);
        return destinationFile;
    }

    private static String escapeIcs(String text) {
        if (text == null) return "";
        return text.replace("\\", "\\\\")
                .replace(";", "\\;")
                .replace(",", "\\,")
                .replace("\n", "\\n")
                .replace("\r", "");
    }
}
