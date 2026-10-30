package com.subguard.ui;

import com.subguard.exception.BudgetExceededException;
import com.subguard.model.*;
import com.subguard.pattern.observer.BudgetObserver;
import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.pattern.strategy.TcmbLiveExchangeRateProvider;
import com.subguard.repository.AccountRepository;
import com.subguard.service.AccountSecurityService;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.ui.viewmodel.*;
import com.subguard.util.I18n;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.collections.ListChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.math.BigDecimal;

/**
 * SubLoom Çift Modlu (Bireysel & Şirket Yönetimi) Modüler İskelet Container Penceresi (< 300 Satır MVVM).
 */
public class MainFrame implements BudgetObserver {

    public static final String VIEW_SUBSCRIPTIONS = "SUBSCRIPTIONS_VIEW";
    public static final String VIEW_COMPANY_LICENSES = "COMPANY_LICENSES_VIEW";
    public static final String VIEW_ANALYTICS = "ANALYTICS_VIEW";
    public static final String VIEW_ADVISOR = "ADVISOR_VIEW";

    private final Stage stage = new Stage();
    private final BudgetAnalysisService budgetService;
    private final TcmbLiveExchangeRateProvider rateProvider;
    private final boolean sqliteActive;
    private final UserAccount activeAccount;
    private final AccountRepository accountRepository;
    private final Runnable onSwitchWorkspaceCallback;

    private final WorkspaceViewModel workspaceViewModel;
    private final SubscriptionListViewModel subscriptionListViewModel;
    private final DashboardKpiViewModel dashboardKpiViewModel;

    private final DashboardSummaryPanel summaryPanel;
    private final PersonalOverviewPanel personalCategoryStrip;
    private final CompanyLicenseAndDeptPanel companyLicensePanel;
    private final AnalyticsChartPanel analyticsChartPanel;
    private final SmartAdvisorAndCalendarPanel advisorAndCalendarPanel;

    private final MainFrameActionController actionController;
    private final MainSidebarView sidebarView;
    private final SubscriptionsWorkspaceView subscriptionsWorkspaceView;

    private final StackPane contentCardContainer = new StackPane();
    private final Label lblPageTitle = new Label();
    private final Label lblPageSubtitle = new Label();
    private String currentViewName = VIEW_SUBSCRIPTIONS;
    private boolean autoTutorialPrompted = false;

    public MainFrame(BudgetAnalysisService budgetService, TcmbLiveExchangeRateProvider rateProvider, boolean sqliteActive) {
        this(budgetService, rateProvider, sqliteActive, createDefaultFallbackAccount(), new AccountRepository(), null);
    }

    public MainFrame(BudgetAnalysisService budgetService, TcmbLiveExchangeRateProvider rateProvider, boolean sqliteActive,
                     UserAccount activeAccount, AccountRepository accountRepository, Runnable onSwitchWorkspaceCallback) {
        this.budgetService = budgetService;
        this.rateProvider = rateProvider;
        this.sqliteActive = sqliteActive;
        this.activeAccount = activeAccount;
        this.accountRepository = accountRepository;
        this.onSwitchWorkspaceCallback = onSwitchWorkspaceCallback;

        if (activeAccount.isCompanyAccount()) this.budgetService.ensureCompanyDepartmentsAssigned();
        this.budgetService.setBaseCurrency(activeAccount.getDefaultCurrency());

        this.workspaceViewModel = new WorkspaceViewModel(activeAccount, budgetService, rateProvider, sqliteActive);
        this.subscriptionListViewModel = new SubscriptionListViewModel(budgetService);
        this.dashboardKpiViewModel = new DashboardKpiViewModel(budgetService, activeAccount.getAccountType());

        this.summaryPanel = new DashboardSummaryPanel(dashboardKpiViewModel, activeAccount.getAccountType());
        this.personalCategoryStrip = new PersonalOverviewPanel(null, null);
        this.companyLicensePanel = new CompanyLicenseAndDeptPanel(budgetService, this::refreshTableData);
        this.companyLicensePanel.setCompanyName(activeAccount.getWorkspaceName());
        this.analyticsChartPanel = new AnalyticsChartPanel(budgetService);
        this.advisorAndCalendarPanel = new SmartAdvisorAndCalendarPanel(budgetService, this::refreshTableData);

        this.actionController = new MainFrameActionController(
                stage, activeAccount, accountRepository, budgetService, rateProvider,
                workspaceViewModel, subscriptionListViewModel,
                this::refreshTableData, this::rebuildFrame, onSwitchWorkspaceCallback,
                this::switchNavigation, this::focusSearchField
        );
        this.subscriptionsWorkspaceView = new SubscriptionsWorkspaceView(
                subscriptionListViewModel, budgetService, rateProvider, activeAccount,
                summaryPanel, personalCategoryStrip,
                actionController::onAddRecordClicked, actionController::onEditSelectedRecordClicked,
                actionController::onPlanCancellationClicked, actionController::onToggleActiveClicked,
                actionController::onQuickConvertAnnualClicked, actionController::onDeleteSelectedRecordClicked
        );
        this.sidebarView = new MainSidebarView(
                workspaceViewModel, this::switchNavigation, actionController::onScanInvoicesClicked,
                actionController::openSettingsDialog, () -> actionController.openSettingsDialog(SettingsDialog.TAB_CURRENCY),
                actionController::onFetchLiveRatesClicked, actionController::onUpdateBudgetLimitClicked,
                actionController::switchOrLogoutWorkspace
        );

        wireDrillDownAndReactiveListeners();
        registerBudgetObservers();
        initStage();
        refreshTableData();
    }

    private static UserAccount createDefaultFallbackAccount() {
        String salt = AccountSecurityService.generateSalt();
        String hash = AccountSecurityService.hashPassword(AccountSecurityService.generateCompliantPassword(), salt);
        UserAccount acc = new UserAccount(AccountType.COMPANY, "Varsayılan Kullanıcı", "kullanici@subloom.local",
                "Varsayılan Çalışma Alanı", hash, salt, Currency.TRY, "Europe/Istanbul");
        acc.setTutorialCompleted(true);
        return acc;
    }

    private void wireDrillDownAndReactiveListeners() {
        analyticsChartPanel.setOnCategoryDrillDown(cat -> { switchNavigation(VIEW_SUBSCRIPTIONS); subscriptionsWorkspaceView.selectCategoryFilter(cat); refreshTableData(); });
        analyticsChartPanel.setOnDepartmentDrillDown(dept -> { switchNavigation(VIEW_SUBSCRIPTIONS); subscriptionsWorkspaceView.setSearchFilterText(dept); refreshTableData(); });
        companyLicensePanel.setOnDepartmentDrillDown(dept -> { switchNavigation(VIEW_SUBSCRIPTIONS); subscriptionsWorkspaceView.setSearchFilterText(dept); refreshTableData(); });
        subscriptionListViewModel.displayedRecordsProperty().addListener(
                (ListChangeListener<FinancialRecord>) c -> subscriptionsWorkspaceView.renderDisplayedRecords(subscriptionListViewModel.getDisplayedRecords())
        );
    }

    private void registerBudgetObservers() {
        budgetService.addObserver(summaryPanel);
        if (activeAccount.isPersonalAccount()) budgetService.addObserver(personalCategoryStrip);
        else { budgetService.addObserver(companyLicensePanel); budgetService.addObserver(analyticsChartPanel); }
        budgetService.addObserver(advisorAndCalendarPanel);
        budgetService.addObserver(this);
    }

    private void initStage() {
        stage.titleProperty().bind(workspaceViewModel.windowTitleProperty());
        stage.setMinWidth(900); stage.setMinHeight(600); stage.setMaximized(true);
        stage.setOnCloseRequest(e -> { e.consume(); onWindowClosingSaveAndExit(); });

        BorderPane mainWorkspace = new BorderPane();
        mainWorkspace.getStyleClass().add("root-pane");
        contentCardContainer.getStyleClass().add("root-pane");
        mainWorkspace.setMinWidth(520);
        mainWorkspace.setPadding(new Insets(16, 20, 12, 20));
        mainWorkspace.setTop(sidebarView.createPageHeader(lblPageTitle, lblPageSubtitle, workspaceViewModel,
                () -> switchNavigation(VIEW_ADVISOR), actionController::openCommandPaletteDialog, this::rebuildFrame));
        contentCardContainer.setPadding(new Insets(12, 0, 8, 0));
        mainWorkspace.setCenter(contentCardContainer);
        mainWorkspace.setBottom(sidebarView.createStatusBar(workspaceViewModel));

        SplitPane rootSplit = new SplitPane(sidebarView, mainWorkspace);
        rootSplit.setDividerPositions(0.155);
        BorderPane root = new BorderPane(rootSplit);
        root.getStyleClass().add("root-pane");

        Rectangle2D b = Screen.getPrimary().getVisualBounds();
        Scene scene = new Scene(root, Math.min(1440, Math.max(900, b.getWidth() * 0.92)), Math.min(860, Math.max(600, b.getHeight() * 0.90)));
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.K, KeyCombination.SHORTCUT_DOWN), actionController::openCommandPaletteDialog);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.N, KeyCombination.SHORTCUT_DOWN), actionController::onAddRecordClicked);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.F, KeyCombination.SHORTCUT_DOWN), () -> subscriptionsWorkspaceView.getSearchField().requestFocus());
        scene.setOnKeyPressed(ev -> {
            if (ev.getCode() == KeyCode.DELETE && subscriptionListViewModel.getSelectedRecord() != null && !subscriptionsWorkspaceView.getSearchField().isFocused()) {
                actionController.onDeleteSelectedRecordClicked();
            } else if (ev.getCode() == KeyCode.ESCAPE && !subscriptionListViewModel.getSelectedRecordIds().isEmpty()) {
                subscriptionsWorkspaceView.clearSelectionVisuals();
            }
        });
        ThemePalette.applyFxTheme(scene);
        stage.setScene(scene);
        switchNavigation(VIEW_SUBSCRIPTIONS);
    }

    private void switchNavigation(String viewName) {
        this.currentViewName = viewName;
        sidebarView.updateActiveNavButton(viewName);
        sidebarView.updateHeaderTitleAndSubtitle(viewName, activeAccount.isPersonalAccount(), lblPageTitle, lblPageSubtitle);
        Node targetNode = switch (viewName) {
            case VIEW_COMPANY_LICENSES -> { companyLicensePanel.refreshContent(); yield companyLicensePanel; }
            case VIEW_ANALYTICS -> { analyticsChartPanel.refreshCharts(); yield analyticsChartPanel; }
            case VIEW_ADVISOR -> { advisorAndCalendarPanel.refreshContent(); yield advisorAndCalendarPanel; }
            default -> subscriptionsWorkspaceView;
        };
        contentCardContainer.getChildren().setAll(targetNode);
        FxAnimations.playPageTransition(targetNode);
    }

    private void refreshTableData() {
        subscriptionListViewModel.reloadFromSource();
        dashboardKpiViewModel.refreshKpis();
        workspaceViewModel.refreshLiveBadges();
        subscriptionsWorkspaceView.renderDisplayedRecords(subscriptionListViewModel.getDisplayedRecords());
        if (activeAccount.isPersonalAccount()) personalCategoryStrip.updateOverview(budgetService.getAllRecords(), budgetService);
        else { companyLicensePanel.refreshContent(); analyticsChartPanel.refreshCharts(); }
        advisorAndCalendarPanel.refreshContent();
        summaryPanel.refreshSummaryCards();
    }

    private void rebuildFrame() {
        ThemePalette.setupTheme(AppConfigManager.getInstance().getThemeMode());
        if (stage.getScene() != null) ThemePalette.applyFxTheme(stage.getScene());
        workspaceViewModel.setCurrentAccount(activeAccount);
        sidebarView.refreshLocalizedTexts(currentViewName);
        subscriptionsWorkspaceView.refreshLocalizedTexts();
        sidebarView.updateActiveNavButton(currentViewName);
        sidebarView.updateHeaderTitleAndSubtitle(currentViewName, activeAccount.isPersonalAccount(), lblPageTitle, lblPageSubtitle);
        refreshTableData();
    }

    private void focusSearchField() {
        if (subscriptionsWorkspaceView != null && subscriptionsWorkspaceView.getSearchField() != null) {
            subscriptionsWorkspaceView.getSearchField().requestFocus();
        }
    }

    private void onWindowClosingSaveAndExit() {
        try {
            for (FinancialRecord record : budgetService.getAllRecords()) budgetService.updateRecord(record);
            if (activeAccount.isCompanyAccount()) {
                AppConfigManager.getInstance().setSavedMonthlyBudgetLimitForWorkspace(activeAccount.getId(), budgetService.getMonthlyBudgetLimitTRY());
            }
            AppConfigManager.getInstance().saveConfig();
        } catch (Exception ignored) {
        } finally {
            stage.close(); Platform.exit(); System.exit(0);
        }
    }

    public WorkspaceViewModel getWorkspaceViewModel() { return workspaceViewModel; }
    public SubscriptionListViewModel getSubscriptionListViewModel() { return subscriptionListViewModel; }
    public DashboardKpiViewModel getDashboardKpiViewModel() { return dashboardKpiViewModel; }

    public static void applyTheme(boolean dark) { ThemePalette.setupTheme(dark); }
    public static void applyTheme(String themeMode) { ThemePalette.setupTheme(themeMode); }

    public void setVisible(boolean visible) {
        if (visible) {
            WelcomeAuthFrame.closeAllWelcomeStages();
            stage.setMaximized(true); stage.show();
            if (!activeAccount.isTutorialCompleted() && !autoTutorialPrompted) {
                autoTutorialPrompted = true;
                activeAccount.setTutorialCompleted(true);
                accountRepository.updateAccount(activeAccount);
                PauseTransition pt = new PauseTransition(Duration.millis(250));
                pt.setOnFinished(ev -> Platform.runLater(actionController::openTutorialDialog));
                pt.play();
            }
        } else stage.hide();
    }

    public void toFront() { stage.toFront(); }
    public void requestFocus() { stage.requestFocus(); }
    public void dispose() { stage.close(); }

    @Override public void onRecordAdded(FinancialRecord r, BigDecimal total) { workspaceViewModel.setStatusBarMessage(I18n.trEn("Eklendi: ", "Added: ") + r.getTitle() + " • " + total + " ₺"); }
    @Override public void onRecordRemoved(FinancialRecord r, BigDecimal total) { workspaceViewModel.setStatusBarMessage(I18n.trEn("Silindi: ", "Removed: ") + r.getTitle() + " • " + total + " ₺"); }
    @Override public void onRecordUpdated(FinancialRecord r, BigDecimal total) { workspaceViewModel.setStatusBarMessage(I18n.trEn("Güncellendi: ", "Updated: ") + r.getTitle() + " • " + total + " ₺"); }
    @Override public void onBudgetLimitChanged(BigDecimal lim, BigDecimal total) { if (activeAccount.isCompanyAccount()) workspaceViewModel.setStatusBarMessage(I18n.trEn("Kurumsal bütçe limiti güncellendi: ", "Corporate budget limit updated: ") + lim + " ₺"); }
    @Override public void onExchangeRatesUpdated(BigDecimal total) { workspaceViewModel.setStatusBarMessage(I18n.trEn("Döviz kurları güncellendi • Aylık Toplam: ", "Exchange rates updated • Monthly Total: ") + total + " ₺"); }
    @Override public void onBudgetExceeded(BudgetExceededException ex) { if (activeAccount.isCompanyAccount()) workspaceViewModel.setStatusBarMessage(I18n.trEn("KURUMSAL BÜTÇE AŞIMI: ", "CORPORATE BUDGET EXCEEDED: ") + ex.getMessage()); }
}
