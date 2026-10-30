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

                StackPane rowLogoHolder = new StackPane();
                rowLogoHolder.setPrefSize(32, 32);
                rowLogoHolder.setMinSize(32, 32);
                rowLogoHolder.setMaxSize(32, 32);
                Runnable syncRowLogo = () -> {
                    Category cat = r.categoryCombo.getValue() != null ? r.categoryCombo.getValue() : Category.STREAMING;
                    rowLogoHolder.getChildren().setAll(
                            FxIcons.createServiceBrandAvatar(r.serviceField.getText(), 32, ThemePalette.fxCategoryColor(cat))
                    );
                };
                syncRowLogo.run();
                r.serviceField.textProperty().addListener((obs, o, n) -> syncRowLogo.run());
                r.categoryCombo.valueProperty().addListener((obs, o, n) -> syncRowLogo.run());

                rowCard.getChildren().addAll(
                        r.selectedCheck,
                        rowLogoHolder,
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

        // Ortak Asenkron Tarama Çalıştırıcı (Butonlar ve Sürükle-Bırak için)
        java.util.function.Consumer<InvoiceScanner> runScannerAsync = scanner -> {
            if (scanner == null) return;
            for (Button b : scanButtons) b.setDisable(true);
            lblStatus.setText(I18n.trEn("Taranıyor: ", "Scanning: ") + scanner.getProviderName() + "...");

            com.subguard.util.AppExecutors.io().submit(() -> {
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
            });
        };

        java.util.function.BiConsumer<String, Supplier<InvoiceScanner>> addSourceBtn = (label, supplier) -> {
            Button btn = new Button(label, FxIcons.scan(13, ThemePalette.fxInfo()));
            btn.getStyleClass().add("btn-tinted-info");
            btn.setMinWidth(Region.USE_PREF_SIZE);
            FxAnimations.attachButtonMicroInteraction(btn);
            scanButtons.add(btn);

            btn.setOnAction(e -> {
                InvoiceScanner scanner = supplier.get();
                if (scanner != null) {
                    runScannerAsync.accept(scanner);
                }
            });
            sourcesRow.getChildren().add(btn);
        };

        Runnable[] refreshBannerRef = {() -> {}};

        addSourceBtn.accept("Gmail (OAuth)", () -> {
            GoogleOAuthGmailScanner gmailScanner = new GoogleOAuthGmailScanner(appData, 60);
            if (!gmailScanner.isClientSecretPresent()) {
                boolean installed = showGoogleOAuthHelperDialog(stage, appData, lblStatus);
                refreshBannerRef[0].run();
                if (!installed || !gmailScanner.isClientSecretPresent()) {
                    lblStatus.setText(I18n.trEn(
                            "Gmail taraması için önce Google OAuth client_secret.json yüklenmelidir.",
                            "Please install Google OAuth client_secret.json first to scan Gmail."
                    ));
                    return null;
                }
            }
            return gmailScanner;
        });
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

        // Google Mail OAuth JSON Durum Şeridi & Yardımcı Sihirbaz Kartı
        HBox oauthHelperBanner = new HBox(10);
        oauthHelperBanner.getStyleClass().add("sg-card-elevated");
        oauthHelperBanner.setPadding(new Insets(10, 14, 10, 14));
        oauthHelperBanner.setAlignment(Pos.CENTER_LEFT);

        Label lblOAuthBadge = new Label();
        lblOAuthBadge.setMinWidth(Region.USE_PREF_SIZE);

        Label lblOAuthHint = new Label();
        lblOAuthHint.getStyleClass().add("sg-subtitle");
        lblOAuthHint.setWrapText(true);
        HBox.setHgrow(lblOAuthHint, Priority.ALWAYS);

        Runnable refreshOAuthStatusBanner = () -> {
            boolean present = java.nio.file.Files.exists(appData.resolve("client_secret.json"));
            lblOAuthBadge.getStyleClass().removeAll("pill-badge-success", "pill-badge-warning");
            if (present) {
                lblOAuthBadge.setText(I18n.trEn("✓ Google Mail JSON Hazır", "✓ Google Mail JSON Ready"));
                lblOAuthBadge.getStyleClass().add("pill-badge-success");
                lblOAuthHint.setText(I18n.trEn(
                        "client_secret.json kurulu. 'Gmail (OAuth)' butonuyla tarayıcıdan doğrulanmış e-posta faturası taraması başlatabilirsiniz.",
                        "client_secret.json is installed. Click 'Gmail (OAuth)' to scan verified invoice emails via browser."
                ));
            } else {
                lblOAuthBadge.setText(I18n.trEn("⚠ Google Mail JSON Eksik", "⚠ Google Mail JSON Missing"));
                lblOAuthBadge.getStyleClass().add("pill-badge-warning");
                lblOAuthHint.setText(I18n.trEn(
                        "Gmail doğrulaması ile fatura taramak için Google Cloud 'client_secret.json' dosyasını nasıl alacağınızı öğrenin veya yükleyin.",
                        "Learn how to obtain or upload Google Cloud 'client_secret.json' to scan invoices with Gmail verification."
                ));
            }
        };
        refreshBannerRef[0] = refreshOAuthStatusBanner;
        refreshOAuthStatusBanner.run();

        Button btnOAuthHelper = new Button(
                I18n.trEn("❓ Google Mail JSON Alma & Yükleme Yardımcısı", "❓ Google Mail JSON Setup & Upload Helper")
        );
        btnOAuthHelper.getStyleClass().add("btn-tinted-primary");
        btnOAuthHelper.setMinWidth(Region.USE_PREF_SIZE);
        FxAnimations.attachButtonMicroInteraction(btnOAuthHelper);
        btnOAuthHelper.setOnAction(e -> {
            showGoogleOAuthHelperDialog(stage, appData, lblStatus);
            refreshBannerRef[0] = refreshOAuthStatusBanner;
        refreshOAuthStatusBanner.run();
        });

        Button btnInstallOAuth = new Button(I18n.trEn("📂 JSON Dosyası Seç...", "📂 Select JSON File..."));
        btnInstallOAuth.getStyleClass().add("btn-secondary");
        btnInstallOAuth.setMinWidth(Region.USE_PREF_SIZE);
        btnInstallOAuth.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle(I18n.trEn("Google OAuth client_secret.json Seçin", "Select Google OAuth client_secret.json"));
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON (*.json)", "*.json"));
            File f = fc.showOpenDialog(stage);
            if (f != null) {
                try {
                    GoogleOAuthGmailScanner.installClientSecretFile(appData, f.toPath());
                    refreshBannerRef[0] = refreshOAuthStatusBanner;
        refreshOAuthStatusBanner.run();
                    lblStatus.setText(I18n.trEn("Google OAuth (client_secret.json) başarıyla kaydedildi.", "Google OAuth (client_secret.json) saved successfully."));
                } catch (Exception ex) {
                    lblStatus.setText(ex.getMessage());
                }
            }
        });

        Button btnInstantGmailSim = new Button(I18n.trEn("⚡ Kurulumsuz E-Posta Tarama (Hızlı)", "⚡ Zero-Setup Email Scan"));
        btnInstantGmailSim.getStyleClass().add("btn-secondary");
        btnInstantGmailSim.setMinWidth(Region.USE_PREF_SIZE);
        btnInstantGmailSim.setOnAction(e -> {
            try {
                runScannerAsync.accept(new LocalEmlFileScanner(
                        LocalEmlFileScanner.extractBundledDemoInvoices(appData.resolve("demo_faturalar"))
                ));
            } catch (Exception ex) {
                lblStatus.setText(ex.getMessage());
            }
        });

        oauthHelperBanner.getChildren().addAll(lblOAuthBadge, lblOAuthHint, btnInstantGmailSim, btnOAuthHelper, btnInstallOAuth);

        // Sürükle-Bırak (Drag & Drop) ile JSON, PDF, CSV ve EML fatura/ekstre tarama desteği
        scrollPane.setOnDragOver(ev -> {
            if (ev.getDragboard().hasFiles()) {
                ev.acceptTransferModes(javafx.scene.input.TransferMode.COPY);
            }
            ev.consume();
        });
        scrollPane.setOnDragDropped(ev -> {
            var db = ev.getDragboard();
            boolean success = false;
            if (db.hasFiles() && !db.getFiles().isEmpty()) {
                File dropped = db.getFiles().get(0);
                String lower = dropped.getName().toLowerCase();
                if (lower.endsWith(".json")) {
                    try {
                        GoogleOAuthGmailScanner.installClientSecretFile(appData, dropped.toPath());
                        refreshBannerRef[0] = refreshOAuthStatusBanner;
        refreshOAuthStatusBanner.run();
                        lblStatus.setText(I18n.trEn(
                                "✓ client_secret.json sürükle-bırak ile yüklendi! Artık 'Gmail (OAuth)' ile tarayabilirsiniz.",
                                "✓ client_secret.json installed via Drag & Drop! You can now scan with 'Gmail (OAuth)'."
                        ));
                        success = true;
                    } catch (Exception ex) {
                        lblStatus.setText(ex.getMessage());
                    }
                    ev.setDropCompleted(success);
                    ev.consume();
                    return;
                }
                InvoiceScanner droppedScanner = null;
                if (lower.endsWith(".pdf")) {
                    droppedScanner = new PdfInvoiceScanner(dropped.toPath());
                } else if (lower.endsWith(".csv")) {
                    droppedScanner = new CsvBankStatementScanner(dropped.toPath());
                } else if (lower.endsWith(".eml") || dropped.isDirectory()) {
                    droppedScanner = new LocalEmlFileScanner(dropped.isDirectory() ? dropped.toPath() : dropped.toPath().getParent());
                }
                if (droppedScanner != null) {
                    success = true;
                    runScannerAsync.accept(droppedScanner);
                }
            }
            ev.setDropCompleted(success);
            ev.consume();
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

        topCard.getChildren().addAll(lblSourceTitle, sourcesRow, oauthHelperBanner);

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

    private static boolean showGoogleOAuthHelperDialog(Stage owner, Path appData, Label parentStatusLabel) {
        boolean[] installedResult = {java.nio.file.Files.exists(appData.resolve("client_secret.json"))};

        Stage helperStage = new Stage();
        if (owner != null) {
            helperStage.initOwner(owner);
        }
        helperStage.initModality(Modality.WINDOW_MODAL);
        helperStage.setTitle("SubLoom — " + I18n.trEn(
                "Google Mail OAuth (client_secret.json) Alma & Yükleme Rehberi",
                "Google Mail OAuth (client_secret.json) Setup & Upload Helper"
        ));
        helperStage.setMinWidth(680);
        helperStage.setMinHeight(540);

        VBox headerCard = new VBox(6);
        headerCard.getStyleClass().add("sg-card-elevated");
        headerCard.setPadding(new Insets(14, 18, 14, 18));

        Label lblTitle = new Label(I18n.trEn(
                "Google Mail (Gmail API) ile Fatura Doğrulama Kurulumu",
                "Google Mail (Gmail API) Invoice Verification Setup"
        ));
        lblTitle.getStyleClass().add("sg-title-lg");

        Label lblSub = new Label(I18n.trEn(
                "SubLoom e-posta şifrenizi asla istemez. Google'ın resmi OAuth 2.0 (salt-okunur) doğrulamasını kullanmak için aşağıdaki 4 adımla kendi 'client_secret.json' dosyanızı oluşturup buraya yükleyebilirsiniz.",
                "SubLoom never asks for your email password. Follow the 4 steps below to create your official Google OAuth 2.0 (read-only) 'client_secret.json' file and load it here."
        ));
        lblSub.getStyleClass().add("sg-subtitle");
        lblSub.setWrapText(true);

        Path targetPath = appData.resolve("client_secret.json");
        Label lblTargetInfo = new Label(I18n.trEn("Hedef Konum: ", "Target Path: ") + targetPath.toAbsolutePath());
        lblTargetInfo.getStyleClass().add("sg-muted");
        lblTargetInfo.setWrapText(true);

        headerCard.getChildren().addAll(lblTitle, lblSub, lblTargetInfo);

        VBox stepsBox = new VBox(10);
        stepsBox.setPadding(new Insets(4));

        stepsBox.getChildren().addAll(
                createHelperStepCard(
                        "1",
                        I18n.trEn("Google Cloud Projesi Açın & Gmail API'yi Etkinleştirin", "Create a Google Cloud Project & Enable Gmail API"),
                        I18n.trEn(
                                "Google Cloud Console'a gidin, yeni bir proje oluşturun (veya mevcut projeyi seçin) ve 'Gmail API' sayfasından 'ENABLE' (Etkinleştir) butonuna tıklayın.",
                                "Open Google Cloud Console, create or select a project, and click 'ENABLE' on the Gmail API library page."
                        ),
                        I18n.trEn("🌐 Gmail API Sayfasını Aç", "🌐 Open Gmail API Page"),
                        "https://console.cloud.google.com/apis/library/gmail.googleapis.com"
                ),
                createHelperStepCard(
                        "2",
                        I18n.trEn("OAuth Onay Ekranı (Consent Screen) & Test Kullanıcısı Ekleyin", "Configure OAuth Consent Screen & Add Test User"),
                        I18n.trEn(
                                "OAuth Consent Screen sayfasında 'External' seçip uygulama adına 'SubLoom' yazın. 'Test users' (Test kullanıcıları) bölümüne kendi Gmail adresinizi ekleyin.",
                                "In OAuth Consent Screen, choose 'External', name the app 'SubLoom', and add your own Gmail address under 'Test users'."
                        ),
                        I18n.trEn("🌐 OAuth Consent Screen Aç", "🌐 Open OAuth Consent Screen"),
                        "https://console.cloud.google.com/apis/credentials/consent"
                ),
                createHelperStepCard(
                        "3",
                        I18n.trEn("Masaüstü (Desktop App) OAuth İstemcisi Oluşturup JSON İndirin", "Create Desktop App OAuth Client & Download JSON"),
                        I18n.trEn(
                                "Credentials sayfasında '+ CREATE CREDENTIALS' → 'OAuth client ID' seçin. Application type olarak 'Desktop app' seçip oluşturun ve 'DOWNLOAD JSON' ile dosyayı indirin.",
                                "In Credentials, click '+ CREATE CREDENTIALS' → 'OAuth client ID'. Choose 'Desktop app' as Application type, create it, and click 'DOWNLOAD JSON'."
                        ),
                        I18n.trEn("🌐 Credentials Sayfasını Aç", "🌐 Open Credentials Page"),
                        "https://console.cloud.google.com/apis/credentials"
                )
        );

        // Adım 4: Dosya Seçme veya JSON İçeriğini Doğrudan Yapıştırma Kartı
        VBox uploadCard = new VBox(10);
        uploadCard.getStyleClass().add("sg-card-elevated");
        uploadCard.setPadding(new Insets(14, 16, 14, 16));

        Label lblStep4Title = new Label(I18n.trEn(
                "4. İndirdiğiniz JSON Dosyasını Seçin veya İçeriğini Aşağıya Yapıştırın",
                "4. Select the Downloaded JSON File or Paste Its Content Below"
        ));
        lblStep4Title.getStyleClass().add("sg-title-md");

        Label lblHelperFeedback = new Label();
        lblHelperFeedback.setWrapText(true);
        lblHelperFeedback.setVisible(false);
        lblHelperFeedback.setManaged(false);

        TextArea txtPasteJson = new TextArea();
        txtPasteJson.setPromptText("{\"installed\":{\"client_id\":\"...apps.googleusercontent.com\",\"client_secret\":\"...\"}}");
        txtPasteJson.setPrefRowCount(4);
        txtPasteJson.setWrapText(true);

        HBox uploadActions = new HBox(10);
        uploadActions.setAlignment(Pos.CENTER_LEFT);

        Button btnPickFile = new Button(I18n.trEn(
                "📂 Bilgisayardan client_secret.json Seç ve Yükle",
                "📂 Choose client_secret.json from Computer"
        ));
        btnPickFile.getStyleClass().add("btn-primary");
        FxAnimations.attachButtonMicroInteraction(btnPickFile);
        btnPickFile.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle(I18n.trEn("Google OAuth client_secret.json Seçin", "Select Google OAuth client_secret.json"));
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON (*.json)", "*.json"));
            File selected = fc.showOpenDialog(helperStage);
            if (selected != null) {
                try {
                    GoogleOAuthGmailScanner.installClientSecretFile(appData, selected.toPath());
                    installedResult[0] = true;
                    String okMsg = I18n.trEn(
                            "✓ client_secret.json başarıyla doğrulandı ve kaydedildi!",
                            "✓ client_secret.json verified and installed successfully!"
                    );
                    lblHelperFeedback.setText(okMsg);
                    lblHelperFeedback.setStyle("-fx-text-fill: " + ThemePalette.toHex(ThemePalette.success()) + "; -fx-font-weight: bold;");
                    lblHelperFeedback.setVisible(true);
                    lblHelperFeedback.setManaged(true);
                    if (parentStatusLabel != null) parentStatusLabel.setText(okMsg);
                } catch (Exception ex) {
                    lblHelperFeedback.setText(ex.getMessage());
                    lblHelperFeedback.setStyle("-fx-text-fill: " + ThemePalette.toHex(ThemePalette.danger()) + "; -fx-font-weight: bold;");
                    lblHelperFeedback.setVisible(true);
                    lblHelperFeedback.setManaged(true);
                }
            }
        });

        Button btnSavePasted = new Button(I18n.trEn(
                "💾 Yapıştırılan JSON'u Doğrula ve Kaydet",
                "💾 Validate & Save Pasted JSON"
        ));
        btnSavePasted.getStyleClass().add("btn-secondary");
        FxAnimations.attachButtonMicroInteraction(btnSavePasted);
        btnSavePasted.setOnAction(e -> {
            try {
                GoogleOAuthGmailScanner.installClientSecretJsonContent(appData, txtPasteJson.getText());
                installedResult[0] = true;
                String okMsg = I18n.trEn(
                        "✓ Yapıştırılan JSON içeriği başarıyla doğrulandı ve client_secret.json olarak kaydedildi!",
                        "✓ Pasted JSON validated and saved as client_secret.json!"
                );
                lblHelperFeedback.setText(okMsg);
                lblHelperFeedback.setStyle("-fx-text-fill: " + ThemePalette.toHex(ThemePalette.success()) + "; -fx-font-weight: bold;");
                lblHelperFeedback.setVisible(true);
                lblHelperFeedback.setManaged(true);
                if (parentStatusLabel != null) parentStatusLabel.setText(okMsg);
            } catch (Exception ex) {
                lblHelperFeedback.setText(ex.getMessage());
                lblHelperFeedback.setStyle("-fx-text-fill: " + ThemePalette.toHex(ThemePalette.danger()) + "; -fx-font-weight: bold;");
                lblHelperFeedback.setVisible(true);
                lblHelperFeedback.setManaged(true);
            }
        });

        uploadActions.getChildren().addAll(btnPickFile, btnSavePasted);
        uploadCard.getChildren().addAll(lblStep4Title, uploadActions, txtPasteJson, lblHelperFeedback);
        stepsBox.getChildren().add(uploadCard);

        ScrollPane scroll = new ScrollPane(stepsBox);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        HBox footer = new HBox(10);
        footer.setAlignment(Pos.CENTER_RIGHT);
        Button btnDone = new Button(I18n.trEn("Tamam / Kapat", "Done / Close"));
        btnDone.getStyleClass().add("btn-primary");
        btnDone.setOnAction(e -> helperStage.close());
        footer.getChildren().add(btnDone);

        VBox root = new VBox(12, headerCard, scroll, footer);
        root.getStyleClass().add("root-pane");
        root.setPadding(new Insets(16, 20, 16, 20));

        Scene scene = new Scene(root, 720, 580);
        ThemePalette.applyFxTheme(scene);
        helperStage.setScene(scene);
        helperStage.showAndWait();

        return installedResult[0];
    }

    private static HBox createHelperStepCard(String stepNo, String title, String description, String linkLabel, String url) {
        HBox card = new HBox(12);
        card.getStyleClass().add("sg-card-elevated");
        card.setPadding(new Insets(12, 16, 12, 16));
        card.setAlignment(Pos.CENTER_LEFT);

        Label badge = new Label(stepNo);
        badge.getStyleClass().add("pill-badge-primary");
        badge.setMinWidth(Region.USE_PREF_SIZE);

        VBox textCol = new VBox(4);
        Label lblT = new Label(title);
        lblT.getStyleClass().add("sg-title-md");
        lblT.setWrapText(true);
        Label lblD = new Label(description);
        lblD.getStyleClass().add("sg-subtitle");
        lblD.setWrapText(true);
        textCol.getChildren().addAll(lblT, lblD);
        HBox.setHgrow(textCol, Priority.ALWAYS);

        Button btnOpenUrl = new Button(linkLabel);
        btnOpenUrl.getStyleClass().add("btn-secondary");
        btnOpenUrl.setMinWidth(Region.USE_PREF_SIZE);
        btnOpenUrl.setOnAction(e -> openExternalUrl(url));

        card.getChildren().addAll(badge, textCol, btnOpenUrl);
        return card;
    }

    private static void openExternalUrl(String url) {
        try {
            if (java.awt.Desktop.isDesktopSupported()) {
                java.awt.Desktop.getDesktop().browse(new java.net.URI(url));
            }
        } catch (Exception ignored) {
        }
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
