package com.subguard.service;

import com.google.gson.*;
import com.subguard.exception.DataPersistenceException;
import com.subguard.model.*;
import com.subguard.model.Currency;
import com.subguard.model.ExecutiveReportData.IdleSeatSummary;
import com.subguard.model.ExecutiveReportData.PlannedCancellationItem;
import com.subguard.model.ExecutiveReportData.UpcomingRenewalItem;
import com.subguard.pattern.strategy.ExchangeRateProvider;
import com.subguard.service.BudgetAnalysisService.CurrencyExposureSummary;
import com.subguard.service.BudgetAnalysisService.DepartmentBudgetSummary;
import com.subguard.service.BudgetAnalysisService.PriceChangeAnalysis;
import com.subguard.util.I18n;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Sürüm 2 kayıpsız CSV/JSON finansal yedekleme ve Apache PDFBox tabanlı
 * Kurumsal Yönetici Özeti (Executive Summary) PDF rapor üretimi servisi.
 */
public class ReportExportService {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting()
            .setStrictness(Strictness.STRICT).create();
    private static final String[] KEYS = {"id", "title", "type", "category", "amount", "currency",
            "monthlyCostTRY", "cycle", "date", "emailOrVendor", "active", "discountPercent",
            "createdAt", "workspaceId", "department", "cancellationPlanned", "plannedCancellationDate",
            "cancellationReason", "reminderDaysBefore", "licenseTotalSeats", "licenseUsedSeats", "schemaVersion"};
    private static final String HEADER = "ID,Baslik,Tur,Kategori,OrijinalTutar,ParaBirimi,AylikTLKarsiligi,PeriyotKodu,Tarih,EpostaVeyaSatici,Aktif,IndirimYuzdesi,OlusturulmaTarihi,CalismaAlani,Departman,IptalPlanlandi,IptalTarihi,IptalNedeni,HatirlatmaGun,LisansToplam,LisansKullanilan,Surum";

    private static final String[] REGULAR_FONT_CANDIDATES = {
            "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
            "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf",
            "/usr/share/fonts/truetype/freefont/FreeSans.ttf",
            "C:/Windows/Fonts/segoeui.ttf",
            "C:/Windows/Fonts/arial.ttf",
            "/System/Library/Fonts/Supplemental/Arial.ttf"
    };

    private static final String[] BOLD_FONT_CANDIDATES = {
            "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
            "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf",
            "/usr/share/fonts/truetype/freefont/FreeSansBold.ttf",
            "C:/Windows/Fonts/segoeuib.ttf",
            "C:/Windows/Fonts/arialbd.ttf",
            "/System/Library/Fonts/Supplemental/Arial Bold.ttf"
    };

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

    public void exportToCsv(List<FinancialRecord> records, ExchangeRateProvider rates, Currency baseCurrency, Path path) {
        exportToCsv(records, rates, path);
    }

    public void exportToJson(List<FinancialRecord> records, ExchangeRateProvider rates, Path path) {
        JsonArray array = new JsonArray();
        records.forEach(record -> array.add(toJson(record, rates)));
        writeBackup(path, JSON.toJson(array));
    }

    public void exportToJson(List<FinancialRecord> records, ExchangeRateProvider rates, Currency baseCurrency, Path path) {
        exportToJson(records, rates, path);
    }

    public void exportToEncryptedBackup(List<FinancialRecord> records,
                                        ExchangeRateProvider rates,
                                        Path path,
                                        String passphrase) {
        JsonArray array = new JsonArray();
        records.forEach(record -> array.add(toJson(record, rates)));
        String jsonPayload = JSON.toJson(array);
        String encrypted = AccountSecurityService.encryptAesGcm(jsonPayload, passphrase);
        writeBackup(path, encrypted);
    }

    public List<FinancialRecord> importFromEncryptedBackup(Path path, String passphrase) {
        try {
            String encrypted = Files.readString(path, StandardCharsets.UTF_8);
            String decryptedJson = AccountSecurityService.decryptAesGcm(encrypted, passphrase);
            Path tempJson = Files.createTempFile("subloom_dec_", ".json");
            try {
                Files.writeString(tempJson, decryptedJson, StandardCharsets.UTF_8);
                return importFromJson(tempJson);
            } finally {
                Files.deleteIfExists(tempJson);
            }
        } catch (IOException e) {
            throw new DataPersistenceException("Şifreli yedek dosyası okunamadı: " + e.getMessage(), e);
        }
    }

    public static void exportExecutiveSummaryPdf(ExecutiveReportData data, File targetFile) {
        Objects.requireNonNull(targetFile, "Hedef dosya boş olamaz");
        new ReportExportService().exportExecutiveSummaryPdf(data, targetFile.toPath());
    }

    // ==================== KURUMSAL YÖNETİCİ ÖZETİ PDF RAPORU ====================

    public void exportExecutiveSummaryPdf(BudgetAnalysisService service,
                                          String companyName,
                                          String reportPeriod,
                                          Path targetPath) {
        Objects.requireNonNull(service, "BudgetAnalysisService boş olamaz");
        ExecutiveReportData data = service.buildExecutiveReportData(companyName, reportPeriod);
        exportExecutiveSummaryPdf(data, targetPath);
    }

    public void exportExecutiveSummaryPdf(ExecutiveReportData data, Path targetPath) {
        Objects.requireNonNull(data, "Rapor verisi boş olamaz");
        Objects.requireNonNull(targetPath, "Hedef dosya yolu boş olamaz");

        Path absoluteTarget = targetPath.toAbsolutePath().normalize();
        try {
            if (absoluteTarget.getParent() != null) {
                Files.createDirectories(absoluteTarget.getParent());
            }
        } catch (IOException e) {
            throw new DataPersistenceException("PDF rapor dizini oluşturulamadı: " + e.getMessage(), e);
        }

        try (PDDocument doc = new PDDocument()) {
            PDFont regularFont = loadFontWithFallback(doc, REGULAR_FONT_CANDIDATES, PDType1Font.HELVETICA);
            PDFont boldFont = loadFontWithFallback(doc, BOLD_FONT_CANDIDATES, PDType1Font.HELVETICA_BOLD);

            PdfReportLayout layout = new PdfReportLayout(doc, regularFont, boldFont, data);
            layout.render();
            doc.save(absoluteTarget.toFile());
        } catch (IOException e) {
            throw new DataPersistenceException("Kurumsal Yönetici Özeti PDF raporu oluşturulamadı: " + e.getMessage(), e);
        }
    }

    private static PDFont loadFontWithFallback(PDDocument doc, String[] candidates, PDFont fallback) {
        for (String candidate : candidates) {
            File f = new File(candidate);
            if (f.isFile() && f.canRead()) {
                try {
                    return PDType0Font.load(doc, f);
                } catch (IOException ignored) {
                }
            }
        }
        return fallback;
    }

    private static final class PdfReportLayout {
        private static final float PAGE_WIDTH = PDRectangle.A4.getWidth();
        private static final float PAGE_HEIGHT = PDRectangle.A4.getHeight();
        private static final float MARGIN_X = 40f;
        private static final float TOP_Y = PAGE_HEIGHT - 42f;
        private static final float BOTTOM_Y = 48f;
        private static final float CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2);

        private final PDDocument doc;
        private final PDFont regular;
        private final PDFont bold;
        private final ExecutiveReportData data;
        private final List<PDPageContentStream> openStreams = new ArrayList<>();
        private PDPageContentStream currentStream;
        private float y;

        PdfReportLayout(PDDocument doc, PDFont regular, PDFont bold, ExecutiveReportData data) {
            this.doc = doc;
            this.regular = regular;
            this.bold = bold;
            this.data = data;
        }

        void render() throws IOException {
            try {
                startNewPage(true);
                renderKpiGrid();
                renderDepartmentBudgetsSection();
                renderRiskAndCurrencySection();
                renderPriceIncreasesAndRenewalsSection();
                renderIdleSeatsSection();
            } finally {
                for (PDPageContentStream s : openStreams) {
                    try {
                        s.close();
                    } catch (IOException ignored) {
                    }
                }
                stampPageFooters();
            }
        }

        private void startNewPage(boolean firstPage) throws IOException {
            if (currentStream != null) {
                currentStream.close();
                openStreams.remove(currentStream);
            }
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            currentStream = new PDPageContentStream(doc, page);
            openStreams.add(currentStream);
            y = TOP_Y;

            if (firstPage) {
                // Kurumsal Başlık Bandı
                currentStream.setNonStrokingColor(new java.awt.Color(19, 28, 46));
                currentStream.addRect(MARGIN_X, y - 54f, CONTENT_WIDTH, 58f);
                currentStream.fill();

                drawText(bold, 15f, MARGIN_X + 14f, y - 20f, 248, 250, 252,
                        "SUBLOOM — KURUMSAL YÖNETİCİ ÖZETİ RAPORU");
                drawText(regular, 9.5f, MARGIN_X + 14f, y - 38f, 203, 213, 225,
                        String.format("Şirket: %s   |   Dönem: %s   |   Tarih: %s   |   Baz Para Birimi: %s (%s)",
                                truncate(data.companyName(), 34),
                                data.reportPeriod(),
                                I18n.formatDate(data.generatedDate()),
                                data.baseCurrency().name(),
                                safeCurrencySymbol(data.baseCurrency())));
                y -= 72f;
            } else {
                drawText(bold, 10.5f, MARGIN_X, y - 10f, 30, 41, 59,
                        "SUBLOOM — Kurumsal Yönetici Özeti (" + data.companyName() + " • " + data.reportPeriod() + ")");
                drawLine(MARGIN_X, y - 16f, MARGIN_X + CONTENT_WIDTH, y - 16f, 203, 213, 225);
                y -= 30f;
            }
        }

        private void ensureSpace(float requiredHeight) throws IOException {
            if (y - requiredHeight < BOTTOM_Y) {
                startNewPage(false);
            }
        }

        private void renderKpiGrid() throws IOException {
            ensureSpace(64f);
            float gap = 10f;
            float boxWidth = (CONTENT_WIDTH - gap * 3) / 4f;
            float boxHeight = 48f;

            Currency base = data.baseCurrency();
            drawKpiBox(MARGIN_X, y - boxHeight, boxWidth, boxHeight,
                    "AYLIK TOPLAM GİDER",
                    formatMoney(data.totalMonthlyCost(), base),
                    "Aktif Abonelik: " + data.activeSubscriptionCount());

            drawKpiBox(MARGIN_X + (boxWidth + gap), y - boxHeight, boxWidth, boxHeight,
                    "YILLIK TAHMİNİ GİDER",
                    formatMoney(data.totalAnnualCost(), base),
                    "12 Aylık Projeksiyon");

            String budgetSub = data.remainingCompanyBudget().compareTo(BigDecimal.ZERO) >= 0
                    ? "Kalan: " + formatMoney(data.remainingCompanyBudget(), base)
                    : "Aşım: " + formatMoney(data.remainingCompanyBudget().abs(), base);
            drawKpiBox(MARGIN_X + (boxWidth + gap) * 2, y - boxHeight, boxWidth, boxHeight,
                    "KURUMSAL BÜTÇE LİMİTİ",
                    formatMoney(data.companyBudgetLimit(), base),
                    budgetSub);

            drawKpiBox(MARGIN_X + (boxWidth + gap) * 3, y - boxHeight, boxWidth, boxHeight,
                    "YENİLEME & İPTAL PLANI",
                    data.upcomingRenewals().size() + " Yenileme / " + data.plannedCancellations().size() + " İptal",
                    "Önümüzdeki 30 Gün");

            y -= (boxHeight + 18f);
        }

        private void drawKpiBox(float x, float bottomY, float w, float h,
                                String title, String value, String sub) throws IOException {
            currentStream.setNonStrokingColor(new java.awt.Color(241, 245, 249));
            currentStream.addRect(x, bottomY, w, h);
            currentStream.fill();

            drawText(bold, 7.5f, x + 8f, bottomY + h - 13f, 71, 85, 105, title);
            drawText(bold, 11f, x + 8f, bottomY + h - 28f, 15, 23, 42, truncate(value, 22));
            drawText(regular, 8f, x + 8f, bottomY + 7f, 100, 116, 139, truncate(sub, 26));
        }

        private void renderDepartmentBudgetsSection() throws IOException {
            ensureSpace(55f);
            drawSectionHeader("1. DEPARTMAN MALİYETLERİ VE BÜTÇE KULLANIM DURUMU");

            List<DepartmentBudgetSummary> depts = data.departmentSummaries();
            if (depts.isEmpty()) {
                drawText(regular, 9f, MARGIN_X + 4f, y - 12f, 100, 116, 139,
                        "Henüz aktif departman harcaması veya tanımlı departman bütçesi bulunmuyor.");
                y -= 24f;
                return;
            }

            // Tablo Başlığı
            float rowH = 16f;
            currentStream.setNonStrokingColor(new java.awt.Color(226, 232, 240));
            currentStream.addRect(MARGIN_X, y - rowH, CONTENT_WIDTH, rowH);
            currentStream.fill();

            drawText(bold, 8.5f, MARGIN_X + 6f, y - 11.5f, 30, 41, 59, "Departman");
            drawText(bold, 8.5f, MARGIN_X + 150f, y - 11.5f, 30, 41, 59, "Aylık Gider");
            drawText(bold, 8.5f, MARGIN_X + 250f, y - 11.5f, 30, 41, 59, "Bütçe Limiti");
            drawText(bold, 8.5f, MARGIN_X + 350f, y - 11.5f, 30, 41, 59, "Kullanım %");
            drawText(bold, 8.5f, MARGIN_X + 425f, y - 11.5f, 30, 41, 59, "Durum / Aşım");
            y -= rowH;

            for (DepartmentBudgetSummary d : depts) {
                ensureSpace(rowH + 4f);
                drawLine(MARGIN_X, y - rowH, MARGIN_X + CONTENT_WIDTH, y - rowH, 226, 232, 240);
                Currency c = d.currency();
                String limitText = d.status() == BudgetAnalysisService.DepartmentBudgetStatus.UNSET
                        ? "Tanımlanmadı"
                        : formatMoney(d.monthlyBudgetLimit(), c);
                String usageText = d.status() == BudgetAnalysisService.DepartmentBudgetStatus.UNSET
                        ? "—"
                        : "%" + d.usagePercent().toPlainString();
                String statusText = switch (d.status()) {
                    case NORMAL -> "Normal (Kalan: " + formatMoney(d.remainingBudget(), c) + ")";
                    case WARNING -> "Uyarı — Limite Yakın";
                    case EXCEEDED -> "AŞIM: +" + formatMoney(d.exceededAmount(), c);
                    case UNSET, UNCONFIGURED -> "Limit Yok";
                };

                drawText(regular, 8.5f, MARGIN_X + 6f, y - 11.5f, 15, 23, 42, truncate(d.department(), 24));
                drawText(regular, 8.5f, MARGIN_X + 150f, y - 11.5f, 15, 23, 42, formatMoney(d.monthlySpend(), c));
                drawText(regular, 8.5f, MARGIN_X + 250f, y - 11.5f, 15, 23, 42, limitText);
                drawText(regular, 8.5f, MARGIN_X + 350f, y - 11.5f, 15, 23, 42, usageText);
                drawText(bold, 8.5f, MARGIN_X + 425f, y - 11.5f,
                        d.status() == BudgetAnalysisService.DepartmentBudgetStatus.EXCEEDED ? 190 : 51,
                        d.status() == BudgetAnalysisService.DepartmentBudgetStatus.EXCEEDED ? 18 : 65,
                        d.status() == BudgetAnalysisService.DepartmentBudgetStatus.EXCEEDED ? 60 : 85,
                        truncate(statusText, 24));
                y -= rowH;
            }
            y -= 14f;
        }

        private void renderRiskAndCurrencySection() throws IOException {
            ensureSpace(55f);
            drawSectionHeader("2. KUR RİSKİ VE DÖVİZ YÜKÜMLÜLÜK DAĞILIMI");

            CurrencyExposureSummary fx = data.currencyExposure();
            Currency base = data.baseCurrency();
            if (fx == null || fx.convertedMonthlyAmountsInBaseCurrency().isEmpty()) {
                drawText(regular, 9f, MARGIN_X + 4f, y - 12f, 100, 116, 139,
                        "Aktif döviz veya kur maruziyeti verisi bulunmuyor.");
                y -= 24f;
                return;
            }

            String summaryLine = String.format(
                    "Toplam Yabancı Para Yükümlülüğü (%s dışı): %s (Toplam giderin %%%s'i)",
                    base.name(),
                    formatMoney(fx.foreignCurrencyTotalInBaseCurrency(), base),
                    fx.foreignCurrencySharePercent().toPlainString()
            );
            drawText(bold, 9f, MARGIN_X + 4f, y - 12f, 30, 41, 59, summaryLine);
            y -= 18f;

            for (Map.Entry<Currency, BigDecimal> entry : fx.convertedMonthlyAmountsInBaseCurrency().entrySet()) {
                ensureSpace(15f);
                Currency cur = entry.getKey();
                BigDecimal convertedVal = entry.getValue();
                BigDecimal origVal = fx.originalMonthlyAmounts().getOrDefault(cur, BigDecimal.ZERO);
                BigDecimal sharePct = fx.sharePercentByCurrency().getOrDefault(cur, BigDecimal.ZERO);

                String line = cur == base
                        ? String.format("• %s kaynaklı aylık yükümlülük: %s (Pay: %%%s)",
                        cur.name(), formatMoney(origVal, cur), sharePct.toPlainString())
                        : String.format("• %s kaynaklı aylık yükümlülük: %s   |   %s karşılığı: %s (Pay: %%%s)",
                        cur.name(), formatMoney(origVal, cur),
                        base.name(), formatMoney(convertedVal, base), sharePct.toPlainString());
                drawText(regular, 8.5f, MARGIN_X + 8f, y - 10f, 15, 23, 42, line);
                y -= 14f;
            }
            y -= 10f;
        }

        private void renderPriceIncreasesAndRenewalsSection() throws IOException {
            ensureSpace(55f);
            drawSectionHeader("3. ÖNEMLİ FİYAT ARTIŞLARI VE YAKLAŞAN YENİLEMELER");

            List<PriceChangeAnalysis> alerts = data.priceIncreaseAlerts();
            if (alerts.isEmpty()) {
                drawText(regular, 8.5f, MARGIN_X + 4f, y - 11f, 100, 116, 139,
                        "• Eşik (%" + BudgetAnalysisService.PRICE_INCREASE_WARNING_THRESHOLD.toPlainString()
                                + ") üzerinde önemli abonelik fiyat artışı tespit edilmedi.");
                y -= 16f;
            } else {
                for (PriceChangeAnalysis alert : alerts) {
                    ensureSpace(15f);
                    String line = String.format(
                            "• FİYAT ARTIŞI: %s — %s -> %s (+%%%s artış, Tarih: %s)",
                            truncate(alert.subscriptionTitle(), 28),
                            formatMoney(alert.previousPrice(), alert.currency()),
                            formatMoney(alert.currentPrice(), alert.currency()),
                            alert.latestChangePercent().toPlainString(),
                            I18n.formatDate(alert.lastEffectiveDate())
                    );
                    drawText(bold, 8.5f, MARGIN_X + 6f, y - 10f, 180, 83, 9, line);
                    y -= 14f;
                }
            }

            List<UpcomingRenewalItem> renewals = data.upcomingRenewals();
            if (!renewals.isEmpty()) {
                int limit = Math.min(5, renewals.size());
                for (int i = 0; i < limit; i++) {
                    ensureSpace(15f);
                    UpcomingRenewalItem item = renewals.get(i);
                    String line = String.format(
                            "• Yaklaşan Yenileme: %s (%s) — Tarih: %s (%d gün) — %s (%s karşılığı: %s)",
                            truncate(item.title(), 24),
                            item.department(),
                            I18n.formatDate(item.renewalDate()),
                            item.daysRemaining(),
                            formatMoney(item.originalAmount(), item.originalCurrency()),
                            data.baseCurrency().name(),
                            formatMoney(item.monthlyCostInBaseCurrency(), data.baseCurrency())
                    );
                    drawText(regular, 8.5f, MARGIN_X + 6f, y - 10f, 15, 23, 42, line);
                    y -= 14f;
                }
            }

            List<PlannedCancellationItem> cancellations = data.plannedCancellations();
            for (PlannedCancellationItem cancel : cancellations) {
                ensureSpace(15f);
                String line = String.format(
                        "• Planlı İptal: %s (%s) — Hedef Tarih: %s — Aylık Etki: %s",
                        truncate(cancel.title(), 26),
                        cancel.department(),
                        I18n.formatDate(cancel.targetCancellationDate()),
                        formatMoney(cancel.monthlyCostInBaseCurrency(), data.baseCurrency())
                );
                drawText(regular, 8.5f, MARGIN_X + 6f, y - 10f, 71, 85, 105, line);
                y -= 14f;
            }
            y -= 8f;
        }

        private void renderIdleSeatsSection() throws IOException {
            ensureSpace(48f);
            drawSectionHeader("4. LİSANS KOLTUK KAPASİTESİ VE ATIL MALİYET ANALİZİ");

            IdleSeatSummary idle = data.idleSeatSummary();
            if (idle == null || !idle.seatDataAvailable()) {
                drawText(regular, 8.5f, MARGIN_X + 4f, y - 12f, 100, 116, 139,
                        "Veri mevcut değil (Aktif lisans koltuk kaydı bulunmuyor).");
                y -= 20f;
                return;
            }

            String line = String.format(
                    "Satın Alınan Koltuk: %d   |   Kullanılan Koltuk: %d   |   Atıl (Boşta) Koltuk: %d   |   Tahmini Aylık Atıl Maliyet: %s",
                    idle.totalPurchasedSeats(),
                    idle.totalUsedSeats(),
                    idle.idleSeats(),
                    formatMoney(idle.estimatedMonthlyIdleCostInBaseCurrency(), data.baseCurrency())
            );
            drawText(bold, 9f, MARGIN_X + 4f, y - 12f, 15, 23, 42, line);
            y -= 22f;
        }

        private void drawSectionHeader(String title) throws IOException {
            currentStream.setNonStrokingColor(new java.awt.Color(241, 245, 249));
            currentStream.addRect(MARGIN_X, y - 18f, CONTENT_WIDTH, 18f);
            currentStream.fill();
            drawText(bold, 9.5f, MARGIN_X + 6f, y - 13f, 30, 41, 59, title);
            y -= 22f;
        }

        private void drawLine(float x1, float y1, float x2, float y2, int r, int g, int b) throws IOException {
            currentStream.setStrokingColor(new java.awt.Color(r, g, b));
            currentStream.setLineWidth(0.6f);
            currentStream.moveTo(x1, y1);
            currentStream.lineTo(x2, y2);
            currentStream.stroke();
        }

        private void drawText(PDFont font, float size, float x, float yPos, int r, int g, int b, String rawText) throws IOException {
            if (rawText == null || rawText.isEmpty()) return;
            String safe = sanitizeForFont(font, rawText);
            currentStream.beginText();
            currentStream.setFont(font, size);
            currentStream.setNonStrokingColor(new java.awt.Color(r, g, b));
            currentStream.newLineAtOffset(x, yPos);
            currentStream.showText(safe);
            currentStream.endText();
        }

        private void stampPageFooters() throws IOException {
            int totalPages = doc.getNumberOfPages();
            for (int i = 0; i < totalPages; i++) {
                PDPage page = doc.getPage(i);
                try (PDPageContentStream footerStream = new PDPageContentStream(
                        doc, page, PDPageContentStream.AppendMode.APPEND, true, true)) {
                    footerStream.setStrokingColor(226, 232, 240);
                    footerStream.setLineWidth(0.6f);
                    footerStream.moveTo(MARGIN_X, 34f);
                    footerStream.lineTo(MARGIN_X + CONTENT_WIDTH, 34f);
                    footerStream.stroke();

                    String footerLeft = sanitizeForFont(regular,
                            "SubLoom Kurumsal Raporlama • Baz Para Birimi: " + data.baseCurrency().name());
                    String footerRight = sanitizeForFont(regular,
                            "Sayfa " + (i + 1) + " / " + totalPages);

                    footerStream.beginText();
                    footerStream.setFont(regular, 8f);
                    footerStream.setNonStrokingColor(100, 116, 139);
                    footerStream.newLineAtOffset(MARGIN_X, 22f);
                    footerStream.showText(footerLeft);
                    footerStream.endText();

                    footerStream.beginText();
                    footerStream.setFont(regular, 8f);
                    footerStream.setNonStrokingColor(100, 116, 139);
                    footerStream.newLineAtOffset(MARGIN_X + CONTENT_WIDTH - 55f, 22f);
                    footerStream.showText(footerRight);
                    footerStream.endText();
                }
            }
        }

        private String formatMoney(BigDecimal amount, Currency currency) {
            Currency c = currency == null ? data.baseCurrency() : currency;
            return I18n.formatAmount(amount, safeCurrencySymbol(c));
        }

        private String safeCurrencySymbol(Currency c) {
            if (c == null) return "";
            String sym = c.getSymbol();
            try {
                regular.encode(sym);
                return sym;
            } catch (Exception e) {
                return c.name();
            }
        }

        private static String sanitizeForFont(PDFont font, String input) {
            StringBuilder sb = new StringBuilder(input.length());
            for (int i = 0; i < input.length(); i++) {
                char ch = input.charAt(i);
                if (ch == '\n' || ch == '\r' || ch == '\t') {
                    sb.append(' ');
                    continue;
                }
                String s = String.valueOf(ch);
                try {
                    font.encode(s);
                    sb.append(ch);
                } catch (Exception notSupported) {
                    String fallback = transliterateChar(ch);
                    try {
                        font.encode(fallback);
                        sb.append(fallback);
                    } catch (Exception ignored) {
                        sb.append('?');
                    }
                }
            }
            return sb.toString();
        }

        private static String transliterateChar(char ch) {
            return switch (ch) {
                case '₺' -> "TL";
                case '₽' -> "RUB";
                case '﷼' -> "SAR";
                case 'ğ' -> "g";
                case 'Ğ' -> "G";
                case 'ı' -> "i";
                case 'İ' -> "I";
                case 'ş' -> "s";
                case 'Ş' -> "S";
                case 'ç' -> "c";
                case 'Ç' -> "C";
                case 'ö' -> "o";
                case 'Ö' -> "O";
                case 'ü' -> "u";
                case 'Ü' -> "U";
                case '•', '—', '–' -> "-";
                default -> "?";
            };
        }

        private static String truncate(String s, int maxLen) {
            if (s == null) return "";
            return s.length() <= maxLen ? s : s.substring(0, maxLen - 1) + "…";
        }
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
        o.addProperty("vatRate", record.getVatRate().toPlainString());
        o.addProperty("reverseChargeVat", record.isReverseChargeVat());
        o.addProperty("withholdingRate", record.getWithholdingRate().toPlainString());
        o.addProperty("pricePerSeat", record.isPricePerSeat());
        o.addProperty("vendorTaxId", record.getVendorTaxId());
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
        String email = value(o, "emailOrVendor", "");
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
        if (o.has("vatRate")) {
            try { record.setVatRate(new BigDecimal(o.get("vatRate").getAsString())); } catch (Exception ignored) {}
        }
        if (o.has("reverseChargeVat")) {
            try { record.setReverseChargeVat(o.get("reverseChargeVat").getAsBoolean()); } catch (Exception ignored) {}
        }
        if (o.has("withholdingRate")) {
            try { record.setWithholdingRate(new BigDecimal(o.get("withholdingRate").getAsString())); } catch (Exception ignored) {}
        }
        if (o.has("pricePerSeat")) {
            try { record.setPricePerSeat(o.get("pricePerSeat").getAsBoolean()); } catch (Exception ignored) {}
        }
        if (o.has("vendorTaxId")) {
            try { record.setVendorTaxId(o.get("vendorTaxId").getAsString()); } catch (Exception ignored) {}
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
