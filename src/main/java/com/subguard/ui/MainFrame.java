package com.subguard.ui;

import com.subguard.exception.BudgetExceededException;
import com.subguard.exception.InvalidAmountException;
import com.subguard.model.AccountType;
import com.subguard.model.Category;
import com.subguard.model.Currency;
import com.subguard.model.FinancialRecord;
import com.subguard.model.MonthlySubscription;
import com.subguard.model.Subscription;
import com.subguard.model.UserAccount;
import com.subguard.pattern.observer.BudgetObserver;
import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.pattern.strategy.TcmbLiveExchangeRateProvider;
import com.subguard.repository.AccountRepository;
import com.subguard.scanner.DetectedSubscription;
import com.subguard.service.AccountSecurityService;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.ReportExportService;
import com.subguard.service.ServiceTemplateCatalog;
import com.subguard.util.I18n;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * SubLoom Çift Modlu (Bireysel Kullanım & Şirket Yönetimi) Modern JavaFX Ana Penceresi.
 * - Bireysel Kullanım (AccountType.PERSONAL): Açılışta doğrudan "Aboneliklerim" ekranını açar;
 *   bütçe limiti olmadan 3 harcama özeti kartı, modern fintech abonelik kartları ve kategori kırılımı sunar.
 *   Döviz kurları ve yedekleme araçları Ayarlar penceresindedir.
 * - Şirket Yönetimi (AccountType.COMPANY): Kurumsal KPI şeridi, lisans koltukları, departman maliyetleri,
 *   4'lü analitik grafikler ve kurumsal bütçe kontrolü sunar.
 */
public class MainFrame implements BudgetObserver {

    private static final String VIEW_SUBSCRIPTIONS = "SUBSCRIPTIONS_VIEW";
    private static final String VIEW_COMPANY_LICENSES = "COMPANY_LICENSES_VIEW";
    private static final String VIEW_ANALYTICS = "ANALYTICS_VIEW";
    private static final String VIEW_ADVISOR = "ADVISOR_VIEW";

    private final Stage stage = new Stage();
    private final BudgetAnalysisService budgetService;
    private final TcmbLiveExchangeRateProvider rateProvider;
    private final ReportExportService exportService = new ReportExportService();
    private final boolean sqliteActive;
    private final UserAccount activeAccount;
    private final AccountRepository accountRepository;
    private final Runnable onSwitchWorkspaceCallback;

    private final DashboardSummaryPanel summaryPanel;
    private final PersonalOverviewPanel personalCategoryStrip;
    private final CompanyLicenseAndDeptPanel companyLicensePanel;
    private final AnalyticsChartPanel analyticsChartPanel;
    private final SmartAdvisorAndCalendarPanel advisorAndCalendarPanel;

    private final StackPane contentCardContainer = new StackPane();
    private Node subscriptionsPageNode;
    private final List<Button> navButtons = new ArrayList<>();
    private String currentView = VIEW_SUBSCRIPTIONS;

    // Navigasyon Butonları
    private final Button btnNavSubscriptions = new Button();
    private final Button btnNavCompanyLicenses = new Button();
    private final Button btnNavAnalytics = new Button();
    private final Button btnNavAdvisor = new Button();
    private final Button btnNavSettings = new Button();

    // Üst Sayfa Başlığı Bileşenleri
    private final Label lblPageTitle = new Label();
    private final Label lblPageSubtitle = new Label();
    private final Button btnUpcomingAlertBadge = new Button();

    // Arama ve Filtre Bileşenleri
    private final TextField txtSearch = new TextField();
    private final ComboBox<Object> cmbCategoryFilter = new ComboBox<>();
    private final ComboBox<String> cmbStatusFilter = new ComboBox<>();

    // Bireysel Mod Abonelik Kart Listesi & Şirket Modu Tablosu
    private final VBox personalCardsContainer = new VBox(10);
    private final TableView<FinancialRecord> companyTable = new TableView<>();
    private FinancialRecord selectedRecord;

    // Bağlamsal Aksiyon Butonları ve Dropdown Menüsü
    private final Button btnCancelPlan = new Button();
    private final Button btnEdit = new Button();
    private final Button btnToggleActive = new Button();
    private final Button btnQuickAnnual = new Button();
    private final Button btnDelete = new Button();
    private final MenuButton menuRecordActions = new MenuButton();
    private final MenuItem miCancelPlan = new MenuItem();
    private final MenuItem miToggleActive = new MenuItem();
    private final MenuItem miQuickAnnual = new MenuItem();
    private final MenuItem miDeleteRecord = new MenuItem();

    // Yan Menü Alt Bilgi & Kur Kartı Bileşenleri (Şirket Modu)
    private final Label lblSidebarUsd = new Label("0.00 ₺");
    private final Label lblSidebarEur = new Label("0.00 ₺");
    private final Label lblSidebarGbp = new Label("0.00 ₺");
    private final Button btnBudgetBadge = new Button();
    private final Label lblStatusBar = new Label();

    public MainFrame(BudgetAnalysisService budgetService,
                     TcmbLiveExchangeRateProvider rateProvider,
                     boolean sqliteActive) {
        this(budgetService, rateProvider, sqliteActive, createDefaultFallbackAccount(), new AccountRepository(), null);
    }

    public MainFrame(BudgetAnalysisService budgetService,
                     TcmbLiveExchangeRateProvider rateProvider,
                     boolean sqliteActive,
                     UserAccount activeAccount,
                     AccountRepository accountRepository,
                     Runnable onSwitchWorkspaceCallback) {
        this.budgetService = budgetService;
        this.rateProvider = rateProvider;
        this.sqliteActive = sqliteActive;
        this.activeAccount = activeAccount;
        this.accountRepository = accountRepository;
        this.onSwitchWorkspaceCallback = onSwitchWorkspaceCallback;

        if (activeAccount.isCompanyAccount()) {
            this.budgetService.ensureCompanyDepartmentsAssigned();
        }
        this.summaryPanel = new DashboardSummaryPanel(budgetService, activeAccount.getAccountType());
        this.personalCategoryStrip = new PersonalOverviewPanel(this::onAddRecordClicked, null);
        this.budgetService.setBaseCurrency(activeAccount.getDefaultCurrency());
        this.companyLicensePanel = new CompanyLicenseAndDeptPanel(budgetService, this::refreshTableData);
        this.companyLicensePanel.setCompanyName(activeAccount.getWorkspaceName());
        this.analyticsChartPanel = new AnalyticsChartPanel(budgetService);
        this.analyticsChartPanel.setOnCategoryDrillDown(cat -> {
            switchNavigation(VIEW_SUBSCRIPTIONS);
            cmbCategoryFilter.setValue(cat);
            refreshTableData();
        });
        this.analyticsChartPanel.setOnDepartmentDrillDown(dept -> {
            switchNavigation(VIEW_SUBSCRIPTIONS);
            txtSearch.setText(dept);
            refreshTableData();
        });
        this.companyLicensePanel.setOnDepartmentDrillDown(dept -> {
            switchNavigation(VIEW_SUBSCRIPTIONS);
            txtSearch.setText(dept);
            refreshTableData();
        });
        this.advisorAndCalendarPanel = new SmartAdvisorAndCalendarPanel(budgetService, this::refreshTableData);

        this.budgetService.addObserver(summaryPanel);
        if (activeAccount.isPersonalAccount()) {
            this.budgetService.addObserver(personalCategoryStrip);
        } else {
            this.budgetService.addObserver(companyLicensePanel);
            this.budgetService.addObserver(analyticsChartPanel);
        }
        this.budgetService.addObserver(advisorAndCalendarPanel);
        this.budgetService.addObserver(this);

        initStage();
        refreshTableData();
        updateLiveBadges();
    }

    private static UserAccount createDefaultFallbackAccount() {
        String salt = AccountSecurityService.generateSalt();
        String hash = AccountSecurityService.hashPassword("1234", salt);
        UserAccount acc = new UserAccount(
                AccountType.COMPANY,
                "Varsayılan Kullanıcı",
                "kullanici@subloom.local",
                "Varsayılan Çalışma Alanı",
                hash, salt, Currency.TRY, "Europe/Istanbul"
        );
        acc.setTutorialCompleted(true);
        return acc;
    }

    private void initStage() {
        stage.setTitle("SubLoom — " + activeAccount.getWorkspaceName()
                + " (" + activeAccount.getAccountType().getDisplayName() + ")");
        stage.setMinWidth(900);
        stage.setMinHeight(600);
        stage.setMaximized(true);
        stage.setOnCloseRequest(e -> {
            e.consume();
            onWindowClosingSaveAndExit();
        });

        BorderPane root = new BorderPane();
        root.getStyleClass().add("root-pane");

        VBox sidebarNode = createSidebar();
        sidebarNode.setMinWidth(220);

        BorderPane mainWorkspace = new BorderPane();
        mainWorkspace.setMinWidth(520);
        mainWorkspace.setPadding(new Insets(16, 20, 12, 20));
        mainWorkspace.setTop(createPageHeader());

        subscriptionsPageNode = createSubscriptionsManagementPage();
        contentCardContainer.setPadding(new Insets(12, 0, 8, 0));
        mainWorkspace.setCenter(contentCardContainer);
        mainWorkspace.setBottom(createStatusBar());

        SplitPane rootSplit = new SplitPane(sidebarNode, mainWorkspace);
        rootSplit.setDividerPositions(0.21);
        root.setCenter(rootSplit);

        Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
        double w = Math.min(1440, Math.max(900, bounds.getWidth() * 0.92));
        double h = Math.min(860, Math.max(600, bounds.getHeight() * 0.90));
        Scene scene = new Scene(root, w, h);
        scene.getAccelerators().put(
                new KeyCodeCombination(KeyCode.K, KeyCombination.SHORTCUT_DOWN),
                this::openCommandPaletteDialog
        );
        scene.getAccelerators().put(
                new KeyCodeCombination(KeyCode.N, KeyCombination.SHORTCUT_DOWN),
                this::onAddRecordClicked
        );
        scene.getAccelerators().put(
                new KeyCodeCombination(KeyCode.F, KeyCombination.SHORTCUT_DOWN),
                txtSearch::requestFocus
        );
        scene.setOnKeyPressed(ev -> {
            if (ev.getCode() == KeyCode.DELETE && selectedRecord != null && !txtSearch.isFocused()) {
                onDeleteSelectedRecordClicked();
            }
        });
        ThemePalette.applyFxTheme(scene);
        stage.setScene(scene);

        switchNavigation(VIEW_SUBSCRIPTIONS);
    }

    private VBox createSidebar() {
        VBox sidebar = new VBox(10);
        sidebar.getStyleClass().add("sidebar-pane");
        sidebar.setPrefWidth(276);
        sidebar.setMinWidth(220);

        // Marka Başlığı (SubLoom)
        HBox brandRow = new HBox(12);
        brandRow.setAlignment(Pos.CENTER_LEFT);
        brandRow.setPadding(new Insets(0, 4, 10, 4));

        StackPane brandIcon = FxIcons.createBrandBadge(38);
        VBox brandText = new VBox(2);
        Label lblBrand = new Label("SubLoom");
        lblBrand.getStyleClass().add("section-title");
        lblBrand.setStyle("-fx-font-size: 17px; -fx-font-weight: 800;");

        Label lblTag = new Label(activeAccount.getAccountType().getDisplayName());
        lblTag.getStyleClass().add(activeAccount.isCompanyAccount() ? "badge-purple" : "badge-primary");
        brandText.getChildren().addAll(lblBrand, lblTag);
        brandRow.getChildren().addAll(brandIcon, brandText);

        // Fatura & Ekstre Tara Butonu
        Button btnScanInvoices = new Button(
                I18n.t("btn.scan.invoices", "Fatura & Ekstre Tara"),
                FxIcons.svg(FxIcons.SearchScan, 15, ThemePalette.fxInfo())
        );
        btnScanInvoices.getStyleClass().add("btn-secondary");
        btnScanInvoices.setMaxWidth(Double.MAX_VALUE);
        btnScanInvoices.setAlignment(Pos.CENTER_LEFT);
        btnScanInvoices.setGraphicTextGap(10);
        FxAnimations.attachButtonMicroInteraction(btnScanInvoices);
        btnScanInvoices.setOnAction(e -> onScanInvoicesClicked());

        Label lblMenuSection = new Label(activeAccount.isPersonalAccount()
                ? I18n.trEn("BİREYSEL MENÜ", "PERSONAL MENU")
                : I18n.trEn("ŞİRKET YÖNETİM MENÜSÜ", "COMPANY WORKSPACE MENU"));
        lblMenuSection.getStyleClass().add("sidebar-section-label");

        sidebar.getChildren().addAll(brandRow, btnScanInvoices, lblMenuSection);

        navButtons.clear();
        if (activeAccount.isPersonalAccount()) {
            configureNavButton(btnNavSubscriptions,
                    I18n.t("nav.personal.subs", "Aboneliklerim"),
                    FxIcons.CreditCard, VIEW_SUBSCRIPTIONS);
            configureNavButton(btnNavAdvisor,
                    I18n.t("nav.personal.payments", "Ödemeler ve Hatırlatıcılar"),
                    FxIcons.Calendar, VIEW_ADVISOR);

            sidebar.getChildren().addAll(btnNavSubscriptions, btnNavAdvisor);
        } else {
            configureNavButton(btnNavSubscriptions,
                    I18n.t("nav.company.overview", "Genel Bakış & Abonelikler"),
                    FxIcons.Dashboard, VIEW_SUBSCRIPTIONS);
            configureNavButton(btnNavCompanyLicenses,
                    I18n.t("nav.company.licenses", "Lisanslar ve Kullanımlar"),
                    FxIcons.Users, VIEW_COMPANY_LICENSES);
            configureNavButton(btnNavAnalytics,
                    I18n.t("nav.company.reports", "Maliyetler ve Raporlar"),
                    FxIcons.ChartPie, VIEW_ANALYTICS);
            configureNavButton(btnNavAdvisor,
                    I18n.t("nav.company.renewals", "Yenilemeler ve Hatırlatıcılar"),
                    FxIcons.Calendar, VIEW_ADVISOR);

            sidebar.getChildren().addAll(
                    btnNavSubscriptions, btnNavCompanyLicenses, btnNavAnalytics, btnNavAdvisor
            );
        }

        // Ayarlar Butonu
        btnNavSettings.setText(I18n.t("nav.personal.settings", "Ayarlar"));
        btnNavSettings.setGraphic(FxIcons.svg(FxIcons.Settings, 16, ThemePalette.fxTextSecondary()));
        btnNavSettings.setGraphicTextGap(10);
        btnNavSettings.setMaxWidth(Double.MAX_VALUE);
        btnNavSettings.setAlignment(Pos.CENTER_LEFT);
        btnNavSettings.getStyleClass().add("nav-button");
        btnNavSettings.getProperties().put("svgPath", FxIcons.Settings);
        FxAnimations.attachSidebarNavHover(btnNavSettings);
        btnNavSettings.setOnAction(e -> openSettingsDialog());
        sidebar.getChildren().add(btnNavSettings);

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        sidebar.getChildren().add(spacer);

        if (activeAccount.isCompanyAccount()) {
            VBox fxCard = new VBox(6);
            fxCard.getStyleClass().add("elevated-card");

            HBox fxTop = new HBox(6);
            fxTop.setAlignment(Pos.CENTER_LEFT);
            Label lblFxTitle = new Label(I18n.trEn("TCMB Döviz Kurları", "TCMB FX Rates"));
            lblFxTitle.setStyle("-fx-font-weight: 700; -fx-font-size: 11.5px;");
            Region fxSp = new Region();
            HBox.setHgrow(fxSp, Priority.ALWAYS);

            Button btnRefreshFx = new Button(I18n.trEn("Yenile", "Sync"));
            btnRefreshFx.getStyleClass().add("btn-ghost");
            btnRefreshFx.setStyle("-fx-font-size: 11px; -fx-padding: 2 8 2 8;");
            btnRefreshFx.setOnAction(e -> onFetchLiveRatesClicked(btnRefreshFx));
            fxTop.getChildren().addAll(lblFxTitle, fxSp, btnRefreshFx);

            Button btnAllRates = new Button(I18n.trEn("Tüm Global Kurları Gör (11 Döviz) →", "All Global Currencies (11 FX) →"));
            btnAllRates.getStyleClass().add("btn-ghost");
            btnAllRates.setMaxWidth(Double.MAX_VALUE);
            btnAllRates.setWrapText(true);
            btnAllRates.setStyle("-fx-font-size: 10.5px; -fx-padding: 3 4 1 4;");
            btnAllRates.setOnAction(e -> openSettingsDialog(SettingsDialog.TAB_CURRENCY));

            fxCard.getChildren().addAll(
                    fxTop,
                    createRateRow("$ USD", lblSidebarUsd),
                    createRateRow("€ EUR", lblSidebarEur),
                    createRateRow("£ GBP", lblSidebarGbp),
                    btnAllRates
            );

            btnBudgetBadge.getStyleClass().add("btn-secondary");
            btnBudgetBadge.setMaxWidth(Double.MAX_VALUE);
            btnBudgetBadge.setWrapText(true);
            btnBudgetBadge.setOnAction(e -> onUpdateBudgetLimitClicked());

            sidebar.getChildren().addAll(fxCard, btnBudgetBadge);
        }

        // Alt Profil & Hesap Değiştirme / Kaldırma Kartı
        HBox profileCard = new HBox(8);
        profileCard.getStyleClass().add("elevated-card");
        profileCard.setAlignment(Pos.CENTER_LEFT);

        String initials = activeAccount.getDisplayName() != null && !activeAccount.getDisplayName().isBlank()
                ? activeAccount.getDisplayName().trim().substring(0, 1).toUpperCase()
                : "U";
        StackPane avatar = FxIcons.createAvatarBadge(initials, 34,
                activeAccount.isCompanyAccount() ? ThemePalette.fxPurple() : ThemePalette.fxPrimary());

        VBox profInfo = new VBox(1);
        HBox.setHgrow(profInfo, Priority.ALWAYS);
        Label lblProfName = new Label(activeAccount.getWorkspaceName());
        lblProfName.setStyle("-fx-font-weight: 700; -fx-font-size: 12px;");
        lblProfName.setWrapText(true);
        Label lblProfEmail = new Label(activeAccount.getEmail());
        lblProfEmail.setWrapText(true);
        lblProfEmail.getStyleClass().add("card-metric-sub");
        lblProfEmail.setStyle("-fx-font-size: 10.5px;");
        profInfo.getChildren().addAll(lblProfName, lblProfEmail);

        Button btnSwitch = new Button("", FxIcons.svg(FxIcons.Logout, 14, ThemePalette.fxTextSecondary()));
        btnSwitch.getStyleClass().add("btn-ghost");
        btnSwitch.setStyle("-fx-padding: 5 7 5 7;");
        btnSwitch.setTooltip(new Tooltip(I18n.t("btn.switch.workspace", "Hesap Değiştir")));
        btnSwitch.setOnAction(e -> switchOrLogoutWorkspace());

        profileCard.getChildren().addAll(avatar, profInfo, btnSwitch);
        sidebar.getChildren().add(profileCard);

        return sidebar;
    }

    private HBox createRateRow(String keyText, Label valLabel) {
        HBox row = new HBox();
        row.setAlignment(Pos.CENTER_LEFT);
        Label k = new Label(keyText);
        k.getStyleClass().add("card-metric-sub");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        valLabel.setStyle("-fx-font-weight: 700; -fx-font-size: 11.5px;");
        row.getChildren().addAll(k, sp, valLabel);
        return row;
    }

    private void configureNavButton(Button btn, String text, String svgPath, String targetView) {
        btn.setText(text);
        btn.setWrapText(true);
        btn.setGraphic(FxIcons.svg(svgPath, 16, ThemePalette.fxTextSecondary()));
        btn.setGraphicTextGap(10);
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.setAlignment(Pos.CENTER_LEFT);
        btn.getStyleClass().add("nav-button");
        btn.setUserData(targetView);
        btn.getProperties().put("svgPath", svgPath);
        FxAnimations.attachSidebarNavHover(btn);
        btn.setOnAction(e -> switchNavigation(targetView));
        navButtons.add(btn);
    }

    private void switchNavigation(String viewName) {
        this.currentView = viewName;

        for (Button btn : navButtons) {
            boolean active = viewName.equals(btn.getUserData());
            Object svg = btn.getProperties().get("svgPath");
            if (active) {
                if (!btn.getStyleClass().contains("nav-button-active")) {
                    btn.getStyleClass().add("nav-button-active");
                }
                btn.setTranslateX(0.0);
                if (svg instanceof String path) {
                    btn.setGraphic(FxIcons.svg(path, 16, Color.WHITE));
                }
            } else {
                btn.getStyleClass().remove("nav-button-active");
                if (svg instanceof String path) {
                    btn.setGraphic(FxIcons.svg(path, 16, ThemePalette.fxTextSecondary()));
                }
            }
        }

        Node targetNode = switch (viewName) {
            case VIEW_COMPANY_LICENSES -> {
                lblPageTitle.setText(I18n.trEn("Lisanslar ve Departman Kullanımları", "Licenses & Department Usage"));
                lblPageSubtitle.setText(I18n.trEn(
                        "Şirket aboneliklerindeki toplam/kullanılan koltuk kapasitesi ve departman bazlı maliyet dağılımı.",
                        "Total vs. used license seat capacity and department-level cost breakdown."));
                companyLicensePanel.refreshContent();
                yield companyLicensePanel;
            }
            case VIEW_ANALYTICS -> {
                lblPageTitle.setText(I18n.trEn("Maliyetler, Kur Riski ve Kurumsal Raporlar", "Costs, FX Risk & Corporate Reports"));
                lblPageSubtitle.setText(I18n.trEn(
                        "Kategori dağılımı, en yüksek giderler, döviz maruziyeti ve hesap bazlı maliyet kırılımı.",
                        "Category breakdown, top expenses, foreign currency exposure, and account cost distribution."));
                analyticsChartPanel.refreshCharts();
                yield analyticsChartPanel;
            }
            case VIEW_ADVISOR -> {
                lblPageTitle.setText(activeAccount.isPersonalAccount()
                        ? I18n.trEn("Ödemeler ve Hatırlatıcılar", "Payments & Reminders")
                        : I18n.trEn("Yenilemeler, İptal Planları ve Tasarruf Danışmanı", "Renewals, Cancellation Plans & Savings Advisor"));
                lblPageSubtitle.setText(I18n.trEn(
                        "Planlanmış iptalleriniz, önümüzdeki 30 günün ödeme takvimi ve yıllık plana geçiş fırsatları.",
                        "Your scheduled cancellations, 30-day billing calendar, and annual billing savings opportunities."));
                advisorAndCalendarPanel.refreshContent();
                yield advisorAndCalendarPanel;
            }
            default -> {
                if (activeAccount.isPersonalAccount()) {
                    lblPageTitle.setText(I18n.trEn("Aboneliklerim", "My Subscriptions"));
                    lblPageSubtitle.setText(I18n.trEn(
                            "Aylık ve yıllık abonelik harcamalarınızı, yaklaşan tahsilatlarınızı ve iptal hatırlatıcılarınızı tek ekranda takip edin.",
                            "Track your monthly and annual subscription spending, upcoming bills, and cancellation reminders in one place."));
                } else {
                    lblPageTitle.setText(I18n.trEn("Şirket Genel Bakış & Abonelikler", "Company Overview & Subscriptions"));
                    lblPageSubtitle.setText(I18n.trEn(
                            "Kurumsal yazılım aboneliklerinizi, lisans koltuklarını, departmanları ve sözleşme yenilemelerini yönetin.",
                            "Manage corporate software subscriptions, license seats, departments, and contract renewals."));
                }
                yield subscriptionsPageNode;
            }
        };

        contentCardContainer.getChildren().setAll(targetNode);
        FxAnimations.playPageTransition(targetNode);
    }

    private HBox createPageHeader() {
        HBox header = new HBox(12);
        header.setAlignment(Pos.CENTER_LEFT);

        VBox titleBox = new VBox(3);
        lblPageTitle.getStyleClass().add("page-title");
        lblPageSubtitle.getStyleClass().add("page-subtitle");
        lblPageSubtitle.setWrapText(true);
        titleBox.getChildren().addAll(lblPageTitle, lblPageSubtitle);
        HBox.setHgrow(titleBox, Priority.ALWAYS);

        btnUpcomingAlertBadge.getStyleClass().add("badge-warning");
        btnUpcomingAlertBadge.setMinWidth(Region.USE_PREF_SIZE);
        btnUpcomingAlertBadge.setStyle("-fx-cursor: hand;");
        btnUpcomingAlertBadge.setOnAction(e -> switchNavigation(VIEW_ADVISOR));

        Button btnCmdPalette = new Button(
                I18n.trEn("⌘ Hızlı Komut (Ctrl+K)", "⌘ Command Palette (Ctrl+K)"),
                FxIcons.search(13, ThemePalette.fxPrimary())
        );
        btnCmdPalette.getStyleClass().add("btn-secondary");
        btnCmdPalette.setMinWidth(Region.USE_PREF_SIZE);
        FxAnimations.attachButtonMicroInteraction(btnCmdPalette);
        btnCmdPalette.setOnAction(e -> openCommandPaletteDialog());

        header.getChildren().addAll(titleBox, btnCmdPalette, btnUpcomingAlertBadge);
        return header;
    }

    private VBox createSubscriptionsManagementPage() {
        VBox page = new VBox(14);
        page.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        page.getChildren().add(summaryPanel);

        VBox tableCard = new VBox(12);
        tableCard.getStyleClass().add("surface-card");
        VBox.setVgrow(tableCard, Priority.ALWAYS);

        // Küçük ekranlarda taşmaması için sarılabilir FlowPane araç çubuğu
        FlowPane toolbar = new FlowPane(10, 8);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        txtSearch.setPromptText(I18n.t("search.placeholder", "Abonelik adı, e-posta veya sağlayıcı ara..."));
        txtSearch.setPrefWidth(220);
        txtSearch.setMinWidth(150);
        txtSearch.textProperty().addListener((obs, oldV, newV) -> refreshTableData());

        cmbCategoryFilter.getItems().add(I18n.t("filter.all.categories", "Tüm Kategoriler"));
        for (Category cat : Category.values()) {
            cmbCategoryFilter.getItems().add(cat);
        }
        cmbCategoryFilter.getSelectionModel().selectFirst();
        cmbCategoryFilter.setMinWidth(Region.USE_PREF_SIZE);
        cmbCategoryFilter.setOnAction(e -> refreshTableData());

        cmbStatusFilter.getItems().addAll(
                I18n.t("filter.all.statuses", "Tümü"),
                I18n.t("status.active", "Aktif"),
                I18n.t("status.paused", "Pasif"),
                I18n.t("status.cancel.planned", "İptal Planlandı"),
                I18n.t("status.onetime", "Tek Seferlik")
        );
        cmbStatusFilter.getSelectionModel().selectFirst();
        cmbStatusFilter.setMinWidth(Region.USE_PREF_SIZE);
        cmbStatusFilter.setOnAction(e -> refreshTableData());

        Button btnAddInline = new Button(
                I18n.t("btn.add.personal", "Abonelik Ekle"),
                FxIcons.svg(FxIcons.Plus, 14, Color.WHITE)
        );
        btnAddInline.getStyleClass().add("btn-primary");
        btnAddInline.setMinWidth(Region.USE_PREF_SIZE);
        FxAnimations.attachButtonMicroInteraction(btnAddInline);
        btnAddInline.setOnAction(e -> onAddRecordClicked());

        btnEdit.setText(I18n.t("btn.edit", "Düzenle"));
        btnEdit.setGraphic(FxIcons.edit(14, ThemePalette.fxTextPrimary()));
        btnEdit.getStyleClass().add("btn-secondary");
        btnEdit.setMinWidth(Region.USE_PREF_SIZE);
        FxAnimations.attachButtonMicroInteraction(btnEdit);
        btnEdit.setOnAction(e -> onEditSelectedRecordClicked());

        btnCancelPlan.setText(I18n.t("btn.cancel.plan", "İptal Planla / Hatırlatıcı"));
        btnCancelPlan.getStyleClass().add("btn-warning");
        btnCancelPlan.setMinWidth(Region.USE_PREF_SIZE);
        btnCancelPlan.setOnAction(e -> onPlanCancellationClicked());

        btnToggleActive.setText(I18n.t("btn.toggle", "Duraklat / Aktif"));
        btnToggleActive.getStyleClass().add("btn-secondary");
        btnToggleActive.setMinWidth(Region.USE_PREF_SIZE);
        btnToggleActive.setOnAction(e -> onToggleActiveClicked());

        btnQuickAnnual.setText(I18n.t("btn.annual", "Yıllığa Geçir"));
        btnQuickAnnual.getStyleClass().add("btn-secondary");
        btnQuickAnnual.setMinWidth(Region.USE_PREF_SIZE);
        btnQuickAnnual.setOnAction(e -> onQuickConvertAnnualClicked());

        btnDelete.setText(I18n.t("btn.delete", "Sil"));
        btnDelete.setGraphic(FxIcons.svg(FxIcons.Trash, 14, Color.WHITE));
        btnDelete.getStyleClass().add("btn-danger");
        btnDelete.setMinWidth(Region.USE_PREF_SIZE);
        FxAnimations.attachButtonMicroInteraction(btnDelete);
        btnDelete.setOnAction(e -> onDeleteSelectedRecordClicked());

        miCancelPlan.setText(I18n.t("btn.cancel.plan", "İptal Planla / Hatırlatıcı"));
        miCancelPlan.setGraphic(FxIcons.svg(FxIcons.Bell, 14, ThemePalette.fxWarning()));
        miCancelPlan.setOnAction(e -> onPlanCancellationClicked());

        miToggleActive.setText(I18n.t("btn.toggle", "Duraklat / Aktif"));
        miToggleActive.setGraphic(FxIcons.svg(FxIcons.Refresh, 14, ThemePalette.fxInfo()));
        miToggleActive.setOnAction(e -> onToggleActiveClicked());

        miQuickAnnual.setText(I18n.t("btn.annual", "Yıllığa Geçir"));
        miQuickAnnual.setGraphic(FxIcons.svg(FxIcons.Sparkles, 14, ThemePalette.fxPrimary()));
        miQuickAnnual.setOnAction(e -> onQuickConvertAnnualClicked());

        miDeleteRecord.setText(I18n.t("btn.delete", "Sil"));
        miDeleteRecord.setGraphic(FxIcons.svg(FxIcons.Trash, 14, ThemePalette.fxDanger()));
        miDeleteRecord.setOnAction(e -> onDeleteSelectedRecordClicked());

        menuRecordActions.setText(I18n.t("btn.actions.menu", "Diğer İşlemler"));
        menuRecordActions.setGraphic(FxIcons.svg(FxIcons.Settings, 14, ThemePalette.fxTextPrimary()));
        menuRecordActions.getStyleClass().add("btn-secondary");
        menuRecordActions.setMinWidth(Region.USE_PREF_SIZE);
        menuRecordActions.getItems().clear();
        menuRecordActions.getItems().addAll(miCancelPlan, miToggleActive);
        if (activeAccount.isCompanyAccount()) {
            menuRecordActions.getItems().add(miQuickAnnual);
        }
        menuRecordActions.getItems().addAll(new SeparatorMenuItem(), miDeleteRecord);

        HBox actionBox = new HBox(8, btnAddInline, btnEdit, menuRecordActions, btnDelete);
        actionBox.setAlignment(Pos.CENTER_LEFT);

        toolbar.getChildren().addAll(txtSearch, cmbCategoryFilter, cmbStatusFilter, actionBox);
        tableCard.getChildren().add(toolbar);

        if (activeAccount.isPersonalAccount()) {
            ScrollPane cardsScroll = new ScrollPane(personalCardsContainer);
            cardsScroll.setFitToWidth(true);
            VBox.setVgrow(cardsScroll, Priority.ALWAYS);
            tableCard.getChildren().add(cardsScroll);

            page.getChildren().addAll(tableCard, personalCategoryStrip);
        } else {
            configureCompanyTable();
            VBox.setVgrow(companyTable, Priority.ALWAYS);
            tableCard.getChildren().add(companyTable);
            page.getChildren().add(tableCard);
        }

        updateContextButtonsState();
        return page;
    }

    private void configureCompanyTable() {
        companyTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<FinancialRecord, String> colTitle = new TableColumn<>(I18n.trEn("Servis / Yazılım", "Service / Software"));
        colTitle.setMinWidth(120);
        colTitle.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTitle()));

        TableColumn<FinancialRecord, String> colDept = new TableColumn<>(I18n.trEn("Departman / E-Posta", "Department / Email"));
        colDept.setMinWidth(130);
        colDept.setCellValueFactory(c -> {
            FinancialRecord r = c.getValue();
            if (r instanceof Subscription s) {
                return new SimpleStringProperty(s.getDepartment() + " • " + s.getAssociatedEmail());
            }
            return new SimpleStringProperty(r.getDepartment() != null ? r.getDepartment() : "—");
        });

        TableColumn<FinancialRecord, String> colCat = new TableColumn<>(I18n.trEn("Kategori", "Category"));
        colCat.setMinWidth(100);
        colCat.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCategory().getDisplayName()));

        TableColumn<FinancialRecord, String> colOrig = new TableColumn<>(I18n.trEn("Sözleşme Tutarı", "Contract Amount"));
        colOrig.setMinWidth(95);
        colOrig.setCellValueFactory(c -> new SimpleStringProperty(
                String.format("%.2f %s", c.getValue().getBaseAmount(), c.getValue().getCurrency().getSymbol())
        ));

        String baseCode = budgetService.getBaseCurrency().name();
        String baseSym = budgetService.getBaseCurrency().getSymbol();
        TableColumn<FinancialRecord, String> colTry = new TableColumn<>(
                I18n.trEn("Aylık Maliyet (" + baseCode + ")", "Monthly Cost (" + baseCode + ")")
        );
        colTry.setMinWidth(105);
        colTry.setCellValueFactory(c -> new SimpleStringProperty(
                I18n.formatAmount(
                        c.getValue().calculateMonthlyCost(rateProvider, budgetService.getBaseCurrency()),
                        baseSym
                ) + I18n.trEn(" / ay", " / mo")
        ));

        TableColumn<FinancialRecord, String> colNext = new TableColumn<>(I18n.trEn("Sonraki Tahsilat", "Next Billing"));
        colNext.setMinWidth(105);
        colNext.setCellValueFactory(c -> {
            if (c.getValue() instanceof Subscription s && s.isActive()) {
                long days = s.getDaysUntilNextBilling(LocalDate.now());
                LocalDate next = s.getNextBillingDate(LocalDate.now());
                return new SimpleStringProperty(next + " (" + days + I18n.t("gün", "d") + ")");
            }
            return new SimpleStringProperty("—");
        });

        TableColumn<FinancialRecord, String> colSeats = new TableColumn<>(I18n.trEn("Lisans Koltuğu", "License Seats"));
        colSeats.setMinWidth(85);
        colSeats.setCellValueFactory(c -> {
            if (c.getValue() instanceof Subscription s) {
                return new SimpleStringProperty(s.getLicenseUsedSeats() + " / " + s.getLicenseTotalSeats());
            }
            return new SimpleStringProperty("—");
        });

        TableColumn<FinancialRecord, String> colStatus = new TableColumn<>(I18n.trEn("Durum", "Status"));
        colStatus.setMinWidth(85);
        colStatus.setCellValueFactory(c -> {
            if (c.getValue() instanceof Subscription s) {
                if (!s.isActive()) return new SimpleStringProperty(I18n.t("status.paused", "Pasif"));
                if (s.isCancellationPlanned()) return new SimpleStringProperty(I18n.t("status.cancel.planned", "İptal Planlandı"));
                return new SimpleStringProperty(I18n.t("status.active", "Aktif"));
            }
            return new SimpleStringProperty(I18n.t("status.onetime", "Tek Seferlik"));
        });

        List<TableColumn<FinancialRecord, String>> allCols = List.of(
                colTitle, colDept, colCat, colOrig, colTry, colNext, colSeats, colStatus
        );
        for (TableColumn<FinancialRecord, String> col : allCols) {
            col.setStyle("-fx-alignment: CENTER; -fx-text-alignment: CENTER;");
        }
        companyTable.getColumns().setAll(allCols);

        companyTable.getSelectionModel().selectedItemProperty().addListener((obs, oldV, newV) -> {
            selectedRecord = newV;
            updateContextButtonsState();
        });

        companyTable.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2 && companyTable.getSelectionModel().getSelectedItem() != null) {
                onEditSelectedRecordClicked();
            }
        });
    }

    private void populatePersonalSubscriptionCards(List<FinancialRecord> records) {
        personalCardsContainer.getChildren().clear();

        if (records.isEmpty()) {
            VBox emptyBox = new VBox(8);
            emptyBox.getStyleClass().add("elevated-card");
            emptyBox.setAlignment(Pos.CENTER);
            emptyBox.setPadding(new Insets(28));
            Label lblE = new Label(I18n.trEn(
                    "Henüz abonelik bulunmuyor. '+ Abonelik Ekle' butonuyla ilk aboneliğinizi ekleyebilirsiniz.",
                    "No subscriptions found. Click '+ Add Subscription' to add your first subscription."));
            lblE.getStyleClass().add("page-subtitle");
            lblE.setWrapText(true);
            emptyBox.getChildren().add(lblE);
            personalCardsContainer.getChildren().add(emptyBox);
            return;
        }

        for (FinancialRecord rec : records) {
            HBox rowCard = new HBox(12);
            rowCard.setUserData(rec.getId());
            boolean isSelected = selectedRecord != null && selectedRecord.getId().equals(rec.getId());
            rowCard.getStyleClass().add(isSelected ? "account-card-selected" : "account-card");
            rowCard.setAlignment(Pos.CENTER);
            rowCard.setPadding(new Insets(12, 16, 12, 16));

            Color catColor = ThemePalette.toFxColor(ThemePalette.categoryColor(rec.getCategory()));
            StackPane avatar = FxIcons.createServiceBrandAvatar(rec.getTitle(), 40, catColor);

            VBox titleInfo = new VBox(3);
            titleInfo.setAlignment(Pos.CENTER);
            HBox.setHgrow(titleInfo, Priority.ALWAYS);

            HBox nameAndCat = new HBox(8);
            nameAndCat.setAlignment(Pos.CENTER);
            Label lblTitle = new Label(rec.getTitle());
            lblTitle.setStyle("-fx-font-size: 14px; -fx-font-weight: 800; -fx-alignment: CENTER; -fx-text-alignment: CENTER;");

            Label lblCatPill = new Label(rec.getCategory().getDisplayName());
            lblCatPill.getStyleClass().add("badge-primary");
            lblCatPill.setStyle("-fx-font-size: 10.5px;");
            nameAndCat.getChildren().addAll(lblTitle, lblCatPill);

            String subMeta = rec.getRecordTypeLabel() + "  •  " + rec.getPaymentMethod();
            if (rec instanceof Subscription s && s.getAssociatedEmail() != null && !s.getAssociatedEmail().isBlank()) {
                subMeta += "  •  " + s.getAssociatedEmail();
            }
            Label lblSubMeta = new Label(subMeta);
            lblSubMeta.getStyleClass().add("card-metric-sub");
            lblSubMeta.setStyle("-fx-alignment: CENTER; -fx-text-alignment: CENTER;");
            titleInfo.getChildren().addAll(nameAndCat, lblSubMeta);

            // Orta: Sonraki Ödeme & Durum Rozeti
            FlowPane badgesBox = new FlowPane(6, 4);
            badgesBox.setAlignment(Pos.CENTER);
            HBox.setHgrow(badgesBox, Priority.ALWAYS);

            if (rec instanceof Subscription s) {
                if (s.isActive()) {
                    long days = s.getDaysUntilNextBilling(LocalDate.now());
                    LocalDate nextDate = s.getNextBillingDate(LocalDate.now());
                    String dayText = days == 0
                            ? I18n.trEn("Bugün • ", "Today • ") + nextDate
                            : days + I18n.trEn(" gün kaldı • ", " days left • ") + nextDate;
                    Label nextBadge = new Label(dayText);
                    nextBadge.getStyleClass().add(days <= 3 ? "badge-danger" : (days <= 7 ? "badge-warning" : "badge-info"));
                    badgesBox.getChildren().add(nextBadge);
                }

                if (s.isCancellationPlanned()) {
                    Label cancelBadge = new Label(I18n.trEn("İptal Planlandı: ", "Cancel Planned: ") + s.getPlannedCancellationDate());
                    cancelBadge.getStyleClass().add("badge-warning");
                    badgesBox.getChildren().add(cancelBadge);
                } else {
                    Label statusBadge = new Label(s.isActive()
                            ? I18n.trEn("● Aktif", "● Active")
                            : I18n.trEn("○ Duraklatıldı", "○ Paused"));
                    statusBadge.getStyleClass().add(s.isActive() ? "badge-success" : "badge-info");
                    badgesBox.getChildren().add(statusBadge);
                }
            }

            // Sağ: Tutar Bilgisi
            VBox priceBox = new VBox(2);
            priceBox.setAlignment(Pos.CENTER);
            priceBox.setMinWidth(115);
            BigDecimal monthlyBase = rec.calculateMonthlyCost(rateProvider, budgetService.getBaseCurrency());
            Label lblTry = new Label(I18n.formatAmount(monthlyBase, budgetService.getBaseCurrency().getSymbol())
                    + I18n.trEn(" / ay", " / mo"));
            lblTry.setStyle("-fx-font-size: 14px; -fx-font-weight: 800; -fx-alignment: CENTER; -fx-text-alignment: CENTER;");

            Label lblOrig = new Label(I18n.formatAmount(rec.getBaseAmount(), rec.getCurrency().getSymbol()));
            lblOrig.getStyleClass().add("card-metric-sub");
            lblOrig.setStyle("-fx-alignment: CENTER; -fx-text-alignment: CENTER;");
            priceBox.getChildren().addAll(lblTry, lblOrig);

            // Kart Üzeri Hızlı Aksiyon Butonları
            HBox inlineActions = new HBox(6);
            inlineActions.setAlignment(Pos.CENTER);

            Button btnCardEdit = new Button("", FxIcons.edit(13, ThemePalette.fxTextSecondary()));
            btnCardEdit.getStyleClass().add("btn-ghost");
            btnCardEdit.setTooltip(new Tooltip(I18n.trEn("Düzenle", "Edit")));
            btnCardEdit.setOnAction(ev -> {
                ev.consume();
                selectedRecord = rec;
                updateContextButtonsState();
                onEditSelectedRecordClicked();
            });

            Button btnCardRemind = new Button("", FxIcons.bell(13, ThemePalette.fxWarning()));
            btnCardRemind.getStyleClass().add("btn-ghost");
            btnCardRemind.setTooltip(new Tooltip(I18n.trEn("Hatırlatıcı / İptal Planla", "Plan Cancellation / Reminder")));
            btnCardRemind.setVisible(rec instanceof Subscription);
            btnCardRemind.setManaged(rec instanceof Subscription);
            btnCardRemind.setOnAction(ev -> {
                ev.consume();
                selectedRecord = rec;
                updateContextButtonsState();
                onPlanCancellationClicked();
            });

            Button btnCardDelete = new Button("", FxIcons.trash(13, ThemePalette.fxDanger()));
            btnCardDelete.getStyleClass().add("btn-ghost");
            btnCardDelete.setTooltip(new Tooltip(I18n.trEn("Sil", "Delete")));
            btnCardDelete.setOnAction(ev -> {
                ev.consume();
                selectedRecord = rec;
                updateContextButtonsState();
                onDeleteSelectedRecordClicked();
            });

            inlineActions.getChildren().addAll(btnCardEdit, btnCardRemind, btnCardDelete);

            rowCard.setOnMouseClicked(e -> {
                selectedRecord = rec;
                updateContextButtonsState();
                for (Node child : personalCardsContainer.getChildren()) {
                    child.getStyleClass().removeAll("account-card-selected", "account-card");
                    boolean match = rec.getId().equals(child.getUserData());
                    child.getStyleClass().add(match ? "account-card-selected" : "account-card");
                }
                if (e.getClickCount() == 2) {
                    onEditSelectedRecordClicked();
                }
            });

            rowCard.getChildren().addAll(avatar, titleInfo, badgesBox, priceBox, inlineActions);
            personalCardsContainer.getChildren().add(rowCard);
        }
    }

    private void updateContextButtonsState() {
        boolean hasSelection = selectedRecord != null;
        btnEdit.setDisable(!hasSelection);
        btnToggleActive.setDisable(!hasSelection);
        btnDelete.setDisable(!hasSelection);
        menuRecordActions.setDisable(!hasSelection);
        miToggleActive.setDisable(!hasSelection);
        miDeleteRecord.setDisable(!hasSelection);

        boolean isSubscription = selectedRecord instanceof Subscription;
        Optional<ServiceTemplateCatalog.AnnualPlanMapping> annualMapping =
                (selectedRecord instanceof MonthlySubscription m && m.isActive())
                        ? ServiceTemplateCatalog.findAnnualPlanMapping(m)
                        : Optional.empty();
        boolean isMonthlyWithCatalogAnnual = annualMapping.isPresent();
        if (annualMapping.isPresent()) {
            String pctStr = annualMapping.get().calculateDiscountPercent().setScale(1, java.math.RoundingMode.HALF_UP).toPlainString();
            String label = I18n.trEn("Yıllığa Geçir (%" + pctStr + ")", "Switch to Annual (" + pctStr + "%)");
            btnQuickAnnual.setText(label);
            miQuickAnnual.setText(label);
        } else {
            String label = I18n.t("btn.annual", "Yıllığa Geçir");
            btnQuickAnnual.setText(label);
            miQuickAnnual.setText(label);
        }
        btnCancelPlan.setDisable(!isSubscription);
        miCancelPlan.setDisable(!isSubscription);
        btnQuickAnnual.setDisable(!isMonthlyWithCatalogAnnual);
        miQuickAnnual.setDisable(!isMonthlyWithCatalogAnnual);
    }

    private HBox createStatusBar() {
        HBox statusPanel = new HBox();
        statusPanel.setAlignment(Pos.CENTER_LEFT);
        statusPanel.setPadding(new Insets(4, 2, 0, 2));

        lblStatusBar.getStyleClass().add("card-metric-sub");
        lblStatusBar.setText("SubLoom • " + I18n.trEn("Çalışma Alanı: ", "Workspace: ") + activeAccount.getWorkspaceName()
                + " (" + activeAccount.getAccountType().getDisplayName() + ") • "
                + (sqliteActive ? "SQLite" : "Memory"));

        statusPanel.getChildren().add(lblStatusBar);
        return statusPanel;
    }

    private void updateLiveBadges() {
        lblSidebarUsd.setText(String.format("%.2f ₺", rateProvider.getRateToTRY(Currency.USD)));
        lblSidebarEur.setText(String.format("%.2f ₺", rateProvider.getRateToTRY(Currency.EUR)));
        lblSidebarGbp.setText(String.format("%.2f ₺", rateProvider.getRateToTRY(Currency.GBP)));

        if (activeAccount.isCompanyAccount()) {
            btnBudgetBadge.setText(String.format("%s: %s",
                    I18n.trEn("Kurumsal Bütçe Limiti", "Corporate Budget Limit"),
                    I18n.formatAmount(budgetService.getMonthlyBudgetLimit(), budgetService.getBaseCurrency().getSymbol())));
        }

        List<Subscription> upcoming7 = budgetService.getUpcomingSubscriptions(LocalDate.now(), 7);
        int plannedCount = budgetService.getPlannedCancellations().size();
        int count = upcoming7.size();
        String alertText = count > 0
                ? count + I18n.trEn(" Yaklaşan Ödeme", " Upcoming")
                : I18n.trEn("Yaklaşan Ödeme Yok", "No Upcoming Bills");
        if (plannedCount > 0) {
            alertText += " • " + plannedCount + I18n.trEn(" İptal Planı", " Cancel Plan");
        }
        btnUpcomingAlertBadge.setText(alertText);
    }

    private void refreshTableData() {
        String query = txtSearch.getText() == null ? "" : txtSearch.getText();
        Object selectedCat = cmbCategoryFilter.getValue();
        Category categoryFilter = (selectedCat instanceof Category cat) ? cat : null;
        String statusFilter = cmbStatusFilter.getValue();

        List<FinancialRecord> filtered = budgetService.searchRecords(query, categoryFilter, statusFilter);

        if (selectedRecord != null) {
            String selId = selectedRecord.getId();
            selectedRecord = filtered.stream()
                    .filter(r -> r.getId().equals(selId))
                    .findFirst()
                    .orElse(null);
        }

        if (activeAccount.isPersonalAccount()) {
            populatePersonalSubscriptionCards(filtered);
            personalCategoryStrip.updateOverview(budgetService.getAllRecords(), budgetService);
        } else {
            companyTable.setItems(FXCollections.observableArrayList(filtered));
            companyLicensePanel.refreshContent();
        }

        summaryPanel.refreshSummaryCards();
        updateContextButtonsState();
        updateLiveBadges();
    }

    private void onAddRecordClicked() {
        FinancialRecord newRecord = RecordFormDialog.showFx(stage, null, activeAccount.getAccountType());
        if (newRecord != null) {
            newRecord.setWorkspaceId(activeAccount.getId());
            budgetService.addRecord(newRecord);
            refreshTableData();
            if (activeAccount.isCompanyAccount()) {
                try {
                    budgetService.verifyBudgetCompliance();
                } catch (BudgetExceededException ex) {
                    Alert warn = new Alert(Alert.AlertType.WARNING, ex.getMessage(), ButtonType.OK);
                    warn.initOwner(stage);
                    warn.setTitle(I18n.trEn("Kurumsal Bütçe Uyarısı", "Corporate Budget Warning"));
                    warn.showAndWait();
                }
            }
        }
    }

    private void onEditSelectedRecordClicked() {
        if (selectedRecord == null) return;

        FinancialRecord updatedRecord = RecordFormDialog.showFx(stage, selectedRecord, activeAccount.getAccountType());
        if (updatedRecord != null) {
            updatedRecord.setWorkspaceId(activeAccount.getId());
            budgetService.updateRecord(updatedRecord);
            selectedRecord = updatedRecord;
            refreshTableData();
            if (activeAccount.isCompanyAccount()) {
                try {
                    budgetService.verifyBudgetCompliance();
                } catch (BudgetExceededException ex) {
                    Alert warn = new Alert(Alert.AlertType.WARNING, ex.getMessage(), ButtonType.OK);
                    warn.initOwner(stage);
                    warn.setTitle(I18n.trEn("Kurumsal Bütçe Uyarısı", "Corporate Budget Warning"));
                    warn.showAndWait();
                }
            }
        }
    }

    private void onPlanCancellationClicked() {
        if (selectedRecord instanceof Subscription sub) {
            if (CancellationPlanDialog.showFx(stage, sub, budgetService)) {
                refreshTableData();
                lblStatusBar.setText(I18n.trEn(
                        "İptal planı ve hatırlatıcı güncellendi: " + sub.getTitle(),
                        "Cancellation plan and reminder updated: " + sub.getTitle()));
            }
        }
    }

    private void onToggleActiveClicked() {
        if (selectedRecord instanceof Subscription sub) {
            sub.setActive(!sub.isActive());
            budgetService.updateRecord(sub);
            refreshTableData();
        }
    }

    private void onQuickConvertAnnualClicked() {
        if (selectedRecord instanceof MonthlySubscription monthly) {
            Optional<ServiceTemplateCatalog.AnnualPlanMapping> mapping = ServiceTemplateCatalog.findAnnualPlanMapping(monthly);
            if (mapping.isEmpty()) {
                lblStatusBar.setText(I18n.trEn("Yıllık fiyat bilgisi mevcut değil.", "Annual price information is not available."));
                return;
            }
            String pct = mapping.get().calculateDiscountPercent().setScale(1, java.math.RoundingMode.HALF_UP).toPlainString();
            budgetService.convertMonthlyToAnnual(monthly);
            refreshTableData();
            lblStatusBar.setText("'" + monthly.getTitle() + "' "
                    + I18n.trEn("%" + pct + " katalog indirimiyle yıllık plana dönüştürüldü.",
                    "converted to annual plan with " + pct + "% catalog discount."));
        }
    }

    private void onDeleteSelectedRecordClicked() {
        if (selectedRecord == null) return;

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "'" + selectedRecord.getTitle() + "' " + I18n.trEn("kaydını silmek istiyor musunuz?", "record will be deleted. Continue?"),
                ButtonType.YES, ButtonType.NO);
        confirm.initOwner(stage);
        confirm.setTitle(I18n.trEn("Kaydı Sil", "Delete Record"));

        Optional<ButtonType> res = confirm.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.YES) {
            budgetService.removeRecord(selectedRecord.getId());
            selectedRecord = null;
            refreshTableData();
        }
    }

    private void openTutorialDialog() {
        TutorialDialog.showFx(
                stage,
                activeAccount.getAccountType(),
                this::onAddRecordClicked,
                () -> switchNavigation(VIEW_ADVISOR),
                completed -> {
                    if (completed && !activeAccount.isTutorialCompleted()) {
                        activeAccount.setTutorialCompleted(true);
                        accountRepository.updateAccount(activeAccount);
                    }
                }
        );
    }

    private void openSettingsDialog() {
        openSettingsDialog(SettingsDialog.TAB_APPEARANCE);
    }

    private void openSettingsDialog(String initialTabKey) {
        SettingsDialog.showFx(
                stage,
                activeAccount,
                accountRepository,
                budgetService,
                rateProvider,
                () -> Platform.runLater(this::rebuildFrame),
                this::openTutorialDialog,
                () -> onExportClicked(true),
                () -> onExportClicked(false),
                () -> onImportClicked(true),
                () -> onImportClicked(false),
                this::switchOrLogoutWorkspace,
                this::deleteCurrentAccountAndSwitch,
                initialTabKey,
                this::onAddRecordClicked,
                () -> switchNavigation(VIEW_ADVISOR)
        );
    }

    private void rebuildFrame() {
        budgetService.removeObserver(summaryPanel);
        budgetService.removeObserver(personalCategoryStrip);
        budgetService.removeObserver(companyLicensePanel);
        budgetService.removeObserver(analyticsChartPanel);
        budgetService.removeObserver(advisorAndCalendarPanel);
        budgetService.removeObserver(this);

        ThemePalette.setupTheme(AppConfigManager.getInstance().isDarkThemePreferred());
        double x = stage.getX();
        double y = stage.getY();
        double w = stage.getWidth();
        double h = stage.getHeight();
        boolean max = stage.isMaximized();
        stage.close();

        MainFrame fresh = new MainFrame(budgetService, rateProvider, sqliteActive,
                activeAccount, accountRepository, onSwitchWorkspaceCallback);
        fresh.stage.setX(x);
        fresh.stage.setY(y);
        fresh.stage.setWidth(w);
        fresh.stage.setHeight(h);
        fresh.stage.setMaximized(max);
        fresh.setVisible(true);
    }

    private void switchOrLogoutWorkspace() {
        AppConfigManager.getInstance().clearActiveSession();
        stage.close();
        if (onSwitchWorkspaceCallback != null) {
            onSwitchWorkspaceCallback.run();
        }
    }

    private void confirmAndDeleteCurrentAccount() {
        Alert confirm = new Alert(Alert.AlertType.WARNING,
                "'" + activeAccount.getDisplayName() + "' "
                        + I18n.trEn("hesabı ve tüm abonelik verileri kalıcı olarak silinecek. Onaylıyor musunuz?",
                        "account and all its subscription data will be permanently deleted. Do you confirm?"),
                ButtonType.YES, ButtonType.NO);
        confirm.initOwner(stage);
        confirm.setTitle(I18n.trEn("Hesabı Kalıcı Olarak Kaldır", "Permanently Remove Account"));
        Optional<ButtonType> res = confirm.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.YES) {
            deleteCurrentAccountAndSwitch();
        }
    }

    private void deleteCurrentAccountAndSwitch() {
        accountRepository.deleteAccountAndData(activeAccount.getId());
        AppConfigManager.getInstance().clearActiveSession();
        stage.close();
        if (onSwitchWorkspaceCallback != null) {
            onSwitchWorkspaceCallback.run();
        }
    }

    private void onUpdateBudgetLimitClicked() {
        if (activeAccount.isPersonalAccount()) return;

        String curCode = budgetService.getBaseCurrency().name();
        TextInputDialog dlg = new TextInputDialog(budgetService.getMonthlyBudgetLimit().toPlainString());
        dlg.initOwner(stage);
        dlg.setTitle(I18n.trEn("Kurumsal Bütçe Limiti", "Corporate Budget Limit"));
        dlg.setHeaderText(I18n.trEn("Yeni aylık kurumsal bütçe limitini girin (" + curCode + "):",
                "Enter new corporate monthly budget limit (" + curCode + "):"));

        Optional<String> input = dlg.showAndWait();
        if (input.isPresent() && !input.get().isBlank()) {
            try {
                BigDecimal newLimit = new BigDecimal(input.get().trim().replace(",", "."));
                budgetService.setMonthlyBudgetLimitTRY(newLimit);
                AppConfigManager.getInstance().setSavedMonthlyBudgetLimitForWorkspace(activeAccount.getId(), newLimit);
                refreshTableData();
            } catch (NumberFormatException | InvalidAmountException ex) {
                Alert err = new Alert(Alert.AlertType.ERROR,
                        I18n.trEn("Lütfen geçerli pozitif bir bütçe tutarı girin.", "Please enter a valid positive amount."),
                        ButtonType.OK);
                err.initOwner(stage);
                err.showAndWait();
            }
        }
    }

    private void onFetchLiveRatesClicked(Button btn) {
        btn.setDisable(true);
        lblStatusBar.setText(I18n.trEn("TCMB sunucusuna bağlanılıyor...", "Connecting to TCMB..."));

        Thread t = new Thread(() -> {
            boolean success = rateProvider.refreshRatesFromTcmb();
            Platform.runLater(() -> {
                btn.setDisable(false);
                updateLiveBadges();
                budgetService.notifyExchangeRatesUpdated();
                refreshTableData();
                lblStatusBar.setText(success
                        ? I18n.trEn("Günlük TCMB global kurları başarıyla güncellendi.", "Daily TCMB global rates updated successfully.")
                        : I18n.trEn("TCMB servisine ulaşılamadı, önbellekteki kurlar kullanılıyor.", "Could not reach TCMB, using cached rates."));
            });
        });
        t.setDaemon(true);
        t.start();
    }

    private void onScanInvoicesClicked() {
        List<DetectedSubscription> accepted = InvoiceScanDialog.showFx(stage, budgetService.getAllRecords());
        int added = 0;
        StringBuilder errors = new StringBuilder();
        for (DetectedSubscription suggestion : accepted) {
            try {
                Subscription existingMatch = budgetService.getAllRecords().stream()
                        .filter(Subscription.class::isInstance)
                        .map(Subscription.class::cast)
                        .filter(s -> s.getTitle().equalsIgnoreCase(suggestion.serviceName())
                                || s.getTitle().toLowerCase().contains(suggestion.serviceName().toLowerCase())
                                || suggestion.serviceName().toLowerCase().contains(s.getTitle().toLowerCase()))
                        .findFirst()
                        .orElse(null);

                if (existingMatch != null && existingMatch.getCurrency() == suggestion.currency()
                        && existingMatch.getBaseAmount().compareTo(suggestion.amount()) != 0) {
                    existingMatch.setBaseAmount(suggestion.amount());
                    budgetService.updateRecord(existingMatch);
                    added++;
                } else {
                    FinancialRecord rec = suggestion.toFinancialRecord();
                    rec.setWorkspaceId(activeAccount.getId());
                    budgetService.addRecord(rec);
                    added++;
                }
            } catch (RuntimeException ex) {
                errors.append("• ").append(suggestion.serviceName()).append(": ").append(ex.getMessage()).append('\n');
            }
        }
        if (added > 0 || errors.length() > 0) {
            refreshTableData();
            lblStatusBar.setText(I18n.trEn(
                    "Fatura & Ekstre Tara: " + added + " yeni kayıt eklendi.",
                    "Scan Invoices & Statements: " + added + " new records added."));
            if (errors.length() > 0) {
                Alert warn = new Alert(Alert.AlertType.WARNING, errors.toString(), ButtonType.OK);
                warn.initOwner(stage);
                warn.showAndWait();
            }
        }
    }

    private void onExportClicked(boolean asCsv) {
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
                lblStatusBar.setText(I18n.trEn("Yedek dışa aktarıldı: ", "Backup exported: ") + file.getAbsolutePath());
                Alert info = new Alert(Alert.AlertType.INFORMATION,
                        I18n.trEn("Dosya başarıyla kaydedildi:\n", "File saved successfully:\n") + file.getAbsolutePath(), ButtonType.OK);
                info.initOwner(stage);
                info.showAndWait();
            } catch (Exception ex) {
                Alert err = new Alert(Alert.AlertType.ERROR,
                        I18n.trEn("Dışa aktarma hatası: ", "Export error: ") + ex.getMessage(), ButtonType.OK);
                err.initOwner(stage);
                err.showAndWait();
            }
        }
    }

    private void onImportClicked(boolean fromCsv) {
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
                refreshTableData();
                lblStatusBar.setText(I18n.trEn("Yedekten geri yüklendi: ", "Restored from backup: ") + imported.size());
                Alert info = new Alert(Alert.AlertType.INFORMATION,
                        imported.size() + " " + I18n.trEn("kayıt başarıyla geri yüklendi.", "records restored successfully."), ButtonType.OK);
                info.initOwner(stage);
                info.showAndWait();
            } catch (Exception ex) {
                Alert err = new Alert(Alert.AlertType.ERROR,
                        I18n.trEn("İçe aktarma hatası: ", "Import error: ") + ex.getMessage(), ButtonType.OK);
                err.initOwner(stage);
                err.showAndWait();
            }
        }
    }

    private void onWindowClosingSaveAndExit() {
        try {
            for (FinancialRecord record : budgetService.getAllRecords()) {
                budgetService.updateRecord(record);
            }
            if (activeAccount.isCompanyAccount()) {
                AppConfigManager.getInstance().setSavedMonthlyBudgetLimitForWorkspace(
                        activeAccount.getId(), budgetService.getMonthlyBudgetLimitTRY());
            }
            AppConfigManager.getInstance().saveConfig();
        } catch (Exception ignored) {
        } finally {
            stage.close();
            Platform.exit();
            System.exit(0);
        }
    }

    public static void applyTheme(boolean dark) {
        ThemePalette.setupTheme(dark);
    }

    public void setVisible(boolean visible) {
        if (visible) {
            WelcomeAuthFrame.closeAllWelcomeStages();
            stage.setMaximized(true);
            stage.show();
            if (!activeAccount.isTutorialCompleted()) {
                javafx.animation.PauseTransition pt = new javafx.animation.PauseTransition(javafx.util.Duration.millis(250));
                pt.setOnFinished(ev -> openTutorialDialog());
                pt.play();
            }
        } else {
            stage.hide();
        }
    }

    public void toFront() {
        stage.toFront();
    }

    public void requestFocus() {
        stage.requestFocus();
    }

    public void dispose() {
        stage.close();
    }

    @Override
    public void onRecordAdded(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        lblStatusBar.setText(I18n.trEn("Eklendi: ", "Added: ") + record.getTitle()
                + " • " + I18n.trEn("Aylık Toplam Harcama: ", "Monthly Total Spend: ") + newMonthlyTotalInTRY + " ₺");
    }

    @Override
    public void onRecordRemoved(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        lblStatusBar.setText(I18n.trEn("Silindi: ", "Removed: ") + record.getTitle()
                + " • " + I18n.trEn("Aylık Toplam Harcama: ", "Monthly Total Spend: ") + newMonthlyTotalInTRY + " ₺");
    }

    @Override
    public void onRecordUpdated(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        lblStatusBar.setText(I18n.trEn("Güncellendi: ", "Updated: ") + record.getTitle()
                + " • " + I18n.trEn("Aylık Toplam Harcama: ", "Monthly Total Spend: ") + newMonthlyTotalInTRY + " ₺");
    }

    @Override
    public void onBudgetLimitChanged(BigDecimal newLimitInTRY, BigDecimal currentMonthlyTotalInTRY) {
        if (activeAccount.isCompanyAccount()) {
            lblStatusBar.setText(I18n.trEn("Kurumsal bütçe limiti güncellendi: ", "Corporate budget limit updated: ") + newLimitInTRY + " ₺");
        }
    }

    @Override
    public void onExchangeRatesUpdated(BigDecimal currentMonthlyTotalInTRY) {
        lblStatusBar.setText(I18n.trEn("Döviz kurları güncellendi • Aylık Toplam: ", "Exchange rates updated • Monthly Total: ") + currentMonthlyTotalInTRY + " ₺");
    }

    @Override
    public void onBudgetExceeded(BudgetExceededException exception) {
        if (activeAccount.isCompanyAccount()) {
            lblStatusBar.setText(I18n.trEn("KURUMSAL BÜTÇE AŞIMI: ", "CORPORATE BUDGET EXCEEDED: ") + exception.getMessage());
        }
    }

    private void openCommandPaletteDialog() {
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
                            switchNavigation(VIEW_SUBSCRIPTIONS);
                            txtSearch.requestFocus();
                        }
                ),
                new CommandPaletteDialog.CommandItem(
                        I18n.trEn("Seçili Aboneliği / Harcamayı Sil", "Delete Selected Subscription / Expense"),
                        I18n.trEn("Listede seçili olan abonelik veya harcama kaydını siler", "Deletes the currently selected subscription or expense record"),
                        "Delete",
                        FxIcons.trash(15, ThemePalette.fxDanger()),
                        () -> {
                            if (selectedRecord != null) {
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
