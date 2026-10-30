package com.subguard.ui;

import com.subguard.model.UserAccount;
import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.pattern.strategy.TcmbLiveExchangeRateProvider;
import com.subguard.repository.AccountRepository;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.ui.settings.*;
import com.subguard.util.I18n;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * SubLoom Kategorilere Ayrılmış Modüler JavaFX Ayarlar Penceresi (< 250 Satır).
 */
public class SettingsDialog {

    public static final String TAB_APPEARANCE = "APPEARANCE";
    public static final String TAB_LANGUAGE = "LANGUAGE";
    public static final String TAB_CURRENCY = "CURRENCY";
    public static final String TAB_BACKUP = "BACKUP";
    public static final String TAB_CONTRACTS = "CONTRACTS";
    public static final String TAB_ACCOUNT = "ACCOUNT";

    private final Stage dialog = new Stage();
    private final UserAccount account;
    private final AccountRepository accountRepository;
    private final BudgetAnalysisService budgetService;
    private final TcmbLiveExchangeRateProvider rateProvider;
    private final Runnable onThemeOrLanguageChanged;
    private final Runnable onRestartTutorialRequested;
    private final Runnable onExportCsvRequested;
    private final Runnable onExportJsonRequested;
    private final Runnable onImportCsvRequested;
    private final Runnable onImportJsonRequested;
    private final Runnable onSwitchOrLogoutRequested;
    private final Runnable onDeleteAccountRequested;
    private final Runnable onOpenAddSubscriptionRequested;
    private final Runnable onNavigateRemindersRequested;
    private String initialTabKey;
    private Runnable pendingAfterCloseAction;

    private final StackPane contentArea = new StackPane();
    private final List<Button> navButtons = new ArrayList<>();

    public static void showFx(Stage owner, UserAccount account, AccountRepository accountRepository,
                              BudgetAnalysisService budgetService, TcmbLiveExchangeRateProvider rateProvider,
                              Runnable onThemeOrLanguageChanged, Runnable onRestartTutorialRequested,
                              Runnable onExportCsvRequested, Runnable onExportJsonRequested,
                              Runnable onImportCsvRequested, Runnable onImportJsonRequested,
                              Runnable onSwitchOrLogoutRequested, Runnable onDeleteAccountRequested) {
        showFx(owner, account, accountRepository, budgetService, rateProvider, onThemeOrLanguageChanged,
                onRestartTutorialRequested, onExportCsvRequested, onExportJsonRequested,
                onImportCsvRequested, onImportJsonRequested, onSwitchOrLogoutRequested,
                onDeleteAccountRequested, TAB_APPEARANCE, null, null);
    }

    public static void showFx(Stage owner, UserAccount account, AccountRepository accountRepository,
                              BudgetAnalysisService budgetService, TcmbLiveExchangeRateProvider rateProvider,
                              Runnable onThemeOrLanguageChanged, Runnable onRestartTutorialRequested,
                              Runnable onExportCsvRequested, Runnable onExportJsonRequested,
                              Runnable onImportCsvRequested, Runnable onImportJsonRequested,
                              Runnable onSwitchOrLogoutRequested, Runnable onDeleteAccountRequested,
                              String initialTabKey) {
        showFx(owner, account, accountRepository, budgetService, rateProvider, onThemeOrLanguageChanged,
                onRestartTutorialRequested, onExportCsvRequested, onExportJsonRequested,
                onImportCsvRequested, onImportJsonRequested, onSwitchOrLogoutRequested,
                onDeleteAccountRequested, initialTabKey, null, null);
    }

    public static void showFx(Stage owner, UserAccount account, AccountRepository accountRepository,
                              BudgetAnalysisService budgetService, TcmbLiveExchangeRateProvider rateProvider,
                              Runnable onThemeOrLanguageChanged, Runnable onRestartTutorialRequested,
                              Runnable onExportCsvRequested, Runnable onExportJsonRequested,
                              Runnable onImportCsvRequested, Runnable onImportJsonRequested,
                              Runnable onSwitchOrLogoutRequested, Runnable onDeleteAccountRequested,
                              String initialTabKey, Runnable onOpenAddSubscriptionRequested,
                              Runnable onNavigateRemindersRequested) {
        SettingsDialog dlg = new SettingsDialog(owner, account, accountRepository, budgetService, rateProvider,
                onThemeOrLanguageChanged, onRestartTutorialRequested, onExportCsvRequested, onExportJsonRequested,
                onImportCsvRequested, onImportJsonRequested, onSwitchOrLogoutRequested, onDeleteAccountRequested,
                initialTabKey, onOpenAddSubscriptionRequested, onNavigateRemindersRequested);
        dlg.dialog.showAndWait();
        if (dlg.pendingAfterCloseAction != null) Platform.runLater(dlg.pendingAfterCloseAction);
    }

    private SettingsDialog(Stage owner, UserAccount account, AccountRepository accountRepository,
                           BudgetAnalysisService budgetService, TcmbLiveExchangeRateProvider rateProvider,
                           Runnable onThemeOrLanguageChanged, Runnable onRestartTutorialRequested,
                           Runnable onExportCsvRequested, Runnable onExportJsonRequested,
                           Runnable onImportCsvRequested, Runnable onImportJsonRequested,
                           Runnable onSwitchOrLogoutRequested, Runnable onDeleteAccountRequested,
                           String initialTabKey, Runnable onOpenAddSubscriptionRequested,
                           Runnable onNavigateRemindersRequested) {
        this.account = account;
        this.accountRepository = accountRepository;
        this.budgetService = budgetService;
        this.rateProvider = rateProvider;
        this.onThemeOrLanguageChanged = onThemeOrLanguageChanged;
        this.onRestartTutorialRequested = onRestartTutorialRequested;
        this.onExportCsvRequested = onExportCsvRequested;
        this.onExportJsonRequested = onExportJsonRequested;
        this.onImportCsvRequested = onImportCsvRequested;
        this.onImportJsonRequested = onImportJsonRequested;
        this.onSwitchOrLogoutRequested = onSwitchOrLogoutRequested;
        this.onDeleteAccountRequested = onDeleteAccountRequested;
        this.initialTabKey = initialTabKey != null ? initialTabKey : TAB_APPEARANCE;
        this.onOpenAddSubscriptionRequested = onOpenAddSubscriptionRequested;
        this.onNavigateRemindersRequested = onNavigateRemindersRequested;

        if (owner != null) dialog.initOwner(owner);
        dialog.initModality(Modality.WINDOW_MODAL);
        dialog.setTitle("SubLoom — " + I18n.trEn("Ayarlar", "Settings"));
        dialog.setMinWidth(740);
        dialog.setMinHeight(500);
        initUI();
    }

    private void initUI() {
        BorderPane root = new BorderPane();
        root.getStyleClass().add("root-pane");
        root.setPadding(new Insets(16, 20, 16, 20));

        VBox leftNav = new VBox(6);
        leftNav.setPrefWidth(225);
        leftNav.setMinWidth(200);
        leftNav.setPadding(new Insets(4, 14, 4, 0));

        Label lblSection = new Label(I18n.trEn("AYAR KATEGORİLERİ", "SETTINGS CATEGORIES"));
        lblSection.getStyleClass().add("sidebar-section-label");
        leftNav.getChildren().add(lblSection);

        Node tabAppearance = AppearanceSettingsTab.build(this::applyThemeMode);
        Node tabLanguage = LanguageSettingsTab.build(this::changeLanguage);
        Node tabCurrency = CurrencySettingsTab.build(dialog, account, accountRepository, budgetService, rateProvider,
                () -> pendingAfterCloseAction = onThemeOrLanguageChanged);
        Node tabBackup = BackupSettingsTab.build(dialog, account, budgetService, rateProvider,
                onExportCsvRequested, onExportJsonRequested, onImportCsvRequested, onImportJsonRequested,
                () -> pendingAfterCloseAction = onThemeOrLanguageChanged);
        Node tabContracts = ContractsSettingsTab.build(dialog, account, accountRepository);
        Node tabAccount = AccountSettingsTab.build(dialog, account, budgetService,
                onRestartTutorialRequested, onSwitchOrLogoutRequested, onDeleteAccountRequested,
                onOpenAddSubscriptionRequested, onNavigateRemindersRequested,
                action -> { pendingAfterCloseAction = action; dialog.close(); });

        Button btnApp = createNavBtn(I18n.trEn("Görünüm ve Tema", "Appearance & Theme"), FxIcons.Sparkles, tabAppearance);
        Button btnLang = createNavBtn(I18n.trEn("Dil Tercihleri", "Language"), FxIcons.Globe, tabLanguage);
        Button btnCur = createNavBtn(account.isCompanyAccount()
                ? I18n.trEn("Döviz Kuru ve Bütçe", "FX Rates & Budget")
                : I18n.trEn("Döviz Kurları (TCMB)", "Exchange Rates (TCMB)"), FxIcons.Currency, tabCurrency);
        Button btnData = createNavBtn(I18n.trEn("Veri ve Yedekleme", "Data & Backup"), FxIcons.Download, tabBackup);
        Button btnLegal = createNavBtn(I18n.trEn("Sözleşmeler ve Gizlilik", "Contracts & Privacy"), FxIcons.Shield, tabContracts);
        Button btnAcc = createNavBtn(I18n.trEn("Rehber ve Hesap", "Guide & Account"), FxIcons.User, tabAccount);
        leftNav.getChildren().addAll(btnApp, btnLang, btnCur, btnData, btnLegal, btnAcc);

        contentArea.setAlignment(Pos.TOP_LEFT);
        ScrollPane centerScroll = new ScrollPane(contentArea);
        centerScroll.setFitToWidth(true);
        centerScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);

        switch (initialTabKey.toUpperCase(Locale.ROOT)) {
            case TAB_LANGUAGE -> selectTab(btnLang, tabLanguage);
            case TAB_CURRENCY -> selectTab(btnCur, tabCurrency);
            case TAB_BACKUP -> selectTab(btnData, tabBackup);
            case TAB_CONTRACTS -> selectTab(btnLegal, tabContracts);
            case TAB_ACCOUNT -> selectTab(btnAcc, tabAccount);
            default -> selectTab(btnApp, tabAppearance);
        }

        HBox bottomBar = new HBox();
        bottomBar.setAlignment(Pos.CENTER_RIGHT);
        bottomBar.setPadding(new Insets(12, 0, 0, 0));
        Button btnClose = new Button(I18n.trEn("Kapat", "Close"));
        btnClose.getStyleClass().add("btn-primary");
        FxAnimations.attachButtonMicroInteraction(btnClose);
        btnClose.setOnAction(e -> dialog.close());
        bottomBar.getChildren().add(btnClose);

        root.setLeft(leftNav);
        root.setCenter(centerScroll);
        root.setBottom(bottomBar);

        if (dialog.getScene() == null) {
            Rectangle2D b = Screen.getPrimary().getVisualBounds();
            Scene scene = new Scene(root, Math.min(900, Math.max(740, b.getWidth() * 0.80)), Math.min(620, Math.max(500, b.getHeight() * 0.82)));
            ThemePalette.applyFxTheme(scene);
            dialog.setScene(scene);
        } else {
            dialog.getScene().setRoot(root);
            ThemePalette.applyFxTheme(dialog.getScene());
        }
    }

    private Button createNavBtn(String title, String svgIcon, Node targetNode) {
        Button btn = new Button(title, FxIcons.svg(svgIcon, 15, ThemePalette.fxTextSecondary()));
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.setAlignment(Pos.CENTER_LEFT);
        btn.setGraphicTextGap(10);
        btn.getStyleClass().add("nav-button");
        btn.getProperties().put("svgPath", svgIcon);
        FxAnimations.attachSidebarNavHover(btn);
        btn.setOnAction(e -> selectTab(btn, targetNode));
        navButtons.add(btn);
        return btn;
    }

    private void selectTab(Button activeBtn, Node targetNode) {
        for (Button b : navButtons) {
            b.getStyleClass().remove("nav-button-active");
            if (b.getProperties().get("svgPath") instanceof String path) b.setGraphic(FxIcons.svg(path, 15, ThemePalette.fxTextSecondary()));
        }
        if (!activeBtn.getStyleClass().contains("nav-button-active")) activeBtn.getStyleClass().add("nav-button-active");
        if (activeBtn.getProperties().get("svgPath") instanceof String path) activeBtn.setGraphic(FxIcons.svg(path, 15, Color.WHITE));
        contentArea.getChildren().setAll(targetNode);
        FxAnimations.playPageTransition(targetNode);
    }

    private void applyThemeMode(String mode) {
        this.initialTabKey = TAB_APPEARANCE;
        AppConfigManager.getInstance().setThemeMode(mode); ThemePalette.setupTheme(mode);
        navButtons.clear(); initUI();
        if (onThemeOrLanguageChanged != null) Platform.runLater(onThemeOrLanguageChanged);
    }

    private void changeLanguage(String code) {
        this.initialTabKey = TAB_LANGUAGE;
        AppConfigManager.getInstance().setLanguageCode(code);
        dialog.setTitle("SubLoom — " + I18n.trEn("Ayarlar", "Settings"));
        navButtons.clear(); initUI();
        if (onThemeOrLanguageChanged != null) Platform.runLater(onThemeOrLanguageChanged);
    }
}
