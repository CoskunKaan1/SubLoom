package com.subguard.ui;

import com.subguard.model.BillingCycle;
import com.subguard.model.Category;
import com.subguard.model.Currency;
import com.subguard.model.FinancialRecord;
import com.subguard.model.Subscription;
import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.scanner.*;
import com.subguard.util.I18n;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * SubLoom "Fatura & Ekstre Tara" Penceresi (JavaFX Modal).
 * Gmail OAuth, EML, CSV Kredi Kartı Ekstresi ve PDF Fatura/Ekstre kaynaklarından
 * abonelikleri otomatik tespit eder; satır içi düzenleme ve tek tıkla içe aktarma sağlar.
 */
public class InvoiceScanDialog {

    private static class EditableRow {
        final CheckBox selectedCheck = new CheckBox();
        final TextField serviceField;
        final TextField amountField;
        final ComboBox<Currency> currencyCombo = new ComboBox<>();
        final ComboBox<BillingCycle> cycleCombo = new ComboBox<>();
        final ComboBox<Category> categoryCombo = new ComboBox<>();
        final DetectedSubscription original;
        final boolean alreadyExists;
        final boolean priceChanged;
        final BigDecimal previousAmount;

        EditableRow(DetectedSubscription d, boolean exists, boolean priceChanged, BigDecimal previousAmount) {
            this.original = d;
            this.alreadyExists = exists;
            this.priceChanged = priceChanged;
            this.previousAmount = previousAmount;
            this.selectedCheck.setSelected(!exists || priceChanged);
            this.serviceField = new TextField(d.serviceName());
            this.amountField = new TextField(d.amount().toPlainString());
            this.currencyCombo.getItems().addAll(Currency.values());
            this.currencyCombo.setValue(d.currency());
            this.cycleCombo.getItems().addAll(BillingCycle.values());
            this.cycleCombo.setValue(d.cycle());
            this.categoryCombo.getItems().addAll(Category.values());
            this.categoryCombo.setValue(d.category());
        }

        DetectedSubscription toUpdatedSubscription() {
            BigDecimal amt = original.amount();
            try {
                BigDecimal parsed = new BigDecimal(amountField.getText().trim().replace(',', '.'));
                if (parsed.compareTo(BigDecimal.ZERO) > 0) {
                    amt = parsed;
                }
            } catch (Exception ignored) {
            }
            String title = serviceField.getText().trim().isEmpty() ? original.serviceName() : serviceField.getText().trim();
            return new DetectedSubscription(
                    title,
                    amt,
                    currencyCombo.getValue(),
                    categoryCombo.getValue(),
                    cycleCombo.getValue(),
                    original.invoiceDate(),
                    original.accountEmail(),
                    original.sourceDescription()
            );
        }
    }

    public static List<DetectedSubscription> showFx(javafx.stage.Window owner, List<FinancialRecord> existingRecords) {
        List<DetectedSubscription> acceptedList = new ArrayList<>();
        List<EditableRow> currentRows = new ArrayList<>();
        List<Button> scanButtons = new ArrayList<>();

        Stage stage = new Stage();
        if (owner != null) {
            stage.initOwner(owner);
        }
        stage.initModality(Modality.APPLICATION_MODAL);
        stage.setTitle("SubLoom — " + I18n.trEn(
                "Fatura & Ekstre Tara — Otomatik Abonelik Tespiti",
                "Scan Invoices & Statements — Auto Subscription Detection"
        ));
        stage.setMinWidth(820);
        stage.setMinHeight(500);

        Path appData = AppConfigManager.getInstance().getAppDataDir();

        // 1. Üst Kaynak Seçim Kartı — küçük ekranlarda taşmaması için sarılabilir FlowPane
        VBox topCard = new VBox(10);
        topCard.getStyleClass().add("sg-card");
        topCard.setPadding(new Insets(14, 18, 14, 18));

        Label lblSourceTitle = new Label(I18n.trEn("Tarama Kaynağı Seçin:", "Select Scan Source:"));
        lblSourceTitle.getStyleClass().add("sg-title-md");

        FlowPane sourcesRow = new FlowPane(8, 8);
        sourcesRow.setAlignment(Pos.CENTER_LEFT);

        Label lblStatus = new Label(I18n.trEn(
                "Bir tarama kaynağı seçin. Tespit edilen aboneliklerin adını, tutarını veya kategorisini satır içinde düzenleyebilirsiniz.",
                "Select a scan source above. You can edit detected subscription names, amounts, or categories inline."
        ));
        lblStatus.getStyleClass().add("sg-subtitle");
        lblStatus.setWrapText(true);
        HBox.setHgrow(lblStatus, Priority.ALWAYS);

        VBox rowsContainer = new VBox(8);
        rowsContainer.setPadding(new Insets(4));

        ScrollPane scrollPane = new ScrollPane(rowsContainer);
        scrollPane.setFitToWidth(true);
        scrollPane.getStyleClass().add("sg-card");
        scrollPane.setPadding(new Insets(12));
        VBox.setVgrow(scrollPane, Priority.ALWAYS);

        Runnable renderRows = () -> {
            rowsContainer.getChildren().clear();
            if (currentRows.isEmpty()) {
                VBox emptyBox = new VBox(8);
                emptyBox.setAlignment(Pos.CENTER);
                emptyBox.setPadding(new Insets(48, 20, 48, 20));
                Label emptyLbl = new Label(I18n.trEn(
                        "Henüz taranmış kayıt yok. Üstteki butonlardan Gmail, EML, CSV veya PDF kaynağı seçin.",
                        "No scanned items yet. Pick Gmail, EML, CSV, or PDF source from the buttons above."
                ));
                emptyLbl.getStyleClass().add("sg-muted");
                emptyLbl.setWrapText(true);
                emptyBox.getChildren().add(emptyLbl);
                rowsContainer.getChildren().add(emptyBox);
                return;
            }

            for (EditableRow r : currentRows) {
                HBox rowCard = new HBox(10);
                rowCard.getStyleClass().add("sg-card-elevated");
                rowCard.setPadding(new Insets(10, 14, 10, 14));
                rowCard.setAlignment(Pos.CENTER_LEFT);

                r.serviceField.setPrefWidth(190);
                r.serviceField.setMinWidth(130);
                r.amountField.setPrefWidth(90);
                r.amountField.setMinWidth(75);
                r.currencyCombo.setPrefWidth(95);
                r.cycleCombo.setPrefWidth(125);
                r.categoryCombo.setPrefWidth(155);

                VBox metaCol = new VBox(2);
                metaCol.setAlignment(Pos.CENTER_LEFT);
                Label srcLbl = new Label(r.original.sourceDescription() + " • " + I18n.formatDate(r.original.invoiceDate()));
                srcLbl.getStyleClass().add("sg-muted");

                String badgeText;
                String badgeStyle;
                if (r.priceChanged && r.previousAmount != null) {
                    badgeText = I18n.trEn(
                            "⚡ Fiyat Değişimi: " + r.previousAmount.toPlainString() + " → " + r.original.amount().toPlainString() + " " + r.original.currency().getSymbol(),
                            "⚡ Price Update: " + r.previousAmount.toPlainString() + " → " + r.original.amount().toPlainString() + " " + r.original.currency().getSymbol()
                    );
                    badgeStyle = "pill-badge-primary";
                } else if (r.alreadyExists) {
                    badgeText = I18n.trEn("Mevcut Kayıt", "Already Exists");
                    badgeStyle = "pill-badge-warning";
                } else {
                    badgeText = I18n.trEn("Yeni Abonelik", "New Subscription");
                    badgeStyle = "pill-badge-success";
                }
                Label stateBadge = new Label(badgeText);
                stateBadge.getStyleClass().add(badgeStyle);
                metaCol.getChildren().addAll(stateBadge, srcLbl);
                HBox.setHgrow(metaCol, Priority.ALWAYS);

                rowCard.getChildren().addAll(
                        r.selectedCheck,
                        r.serviceField,
                        r.amountField,
                        r.currencyCombo,
                        r.cycleCombo,
                        r.categoryCombo,
                        metaCol
                );
                rowsContainer.getChildren().add(rowCard);
            }
        };

        renderRows.run();

        // Tarama Çalıştırıcı
        java.util.function.BiConsumer<String, Supplier<InvoiceScanner>> addSourceBtn = (label, supplier) -> {
            Button btn = new Button(label, FxIcons.scan(13, ThemePalette.fxInfo()));
            btn.getStyleClass().add("btn-tinted-info");
            btn.setMinWidth(Region.USE_PREF_SIZE);
            FxAnimations.attachButtonMicroInteraction(btn);
            scanButtons.add(btn);

            btn.setOnAction(e -> {
                InvoiceScanner scanner = supplier.get();
                if (scanner == null) return;

                for (Button b : scanButtons) b.setDisable(true);
                lblStatus.setText(I18n.trEn("Taranıyor: ", "Scanning: ") + scanner.getProviderName() + "...");

                Thread worker = new Thread(() -> {
                    try {
                        List<DetectedSubscription> found = scanner.scanInvoices();
                        Platform.runLater(() -> {
                            currentRows.clear();
                            for (DetectedSubscription d : found) {
                                Subscription matchedSub = null;
                                if (existingRecords != null) {
                                    for (FinancialRecord r : existingRecords) {
                                        if (r instanceof Subscription s
                                                && (s.getTitle().toLowerCase().contains(d.serviceName().toLowerCase())
                                                || d.serviceName().toLowerCase().contains(s.getTitle().toLowerCase()))) {
                                            matchedSub = s;
                                            break;
                                        }
                                    }
                                }
                                boolean exists = matchedSub != null;
                                boolean priceChanged = matchedSub != null
                                        && matchedSub.getCurrency() == d.currency()
                                        && matchedSub.getBaseAmount().compareTo(d.amount()) != 0;
                                BigDecimal prevAmt = matchedSub != null ? matchedSub.getBaseAmount() : null;
                                currentRows.add(new EditableRow(d, exists, priceChanged, prevAmt));
                            }
                            renderRows.run();
                            long newCount = currentRows.stream().filter(r -> !r.alreadyExists).count();
                            lblStatus.setText(String.format(
                                    I18n.trEn("%s tamamlandı: %d abonelik bulundu (%d yeni).",
                                            "%s completed: %d subscriptions detected (%d new)."),
                                    scanner.getProviderName(), currentRows.size(), newCount
                            ));
                            for (Button b : scanButtons) b.setDisable(false);
                        });
                    } catch (Exception ex) {
                        Platform.runLater(() -> {
                            String cleanMsg = formatScanErrorMessage(ex.getMessage());
                            lblStatus.setText(I18n.trEn("Tarama hatası: ", "Scan error: ") + cleanMsg);
                            if (currentRows.isEmpty()) {
                                rowsContainer.getChildren().clear();
                                VBox errBox = new VBox(8);
                                errBox.getStyleClass().add("sg-card-elevated");
                                errBox.setAlignment(Pos.CENTER);
                                errBox.setPadding(new Insets(36, 24, 36, 24));
                                Label errTitle = new Label(I18n.trEn("Tarama Sırasında Uyarı Oluştu", "Scan Warning"));
                                errTitle.getStyleClass().add("sg-title-md");
                                errTitle.setStyle("-fx-text-fill: " + ThemePalette.toHex(ThemePalette.danger()) + ";");
                                Label errSub = new Label(cleanMsg);
                                errSub.getStyleClass().add("sg-subtitle");
                                errSub.setWrapText(true);
                                errBox.getChildren().addAll(errTitle, errSub);
                                rowsContainer.getChildren().add(errBox);
                            }
                            for (Button b : scanButtons) b.setDisable(false);
                        });
                    }
                }, "subloom-invoice-scanner");
                worker.setDaemon(true);
                worker.start();
            });
            sourcesRow.getChildren().add(btn);
        };

        addSourceBtn.accept("Gmail (OAuth)", () -> new GoogleOAuthGmailScanner(appData, 60));
        addSourceBtn.accept("Demo EML", () -> {
            try {
                return new LocalEmlFileScanner(
                        LocalEmlFileScanner.extractBundledDemoInvoices(appData.resolve("demo_faturalar"))
                );
            } catch (Exception ex) {
                lblStatus.setText(ex.getMessage());
                return null;
            }
        });
        addSourceBtn.accept(I18n.trEn("EML Klasörü...", "EML Folder..."), () -> {
            DirectoryChooser dc = new DirectoryChooser();
            dc.setTitle(I18n.trEn("EML Klasörü Seçin", "Select EML Directory"));
            File dir = dc.showDialog(stage);
            return dir != null ? new LocalEmlFileScanner(dir.toPath()) : null;
        });
        addSourceBtn.accept(I18n.trEn("Demo CSV Ekstre", "Demo CSV Statement"), () -> {
            try {
                return new CsvBankStatementScanner(
                        CsvBankStatementScanner.extractBundledDemoCsv(appData.resolve("demo_faturalar"))
                );
            } catch (Exception ex) {
                lblStatus.setText(ex.getMessage());
                return null;
            }
        });
        addSourceBtn.accept(I18n.trEn("CSV Ekstre Seç...", "Choose CSV..."), () -> {
            FileChooser fc = new FileChooser();
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV (*.csv)", "*.csv"));
            File f = fc.showOpenDialog(stage);
            return f != null ? new CsvBankStatementScanner(f.toPath()) : null;
        });
        addSourceBtn.accept(I18n.trEn("Demo PDF Ekstre", "Demo PDF Statement"), () -> {
            try {
                return new PdfInvoiceScanner(
                        PdfInvoiceScanner.createBundledDemoPdf(appData.resolve("demo_faturalar"))
                );
            } catch (Exception ex) {
                lblStatus.setText(ex.getMessage());
                return null;
            }
        });
        addSourceBtn.accept(I18n.trEn("PDF Fatura Seç...", "Choose PDF..."), () -> {
            FileChooser fc = new FileChooser();
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF (*.pdf)", "*.pdf"));
            File f = fc.showOpenDialog(stage);
            return f != null ? new PdfInvoiceScanner(f.toPath()) : null;
        });

        Button btnSignOut = new Button(I18n.trEn("Google Çıkış", "Google Sign Out"));
        btnSignOut.getStyleClass().add("btn-secondary");
        btnSignOut.setMinWidth(Region.USE_PREF_SIZE);
        btnSignOut.setOnAction(e -> {
            try {
                new GoogleOAuthGmailScanner(appData, 1).signOut();
                lblStatus.setText(I18n.trEn("Google oturumu kapatıldı.", "Signed out of Google."));
            } catch (Exception ex) {
                lblStatus.setText(ex.getMessage());
            }
        });
        sourcesRow.getChildren().add(btnSignOut);

        topCard.getChildren().addAll(lblSourceTitle, sourcesRow);

        // Alt Bar
        HBox bottomBar = new HBox(10);
        bottomBar.setAlignment(Pos.CENTER_LEFT);

        Button btnSelectAll = new Button(I18n.trEn("Tümünü Seç", "Select All"));
        btnSelectAll.getStyleClass().add("btn-secondary");
        btnSelectAll.setMinWidth(Region.USE_PREF_SIZE);
        btnSelectAll.setOnAction(e -> currentRows.forEach(r -> r.selectedCheck.setSelected(true)));

        Button btnSelectNone = new Button(I18n.trEn("Seçimi Temizle", "Clear Selection"));
        btnSelectNone.getStyleClass().add("btn-secondary");
        btnSelectNone.setMinWidth(Region.USE_PREF_SIZE);
        btnSelectNone.setOnAction(e -> currentRows.forEach(r -> r.selectedCheck.setSelected(false)));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button btnClose = new Button(I18n.trEn("Kapat", "Close"));
        btnClose.getStyleClass().add("btn-ghost");
        btnClose.setMinWidth(Region.USE_PREF_SIZE);
        btnClose.setOnAction(e -> stage.close());

        Button btnImport = new Button(I18n.trEn("Seçilenleri Aboneliklere Ekle", "Import Selected Subscriptions"),
                FxIcons.check(15, Color.WHITE));
        btnImport.getStyleClass().add("btn-primary");
        btnImport.setMinWidth(Region.USE_PREF_SIZE);
        FxAnimations.attachButtonMicroInteraction(btnImport);
        btnImport.setOnAction(e -> {
            acceptedList.clear();
            for (EditableRow r : currentRows) {
                if (r.selectedCheck.isSelected()) {
                    acceptedList.add(r.toUpdatedSubscription());
                }
            }
            stage.close();
        });

        bottomBar.getChildren().addAll(btnSelectAll, btnSelectNone, lblStatus, spacer, btnClose, btnImport);

        VBox root = new VBox(14, topCard, scrollPane, bottomBar);
        root.getStyleClass().add("root-pane");
        root.setPadding(new Insets(18, 22, 18, 22));

        Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
        double w = Math.min(1140, Math.max(820, bounds.getWidth() * 0.88));
        double h = Math.min(640, Math.max(500, bounds.getHeight() * 0.82));
        Scene scene = new Scene(root, w, h);
        ThemePalette.applyFxTheme(scene);
        stage.setScene(scene);
        stage.showAndWait();

        return acceptedList;
    }

    private static String formatScanErrorMessage(String raw) {
        if (raw == null || raw.isBlank()) {
            return I18n.trEn("Bilinmeyen bir hata oluştu.", "An unknown error occurred.");
        }
        if (raw.contains("RATE_LIMIT_EXCEEDED") || raw.contains("rateLimitExceeded") || raw.contains("429")) {
            return I18n.trEn(
                    "Gmail API dakika sorgu kotası doldu (403 Rate Limit). Lütfen 30-60 saniye bekleyip tekrar deneyin.",
                    "Gmail API per-minute quota exceeded (403 Rate Limit). Please wait 30-60 seconds and try again."
            );
        }
        String singleLine = raw.lines()
                .map(String::trim)
                .filter(l -> !l.isEmpty() && !l.startsWith("{") && !l.startsWith("}") && !l.startsWith("\""))
                .findFirst()
                .orElse(raw.replace('\n', ' ').trim());
        return singleLine.length() > 130 ? singleLine.substring(0, 130) + "..." : singleLine;
    }
}
