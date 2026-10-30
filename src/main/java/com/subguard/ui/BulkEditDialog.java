package com.subguard.ui;

import com.subguard.model.AccountType;
import com.subguard.model.Category;
import com.subguard.model.Currency;
import com.subguard.model.FinancialRecord;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.ServiceTemplateCatalog;
import com.subguard.util.I18n;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Birden fazla abonelik seçildiğinde kategori, durum (Aktif/Pasif), ödeme yöntemi,
 * bağlı e-posta, hatırlatıcı günü, departman, çalışan lisans ataması ve toplu fiyat/oran
 * değişimini tek seferde uygulayan modern toplu düzenleme (Bulk Edit) penceresi.
 */
public final class BulkEditDialog {

    private BulkEditDialog() {
    }

    public static BudgetAnalysisService.BulkUpdateSpec showFx(
            Stage owner,
            List<FinancialRecord> selectedRecords,
            AccountType accountType
    ) {
        if (selectedRecords == null || selectedRecords.isEmpty()) {
            return null;
        }
        boolean isCompany = accountType == AccountType.COMPANY;
        AtomicReference<BudgetAnalysisService.BulkUpdateSpec> resultRef = new AtomicReference<>(null);

        Stage stage = new Stage();
        if (owner != null) {
            stage.initOwner(owner);
        }
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setTitle(I18n.trEn(
                "Toplu Abonelik Düzenleme (" + selectedRecords.size() + " Kayıt)",
                "Bulk Edit Subscriptions (" + selectedRecords.size() + " Records)"
        ));
        stage.setMinWidth(580);
        stage.setMinHeight(540);

        // Üst Başlık ve Seçili Aboneliklerin Gerçek Logolu Önizleme Şeridi
        VBox headerCard = new VBox(10);
        headerCard.getStyleClass().add("sg-card-elevated");
        headerCard.setPadding(new Insets(14, 18, 14, 18));

        Label lblTitle = new Label(I18n.trEn(
                selectedRecords.size() + " Abonelik İçin Toplu Düzenleme",
                "Bulk Edit for " + selectedRecords.size() + " Subscriptions"
        ));
        lblTitle.setStyle("-fx-font-size: 16px; -fx-font-weight: 800;");

        Label lblSubtitle = new Label(I18n.trEn(
                "Yalnızca değiştirmek istediğiniz alanları seçin. 'Değiştirme' olarak bırakılan alanlarda her aboneliğin kendi mevcut değeri korunur.",
                "Select only the fields you want to update. Fields left as 'Keep Current' will preserve each subscription's existing value."
        ));
        lblSubtitle.getStyleClass().add("sg-muted");
        lblSubtitle.setWrapText(true);

        FlowPane previewChips = new FlowPane(8, 6);
        int shown = 0;
        for (FinancialRecord rec : selectedRecords) {
            if (shown >= 8) {
                Label moreBadge = new Label("+" + (selectedRecords.size() - shown) + I18n.trEn(" diğer", " more"));
                moreBadge.getStyleClass().add("badge-info");
                previewChips.getChildren().add(moreBadge);
                break;
            }
            HBox chip = new HBox(6);
            chip.setAlignment(Pos.CENTER_LEFT);
            chip.setStyle("-fx-background-color: rgba(148,163,184,0.14); -fx-background-radius: 8; -fx-padding: 4 9 4 6;");
            Color catColor = ThemePalette.toFxColor(ThemePalette.categoryColor(rec.getCategory()));
            StackPane logo = FxIcons.createServiceBrandAvatar(rec.getTitle(), 20, catColor);
            Label nameLbl = new Label(rec.getTitle());
            nameLbl.setStyle("-fx-font-size: 11.5px; -fx-font-weight: 700;");
            chip.getChildren().addAll(logo, nameLbl);
            previewChips.getChildren().add(chip);
            shown++;
        }

        headerCard.getChildren().addAll(lblTitle, lblSubtitle, previewChips);

        // Form Alanları
        VBox formCard = new VBox(13);
        formCard.getStyleClass().add("sg-card");
        formCard.setPadding(new Insets(18, 20, 18, 20));

        String keepLabel = I18n.trEn("— Değiştirme (Mevcut Değerleri Koru) —", "— Keep Current Values —");

        // 1. Kategori
        ComboBox<Object> cmbCategory = new ComboBox<>();
        cmbCategory.getItems().add(keepLabel);
        cmbCategory.getItems().addAll(java.util.Arrays.asList(Category.values()));
        cmbCategory.getSelectionModel().selectFirst();
        cmbCategory.setMaxWidth(Double.MAX_VALUE);

        // 2. Durum (Aktif / Duraklatıldı)
        String statusActiveLabel = I18n.trEn("● Tümünü Aktif Et (Active)", "● Set All Active");
        String statusPausedLabel = I18n.trEn("○ Tümünü Duraklat (Paused)", "○ Pause All");
        ComboBox<String> cmbStatus = new ComboBox<>();
        cmbStatus.getItems().addAll(keepLabel, statusActiveLabel, statusPausedLabel);
        cmbStatus.getSelectionModel().selectFirst();
        cmbStatus.setMaxWidth(Double.MAX_VALUE);

        // 3. Ödeme Yöntemi / Kart
        CheckBox chkUpdatePayment = new CheckBox(I18n.trEn("Ödeme Yöntemi / Kart Bilgisini Güncelle", "Update Payment Method / Card"));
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
        cmbPaymentMethod.setDisable(true);
        chkUpdatePayment.selectedProperty().addListener((obs, o, n) -> cmbPaymentMethod.setDisable(!n));

        // 4. Bağlı E-posta / Sağlayıcı Notu
        CheckBox chkUpdateEmail = new CheckBox(I18n.trEn("Bağlı E-Posta / Sağlayıcı Bilgisini Güncelle", "Update Associated Email / Vendor"));
        TextField txtEmail = new TextField();
        txtEmail.setPromptText(isCompany ? "finans@sirket.com" : "kullanici@mail.com");
        txtEmail.setDisable(true);
        chkUpdateEmail.selectedProperty().addListener((obs, o, n) -> txtEmail.setDisable(!n));

        // 5. Yenileme Öncesi Hatırlatıcı Günü
        ComboBox<String> cmbReminderDays = new ComboBox<>();
        cmbReminderDays.getItems().addAll(
                keepLabel,
                I18n.trEn("1 gün önce hatırlat", "1 day before"),
                I18n.trEn("3 gün önce hatırlat", "3 days before"),
                I18n.trEn("7 gün önce hatırlat", "7 days before"),
                I18n.trEn("14 gün önce hatırlat", "14 days before"),
                I18n.trEn("30 gün önce hatırlat", "30 days before")
        );
        cmbReminderDays.getSelectionModel().selectFirst();
        cmbReminderDays.setMaxWidth(Double.MAX_VALUE);

        // 6. Toplu Fiyat / Oran Güncelleme
        String priceKeepLbl = keepLabel;
        String pricePctLbl = I18n.trEn("Yüzde Oranında Artış / İndirim Uygula (%)", "Apply Percentage Increase / Discount (%)");
        String priceFixedLbl = I18n.trEn("Sabit Yeni Tutar Belirle", "Set Fixed New Amount");

        ComboBox<String> cmbPriceMode = new ComboBox<>();
        cmbPriceMode.getItems().addAll(priceKeepLbl, pricePctLbl, priceFixedLbl);
        cmbPriceMode.getSelectionModel().selectFirst();
        cmbPriceMode.setMaxWidth(Double.MAX_VALUE);

        TextField txtPriceValue = new TextField();
        txtPriceValue.setPromptText(I18n.trEn("Örn: 15 (veya indirim için -10)", "e.g. 15 (or -10 for discount)"));
        txtPriceValue.setDisable(true);
        HBox.setHgrow(txtPriceValue, Priority.ALWAYS);

        ComboBox<Object> cmbCurrency = new ComboBox<>();
        cmbCurrency.getItems().add(I18n.trEn("Para Birimini Koru", "Keep Currency"));
        cmbCurrency.getItems().addAll(java.util.Arrays.asList(Currency.values()));
        cmbCurrency.getSelectionModel().selectFirst();
        cmbCurrency.setDisable(true);

        cmbPriceMode.setOnAction(e -> {
            String sel = cmbPriceMode.getValue();
            boolean isKeep = priceKeepLbl.equals(sel);
            boolean isFixed = priceFixedLbl.equals(sel);
            txtPriceValue.setDisable(isKeep);
            cmbCurrency.setDisable(!isFixed);
            if (pricePctLbl.equals(sel)) {
                txtPriceValue.setPromptText(I18n.trEn("Örn: +20 veya -10 (%)", "e.g. +20 or -10 (%)"));
            } else if (isFixed) {
                txtPriceValue.setPromptText(I18n.trEn("Yeni tutar (Örn: 199.99)", "New amount (e.g. 199.99)"));
            }
        });

        HBox priceInputRow = new HBox(10, txtPriceValue, cmbCurrency);
        priceInputRow.setAlignment(Pos.CENTER_LEFT);
        VBox priceBox = new VBox(6, cmbPriceMode, priceInputRow);

        // 7. Kurumsal Mod (COMPANY) Ek Alanları: Departman ve Toplu Çalışan Ekle/Çıkar
        ComboBox<String> cmbDepartment = new ComboBox<>();
        cmbDepartment.getItems().add(keepLabel);
        for (String d : ServiceTemplateCatalog.CORPORATE_DEPARTMENTS) {
            cmbDepartment.getItems().add(I18n.translateDepartment(d));
        }
        cmbDepartment.getSelectionModel().selectFirst();
        cmbDepartment.setMaxWidth(Double.MAX_VALUE);

        TextField txtAddMember = new TextField();
        txtAddMember.setPromptText(I18n.trEn("Tüm seçili lisanslara eklenecek e-posta (örn: yeni@sirket.com)", "Email to add to all selected licenses"));

        TextField txtRemoveMember = new TextField();
        txtRemoveMember.setPromptText(I18n.trEn("Tüm seçili lisanslardan çıkarılacak e-posta (örn: ayrilan@sirket.com)", "Email to remove from all selected licenses"));

        formCard.getChildren().addAll(
                createLabeledControl(I18n.trEn("Kategori", "Category"), cmbCategory),
                createLabeledControl(I18n.trEn("Abonelik Durumu (Aktif / Pasif)", "Subscription Status"), cmbStatus),
                new VBox(5, chkUpdatePayment, cmbPaymentMethod),
                new VBox(5, chkUpdateEmail, txtEmail),
                createLabeledControl(I18n.trEn("Yenileme Öncesi Hatırlatıcı", "Renewal Reminder"), cmbReminderDays),
                createLabeledControl(I18n.trEn("Toplu Fiyat / Zam / İndirim Ayarı", "Bulk Price Adjustment"), priceBox)
        );

        if (isCompany) {
            formCard.getChildren().addAll(
                    new Separator(),
                    createLabeledControl(I18n.trEn("Kurumsal Departman / Ekip", "Corporate Department / Team"), cmbDepartment),
                    createLabeledControl(I18n.trEn("Seçili Lisanslara Çalışan Ekle (İsteğe Bağlı)", "Add Member to Selected Licenses (Optional)"), txtAddMember),
                    createLabeledControl(I18n.trEn("Seçili Lisanslardan Çalışan Çıkar (İsteğe Bağlı)", "Remove Member from Selected Licenses (Optional)"), txtRemoveMember)
            );
        }

        ScrollPane scrollPane = new ScrollPane(formCard);
        scrollPane.setFitToWidth(true);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(scrollPane, Priority.ALWAYS);

        Label lblError = new Label();
        lblError.setWrapText(true);
        lblError.setStyle("-fx-text-fill: " + ThemePalette.toHex(ThemePalette.danger()) + "; -fx-font-weight: bold; -fx-font-size: 12px;");
        lblError.setVisible(false);
        lblError.setManaged(false);

        // Alt Butonlar
        HBox footer = new HBox(10);
        footer.setAlignment(Pos.CENTER_RIGHT);

        Button btnCancel = new Button(I18n.trEn("İptal", "Cancel"));
        btnCancel.getStyleClass().add("btn-secondary");
        btnCancel.setOnAction(e -> stage.close());

        Button btnApply = new Button(
                I18n.trEn("Değişiklikleri Uygula (" + selectedRecords.size() + ")", "Apply Bulk Changes (" + selectedRecords.size() + ")"),
                FxIcons.check(14, Color.WHITE)
        );
        btnApply.getStyleClass().add("btn-primary");
        FxAnimations.attachButtonMicroInteraction(btnApply);

        btnApply.setOnAction(e -> {
            Category newCat = (cmbCategory.getValue() instanceof Category c) ? c : null;

            Boolean newActive = null;
            if (statusActiveLabel.equals(cmbStatus.getValue())) {
                newActive = Boolean.TRUE;
            } else if (statusPausedLabel.equals(cmbStatus.getValue())) {
                newActive = Boolean.FALSE;
            }

            String newPayMethod = null;
            if (chkUpdatePayment.isSelected()) {
                String pm = cmbPaymentMethod.getEditor().getText() != null && !cmbPaymentMethod.getEditor().getText().isBlank()
                        ? cmbPaymentMethod.getEditor().getText().trim()
                        : cmbPaymentMethod.getValue();
                if (pm == null || pm.isBlank()) {
                    lblError.setText(I18n.trEn("Lütfen geçerli bir ödeme yöntemi girin.", "Please enter a valid payment method."));
                    lblError.setVisible(true);
                    lblError.setManaged(true);
                    return;
                }
                newPayMethod = pm;
            }

            String newEmail = null;
            if (chkUpdateEmail.isSelected()) {
                newEmail = txtEmail.getText() != null ? txtEmail.getText().trim() : "";
            }

            Integer newReminderDays = null;
            int remIdx = cmbReminderDays.getSelectionModel().getSelectedIndex();
            if (remIdx == 1) newReminderDays = 1;
            else if (remIdx == 2) newReminderDays = 3;
            else if (remIdx == 3) newReminderDays = 7;
            else if (remIdx == 4) newReminderDays = 14;
            else if (remIdx == 5) newReminderDays = 30;

            BigDecimal pctChange = null;
            BigDecimal fixedAmount = null;
            Currency newCur = null;

            String pMode = cmbPriceMode.getValue();
            if (pricePctLbl.equals(pMode)) {
                try {
                    pctChange = new BigDecimal(txtPriceValue.getText().trim().replace(",", ".").replace("+", ""));
                    if (pctChange.compareTo(new BigDecimal("-95")) <= 0 || pctChange.compareTo(new BigDecimal("1000")) > 0) {
                        throw new NumberFormatException();
                    }
                } catch (Exception ex) {
                    lblError.setText(I18n.trEn("Lütfen -95 ile +1000 arasında geçerli bir yüzde oranı girin.", "Please enter a valid percentage between -95 and +1000."));
                    lblError.setVisible(true);
                    lblError.setManaged(true);
                    return;
                }
            } else if (priceFixedLbl.equals(pMode)) {
                try {
                    fixedAmount = new BigDecimal(txtPriceValue.getText().trim().replace(",", "."));
                    if (fixedAmount.compareTo(BigDecimal.ZERO) <= 0) {
                        throw new NumberFormatException();
                    }
                } catch (Exception ex) {
                    lblError.setText(I18n.trEn("Lütfen 0'dan büyük geçerli bir tutar girin.", "Please enter a valid amount greater than 0."));
                    lblError.setVisible(true);
                    lblError.setManaged(true);
                    return;
                }
                if (cmbCurrency.getValue() instanceof Currency c) {
                    newCur = c;
                }
            }

            String newDept = null;
            String addMem = null;
            String remMem = null;
            if (isCompany) {
                if (cmbDepartment.getValue() != null && !keepLabel.equals(cmbDepartment.getValue())) {
                    newDept = cmbDepartment.getValue().trim();
                }
                if (txtAddMember.getText() != null && !txtAddMember.getText().isBlank()) {
                    addMem = txtAddMember.getText().trim();
                }
                if (txtRemoveMember.getText() != null && !txtRemoveMember.getText().isBlank()) {
                    remMem = txtRemoveMember.getText().trim();
                }
            }

            BudgetAnalysisService.BulkUpdateSpec spec = new BudgetAnalysisService.BulkUpdateSpec(
                    newCat,
                    newDept,
                    newPayMethod,
                    newEmail,
                    newActive,
                    newReminderDays,
                    pctChange,
                    fixedAmount,
                    newCur,
                    addMem,
                    remMem
            );

            if (!spec.hasAnyChange()) {
                lblError.setText(I18n.trEn(
                        "Lütfen toplu olarak güncellemek için en az bir alanı değiştirin.",
                        "Please select at least one field to bulk update."
                ));
                lblError.setVisible(true);
                lblError.setManaged(true);
                return;
            }

            resultRef.set(spec);
            stage.close();
        });

        footer.getChildren().addAll(btnCancel, btnApply);

        VBox root = new VBox(14, headerCard, scrollPane, lblError, footer);
        root.getStyleClass().add("root-pane");
        root.setPadding(new Insets(18, 22, 18, 22));

        Scene scene = new Scene(root, 620, 620);
        ThemePalette.applyFxTheme(scene);
        stage.setScene(scene);
        stage.showAndWait();

        return resultRef.get();
    }

    private static VBox createLabeledControl(String labelText, javafx.scene.Node control) {
        VBox box = new VBox(5);
        Label lbl = new Label(labelText);
        lbl.setStyle("-fx-font-weight: bold; -fx-font-size: 12px; -fx-text-fill: " + ThemePalette.toHex(ThemePalette.textSecondary()) + ";");
        box.getChildren().addAll(lbl, control);
        return box;
    }
}
