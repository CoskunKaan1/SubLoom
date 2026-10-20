package com.subguard.ui;

import com.subguard.model.Subscription;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.ServiceTemplateCatalog;
import com.subguard.util.I18n;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.awt.Desktop;
import java.net.URI;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * SubLoom Abonelik İptal Planlama ve Yenileme Öncesi Hatırlatıcı Diyaloğu (JavaFX Modal).
 * İptal planlaması ile gerçek sağlayıcı iptalini açıkça ayırır ve resmi iptal bağlantısı sunar.
 */
public class CancellationPlanDialog {

    public static boolean showFx(javafx.stage.Window owner,
                                 Subscription subscription,
                                 BudgetAnalysisService budgetService) {
        AtomicBoolean saved = new AtomicBoolean(false);

        Stage stage = new Stage();
        if (owner != null) {
            stage.initOwner(owner);
        }
        stage.initModality(Modality.APPLICATION_MODAL);
        stage.setTitle("SubLoom — " + I18n.trEn("İptal Planla ve Hatırlatıcı: ", "Cancellation Plan & Reminder: ") + subscription.getTitle());
        stage.setMinWidth(560);
        stage.setMinHeight(460);

        VBox root = new VBox(14);
        root.setPadding(new Insets(20, 24, 20, 24));

        // 1. Uyarı Banner Kartı
        VBox warnCard = new VBox(8);
        warnCard.setPadding(new Insets(14, 16, 14, 16));
        warnCard.setStyle("-fx-background-color: " + ThemePalette.rgbaCss(ThemePalette.warning(), 0.14)
                + "; -fx-background-radius: 12px; -fx-border-color: " + ThemePalette.rgbaCss(ThemePalette.warning(), 0.45)
                + "; -fx-border-radius: 12px;");

        Label warnTitle = new Label(I18n.trEn(
                "Önemli: İptal Planı Otomatik Sağlayıcı İptali Değildir",
                "Important: Reminder Plan Does Not Automatically Cancel with Provider"
        ));
        warnTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: " + ThemePalette.toHex(ThemePalette.warning()) + ";");

        Label warnDesc = new Label(I18n.trEn(
                "Burada kuracağınız hatırlatıcı, ödeme çekilmeden önce SubLoom içinde sizi uyarır. "
                        + "Gerçek iptal işlemi için sağlayıcının resmi hesap sayfasını kullanabilirsiniz.",
                "Scheduling a reminder alerts you in SubLoom before renewal. "
                        + "To complete actual cancellation, visit the provider's official account page below."
        ));
        warnDesc.getStyleClass().add("sg-subtitle");
        warnDesc.setWrapText(true);
        warnCard.getChildren().addAll(warnTitle, warnDesc);

        String officialUrl = ServiceTemplateCatalog.getOfficialCancellationUrl(subscription.getTitle());
        if (officialUrl != null) {
            Button openUrlBtn = new Button(
                    I18n.trEn("Sağlayıcının Resmi İptal Sayfasını Aç", "Open Official Cancellation Page"),
                    FxIcons.externalLink(14, ThemePalette.fxInfo())
            );
            openUrlBtn.getStyleClass().add("btn-tinted-info");
            FxAnimations.attachButtonMicroInteraction(openUrlBtn);
            openUrlBtn.setOnAction(e -> {
                try {
                    if (Desktop.isDesktopSupported()) {
                        Desktop.getDesktop().browse(URI.create(officialUrl));
                    }
                } catch (Exception ignored) {
                }
            });
            warnCard.getChildren().add(openUrlBtn);
        }

        // 2. Form Kartı
        VBox formCard = new VBox(12);
        formCard.getStyleClass().add("sg-card");
        formCard.setPadding(new Insets(18, 20, 18, 20));

        CheckBox chkEnable = new CheckBox(I18n.trEn(
                "Bu abonelik için iptal planı ve yenileme öncesi hatırlatıcıyı etkinleştir",
                "Enable cancellation plan and pre-renewal reminder for this subscription"
        ));
        chkEnable.setStyle("-fx-font-weight: bold;");
        chkEnable.setSelected(subscription.isCancellationPlanned() || subscription.getPlannedCancellationDate() == null);

        LocalDate defaultDate = subscription.getPlannedCancellationDate() != null
                ? subscription.getPlannedCancellationDate()
                : subscription.getNextRenewalDate();
        DatePicker datePicker = new DatePicker(defaultDate);
        datePicker.setMaxWidth(Double.MAX_VALUE);

        ComboBox<Integer> cmbDays = new ComboBox<>();
        cmbDays.getItems().addAll(1, 3, 7, 14);
        int currentDays = subscription.getReminderDaysBefore() > 0 ? subscription.getReminderDaysBefore() : 3;
        cmbDays.setValue(cmbDays.getItems().contains(currentDays) ? currentDays : 3);
        cmbDays.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(Integer d) {
                if (d == null) return "";
                return d + " " + I18n.trEn("gün önce hatırlat", "days before renewal");
            }
            @Override
            public Integer fromString(String s) { return 3; }
        });
        cmbDays.setMaxWidth(Double.MAX_VALUE);

        TextField txtReason = new TextField(subscription.getCancellationReason() != null ? subscription.getCancellationReason() : "");
        txtReason.setPromptText(I18n.trEn("Örn: Ücretsiz deneme bitiyor / Kullanmıyorum", "e.g. Free trial ending / Rarely used"));

        Runnable syncDisabled = () -> {
            boolean en = chkEnable.isSelected();
            datePicker.setDisable(!en);
            cmbDays.setDisable(!en);
            txtReason.setDisable(!en);
        };
        chkEnable.setOnAction(e -> syncDisabled.run());
        syncDisabled.run();

        formCard.getChildren().addAll(
                chkEnable,
                createLabeled(I18n.trEn("Hedef İptal Tarihi", "Target Cancellation Date"), datePicker),
                createLabeled(I18n.trEn("Yenilemeden Kaç Gün Önce Uyarılsın?", "Reminder Before Renewal"), cmbDays),
                createLabeled(I18n.trEn("İptal Nedeni / Not (İsteğe Bağlı)", "Cancellation Note (Optional)"), txtReason)
        );

        // Alt Bar
        HBox footer = new HBox(10);
        footer.setAlignment(Pos.CENTER_LEFT);

        if (subscription.isCancellationPlanned()) {
            Button clearBtn = new Button(I18n.trEn("İptal Planını Kaldır", "Clear Plan"), FxIcons.trash(14, ThemePalette.fxDanger()));
            clearBtn.getStyleClass().add("btn-tinted-danger");
            FxAnimations.attachButtonMicroInteraction(clearBtn);
            clearBtn.setOnAction(e -> {
                subscription.clearCancellationPlan();
                budgetService.updateRecord(subscription);
                saved.set(true);
                stage.close();
            });
            footer.getChildren().add(clearBtn);
        }

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button cancelBtn = new Button(I18n.trEn("Vazgeç", "Cancel"));
        cancelBtn.getStyleClass().add("btn-secondary");
        cancelBtn.setOnAction(e -> stage.close());

        Button saveBtn = new Button(I18n.trEn("Planı Kaydet", "Save Plan"), FxIcons.check(15, Color.WHITE));
        saveBtn.getStyleClass().add("btn-primary");
        FxAnimations.attachButtonMicroInteraction(saveBtn);
        saveBtn.setOnAction(e -> {
            if (!chkEnable.isSelected()) {
                subscription.clearCancellationPlan();
            } else {
                LocalDate target = datePicker.getValue() != null ? datePicker.getValue() : subscription.getNextRenewalDate();
                int days = cmbDays.getValue() != null ? cmbDays.getValue() : 3;
                subscription.scheduleCancellationPlan(target, days, txtReason.getText().trim());
            }
            budgetService.updateRecord(subscription);
            saved.set(true);
            stage.close();
        });

        footer.getChildren().addAll(spacer, cancelBtn, saveBtn);

        root.getChildren().addAll(warnCard, formCard, footer);

        Scene scene = new Scene(root, 580, 480);
        ThemePalette.applyFxTheme(scene);
        stage.setScene(scene);
        FxAnimations.playPageTransition(root);
        stage.showAndWait();

        return saved.get();
    }

    private static VBox createLabeled(String text, Control c) {
        VBox box = new VBox(5);
        Label l = new Label(text);
        l.setStyle("-fx-font-weight: bold; -fx-font-size: 12px; -fx-text-fill: " + ThemePalette.toHex(ThemePalette.textSecondary()) + ";");
        box.getChildren().addAll(l, c);
        return box;
    }
}
