package com.subguard.ui.settings;

import com.subguard.model.ExecutiveReportData;
import com.subguard.model.FinancialRecord;
import com.subguard.model.UserAccount;
import com.subguard.pattern.strategy.TcmbLiveExchangeRateProvider;
import com.subguard.service.AccountSecurityService;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.ReportExportService;
import com.subguard.ui.FxAnimations;
import com.subguard.ui.FxIcons;
import com.subguard.ui.ThemePalette;
import com.subguard.util.I18n;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Ayarlar Sekmesi 4: Veri Dışa Aktarma, Yedekleme ve AES-256-GCM Şifreli Yedek Yönetimi.
 */
public final class BackupSettingsTab {

    private BackupSettingsTab() {
    }

    public static Node build(Stage dialog,
                             UserAccount account,
                             BudgetAnalysisService budgetService,
                             TcmbLiveExchangeRateProvider rateProvider,
                             Runnable onExportCsvRequested,
                             Runnable onExportJsonRequested,
                             Runnable onImportCsvRequested,
                             Runnable onImportJsonRequested,
                             Runnable onScheduleRebuildAfterClose) {
        VBox card = SettingsTabHelper.createCardContainer(
                I18n.trEn("Veri Dışa Aktarma ve Yedekleme", "Data Export & Backup"),
                I18n.trEn("Abonelik kayıtlarınızı CSV, JSON veya AES-256-GCM şifreli formatta dışa aktarın ya da önceki bir yedekten geri yükleyin.",
                        "Export your subscription records as CSV, JSON, or AES-256-GCM encrypted backup, or restore from a previous backup.")
        );

        VBox exportBox = new VBox(10);
        exportBox.getStyleClass().add("elevated-card");
        Label lblExpTitle = new Label(I18n.trEn("Dışa Aktar (Yedek Oluştur)", "Export Data (Create Backup)"));
        lblExpTitle.getStyleClass().add("section-title");
        Label lblExpSub = new Label(I18n.trEn("Mevcut çalışma alanındaki tüm aboneliklerinizi bilgisayarınıza kaydedin.",
                "Save all subscriptions in the current workspace to your computer."));
        lblExpSub.getStyleClass().add("page-subtitle");
        lblExpSub.setWrapText(true);

        FlowPane expBtns = new FlowPane(10, 8);
        Button btnExpCsv = new Button(I18n.trEn("CSV Olarak Dışa Aktar (.csv)", "Export as CSV (.csv)"),
                FxIcons.svg(FxIcons.Download, 14, ThemePalette.fxPrimary()));
        btnExpCsv.getStyleClass().add("btn-secondary");
        btnExpCsv.setOnAction(e -> {
            if (onExportCsvRequested != null) onExportCsvRequested.run();
        });

        Button btnExpJson = new Button(I18n.trEn("JSON Olarak Dışa Aktar (.json)", "Export as JSON (.json)"),
                FxIcons.svg(FxIcons.Download, 14, ThemePalette.fxPrimary()));
        btnExpJson.getStyleClass().add("btn-secondary");
        btnExpJson.setOnAction(e -> {
            if (onExportJsonRequested != null) onExportJsonRequested.run();
        });
        Button btnExpEnc = new Button(I18n.trEn("AES-256 Şifreli Yedek (.enc)", "AES-256 Encrypted Backup (.enc)"),
                FxIcons.svg(FxIcons.Shield, 14, ThemePalette.fxSuccess()));
        btnExpEnc.getStyleClass().add("btn-secondary");
        btnExpEnc.setOnAction(e -> promptEncryptedBackupExport(dialog, budgetService, rateProvider));

        Button btnExpIcs = new Button(I18n.trEn("Takvim Dışa Aktar (.ics)", "Export Calendar (.ics)"),
                FxIcons.svg(FxIcons.Calendar, 14, ThemePalette.fxPrimary()));
        btnExpIcs.getStyleClass().add("btn-secondary");
        btnExpIcs.setOnAction(e -> promptCalendarExport(dialog, budgetService));

        expBtns.getChildren().addAll(btnExpCsv, btnExpJson, btnExpEnc, btnExpIcs);
        exportBox.getChildren().addAll(lblExpTitle, lblExpSub, expBtns);

        VBox importBox = new VBox(10);
        importBox.getStyleClass().add("elevated-card");
        Label lblImpTitle = new Label(I18n.trEn("Yedekten Geri Yükle (İçe Aktar)", "Restore from Backup (Import)"));
        lblImpTitle.getStyleClass().add("section-title");
        Label lblImpSub = new Label(I18n.trEn("Daha önce aldığınız CSV, JSON veya AES-256 şifreli yedeğindeki abonelikleri içe aktarın.",
                "Import subscriptions from a previously saved CSV, JSON, or AES-256 encrypted backup file."));
        lblImpSub.getStyleClass().add("page-subtitle");
        lblImpSub.setWrapText(true);

        FlowPane impBtns = new FlowPane(10, 8);
        Button btnImpCsv = new Button(I18n.trEn("CSV Yedeğinden Yükle (.csv)", "Import from CSV (.csv)"),
                FxIcons.svg(FxIcons.Folder, 14, ThemePalette.fxInfo()));
        btnImpCsv.getStyleClass().add("btn-secondary");
        btnImpCsv.setOnAction(e -> {
            if (onImportCsvRequested != null) onImportCsvRequested.run();
        });

        Button btnImpJson = new Button(I18n.trEn("JSON Yedeğinden Yükle (.json)", "Import from JSON (.json)"),
                FxIcons.svg(FxIcons.Folder, 14, ThemePalette.fxInfo()));
        btnImpJson.getStyleClass().add("btn-secondary");
        btnImpJson.setOnAction(e -> {
            if (onImportJsonRequested != null) onImportJsonRequested.run();
        });
        Button btnImpEnc = new Button(I18n.trEn("Şifreli Yedekten Yükle (.enc)", "Restore Encrypted Backup (.enc)"),
                FxIcons.svg(FxIcons.Shield, 14, ThemePalette.fxSuccess()));
        btnImpEnc.getStyleClass().add("btn-secondary");
        btnImpEnc.setOnAction(e -> promptEncryptedBackupImport(dialog, account, budgetService, onScheduleRebuildAfterClose));

        impBtns.getChildren().addAll(btnImpCsv, btnImpJson, btnImpEnc);
        importBox.getChildren().addAll(lblImpTitle, lblImpSub, impBtns);

        if (account.isCompanyAccount()) {
            VBox pdfBox = new VBox(10);
            pdfBox.getStyleClass().add("elevated-card");
            Label lblPdfTitle = new Label(I18n.get("report.executive.title"));
            lblPdfTitle.getStyleClass().add("section-title");
            Label lblPdfSub = new Label(I18n.trEn(
                    "Şirket yönetimi ve muhasebe ekibi için baz para biriminde (" + budgetService.getBaseCurrency().name() + ") tek bakışta finansal özet, departman bütçeleri, kur riski ve atıl lisans maliyeti PDF raporu üretin.",
                    "Generate a corporate Executive Summary PDF report in your base currency (" + budgetService.getBaseCurrency().name() + ") covering KPIs, department budgets, FX exposure, and idle seat costs."
            ));
            lblPdfSub.getStyleClass().add("page-subtitle");
            lblPdfSub.setWrapText(true);

            Button btnExportPdf = new Button(I18n.get("report.executive.exportBtn"),
                    FxIcons.svg(FxIcons.Download, 14, ThemePalette.fxPrimary()));
            btnExportPdf.getStyleClass().add("btn-primary");
            FxAnimations.attachButtonMicroInteraction(btnExportPdf);
            btnExportPdf.setOnAction(e -> {
                FileChooser chooser = new FileChooser();
                chooser.setTitle(I18n.get("report.executive.title"));
                chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF (*.pdf)", "*.pdf"));
                chooser.setInitialFileName("subloom_executive_summary_" + LocalDate.now() + ".pdf");
                File target = chooser.showSaveDialog(dialog);
                if (target != null) {
                    try {
                        ExecutiveReportData reportData = budgetService.buildExecutiveReportData(
                                account.getWorkspaceName(), LocalDate.now()
                        );
                        ReportExportService.exportExecutiveSummaryPdf(reportData, target);
                        Alert ok = new Alert(Alert.AlertType.INFORMATION,
                                I18n.trEn("Yönetici Özeti PDF raporu kaydedildi:\n", "Executive Summary PDF report saved:\n")
                                        + target.getAbsolutePath(),
                                ButtonType.OK);
                        ok.initOwner(dialog);
                        ThemePalette.styleDialog(ok);
                        ok.showAndWait();
                    } catch (Exception ex) {
                        Alert err = new Alert(Alert.AlertType.ERROR,
                                I18n.trEn("PDF raporu oluşturulamadı: ", "Failed to generate PDF report: ") + ex.getMessage(),
                                ButtonType.OK);
                        err.initOwner(dialog);
                        ThemePalette.styleDialog(err);
                        err.showAndWait();
                    }
                }
            });

            pdfBox.getChildren().addAll(lblPdfTitle, lblPdfSub, btnExportPdf);
            card.getChildren().addAll(pdfBox, exportBox, importBox);
        } else {
            card.getChildren().addAll(exportBox, importBox);
        }
        return card;
    }

    private static void promptEncryptedBackupExport(Stage dialog,
                                                    BudgetAnalysisService budgetService,
                                                    TcmbLiveExchangeRateProvider rateProvider) {
        TextInputDialog pwdDlg = new TextInputDialog();
        pwdDlg.initOwner(dialog);
        pwdDlg.setTitle(I18n.trEn("AES-256-GCM Şifreli Yedek", "AES-256-GCM Encrypted Backup"));
        pwdDlg.setHeaderText(I18n.trEn(
                "Yedek dosyasını şifrelemek için güçlü bir parola girin (en az 8 karakter; büyük/küçük harf, sayı ve özel karakter):",
                "Enter a strong passphrase (min 8 chars; uppercase, lowercase, digit, special char) to encrypt the backup:"));
        ThemePalette.styleDialog(pwdDlg);
        Optional<String> passOpt = pwdDlg.showAndWait();
        if (passOpt.isEmpty()) {
            return;
        }
        String pass = passOpt.get().trim();
        if (!AccountSecurityService.isPasswordCompliant(pass)) {
            Alert err = new Alert(Alert.AlertType.ERROR,
                    I18n.trEn("Parola en az 8 karakter olmalı; büyük harf, küçük harf, sayı ve özel karakter içermelidir.",
                            "Passphrase must be at least 8 characters and include uppercase, lowercase, digit, and special character."),
                    ButtonType.OK);
            err.initOwner(dialog);
            ThemePalette.styleDialog(err);
            err.showAndWait();
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle(I18n.trEn("Şifreli Yedeği Kaydet (.enc)", "Save Encrypted Backup (.enc)"));
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Encrypted Backup (*.enc)", "*.enc"));
        chooser.setInitialFileName("subloom_encrypted_" + LocalDate.now() + ".enc");
        File file = chooser.showSaveDialog(dialog);
        if (file != null) {
            try {
                new ReportExportService().exportToEncryptedBackup(
                        budgetService.getAllRecords(), rateProvider, file.toPath(), pass
                );
                Alert ok = new Alert(Alert.AlertType.INFORMATION,
                        I18n.trEn("AES-256-GCM şifreli yedek kaydedildi:\n", "AES-256-GCM encrypted backup saved:\n")
                                + file.getAbsolutePath(),
                        ButtonType.OK);
                ok.initOwner(dialog);
                ThemePalette.styleDialog(ok);
                ok.showAndWait();
            } catch (Exception ex) {
                Alert err = new Alert(Alert.AlertType.ERROR, ex.getMessage(), ButtonType.OK);
                err.initOwner(dialog);
                ThemePalette.styleDialog(err);
                err.showAndWait();
            }
        }
    }

    private static void promptEncryptedBackupImport(Stage dialog,
                                                    UserAccount account,
                                                    BudgetAnalysisService budgetService,
                                                    Runnable onScheduleRebuildAfterClose) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(I18n.trEn("Şifreli Yedekten Yükle (.enc)", "Restore Encrypted Backup (.enc)"));
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Encrypted Backup (*.enc)", "*.enc"));
        File file = chooser.showOpenDialog(dialog);
        if (file == null) {
            return;
        }
        TextInputDialog pwdDlg = new TextInputDialog();
        pwdDlg.initOwner(dialog);
        pwdDlg.setTitle(I18n.trEn("Şifreli Yedek Parolası", "Encrypted Backup Passphrase"));
        pwdDlg.setHeaderText(I18n.trEn("Şifreli yedeği çözmek için parolanızı girin:", "Enter the passphrase to decrypt the backup:"));
        ThemePalette.styleDialog(pwdDlg);
        Optional<String> passOpt = pwdDlg.showAndWait();
        if (passOpt.isEmpty() || passOpt.get().isBlank()) {
            return;
        }
        try {
            List<FinancialRecord> imported = new ReportExportService()
                    .importFromEncryptedBackup(file.toPath(), passOpt.get().trim());
            for (FinancialRecord record : imported) {
                record.setWorkspaceId(account.getId());
                budgetService.addRecord(record);
            }
            if (onScheduleRebuildAfterClose != null) {
                onScheduleRebuildAfterClose.run();
            }
            Alert ok = new Alert(Alert.AlertType.INFORMATION,
                    imported.size() + " " + I18n.trEn("kayıt şifreli yedekten başarıyla geri yüklendi.", "records restored from encrypted backup."),
                    ButtonType.OK);
            ok.initOwner(dialog);
            ThemePalette.styleDialog(ok);
            ok.showAndWait();
        } catch (Exception ex) {
            Alert err = new Alert(Alert.AlertType.ERROR, ex.getMessage(), ButtonType.OK);
            err.initOwner(dialog);
            ThemePalette.styleDialog(err);
            err.showAndWait();
        }
    }

    private static void promptCalendarExport(Stage dialog, BudgetAnalysisService budgetService) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(I18n.trEn("Abonelik Takvimini Dışa Aktar (.ics)", "Export Subscription Calendar (.ics)"));
        chooser.setInitialFileName("subloom_takvim_" + LocalDate.now() + ".ics");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("iCalendar Files (*.ics)", "*.ics"));
        File file = chooser.showSaveDialog(dialog);
        if (file == null) {
            return;
        }
        try {
            com.subguard.service.CalendarExportService.exportToFile(budgetService.getAllRecords(), file.toPath());
            Alert ok = new Alert(Alert.AlertType.INFORMATION,
                    I18n.trEn("iCalendar (.ics) takvimi başarıyla kaydedildi:\n", "iCalendar (.ics) calendar saved successfully:\n")
                            + file.getAbsolutePath(),
                    ButtonType.OK);
            ok.initOwner(dialog);
            ThemePalette.styleDialog(ok);
            ok.showAndWait();
        } catch (Exception ex) {
            Alert err = new Alert(Alert.AlertType.ERROR, ex.getMessage(), ButtonType.OK);
            err.initOwner(dialog);
            ThemePalette.styleDialog(err);
            err.showAndWait();
        }
    }
}
