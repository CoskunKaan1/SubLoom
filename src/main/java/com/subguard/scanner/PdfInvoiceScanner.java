package com.subguard.scanner;

import com.subguard.model.BillingCycle;
import com.subguard.model.Category;
import com.subguard.model.Currency;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.text.PDFTextStripper;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Strategy Deseni (PDF Modu): Apache PDFBox kullanarak .pdf formatındaki e-fatura
 * veya kredi kartı ekstresi dosyalarından dijital abonelikleri otomatik yakalayan sınıf.
 */
public class PdfInvoiceScanner implements InvoiceScanner {

    public static final String DEMO_PDF_FILENAME = "ornek_banka_ekstresi_ve_fatura.pdf";

    private static final Pattern DATE_PATTERN = Pattern.compile(
            "(\\d{4}-\\d{2}-\\d{2}|\\d{2}\\.\\d{2}\\.\\d{4}|\\d{2}/\\d{2}/\\d{4})");

    private static final List<DateTimeFormatter> DATE_FORMATTERS = List.of(
            DateTimeFormatter.ofPattern("yyyy-MM-dd"),
            DateTimeFormatter.ofPattern("dd.MM.yyyy"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy")
    );

    private final Path pdfPath;

    public PdfInvoiceScanner(Path pdfPath) {
        this.pdfPath = Objects.requireNonNull(pdfPath, "PDF dosya veya klasör yolu boş olamaz");
    }

    /**
     * Test ve demo amacıyla gerçek bir PDF banka ekstresi / e-fatura belgesi üretir.
     */
    public static Path createBundledDemoPdf(Path targetDir) throws IOException {
        Files.createDirectories(targetDir);
        Path pdfFile = targetDir.resolve(DEMO_PDF_FILENAME);

        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);

            try (PDPageContentStream content = new PDPageContentStream(doc, page)) {
                content.beginText();
                content.setFont(PDType1Font.HELVETICA_BOLD, 14);
                content.newLineAtOffset(50, 740);
                content.showText("SUBGUARD DEMO - KREDI KARTI EKSTRESI VE E-FATURA OZETI (PDF)");

                content.setFont(PDType1Font.HELVETICA, 11);
                String[] lines = {
                        "Hesap: kullanici.kisisel@gmail.com | Donem: Ekim 2026",
                        "------------------------------------------------------------------------",
                        "2026-10-03  CARREFOURSA MARKET ISTANBUL            640,00 TL",
                        "2026-10-05  ADOBE CREATIVE CLOUD AYLIK ABONELIK    359,99 TL",
                        "2026-10-07  DISCORD NITRO MONTHLY SUBSCRIPTION       9.99 USD",
                        "2026-10-09  OPET AKARYAKIT ISTASYONU             1.250,00 TL",
                        "2026-10-11  AMAZON PRIME UYELIK FATURASI            39,00 TL",
                        "2026-10-14  COURSERA PLUS YILLIK ABONELIK          399.00 USD",
                        "------------------------------------------------------------------------",
                        "Not: Yillik plana gecerek %20 tasarruf kampanyasi reklami."
                };

                for (String line : lines) {
                    content.newLineAtOffset(0, -22);
                    content.showText(line);
                }
                content.endText();
            }
            doc.save(pdfFile.toFile());
        }
        return pdfFile;
    }

    @Override
    public List<DetectedSubscription> scanInvoices() throws InvoiceScanException {
        if (!Files.exists(pdfPath)) {
            throw new InvoiceScanException("PDF dosyası veya klasörü bulunamadı: " + pdfPath);
        }

        List<Path> pdfFiles = new ArrayList<>();
        try {
            if (Files.isDirectory(pdfPath)) {
                try (Stream<Path> stream = Files.list(pdfPath)) {
                    stream.filter(p -> p.toString().toLowerCase(Locale.ROOT).endsWith(".pdf"))
                            .forEach(pdfFiles::add);
                }
            } else {
                pdfFiles.add(pdfPath);
            }
        } catch (IOException e) {
            throw new InvoiceScanException("PDF dizini okunamadı: " + e.getMessage(), e);
        }

        Map<String, DetectedSubscription> deduplicated = new LinkedHashMap<>();
        for (Path file : pdfFiles) {
            for (DetectedSubscription sub : parseSinglePdf(file)) {
                deduplicated.put(sub.serviceName(), sub);
            }
        }
        return new ArrayList<>(deduplicated.values());
    }

    private List<DetectedSubscription> parseSinglePdf(Path file) throws InvoiceScanException {
        List<DetectedSubscription> results = new ArrayList<>();
        try (PDDocument document = PDDocument.load(file.toFile())) {
            PDFTextStripper stripper = new PDFTextStripper();
            String fullText = stripper.getText(document);
            if (fullText == null || fullText.isBlank()) {
                return results;
            }

            String accountEmail = extractAccountEmail(fullText);

            // 1. Satır bazlı ekstre taraması (Her satırda bilinen servis + tutar var mı?)
            for (String rawLine : fullText.split("\r?\n")) {
                String line = rawLine.trim();
                if (line.isEmpty()) {
                    continue;
                }
                Optional<Object[]> matchedService = InvoiceTextParser.matchKnownService(line);
                if (matchedService.isPresent()) {
                    Object[] amountInfo = InvoiceTextParser.findAmount(line);
                    if (amountInfo != null) {
                        String serviceName = (String) matchedService.get()[0];
                        Category category = (Category) matchedService.get()[1];
                        BigDecimal amount = (BigDecimal) amountInfo[0];
                        Currency currency = (Currency) amountInfo[1];
                        BillingCycle cycle = InvoiceTextParser.detectBillingCycle(line, "");
                        LocalDate date = extractDateFromLine(line);

                        results.add(new DetectedSubscription(
                                serviceName,
                                amount,
                                currency,
                                category,
                                cycle,
                                date,
                                accountEmail,
                                "PDF: " + file.getFileName()
                        ));
                    }
                }
            }

            // 2. Satır bazlı sonuç çıkmadıysa tekil e-fatura PDF belgesi olarak tam metin ayrıştır
            if (results.isEmpty()) {
                InvoiceTextParser.parse(
                        "",
                        file.getFileName().toString(),
                        fullText,
                        extractDateFromLine(fullText),
                        accountEmail,
                        "PDF Fatura: " + file.getFileName()
                ).ifPresent(results::add);
            }
        } catch (IOException e) {
            throw new InvoiceScanException("PDF okunamadı (" + file.getFileName() + "): " + e.getMessage(), e);
        }
        return results;
    }

    private String extractAccountEmail(String text) {
        Matcher emailMatcher = Pattern.compile("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}").matcher(text);
        if (emailMatcher.find()) {
            return emailMatcher.group();
        }
        return "PDF Ekstre / Fatura";
    }

    private LocalDate extractDateFromLine(String text) {
        Matcher m = DATE_PATTERN.matcher(text);
        if (m.find()) {
            String raw = m.group(1);
            for (DateTimeFormatter fmt : DATE_FORMATTERS) {
                try {
                    return LocalDate.parse(raw, fmt);
                } catch (Exception ignored) {
                }
            }
        }
        return LocalDate.now();
    }

    @Override
    public String getProviderName() {
        return "PDF Fatura / Ekstre (" + pdfPath.getFileName() + ")";
    }
}
