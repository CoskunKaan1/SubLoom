package com.subguard.ui.settings;

import com.subguard.model.AuditLogEntry;
import com.subguard.model.UserAccount;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.UpdateCheckerService;
import com.subguard.ui.FxIcons;
import com.subguard.ui.ThemePalette;
import com.subguard.ui.TutorialDialog;
import com.subguard.util.I18n;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Ayarlar Sekmesi 6: Rehber, Hesap Bilgileri, Sürüm Denetimi, Denetim İzi ve Oturum Yönetimi.
 */
public final class AccountSettingsTab {

    private AccountSettingsTab() {
    }

    public static Node build(Stage dialog,
                             UserAccount account,
                             BudgetAnalysisService budgetService,
                             Runnable onRestartTutorialRequested,
                             Runnable onSwitchOrLogoutRequested,
                             Runnable onDeleteAccountRequested,
                             Runnable onOpenAddSubscriptionRequested,
                             Runnable onNavigateRemindersRequested,
                             Consumer<Runnable> scheduleAndCloseDialog) {
        VBox card = SettingsTabHelper.createCardContainer(
                I18n.trEn("Rehber, Hesap ve Uygulama Bilgileri", "Guide, Account & About SubLoom"),
                I18n.trEn("5 adımlı interaktif kullanım rehberini inceleyin, aktif hesap bilgilerinizi görüntüleyin veya oturumu yönetin.",
                        "Explore the 5-step interactive guide, view active account details, or manage your session.")
        );

        VBox tutorialSection = new VBox(8);
        Label lblGuideTitle = new Label(I18n.trEn("İnteraktif Başlangıç Rehberi (5 Adım)", "Interactive Quick Start Guide (5 Steps)"));
        lblGuideTitle.getStyleClass().add("section-title");

        VBox embeddedTutorial = TutorialDialog.createEmbeddedGuidePane(
                account.getAccountType(),
                onOpenAddSubscriptionRequested != null ? () -> scheduleAndCloseDialog.accept(onOpenAddSubscriptionRequested) : null,
                onNavigateRemindersRequested != null ? () -> scheduleAndCloseDialog.accept(onNavigateRemindersRequested) : null,
                () -> scheduleAndCloseDialog.accept(onRestartTutorialRequested)
        );
        tutorialSection.getChildren().addAll(lblGuideTitle, embeddedTutorial);

        VBox infoBox = new VBox(6);
        infoBox.getStyleClass().add("elevated-card");
        infoBox.getChildren().addAll(
                SettingsTabHelper.makeInfoRow(I18n.trEn("Uygulama:", "Application:"), "SubLoom v" + UpdateCheckerService.CURRENT_VERSION + " (" + UpdateCheckerService.DISTRIBUTION_CHANNEL + ")"),
                SettingsTabHelper.makeInfoRow(I18n.trEn("Hesap Türü:", "Account Type:"), account.getAccountType().getDisplayName()),
                SettingsTabHelper.makeInfoRow(I18n.trEn("Hesap Sahibi:", "Owner:"), account.getDisplayName() + " (" + account.getEmail() + ")"),
                SettingsTabHelper.makeInfoRow(I18n.trEn("Çalışma Alanı:", "Workspace:"), account.getWorkspaceName())
        );

        HBox actionRow = new HBox(10);
        actionRow.setAlignment(Pos.CENTER_LEFT);

        Button btnSwitch = new Button(I18n.trEn("Hesap Değiştir / Oturumu Kapat", "Switch Account / Sign Out"),
                FxIcons.svg(FxIcons.Logout, 14, ThemePalette.fxTextPrimary()));
        btnSwitch.getStyleClass().add("btn-secondary");
        btnSwitch.setMinWidth(Region.USE_PREF_SIZE);
        btnSwitch.setOnAction(e -> scheduleAndCloseDialog.accept(onSwitchOrLogoutRequested));

        Region actionSpacer = new Region();
        HBox.setHgrow(actionSpacer, Priority.ALWAYS);

        Button btnDelete = new Button(I18n.trEn("Hesabı Sil", "Delete Account"),
                FxIcons.svg(FxIcons.Trash, 14, ThemePalette.fxDanger()));
        btnDelete.getStyleClass().add("btn-danger");
        btnDelete.setMinWidth(Region.USE_PREF_SIZE);
        btnDelete.setOnAction(e -> {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                    I18n.trEn("'" + account.getWorkspaceName() + "' hesabını ve tüm abonelik verilerini kalıcı olarak silmek istiyor musunuz?",
                            "Are you sure you want to permanently delete '" + account.getWorkspaceName() + "' and all its subscription data?"),
                    ButtonType.YES, ButtonType.NO);
            confirm.initOwner(dialog);
            confirm.setTitle(I18n.trEn("Hesabı Sil", "Delete Account"));
            ThemePalette.styleDialog(confirm);
            Optional<ButtonType> res = confirm.showAndWait();
            if (res.isPresent() && res.get() == ButtonType.YES) {
                scheduleAndCloseDialog.accept(onDeleteAccountRequested);
            }
        });

        Button btnCheckUpdate = new Button(I18n.trEn("Güncellemeleri Denetle", "Check for Updates"),
                FxIcons.svg(FxIcons.Refresh, 14, ThemePalette.fxInfo()));
        btnCheckUpdate.getStyleClass().add("btn-secondary");
        btnCheckUpdate.setOnAction(e -> {
            UpdateCheckerService.UpdateCheckResult res = UpdateCheckerService.checkForUpdates();
            String msg = I18n.trEn("Güncel Sürüm: v", "Current Version: v") + res.currentVersion()
                    + " (" + res.releaseDate() + ")\n\n• "
                    + String.join("\n• ", res.releaseHighlights());
            Alert a = new Alert(Alert.AlertType.INFORMATION, msg, ButtonType.OK);
            a.initOwner(dialog);
            a.setTitle(I18n.trEn("SubLoom Sürüm Durumu", "SubLoom Update Status"));
            ThemePalette.styleDialog(a);
            a.showAndWait();
        });

        VBox auditBox = new VBox(6);
        auditBox.getStyleClass().add("elevated-card");
        Label lblAuditTitle = new Label(I18n.get("audit.log.title"));
        lblAuditTitle.getStyleClass().add("section-title");
        auditBox.getChildren().add(lblAuditTitle);

        List<AuditLogEntry> logs = budgetService.getAuditLogs();
        if (logs.isEmpty()) {
            Label emptyLog = new Label(I18n.trEn("Henüz kaydedilmiş denetim izi bulunmuyor.", "No audit trail entries recorded yet."));
            emptyLog.getStyleClass().add("card-metric-sub");
            auditBox.getChildren().add(emptyLog);
        } else {
            int maxLogs = Math.min(5, logs.size());
            for (int i = 0; i < maxLogs; i++) {
                AuditLogEntry entry = logs.get(i);
                String ts = entry.getTimestamp().length() >= 16 ? entry.getTimestamp().substring(0, 16).replace('T', ' ') : entry.getTimestamp();
                Label lRow = new Label("• [" + ts + "] " + entry.getActionType() + " — " + entry.getTargetEntity() + " (" + entry.getDetails() + ")");
                lRow.getStyleClass().add("card-metric-sub");
                lRow.setWrapText(true);
                auditBox.getChildren().add(lRow);
            }
        }

        actionRow.getChildren().addAll(btnSwitch, btnCheckUpdate, actionSpacer, btnDelete);
        card.getChildren().addAll(tutorialSection, infoBox, auditBox, actionRow);
        return card;
    }
}
