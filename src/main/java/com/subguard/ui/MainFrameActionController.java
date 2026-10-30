package com.subguard.ui;

import com.subguard.core.usecase.InvoiceIngestionUseCase.IngestionResult;
import com.subguard.exception.BudgetExceededException;
import com.subguard.exception.InvalidAmountException;
import com.subguard.model.FinancialRecord;
import com.subguard.model.MonthlySubscription;
import com.subguard.model.Subscription;
import com.subguard.model.UserAccount;
import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.pattern.strategy.TcmbLiveExchangeRateProvider;
import com.subguard.repository.AccountRepository;
import com.subguard.scanner.DetectedSubscription;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.ReportExportService;
import com.subguard.service.ServiceTemplateCatalog;
import com.subguard.ui.viewmodel.SubscriptionListViewModel;
import com.subguard.ui.viewmodel.WorkspaceViewModel;
import com.subguard.util.I18n;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TextInputDialog;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Ana pencere kullanıcı aksiyonları ve modal diyalog iş akışlarını (Ekle, Düzenle,
 * Toplu Düzenle, Sil, İptal Planla, Fatura Tarama, CSV/JSON Dışa-İçe Aktarma,
 * Komut Paleti, Ayarlar ve Rehber) koordine eden denetleyici sınıfı.
 */
public class MainFrameActionController {

    private final Stage stage;
    private final UserAccount activeAccount;
    private final AccountRepository accountRepository;
    private final BudgetAnalysisService budgetService;
    private final TcmbLiveExchangeRateProvider rateProvider;
    private final WorkspaceViewModel workspaceViewModel;
    private final SubscriptionListViewModel listViewModel;
    private final ReportExportService exportService = new ReportExportService();

    private final Runnable onRefreshAllCallback;
    private final Runnable onRebuildFrameCallback;
    private final Runnable onSwitchWorkspaceCallback;
    private final Consumer<String> onNavigateCallback;
    private final Runnable onFocusSearchCallback;

    public MainFrameActionController(Stage stage,
                                     UserAccount activeAccount,
                                     AccountRepository accountRepository,
                                     BudgetAnalysisService budgetService,
                                     TcmbLiveExchangeRateProvider rateProvider,
                                     WorkspaceViewModel workspaceViewModel,
                                     SubscriptionListViewModel listViewModel,
                                     Runnable onRefreshAllCallback,
                                     Runnable onRebuildFrameCallback,
                                     Runnable onSwitchWorkspaceCallback,
                                     Consumer<String> onNavigateCallback,
                                     Runnable onFocusSearchCallback) {
        this.stage = stage;
        this.activeAccount = activeAccount;
        this.accountRepository = accountRepository;
        this.budgetService = budgetService;
        this.rateProvider = rateProvider;
        this.workspaceViewModel = workspaceViewModel;
        this.listViewModel = listViewModel;
        this.onRefreshAllCallback = onRefreshAllCallback;
        this.onRebuildFrameCallback = onRebuildFrameCallback;
        this.onSwitchWorkspaceCallback = onSwitchWorkspaceCallback;
        this.onNavigateCallback = onNavigateCallback;
        this.onFocusSearchCallback = onFocusSearchCallback;
    }

    public void onAddRecordClicked() {
        FinancialRecord newRecord = RecordFormDialog.showFx(stage, null, activeAccount.getAccountType());
        if (newRecord != null) {
            newRecord.setWorkspaceId(activeAccount.getId());
            listViewModel.addRecord(newRecord);
            onRefreshAllCallback.run();
            checkCompanyBudgetComplianceWarning();
        }
    }

    public void onEditSelectedRecordClicked() {
        List<FinancialRecord> selList = listViewModel.getSelectedRecordObjects();
        if (selList.isEmpty()) return;

        if (selList.size() > 1) {
            BudgetAnalysisService.BulkUpdateSpec spec = BulkEditDialog.showFx(stage, selList, activeAccount.getAccountType());
            if (spec != null) {
                List<String> ids = new ArrayList<>();
                for (FinancialRecord r : selList) ids.add(r.getId());
                int count = listViewModel.bulkUpdateRecords(ids, spec);
                onRefreshAllCallback.run();
                workspaceViewModel.setStatusBarMessage(I18n.trEn(
                        count + " abonelik toplu olarak güncellendi.",
                        count + " subscriptions updated in bulk."
                ));
                checkCompanyBudgetComplianceWarning();
            }
            return;
        }

        FinancialRecord target = selList.get(0);
        FinancialRecord updatedRecord = RecordFormDialog.showFx(stage, target, activeAccount.getAccountType());
        if (updatedRecord != null) {
            updatedRecord.setWorkspaceId(activeAccount.getId());
            listViewModel.updateRecord(updatedRecord);
            onRefreshAllCallback.run();
            checkCompanyBudgetComplianceWarning();
        }
    }

    private void checkCompanyBudgetComplianceWarning() {
        if (activeAccount.isCompanyAccount()) {
            try {
                budgetService.verifyBudgetCompliance();
            } catch (BudgetExceededException ex) {
                Alert warn = new Alert(Alert.AlertType.WARNING, ex.getMessage(), ButtonType.OK);
                warn.initOwner(stage);
                warn.setTitle(I18n.trEn("Kurumsal Bütçe Uyarısı", "Corporate Budget Warning"));
                ThemePalette.styleDialog(warn);
                warn.showAndWait();
            }
        }
    }

    public void onPlanCancellationClicked() {
        if (listViewModel.getSelectedRecord() instanceof Subscription sub) {
            if (CancellationPlanDialog.showFx(stage, sub, budgetService)) {
                onRefreshAllCallback.run();
                workspaceViewModel.setStatusBarMessage(I18n.trEn(
                        "İptal planı ve hatırlatıcı güncellendi: " + sub.getTitle(),
                        "Cancellation plan and reminder updated: " + sub.getTitle()));
            }
        }
    }

    public void onToggleActiveClicked() {
        List<FinancialRecord> selList = listViewModel.getSelectedRecordObjects();
        if (selList.isEmpty()) return;
        int count = listViewModel.toggleSelectedActive();
        onRefreshAllCallback.run();
        if (selList.size() > 1) {
            workspaceViewModel.setStatusBarMessage(I18n.trEn(
                    count + " aboneliğin aktiflik durumu topluca değiştirildi.",
                    "Toggled active status for " + count + " subscriptions."
            ));
        }
    }

    public void onQuickConvertAnnualClicked() {
        if (listViewModel.getSelectedRecord() instanceof MonthlySubscription monthly) {
            Optional<ServiceTemplateCatalog.AnnualPlanMapping> mapping = ServiceTemplateCatalog.findAnnualPlanMapping(monthly);
            if (mapping.isEmpty()) {
                workspaceViewModel.setStatusBarMessage(I18n.trEn(
                        "Yıllık fiyat bilgisi mevcut değil.",
                        "Annual price information is not available."));
                return;
            }
            String pct = mapping.get().calculateDiscountPercent().setScale(1, RoundingMode.HALF_UP).toPlainString();
            listViewModel.convertMonthlyToAnnual(monthly);
            onRefreshAllCallback.run();
            workspaceViewModel.setStatusBarMessage("'" + monthly.getTitle() + "' "
                    + I18n.trEn("%" + pct + " katalog indirimiyle yıllık plana dönüştürüldü.",
                    "converted to annual plan with " + pct + "% catalog discount."));
        }
    }

    public void onDeleteSelectedRecordClicked() {
        List<FinancialRecord> selList = listViewModel.getSelectedRecordObjects();
        if (selList.isEmpty()) return;

        if (selList.size() > 1) {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                    selList.size() + I18n.trEn(" adet seçili kaydı toplu olarak silmek istiyor musunuz?",
                            " selected records will be deleted. Continue?"),
                    ButtonType.YES, ButtonType.NO);
            confirm.initOwner(stage);
            confirm.setTitle(I18n.trEn("Toplu Kayıt Silme", "Bulk Delete Records"));
            ThemePalette.styleDialog(confirm);
            Optional<ButtonType> res = confirm.showAndWait();
            if (res.isPresent() && res.get() == ButtonType.YES) {
                int removed = listViewModel.deleteSelectedRecords();
                onRefreshAllCallback.run();
                workspaceViewModel.setStatusBarMessage(I18n.trEn(
                        removed + " kayıt toplu olarak silindi.",
                        removed + " records deleted in bulk."
                ));
            }
            return;
        }

        FinancialRecord target = selList.get(0);
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "'" + target.getTitle() + "' " + I18n.trEn("kaydını silmek istiyor musunuz?", "record will be deleted. Continue?"),
                ButtonType.YES, ButtonType.NO);
        confirm.initOwner(stage);
        confirm.setTitle(I18n.trEn("Kaydı Sil", "Delete Record"));
        ThemePalette.styleDialog(confirm);

        Optional<ButtonType> res = confirm.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.YES) {
            listViewModel.deleteSelectedRecords();
            onRefreshAllCallback.run();
        }
    }

    public void onScanInvoicesClicked() {
        List<DetectedSubscription> accepted = InvoiceScanDialog.showFx(stage, budgetService.getAllRecords());
        if (accepted == null || accepted.isEmpty()) return;

        IngestionResult result = listViewModel.ingestDetectedSubscriptions(accepted, activeAccount.getId());
        if (result.totalAffectedCount() > 0 || !result.errors().isEmpty()) {
            onRefreshAllCallback.run();
            workspaceViewModel.setStatusBarMessage(I18n.trEn(
                    "Fatura & Ekstre Tara: " + result.totalAffectedCount() + " kayıt işlendi.",
                    "Scan Invoices & Statements: " + result.totalAffectedCount() + " records processed."));
            if (!result.errors().isEmpty()) {
                Alert warn = new Alert(Alert.AlertType.WARNING, String.join("\n• ", result.errors()), ButtonType.OK);
                warn.initOwner(stage);
                ThemePalette.styleDialog(warn);
                warn.showAndWait();
            }
        }
    }

    public void onExportClicked(boolean asCsv) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(asCsv
                ? I18n.trEn("CSV Yedeği Olarak Kaydet", "Save as CSV Backup")
                : I18n.trEn("JSON Yedeği Olarak Kaydet", "Save as JSON Backup"));
        chooser.setInitialFileName(asCsv ? "subloom_yedek.csv" : "subloom_yedek.json");
        File file = chooser.showSaveDialog(stage);
        if (file != null) {
            try {
                if (asCsv) {
                    exportService.exportToCsv(budgetService.getAllRecords(), rateProvider, budgetService.getBaseCurrency(), file.toPath());
                } else {
                    exportService.exportToJson(budgetService.getAllRecords(), rateProvider, budgetService.getBaseCurrency(), file.toPath());
                }
                workspaceViewModel.setStatusBarMessage(I18n.trEn("Yedek dışa aktarıldı: ", "Backup exported: ") + file.getAbsolutePath());
                Alert info = new Alert(Alert.AlertType.INFORMATION,
                        I18n.trEn("Dosya başarıyla kaydedildi:\n", "File saved successfully:\n") + file.getAbsolutePath(), ButtonType.OK);
                info.initOwner(stage);
                ThemePalette.styleDialog(info);
                info.showAndWait();
            } catch (Exception ex) {
                Alert err = new Alert(Alert.AlertType.ERROR,
                        I18n.trEn("Dışa aktarma hatası: ", "Export error: ") + ex.getMessage(), ButtonType.OK);
                err.initOwner(stage);
                ThemePalette.styleDialog(err);
                err.showAndWait();
            }
        }
    }

    public void onImportClicked(boolean fromCsv) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(fromCsv
                ? I18n.trEn("CSV Yedeğinden Geri Yükle", "Restore from CSV Backup")
                : I18n.trEn("JSON Yedeğinden Geri Yükle", "Restore from JSON Backup"));
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                fromCsv ? "CSV (*.csv)" : "JSON (*.json)",
                fromCsv ? "*.csv" : "*.json"
        ));
        File file = chooser.showOpenDialog(stage);
        if (file != null) {
            try {
                List<FinancialRecord> imported = fromCsv
                        ? exportService.importFromCsv(file.toPath())
                        : exportService.importFromJson(file.toPath());
                for (FinancialRecord record : imported) {
                    record.setWorkspaceId(activeAccount.getId());
                    budgetService.addRecord(record);
                }
                onRefreshAllCallback.run();
                workspaceViewModel.setStatusBarMessage(I18n.trEn("Yedekten geri yüklendi: ", "Restored from backup: ") + imported.size());
                Alert info = new Alert(Alert.AlertType.INFORMATION,
                        imported.size() + " " + I18n.trEn("kayıt başarıyla geri yüklendi.", "records restored successfully."), ButtonType.OK);
                info.initOwner(stage);
                ThemePalette.styleDialog(info);
                info.showAndWait();
            } catch (Exception ex) {
                Alert err = new Alert(Alert.AlertType.ERROR,
                        I18n.trEn("İçe aktarma hatası: ", "Import error: ") + ex.getMessage(), ButtonType.OK);
                err.initOwner(stage);
                ThemePalette.styleDialog(err);
                err.showAndWait();
            }
        }
    }

    public void onUpdateBudgetLimitClicked() {
        if (activeAccount.isPersonalAccount()) return;

        String curCode = budgetService.getBaseCurrency().name();
        TextInputDialog dlg = new TextInputDialog(budgetService.getMonthlyBudgetLimit().toPlainString());
        dlg.initOwner(stage);
        dlg.setTitle(I18n.trEn("Kurumsal Bütçe Limiti", "Corporate Budget Limit"));
        dlg.setHeaderText(I18n.trEn("Yeni aylık kurumsal bütçe limitini girin (" + curCode + "):",
                "Enter new corporate monthly budget limit (" + curCode + "):"));
        ThemePalette.styleDialog(dlg);

        Optional<String> input = dlg.showAndWait();
        if (input.isPresent() && !input.get().isBlank()) {
            try {
                BigDecimal newLimit = new BigDecimal(input.get().trim().replace(",", "."));
                workspaceViewModel.updateCorporateBudgetLimit(newLimit);
                onRefreshAllCallback.run();
            } catch (NumberFormatException | InvalidAmountException ex) {
                Alert err = new Alert(Alert.AlertType.ERROR,
                        I18n.trEn("Lütfen geçerli pozitif bir bütçe tutarı girin.", "Please enter a valid positive amount."),
                        ButtonType.OK);
                err.initOwner(stage);
                ThemePalette.styleDialog(err);
                err.showAndWait();
            }
        }
    }

    public void onFetchLiveRatesClicked(Button btn) {
        btn.setDisable(true);
        workspaceViewModel.setStatusBarMessage(I18n.trEn("TCMB sunucusuna bağlanılıyor...", "Connecting to TCMB..."));

        com.subguard.util.AppExecutors.network().submit(() -> {
            boolean success = rateProvider.refreshRatesFromTcmb();
            Platform.runLater(() -> {
                btn.setDisable(false);
                budgetService.notifyExchangeRatesUpdated();
                onRefreshAllCallback.run();
                workspaceViewModel.setStatusBarMessage(success
                        ? I18n.trEn("Günlük TCMB global kurları başarıyla güncellendi.", "Daily TCMB global rates updated successfully.")
                        : I18n.trEn("TCMB servisine ulaşılamadı, önbellekteki kurlar kullanılıyor.", "Could not reach TCMB, using cached rates."));
            });
        });
    }

    public void openTutorialDialog() {
        TutorialDialog.showFx(
                stage,
                activeAccount.getAccountType(),
                this::onAddRecordClicked,
                () -> onNavigateCallback.accept(MainFrame.VIEW_ADVISOR),
                completed -> {
                    if (completed && !activeAccount.isTutorialCompleted()) {
                        activeAccount.setTutorialCompleted(true);
                        accountRepository.updateAccount(activeAccount);
                    }
                }
        );
    }

    public void openSettingsDialog() {
        openSettingsDialog(SettingsDialog.TAB_APPEARANCE);
    }

    public void openSettingsDialog(String initialTabKey) {
        SettingsDialog.showFx(
                stage,
                activeAccount,
                accountRepository,
                budgetService,
                rateProvider,
                () -> Platform.runLater(onRebuildFrameCallback),
                this::openTutorialDialog,
                () -> onExportClicked(true),
                () -> onExportClicked(false),
                () -> onImportClicked(true),
                () -> onImportClicked(false),
                this::switchOrLogoutWorkspace,
                this::deleteCurrentAccountAndSwitch,
                initialTabKey,
                this::onAddRecordClicked,
                () -> onNavigateCallback.accept(MainFrame.VIEW_ADVISOR)
        );
    }

    public void switchOrLogoutWorkspace() {
        AppConfigManager.getInstance().clearActiveSession();
        stage.close();
        if (onSwitchWorkspaceCallback != null) {
            onSwitchWorkspaceCallback.run();
        }
    }

    public void deleteCurrentAccountAndSwitch() {
        accountRepository.deleteAccountAndData(activeAccount.getId());
        AppConfigManager.getInstance().clearActiveSession();
        stage.close();
        if (onSwitchWorkspaceCallback != null) {
            onSwitchWorkspaceCallback.run();
        }
    }

    public void openCommandPaletteDialog() {
        List<CommandPaletteDialog.CommandItem> commands = List.of(
                new CommandPaletteDialog.CommandItem(
                        I18n.trEn("Yeni Abonelik / Harcama Ekle", "Add New Subscription / Expense"),
                        I18n.trEn("4 adımlı abonelik ve harcama ekleme sihirbazını açar", "Opens the 4-step subscription & expense wizard"),
                        "Ctrl + N",
                        FxIcons.plus(15, ThemePalette.fxPrimary()),
                        this::onAddRecordClicked
                ),
                new CommandPaletteDialog.CommandItem(
                        I18n.trEn("Abonelik Arama Kutusuna Odaklan", "Focus Subscription Search Box"),
                        I18n.trEn("Ana abonelik sayfasındaki arama ve filtreleme kutusuna odaklanır", "Focuses the main subscription search and filter input"),
                        "Ctrl + F",
                        FxIcons.search(15, ThemePalette.fxInfo()),
                        () -> {
                            onNavigateCallback.accept(MainFrame.VIEW_SUBSCRIPTIONS);
                            onFocusSearchCallback.run();
                        }
                ),
                new CommandPaletteDialog.CommandItem(
                        I18n.trEn("Seçili Aboneliği / Harcamayı Sil", "Delete Selected Subscription / Expense"),
                        I18n.trEn("Listede seçili olan abonelik veya harcama kaydını siler", "Deletes the currently selected subscription or expense record"),
                        "Delete",
                        FxIcons.trash(15, ThemePalette.fxDanger()),
                        () -> {
                            if (listViewModel.getSelectedRecord() != null) {
                                onDeleteSelectedRecordClicked();
                            }
                        }
                ),
                new CommandPaletteDialog.CommandItem(
                        I18n.trEn("Hızlı Kısayol Penceresini Aç", "Open Quick Shortcuts Dialog"),
                        I18n.trEn("Uygulama genelinde klavye kısayolları penceresini görüntüler", "Displays the global keyboard shortcuts dialog"),
                        "Ctrl + K",
                        FxIcons.sparkles(15, ThemePalette.fxPurple()),
                        null
                ),
                new CommandPaletteDialog.CommandItem(
                        I18n.trEn("Açık Pencereyi Kapat", "Close Active Dialog"),
                        I18n.trEn("Açık olan kısayol veya iletişim penceresini kapatır", "Closes the currently active modal dialog"),
                        "Esc",
                        FxIcons.close(15, ThemePalette.fxTextSecondary()),
                        null
                )
        );
        CommandPaletteDialog.showFx(stage, commands, List.of(), null);
    }
}
