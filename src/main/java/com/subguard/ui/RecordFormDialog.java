package com.subguard.ui;

import com.subguard.model.*;
import com.subguard.model.Currency;
import com.subguard.pattern.factory.FinancialRecordFactory;
import com.subguard.service.ServiceTemplateCatalog;
import com.subguard.util.I18n;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicReference;

/**
 * SubLoom 4 Adımlı Animasyonlu Abonelik Ekleme / Düzenleme Sihirbazı (JavaFX Stage).
 * Adım 1: Hazır Şablon Çipleri ve Servis Seçimi
 * Adım 2: Tutar, Döviz ve Ödeme Periyodu
 * Adım 3: Tarih ve Hesap Detayları (Şirket modunda Departman & Lisans Koltukları)
 * Adım 4: Özet ve Kayıt Onayı
 */
public class RecordFormDialog {

    private static final int TOTAL_STEPS = 4;

    public static FinancialRecord showFx(javafx.stage.Window owner,
                                         FinancialRecord existingRecord,
                                         AccountType accountType) {
        AtomicReference<FinancialRecord> resultRef = new AtomicReference<>(null);
        AccountType accType = accountType != null ? accountType : AccountType.PERSONAL;
        boolean isCompany = accType == AccountType.COMPANY;

        Stage stage = new Stage();
        if (owner != null && owner.isShowing()) {
            stage.initOwner(owner);
            stage.initModality(Modality.WINDOW_MODAL);
        } else {
            stage.initModality(Modality.APPLICATION_MODAL);
        }
        stage.setTitle("SubLoom — " + (existingRecord == null
                ? I18n.trEn("Yeni Abonelik Ekle", "Add Subscription")
                : I18n.trEn("Aboneliği Düzenle", "Edit Subscription")));
        stage.setMinWidth(520);
        stage.setMinHeight(460);

        // Form Kontrolleri
        java.util.List<ServicePreset> availablePresets = ServiceTemplateCatalog.getPresetsForAccountType(accType);
        ComboBox<Object> cmbPreset = new ComboBox<>();
        cmbPreset.getItems().add(I18n.trEn("Hazır şablon seçin (isteğe bağlı)...", "Pick a preset template (optional)..."));
        cmbPreset.getItems().addAll(availablePresets);
        cmbPreset.getSelectionModel().selectFirst();
        cmbPreset.setMaxWidth(Double.MAX_VALUE);
        javafx.util.Callback<ListView<Object>, ListCell<Object>> presetCellFactory = lv -> new ListCell<>() {
            @Override
            protected void updateItem(Object item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                } else if (item instanceof ServicePreset p) {
                    StackPane logo = FxIcons.createServiceBrandAvatar(
                            p.getServiceName(), 22, ThemePalette.fxCategoryColor(p.getCategory()));
                    Label lbl = new Label(p.toString());
                    HBox row = new HBox(9, logo, lbl);
                    row.setAlignment(Pos.CENTER_LEFT);
                    setText(null);
                    setGraphic(row);
                } else {
                    setGraphic(null);
                    setText(item.toString());
                }
            }
        };
        cmbPreset.setCellFactory(presetCellFactory);
        cmbPreset.setButtonCell(presetCellFactory.call(null));

        TextField txtTitle = new TextField();
        txtTitle.setPromptText(isCompany
                ? I18n.trEn("Örn: GitHub Copilot, JetBrains, Figma, Google Workspace...", "e.g. GitHub Copilot, JetBrains, Figma, Google Workspace...")
                : I18n.trEn("Örn: Netflix, Spotify, Google AI Pro, iCloud+...", "e.g. Netflix, Spotify, Google AI Pro, iCloud+..."));

        ComboBox<Category> cmbCategory = new ComboBox<>();
        cmbCategory.getItems().addAll(Category.values());
        cmbCategory.setValue(isCompany ? Category.SOFTWARE : Category.STREAMING);
        cmbCategory.setMaxWidth(Double.MAX_VALUE);

        TextField txtAmount = new TextField();
        txtAmount.setPromptText("0.00");

        ComboBox<Currency> cmbCurrency = new ComboBox<>();
        cmbCurrency.getItems().addAll(Currency.values());
        cmbCurrency.setValue(Currency.TRY);
        cmbCurrency.setMaxWidth(Double.MAX_VALUE);

        ComboBox<BillingCycle> cmbCycle = new ComboBox<>();
        if (isCompany) {
            cmbCycle.getItems().addAll(BillingCycle.values());
        } else {
            cmbCycle.getItems().addAll(BillingCycle.MONTHLY, BillingCycle.ANNUAL);
        }
        cmbCycle.setValue(BillingCycle.MONTHLY);
        cmbCycle.setMaxWidth(Double.MAX_VALUE);

        TextField txtDiscount = new TextField("0");
        txtDiscount.setPromptText("0 - 90");

        DatePicker datePicker = new DatePicker(LocalDate.now());
        datePicker.setMaxWidth(Double.MAX_VALUE);

        TextField txtEmail = new TextField();
        txtEmail.setPromptText(isCompany ? "finans@sirket.com / AWS" : "isim@mail.com");

        CheckBox chkActive = new CheckBox(I18n.trEn("Abonelik aktif olarak takip edilsin", "Subscription is active"));
        chkActive.setSelected(true);

        ComboBox<String> cmbPaymentMethod = new ComboBox<>();
        cmbPaymentMethod.getItems().addAll(
                I18n.translatePaymentMethod("Kredi Kartı"),
                I18n.translatePaymentMethod("Sanal Kart"),
                I18n.translatePaymentMethod("Kurumsal Ticari Kart"),
                I18n.translatePaymentMethod("Banka / Otomatik Ödeme"),
                I18n.translatePaymentMethod("App Store / Google Play")
        );
        cmbPaymentMethod.setEditable(true);
        cmbPaymentMethod.setValue(I18n.translatePaymentMethod(isCompany ? "Kurumsal Ticari Kart" : "Kredi Kartı"));
        cmbPaymentMethod.setMaxWidth(Double.MAX_VALUE);

        TextField txtAssignedMembers = new TextField();
        txtAssignedMembers.setPromptText("ahmet@sirket.com, ayse@sirket.com");

        ComboBox<String> cmbDept = new ComboBox<>();
        for (String d : ServiceTemplateCatalog.CORPORATE_DEPARTMENTS) {
            cmbDept.getItems().add(I18n.translateDepartment(d));
        }
        cmbDept.setEditable(true);
        cmbDept.setValue(I18n.translateDepartment(isCompany ? "Mühendislik" : "Genel"));
        cmbDept.setMaxWidth(Double.MAX_VALUE);

        Spinner<Integer> spnTotalSeats = new Spinner<>(1, 10000, 1);
        spnTotalSeats.setEditable(true);
        spnTotalSeats.setMaxWidth(Double.MAX_VALUE);

        Spinner<Integer> spnUsedSeats = new Spinner<>(0, 10000, 1);
        spnUsedSeats.setEditable(true);
        spnUsedSeats.setMaxWidth(Double.MAX_VALUE);

        Spinner<Integer> spnContractNoticeDays = new Spinner<>(0, 180, isCompany ? 30 : 0);
        spnContractNoticeDays.setEditable(true);
        spnContractNoticeDays.setMaxWidth(Double.MAX_VALUE);

        CheckBox chkPricePerSeat = new CheckBox(I18n.trEn(
                "Kullanıcı / Lisans Başına Fiyatlandırma (Tutar × Toplam Lisans)",
                "Per-Seat Pricing (Unit Price × Total License Seats)"
        ));
        chkPricePerSeat.setStyle("-fx-font-weight: bold;");

        TextField txtVatRate = new TextField("20");
        txtVatRate.setPromptText("20, 10, 0");

        CheckBox chkReverseChargeVat = new CheckBox(I18n.trEn(
                "Yurt Dışı SaaS Sorumlu Sıfatıyla KDV (KDV-2)",
                "Foreign SaaS Reverse-Charge VAT (KDV-2)"
        ));

        TextField txtWithholdingRate = new TextField("0");
        txtWithholdingRate.setPromptText("0, 15, 20");

        TextField txtVendorTaxId = new TextField();
        txtVendorTaxId.setPromptText(I18n.trEn("Satıcı VKN / Vergi Kimlik No", "Vendor Tax ID / VAT Number"));

        // Mevcut kayıt düzenleniyorsa alanları doldur
        if (existingRecord != null) {
            txtTitle.setText(existingRecord.getTitle());
            txtAmount.setText(existingRecord.getBaseAmount().toPlainString());
            cmbCurrency.setValue(existingRecord.getCurrency());
            cmbCategory.setValue(existingRecord.getCategory());
            chkPricePerSeat.setSelected(existingRecord.isPricePerSeat());
            txtVatRate.setText(existingRecord.getVatRate().toPlainString());
            chkReverseChargeVat.setSelected(existingRecord.isReverseChargeVat());
            txtWithholdingRate.setText(existingRecord.getWithholdingRate().toPlainString());
            txtVendorTaxId.setText(existingRecord.getVendorTaxId());
            if (existingRecord.getDepartment() != null && !existingRecord.getDepartment().isBlank()) {
                cmbDept.setValue(I18n.translateDepartment(existingRecord.getDepartment()));
            }
            if (existingRecord.getPaymentMethod() != null && !existingRecord.getPaymentMethod().isBlank()) {
                cmbPaymentMethod.setValue(I18n.translatePaymentMethod(existingRecord.getPaymentMethod()));
            }
            if (existingRecord instanceof Subscription sub) {
                cmbCycle.setValue(sub.getBillingCycle());
                datePicker.setValue(sub.getBillingStartDate());
                txtEmail.setText(sub.getAssociatedEmail());
                chkActive.setSelected(sub.isActive());
                spnTotalSeats.getValueFactory().setValue(Math.max(1, sub.getLicenseTotalSeats()));
                spnUsedSeats.getValueFactory().setValue(Math.max(0, sub.getLicenseUsedSeats()));
                spnContractNoticeDays.getValueFactory().setValue(Math.max(0, sub.getContractNoticeDays()));
                txtAssignedMembers.setText(sub.getAssignedMembers());
                if (sub instanceof AnnualSubscription annual) {
                    txtDiscount.setText(annual.getDiscountPercent().toPlainString());
                }
            } else if (existingRecord instanceof OneTimeExpense exp) {
                if (!cmbCycle.getItems().contains(BillingCycle.ONE_TIME)) {
                    cmbCycle.getItems().add(BillingCycle.ONE_TIME);
                }
                cmbCycle.setValue(BillingCycle.ONE_TIME);
                datePicker.setValue(exp.getPurchaseDate());
                txtEmail.setText(exp.getVendor());
            }
        }

        Label lblPresetInfo = new Label();
        lblPresetInfo.getStyleClass().add("pill-badge-success");
        lblPresetInfo.setVisible(false);
        lblPresetInfo.setManaged(false);

        boolean[] suppressPresetComboEvent = {false};
        java.util.List<Button> chipButtons = new java.util.ArrayList<>();

        java.util.function.Consumer<ServicePreset> applyPresetValues = preset -> {
            if (preset == null) return;
            txtTitle.setText(preset.getFullTitle());
            txtAmount.setText(preset.getDefaultAmount().toPlainString());
            cmbCurrency.setValue(preset.getCurrency());
            cmbCategory.setValue(preset.getCategory());
            if (isCompany) {
                cmbDept.setValue(I18n.translateDepartment(ServiceTemplateCatalog.suggestDepartmentForService(preset.getFullTitle(), preset.getCategory())));
            }
            if (cmbCycle.getItems().contains(preset.getCycle())) {
                cmbCycle.setValue(preset.getCycle());
            }
            lblPresetInfo.setText("✓ " + preset.getFullTitle() + "  •  "
                    + preset.getDefaultAmount().toPlainString() + " " + preset.getCurrency().getSymbol()
                    + " (" + preset.getCycle().getLabel() + ")");
            lblPresetInfo.setVisible(true);
            lblPresetInfo.setManaged(true);
        };

        cmbPreset.setOnAction(e -> {
            if (suppressPresetComboEvent[0]) return;
            Object sel = cmbPreset.getValue();
            if (sel instanceof ServicePreset preset) {
                applyPresetValues.accept(preset);
                for (Button b : chipButtons) {
                    boolean match = preset.getFullTitle().equals(b.getUserData());
                    b.getStyleClass().removeAll("btn-secondary", "btn-tinted-primary");
                    b.getStyleClass().add(match ? "btn-tinted-primary" : "btn-secondary");
                }
            }
        });

        // Sihirbaz Üst Başlık ve İlerleme Çubuğu
        Label lblStepBadge = new Label();
        lblStepBadge.getStyleClass().add("pill-badge-primary");
        lblStepBadge.setMinWidth(Region.USE_PREF_SIZE);

        Label lblStepTitle = new Label();
        lblStepTitle.getStyleClass().add("sg-title-lg");

        ProgressBar stepProgress = new ProgressBar(0.25);
        stepProgress.setMaxWidth(Double.MAX_VALUE);
        stepProgress.setPrefHeight(8);

        VBox headerCard = new VBox(8);
        headerCard.getStyleClass().add("sg-card");
        headerCard.setPadding(new Insets(14, 18, 14, 18));
        HBox topRow = new HBox(10);
        topRow.setAlignment(Pos.CENTER_LEFT);
        Region topSpacer = new Region();
        HBox.setHgrow(topSpacer, Priority.ALWAYS);
        topRow.getChildren().addAll(lblStepTitle, topSpacer, lblStepBadge);
        headerCard.getChildren().addAll(topRow, stepProgress);

        StackPane stepHolder = new StackPane();
        ScrollPane stepScroll = new ScrollPane(stepHolder);
        stepScroll.setFitToWidth(true);
        stepScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(stepScroll, Priority.ALWAYS);

        Label lblError = new Label();
        lblError.setWrapText(true);
        lblError.setStyle("-fx-text-fill: " + ThemePalette.toHex(ThemePalette.danger()) + "; -fx-font-weight: bold; -fx-font-size: 12px;");
        lblError.setVisible(false);
        lblError.setManaged(false);

        // Adım 1 Görünümü: Şablonlar & Servis Adı
        VBox step1Pane = new VBox(12);
        step1Pane.getStyleClass().add("sg-card");
        step1Pane.setPadding(new Insets(18, 20, 18, 20));

        FlowPane quickChips = new FlowPane(8, 8);
        Label lblQuickPick = new Label(isCompany
                ? I18n.trEn("Kurumsal Servis Şablonları (Tek Tıkla Doldur):", "Corporate Service Templates (One-Click Fill):")
                : I18n.trEn("Popüler Servisler (Tek Tıkla Doldur):", "Popular Services (One-Click Fill):"));
        lblQuickPick.getStyleClass().add("sg-muted");

        java.util.List<ServicePreset> distinctBrandChips = new java.util.ArrayList<>();
        java.util.Set<String> seenBrands = new java.util.HashSet<>();
        for (ServicePreset p : availablePresets) {
            if (seenBrands.add(p.getServiceName())) {
                distinctBrandChips.add(p);
                if (distinctBrandChips.size() >= 8) break;
            }
        }

        for (ServicePreset preset : distinctBrandChips) {
            Button chip = new Button(
                    preset.getServiceName(),
                    FxIcons.createServiceBrandAvatar(preset.getServiceName(), 22, ThemePalette.fxCategoryColor(preset.getCategory()))
            );
            chip.setUserData(preset.getFullTitle());
            chip.getStyleClass().add("btn-secondary");
            chip.setStyle("-fx-padding: 5 12 5 12; -fx-font-size: 11.5px;");
            chip.setMinWidth(Region.USE_PREF_SIZE);
            FxAnimations.attachButtonMicroInteraction(chip);
            chipButtons.add(chip);
            chip.setOnAction(ev -> {
                suppressPresetComboEvent[0] = true;
                try {
                    cmbPreset.setValue(preset);
                } finally {
                    suppressPresetComboEvent[0] = false;
                }
                applyPresetValues.accept(preset);
                for (Button b : chipButtons) {
                    b.getStyleClass().removeAll("btn-secondary", "btn-tinted-primary");
                    b.getStyleClass().add(b == chip ? "btn-tinted-primary" : "btn-secondary");
                }
            });
            quickChips.getChildren().add(chip);
        }

        step1Pane.getChildren().addAll(
                lblQuickPick,
                quickChips,
                lblPresetInfo,
                createFieldBlock(I18n.trEn("Tüm Hazır Şablonlar", "All Service Templates"), cmbPreset),
                createTitleFieldWithLiveLogo(I18n.trEn("Abonelik / Servis Adı *", "Subscription / Service Name *"), txtTitle, cmbCategory),
                createFieldBlock(I18n.trEn("Kategori *", "Category *"), cmbCategory)
        );
        if (isCompany) {
            step1Pane.getChildren().add(
                    createFieldBlock(I18n.trEn("Departman / Ekip *", "Department / Team *"), cmbDept)
            );
        }

        // Adım 2 Görünümü: Tutar ve Ödeme Periyodu
        VBox step2Pane = new VBox(14);
        step2Pane.getStyleClass().add("sg-card");
        step2Pane.setPadding(new Insets(20, 22, 20, 22));

        HBox amountRow = new HBox(12);
        VBox amtBox = createFieldBlock(I18n.trEn("Tutar *", "Amount *"), txtAmount);
        VBox curBox = createFieldBlock(I18n.trEn("Para Birimi *", "Currency *"), cmbCurrency);
        HBox.setHgrow(amtBox, Priority.ALWAYS);
        curBox.setMinWidth(130);
        amountRow.getChildren().addAll(amtBox, curBox);

        VBox discountBlock = createFieldBlock(
                I18n.trEn("Yıllık Plan İndirim Oranı (%)", "Annual Plan Discount (%)"),
                txtDiscount
        );
        Runnable syncDiscountVisibility = () -> {
            boolean isAnnual = cmbCycle.getValue() == BillingCycle.ANNUAL;
            discountBlock.setVisible(isAnnual);
            discountBlock.setManaged(isAnnual);
        };
        cmbCycle.setOnAction(e -> syncDiscountVisibility.run());
        syncDiscountVisibility.run();

        step2Pane.getChildren().addAll(
                amountRow,
                createFieldBlock(I18n.trEn("Ödeme Periyodu *", "Billing Cycle *"), cmbCycle),
                discountBlock
        );
        if (isCompany) {
            step2Pane.getChildren().add(chkPricePerSeat);
        }

        // Adım 3 Görünümü: Tarih ve Detaylar
        VBox step3Pane = new VBox(14);
        step3Pane.getStyleClass().add("sg-card");
        step3Pane.setPadding(new Insets(20, 22, 20, 22));

        step3Pane.getChildren().addAll(
                createFieldBlock(I18n.trEn("Başlangıç / Son Ödeme Tarihi *", "Start / Billing Date *"), datePicker),
                createFieldBlock(I18n.trEn("Ödeme Yöntemi / Kart Bilgisi", "Payment Method / Card"), cmbPaymentMethod),
                createFieldBlock(I18n.trEn("Bağlı E-posta veya Sağlayıcı Notu", "Associated Email or Vendor Note"), txtEmail),
                chkActive
        );

        if (isCompany) {
            HBox seatsRow = new HBox(12);
            VBox totBox = createFieldBlock(I18n.trEn("Toplam Lisans (Seat)", "Total License Seats"), spnTotalSeats);
            VBox usedBox = createFieldBlock(I18n.trEn("Kullanılan Lisans", "Used License Seats"), spnUsedSeats);
            HBox.setHgrow(totBox, Priority.ALWAYS);
            HBox.setHgrow(usedBox, Priority.ALWAYS);
            seatsRow.getChildren().addAll(totBox, usedBox);

            HBox taxRatesRow = new HBox(12);
            VBox vatBox = createFieldBlock(I18n.trEn("KDV Oranı (%)", "VAT Rate (%)"), txtVatRate);
            VBox stopajBox = createFieldBlock(I18n.trEn("Stopaj Oranı (%)", "Withholding Rate (%)"), txtWithholdingRate);
            HBox.setHgrow(vatBox, Priority.ALWAYS);
            HBox.setHgrow(stopajBox, Priority.ALWAYS);
            taxRatesRow.getChildren().addAll(vatBox, stopajBox);

            step3Pane.getChildren().addAll(
                    new Separator(),
                    seatsRow,
                    createFieldBlock(I18n.trEn("Atanan Çalışan E-postaları (Offboarding Takibi)", "Assigned Employee Emails (Offboarding)"), txtAssignedMembers),
                    createFieldBlock(I18n.trEn("Sözleşme Otomatik Yenileme İhbar Süresi (Gün — 0: Yok)", "Contract Auto-Renewal Notice Period (Days — 0: None)"), spnContractNoticeDays),
                    new Separator(),
                    taxRatesRow,
                    chkReverseChargeVat,
                    createFieldBlock(I18n.trEn("Satıcı VKN / Vergi No", "Vendor Tax ID / VKN"), txtVendorTaxId)
            );
        }

        // Adım 4 Görünümü: Özet ve Onay
        VBox step4Pane = new VBox(12);
        step4Pane.getStyleClass().add("sg-card");
        step4Pane.setPadding(new Insets(20, 22, 20, 22));
        VBox summaryRowsBox = new VBox(10);
        step4Pane.getChildren().add(summaryRowsBox);

        // Alt Butonlar
        Button btnCancel = new Button(I18n.trEn("Vazgeç", "Cancel"));
        btnCancel.getStyleClass().add("btn-ghost");
        btnCancel.setOnAction(e -> stage.close());

        Button btnBack = new Button(I18n.trEn("Geri", "Back"), FxIcons.chevronLeft(15, ThemePalette.fxTextPrimary()));
        btnBack.getStyleClass().add("btn-secondary");

        Button btnQuickSave = new Button(I18n.trEn("Hızlı Kaydet", "Quick Save"), FxIcons.check(14, ThemePalette.fxPrimary()));
        btnQuickSave.getStyleClass().add("btn-secondary");
        btnQuickSave.setStyle("-fx-border-color: " + ThemePalette.toHex(ThemePalette.primary()) + "; -fx-text-fill: " + ThemePalette.toHex(ThemePalette.primary()) + "; -fx-font-weight: bold;");

        Button btnNext = new Button();
        btnNext.getStyleClass().add("btn-primary");

        FxAnimations.attachButtonMicroInteraction(btnBack);
        FxAnimations.attachButtonMicroInteraction(btnQuickSave);
        FxAnimations.attachButtonMicroInteraction(btnNext);

        Region footerSpacer = new Region();
        HBox.setHgrow(footerSpacer, Priority.ALWAYS);
        HBox footer = new HBox(10, btnCancel, footerSpacer, btnBack, btnQuickSave, btnNext);
        footer.setAlignment(Pos.CENTER_LEFT);

        int[] currentStep = {0};

        Runnable populateSummary = () -> {
            summaryRowsBox.getChildren().clear();
            Label sumHeader = new Label(I18n.trEn("Kayıt Özeti — Lütfen bilgileri kontrol edin", "Subscription Summary — Please review"));
            sumHeader.getStyleClass().add("sg-title-md");
            summaryRowsBox.getChildren().add(sumHeader);

            VBox infoCard = new VBox(8);
            infoCard.getStyleClass().add("sg-card-elevated");
            infoCard.setPadding(new Insets(14, 16, 14, 16));

            infoCard.getChildren().addAll(
                    createSummaryLine(I18n.trEn("Servis Adı", "Service Name"), txtTitle.getText().trim()),
                    createSummaryLine(I18n.trEn("Kategori", "Category"), cmbCategory.getValue() != null ? cmbCategory.getValue().getLocalizedName() : "-"),
                    createSummaryLine(I18n.trEn("Tutar & Birim", "Amount & Currency"), txtAmount.getText().trim() + " " + (cmbCurrency.getValue() != null ? cmbCurrency.getValue().getSymbol() : "")),
                    createSummaryLine(I18n.trEn("Periyot", "Billing Cycle"), cmbCycle.getValue() != null ? cmbCycle.getValue().getLabel() : "-"),
                    createSummaryLine(I18n.trEn("Başlangıç Tarihi", "Start Date"), datePicker.getValue() != null ? I18n.formatDate(datePicker.getValue()) : "-"),
                    createSummaryLine(I18n.trEn("E-posta / Hesap", "Account / Email"), txtEmail.getText().isBlank() ? "—" : txtEmail.getText().trim())
            );
            if (isCompany) {
                String deptVal = cmbDept.getEditor().getText() != null && !cmbDept.getEditor().getText().isBlank()
                        ? cmbDept.getEditor().getText().trim()
                        : (cmbDept.getValue() != null && !cmbDept.getValue().isBlank() ? cmbDept.getValue().trim() : "Genel");
                infoCard.getChildren().addAll(
                        createSummaryLine(I18n.trEn("Departman", "Department"), deptVal),
                        createSummaryLine(I18n.trEn("Lisans Koltuk", "License Seats"), spnUsedSeats.getValue() + " / " + spnTotalSeats.getValue())
                );
                if (chkPricePerSeat.isSelected()) {
                    try {
                        BigDecimal unitAmt = new BigDecimal(txtAmount.getText().trim().replace(',', '.'));
                        BigDecimal totAmt = unitAmt.multiply(BigDecimal.valueOf(spnTotalSeats.getValue()));
                        infoCard.getChildren().add(createSummaryLine(
                                I18n.trEn("Koltuk Başına Hesap", "Per-Seat Pricing"),
                                unitAmt + " × " + spnTotalSeats.getValue() + " Seat = " + totAmt + " " + (cmbCurrency.getValue() != null ? cmbCurrency.getValue().getSymbol() : "")
                        ));
                    } catch (Exception ignored) {
                    }
                }
                String taxLine = "KDV %" + txtVatRate.getText().trim()
                        + (chkReverseChargeVat.isSelected() ? " (KDV-2 Sorumlu)" : "")
                        + (!"0".equals(txtWithholdingRate.getText().trim()) ? " | Stopaj %" + txtWithholdingRate.getText().trim() : "");
                infoCard.getChildren().add(createSummaryLine(I18n.trEn("Vergi Durumu", "Tax Status"), taxLine));
                if (!txtVendorTaxId.getText().isBlank()) {
                    infoCard.getChildren().add(createSummaryLine(I18n.trEn("Satıcı VKN", "Vendor Tax ID"), txtVendorTaxId.getText().trim()));
                }
            }
            summaryRowsBox.getChildren().add(infoCard);
        };

        Runnable saveAndClose = () -> {
            if (txtTitle.getText().trim().isEmpty()) {
                lblError.setText(I18n.trEn("Lütfen abonelik/servis adını girin.", "Please enter a service name."));
                lblError.setVisible(true);
                lblError.setManaged(true);
                txtTitle.requestFocus();
                return;
            }
            BigDecimal amount;
            try {
                amount = new BigDecimal(txtAmount.getText().trim().replace(',', '.'));
                if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                    throw new NumberFormatException();
                }
            } catch (Exception ex) {
                lblError.setText(I18n.trEn("Lütfen 0'dan büyük geçerli bir tutar girin (Örn: 229.99).", "Please enter a valid positive amount."));
                lblError.setVisible(true);
                lblError.setManaged(true);
                return;
            }
            try {
                String title = txtTitle.getText().trim();
                Currency currency = cmbCurrency.getValue();
                Category category = cmbCategory.getValue();
                LocalDate date = datePicker.getValue() != null ? datePicker.getValue() : LocalDate.now();
                String email = txtEmail.getText().trim();
                BillingCycle cycle = cmbCycle.getValue();

                FinancialRecord created;
                if (existingRecord != null) {
                    String id = existingRecord.getId();
                    LocalDate createdAt = existingRecord.getCreatedAt();
                    if (cycle == BillingCycle.ONE_TIME) {
                        created = new OneTimeExpense(id, title, amount, currency, category, createdAt, date,
                                email.isEmpty() ? "Genel" : email);
                    } else if (cycle == BillingCycle.ANNUAL) {
                        BigDecimal disc = BigDecimal.ZERO;
                        try {
                            disc = new BigDecimal(txtDiscount.getText().trim().replace(',', '.'));
                        } catch (Exception ignored) {
                        }
                        created = new AnnualSubscription(id, title, amount, currency, category, createdAt, date,
                                chkActive.isSelected(), email, disc);
                    } else {
                        created = new MonthlySubscription(id, title, amount, currency, category, createdAt, date,
                                chkActive.isSelected(), email);
                    }
                    created.setWorkspaceId(existingRecord.getWorkspaceId());
                } else {
                    if (cycle == BillingCycle.ONE_TIME) {
                        created = FinancialRecordFactory.createOneTimeExpense(
                                title, amount, currency, category, date, email.isEmpty() ? "Genel" : email
                        );
                    } else if (cycle == BillingCycle.ANNUAL) {
                        BigDecimal disc = BigDecimal.ZERO;
                        try {
                            disc = new BigDecimal(txtDiscount.getText().trim().replace(',', '.'));
                        } catch (Exception ignored) {
                        }
                        AnnualSubscription sub = FinancialRecordFactory.createDiscountedAnnualSubscription(
                                title, amount, currency, category, date, email, disc
                        );
                        sub.setActive(chkActive.isSelected());
                        created = sub;
                    } else {
                        Subscription sub = FinancialRecordFactory.createSubscription(
                                cycle, title, amount, currency, category, date, email
                        );
                        sub.setActive(chkActive.isSelected());
                        created = sub;
                    }
                }

                String selectedDept = cmbDept.getEditor().getText();
                if (selectedDept == null || selectedDept.isBlank()) {
                    selectedDept = cmbDept.getValue();
                }

                String selectedMethod = cmbPaymentMethod.getEditor().getText();
                if (selectedMethod == null || selectedMethod.isBlank()) {
                    selectedMethod = cmbPaymentMethod.getValue();
                }

                if (created instanceof Subscription sub) {
                    if (existingRecord instanceof Subscription oldSub) {
                        sub.copyExtendedMetadataFrom(oldSub);
                    }
                    sub.setPaymentMethod(selectedMethod);
                    if (isCompany) {
                        sub.setDepartment(selectedDept == null || selectedDept.isBlank() ? "Genel" : selectedDept.trim());
                        int tot = spnTotalSeats.getValue();
                        int used = Math.min(tot, spnUsedSeats.getValue());
                        sub.setLicenseTotalSeats(tot);
                        sub.setLicenseUsedSeats(used);
                        sub.setAssignedMembers(txtAssignedMembers.getText());
                        sub.setContractNoticeDays(spnContractNoticeDays.getValue() != null ? spnContractNoticeDays.getValue() : 0);
                    } else {
                        sub.setDepartment("Kişisel");
                        sub.setLicenseTotalSeats(1);
                        sub.setLicenseUsedSeats(1);
                    }
                } else {
                    created.setPaymentMethod(selectedMethod);
                    created.setDepartment(isCompany
                            ? (selectedDept == null || selectedDept.isBlank() ? "Genel" : selectedDept.trim())
                            : "Kişisel");
                }

                BigDecimal vat = BigDecimal.ZERO;
                try {
                    vat = new BigDecimal(txtVatRate.getText().trim().replace(',', '.'));
                } catch (Exception ignored) {
                }
                BigDecimal withholding = BigDecimal.ZERO;
                try {
                    withholding = new BigDecimal(txtWithholdingRate.getText().trim().replace(',', '.'));
                } catch (Exception ignored) {
                }

                created.setPricePerSeat(isCompany && chkPricePerSeat.isSelected());
                created.setVatRate(isCompany ? vat : BigDecimal.ZERO);
                created.setReverseChargeVat(isCompany && chkReverseChargeVat.isSelected());
                created.setWithholdingRate(isCompany ? withholding : BigDecimal.ZERO);
                created.setVendorTaxId(isCompany ? txtVendorTaxId.getText().trim() : "");

                resultRef.set(created);
                stage.close();
            } catch (Exception ex) {
                lblError.setText(ex.getMessage());
                lblError.setVisible(true);
                lblError.setManaged(true);
            }
        };

        Runnable updateQuickSaveVisibility = () -> {
            boolean hasTitleAndAmount = !txtTitle.getText().trim().isEmpty() && !txtAmount.getText().trim().isEmpty();
            boolean showQuick = currentStep[0] < TOTAL_STEPS - 1 && hasTitleAndAmount;
            btnQuickSave.setVisible(showQuick);
            btnQuickSave.setManaged(showQuick);
        };
        txtTitle.textProperty().addListener((obs, o, n) -> updateQuickSaveVisibility.run());
        txtAmount.textProperty().addListener((obs, o, n) -> updateQuickSaveVisibility.run());
        btnQuickSave.setOnAction(e -> saveAndClose.run());

        Runnable updateStepView = () -> {
            lblError.setVisible(false);
            lblError.setManaged(false);
            int s = currentStep[0];
            lblStepBadge.setText(I18n.trEn("Adım ", "Step ") + (s + 1) + " / " + TOTAL_STEPS);
            stepProgress.setProgress((s + 1) / (double) TOTAL_STEPS);
            btnBack.setDisable(s == 0);
            updateQuickSaveVisibility.run();

            String[] titlesTr = {"1. Servis ve Kategori", "2. Ücret ve Ödeme Periyodu", "3. Tarih ve Detaylar", "4. Özet ve Kaydet"};
            String[] titlesEn = {"1. Service & Category", "2. Price & Billing Cycle", "3. Date & Details", "4. Review & Save"};
            lblStepTitle.setText(I18n.trEn(titlesTr[s], titlesEn[s]));

            if (s < TOTAL_STEPS - 1) {
                btnNext.setText(I18n.trEn("İleri", "Next"));
                btnNext.setGraphic(FxIcons.chevronRight(15, Color.WHITE));
                btnNext.setContentDisplay(ContentDisplay.RIGHT);
            } else {
                populateSummary.run();
                btnNext.setText(I18n.trEn("Kaydet ve Tamamla", "Save Subscription"));
                btnNext.setGraphic(FxIcons.check(15, Color.WHITE));
                btnNext.setContentDisplay(ContentDisplay.LEFT);
            }

            Node targetPane = switch (s) {
                case 0 -> step1Pane;
                case 1 -> step2Pane;
                case 2 -> step3Pane;
                default -> step4Pane;
            };
            stepHolder.getChildren().setAll(targetPane);
        };

        btnBack.setOnAction(e -> {
            if (currentStep[0] > 0) {
                currentStep[0]--;
                updateStepView.run();
                FxAnimations.playStepSlide(stepHolder.getChildren().get(0), false);
            }
        });

        btnNext.setOnAction(e -> {
            int s = currentStep[0];
            if (s == 0) {
                if (txtTitle.getText().trim().isEmpty()) {
                    lblError.setText(I18n.trEn("Lütfen abonelik/servis adını girin.", "Please enter a service name."));
                    lblError.setVisible(true);
                    lblError.setManaged(true);
                    txtTitle.requestFocus();
                    return;
                }
            } else if (s == 1) {
                try {
                    BigDecimal val = new BigDecimal(txtAmount.getText().trim().replace(',', '.'));
                    if (val.compareTo(BigDecimal.ZERO) <= 0) {
                        throw new NumberFormatException();
                    }
                } catch (Exception ex) {
                    lblError.setText(I18n.trEn("Lütfen 0'dan büyük geçerli bir tutar girin (Örn: 229.99).", "Please enter a valid positive amount."));
                    lblError.setVisible(true);
                    lblError.setManaged(true);
                    txtAmount.requestFocus();
                    return;
                }
            } else if (s == 2) {
                if (datePicker.getValue() == null) {
                    lblError.setText(I18n.trEn("Lütfen geçerli bir tarih seçin.", "Please select a valid date."));
                    lblError.setVisible(true);
                    lblError.setManaged(true);
                    return;
                }
            }

            if (s < TOTAL_STEPS - 1) {
                currentStep[0]++;
                updateStepView.run();
                FxAnimations.playStepSlide(stepHolder.getChildren().get(0), true);
            } else {
                saveAndClose.run();
            }
        });

        VBox root = new VBox(14, headerCard, stepScroll, lblError, footer);
        root.getStyleClass().add("root-pane");
        root.setPadding(new Insets(18, 22, 18, 22));

        updateStepView.run();

        Scene scene = new Scene(root, 620, 540);
        ThemePalette.applyFxTheme(scene);
        stage.setScene(scene);
        stage.showAndWait();

        return resultRef.get();
    }

    private static VBox createTitleFieldWithLiveLogo(String labelText, TextField txtTitle, ComboBox<Category> cmbCategory) {
        StackPane liveLogoHolder = new StackPane();
        liveLogoHolder.setPrefSize(34, 34);
        liveLogoHolder.setMinSize(34, 34);
        liveLogoHolder.setMaxSize(34, 34);
        Runnable updateLiveLogo = () -> {
            Category cat = cmbCategory.getValue() != null ? cmbCategory.getValue() : Category.SOFTWARE;
            String titleVal = txtTitle.getText() != null && !txtTitle.getText().isBlank() ? txtTitle.getText() : "SubLoom";
            liveLogoHolder.getChildren().setAll(
                    FxIcons.createServiceBrandAvatar(titleVal, 34, ThemePalette.fxCategoryColor(cat))
            );
        };
        updateLiveLogo.run();
        txtTitle.textProperty().addListener((obs, o, n) -> updateLiveLogo.run());
        cmbCategory.valueProperty().addListener((obs, o, n) -> updateLiveLogo.run());
        HBox.setHgrow(txtTitle, Priority.ALWAYS);
        HBox row = new HBox(10, liveLogoHolder, txtTitle);
        row.setAlignment(Pos.CENTER_LEFT);
        VBox box = new VBox(5);
        Label lbl = new Label(labelText);
        lbl.setStyle("-fx-font-weight: bold; -fx-font-size: 12px; -fx-text-fill: " + ThemePalette.toHex(ThemePalette.textSecondary()) + ";");
        box.getChildren().addAll(lbl, row);
        return box;
    }

    private static VBox createFieldBlock(String labelText, Control control) {
        VBox box = new VBox(5);
        Label lbl = new Label(labelText);
        lbl.setStyle("-fx-font-weight: bold; -fx-font-size: 12px; -fx-text-fill: " + ThemePalette.toHex(ThemePalette.textSecondary()) + ";");
        box.getChildren().addAll(lbl, control);
        return box;
    }

    private static HBox createSummaryLine(String key, String value) {
        HBox row = new HBox(10);
        row.setAlignment(Pos.CENTER_LEFT);
        Label k = new Label(key);
        k.getStyleClass().add("sg-muted");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        Label v = new Label(value);
        v.setStyle("-fx-font-weight: bold; -fx-font-size: 13px;");
        row.getChildren().addAll(k, sp, v);
        return row;
    }
}
