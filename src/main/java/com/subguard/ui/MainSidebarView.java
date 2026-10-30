package com.subguard.ui;

import com.subguard.model.UserAccount;
import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.ui.viewmodel.WorkspaceViewModel;
import com.subguard.util.I18n;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Yan menü (Sidebar) bileşeni: Marka başlığı, navigasyon sekmeleri, canlı TCMB döviz kur kartı
 * ve aktif kullanıcı profil kartını {@link WorkspaceViewModel} üzerinden reaktif olarak sunar.
 */
public class MainSidebarView extends VBox {

    private final WorkspaceViewModel workspaceViewModel;
    private final List<Button> navButtons = new ArrayList<>();
    private final Button btnScanInvoices = new Button();
    private final Button btnNavSubscriptions = new Button();
    private final Button btnNavCompanyLicenses = new Button();
    private final Button btnNavAnalytics = new Button();
    private final Button btnNavAdvisor = new Button();
    private final Button btnNavSettings = new Button();
    private final Button btnSwitch = new Button();
    private Button btnCmdPalette;
    private MenuButton menuLangQuick;

    private final Label lblTag = new Label();
    private final Label lblMenuSection = new Label();
    private final Label lblFxTitle = new Label();
    private final Button btnRefreshFx = new Button();
    private final Button btnAllRates = new Button();
    private final Label lblProfName = new Label();

    private final Label lblSidebarUsd = new Label();
    private final Label lblSidebarEur = new Label();
    private final Label lblSidebarGbp = new Label();
    private final Button btnBudgetBadge = new Button();

    public MainSidebarView(WorkspaceViewModel workspaceViewModel,
                           Consumer<String> onNavigate,
                           Runnable onScanInvoices,
                           Runnable onOpenSettings,
                           Runnable onOpenCurrencySettings,
                           Consumer<Button> onRefreshLiveRates,
                           Runnable onUpdateBudgetLimit,
                           Runnable onSwitchWorkspace) {
        super(10);
        this.workspaceViewModel = workspaceViewModel;
        getStyleClass().add("sidebar-pane");
        setPrefWidth(215);
        setMinWidth(185);

        UserAccount activeAccount = workspaceViewModel.getCurrentAccount();

        HBox brandRow = new HBox(12);
        brandRow.setAlignment(Pos.CENTER_LEFT);
        brandRow.setPadding(new Insets(0, 4, 10, 4));

        StackPane brandIcon = FxIcons.createBrandBadge(38);
        VBox brandText = new VBox(2);
        Label lblBrand = new Label("SubLoom");
        lblBrand.getStyleClass().add("section-title");
        lblBrand.setStyle("-fx-font-size: 17px; -fx-font-weight: 800;");

        lblTag.setText(activeAccount.getAccountType().getDisplayName());
        lblTag.getStyleClass().add(activeAccount.isCompanyAccount() ? "badge-purple" : "badge-primary");
        brandText.getChildren().addAll(lblBrand, lblTag);
        brandRow.getChildren().addAll(brandIcon, brandText);

        btnScanInvoices.setText(I18n.t("btn.scan.invoices", "Fatura & Ekstre Tara"));
        btnScanInvoices.setGraphic(FxIcons.svg(FxIcons.SearchScan, 15, ThemePalette.fxInfo()));
        btnScanInvoices.getStyleClass().add("btn-secondary");
        btnScanInvoices.setMaxWidth(Double.MAX_VALUE);
        btnScanInvoices.setAlignment(Pos.CENTER_LEFT);
        btnScanInvoices.setGraphicTextGap(10);
        FxAnimations.attachButtonMicroInteraction(btnScanInvoices);
        btnScanInvoices.setOnAction(e -> onScanInvoices.run());

        lblMenuSection.setText(activeAccount.isPersonalAccount()
                ? I18n.trEn("BİREYSEL MENÜ", "PERSONAL MENU")
                : I18n.trEn("ŞİRKET YÖNETİM MENÜSÜ", "COMPANY WORKSPACE MENU"));
        lblMenuSection.getStyleClass().add("sidebar-section-label");

        getChildren().addAll(brandRow, btnScanInvoices, lblMenuSection);

        if (activeAccount.isPersonalAccount()) {
            configureNavButton(btnNavSubscriptions,
                    I18n.t("nav.personal.subs", "Aboneliklerim"),
                    FxIcons.CreditCard, MainFrame.VIEW_SUBSCRIPTIONS, onNavigate);
            configureNavButton(btnNavAdvisor,
                    I18n.t("nav.personal.payments", "Ödemeler ve Hatırlatıcılar"),
                    FxIcons.Calendar, MainFrame.VIEW_ADVISOR, onNavigate);
            getChildren().addAll(btnNavSubscriptions, btnNavAdvisor);
        } else {
            configureNavButton(btnNavSubscriptions,
                    I18n.t("nav.company.overview", "Genel Bakış & Abonelikler"),
                    FxIcons.Dashboard, MainFrame.VIEW_SUBSCRIPTIONS, onNavigate);
            configureNavButton(btnNavCompanyLicenses,
                    I18n.t("nav.company.licenses", "Lisanslar ve Kullanımlar"),
                    FxIcons.Users, MainFrame.VIEW_COMPANY_LICENSES, onNavigate);
            configureNavButton(btnNavAnalytics,
                    I18n.t("nav.company.reports", "Maliyetler ve Raporlar"),
                    FxIcons.ChartPie, MainFrame.VIEW_ANALYTICS, onNavigate);
            configureNavButton(btnNavAdvisor,
                    I18n.t("nav.company.renewals", "Yenilemeler ve Hatırlatıcılar"),
                    FxIcons.Calendar, MainFrame.VIEW_ADVISOR, onNavigate);
            getChildren().addAll(btnNavSubscriptions, btnNavCompanyLicenses, btnNavAnalytics, btnNavAdvisor);
        }

        btnNavSettings.setText(I18n.t("nav.personal.settings", "Ayarlar"));
        btnNavSettings.setGraphic(FxIcons.svg(FxIcons.Settings, 16, ThemePalette.fxTextSecondary()));
        btnNavSettings.setGraphicTextGap(10);
        btnNavSettings.setMaxWidth(Double.MAX_VALUE);
        btnNavSettings.setAlignment(Pos.CENTER_LEFT);
        btnNavSettings.getStyleClass().add("nav-button");
        btnNavSettings.getProperties().put("svgPath", FxIcons.Settings);
        FxAnimations.attachSidebarNavHover(btnNavSettings);
        btnNavSettings.setOnAction(e -> onOpenSettings.run());
        getChildren().add(btnNavSettings);

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        getChildren().add(spacer);

        lblSidebarUsd.textProperty().bind(workspaceViewModel.usdRateFormattedProperty());
        lblSidebarEur.textProperty().bind(workspaceViewModel.eurRateFormattedProperty());
        lblSidebarGbp.textProperty().bind(workspaceViewModel.gbpRateFormattedProperty());
        btnBudgetBadge.textProperty().bind(workspaceViewModel.budgetBadgeTextProperty());

        if (activeAccount.isCompanyAccount()) {
            VBox fxCard = new VBox(6);
            fxCard.getStyleClass().add("elevated-card");

            HBox fxTop = new HBox(6);
            fxTop.setAlignment(Pos.CENTER_LEFT);
            lblFxTitle.setText(I18n.trEn("TCMB Döviz Kurları", "TCMB FX Rates"));
            lblFxTitle.setStyle("-fx-font-weight: 700; -fx-font-size: 11.5px;");
            Region fxSp = new Region();
            HBox.setHgrow(fxSp, Priority.ALWAYS);

            btnRefreshFx.setText(I18n.trEn("Yenile", "Sync"));
            btnRefreshFx.getStyleClass().add("btn-ghost");
            btnRefreshFx.setStyle("-fx-font-size: 11px; -fx-padding: 2 8 2 8;");
            btnRefreshFx.setOnAction(e -> onRefreshLiveRates.accept(btnRefreshFx));
            fxTop.getChildren().addAll(lblFxTitle, fxSp, btnRefreshFx);

            btnAllRates.setText(I18n.trEn("Tüm Global Kurları Gör (11 Döviz) →", "All Global Currencies (11 FX) →"));
            btnAllRates.getStyleClass().add("btn-ghost");
            btnAllRates.setMaxWidth(Double.MAX_VALUE);
            btnAllRates.setWrapText(true);
            btnAllRates.setStyle("-fx-font-size: 10.5px; -fx-padding: 3 4 1 4;");
            btnAllRates.setOnAction(e -> onOpenCurrencySettings.run());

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
            btnBudgetBadge.setOnAction(e -> onUpdateBudgetLimit.run());

            getChildren().addAll(fxCard, btnBudgetBadge);
        }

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
        lblProfName.setText(I18n.translateWorkspaceName(activeAccount.getWorkspaceName()));
        lblProfName.setStyle("-fx-font-weight: 700; -fx-font-size: 12px;");
        lblProfName.setWrapText(true);
        Label lblProfEmail = new Label(activeAccount.getEmail());
        lblProfEmail.setWrapText(true);
        lblProfEmail.getStyleClass().add("card-metric-sub");
        lblProfEmail.setStyle("-fx-font-size: 10.5px;");
        profInfo.getChildren().addAll(lblProfName, lblProfEmail);

        btnSwitch.setGraphic(FxIcons.svg(FxIcons.Logout, 14, ThemePalette.fxTextSecondary()));
        btnSwitch.getStyleClass().add("btn-ghost");
        btnSwitch.setStyle("-fx-padding: 5 7 5 7;");
        btnSwitch.setTooltip(new Tooltip(I18n.t("btn.switch.workspace", "Hesap Değiştir")));
        btnSwitch.setOnAction(e -> onSwitchWorkspace.run());

        profileCard.getChildren().addAll(avatar, profInfo, btnSwitch);
        getChildren().add(profileCard);
    }

    public void refreshLocalizedTexts(String currentViewName) {
        UserAccount activeAccount = workspaceViewModel.getCurrentAccount();
        lblTag.setText(activeAccount.getAccountType().getDisplayName());
        btnScanInvoices.setText(I18n.t("btn.scan.invoices", "Fatura & Ekstre Tara"));
        lblMenuSection.setText(activeAccount.isPersonalAccount()
                ? I18n.trEn("BİREYSEL MENÜ", "PERSONAL MENU")
                : I18n.trEn("ŞİRKET YÖNETİM MENÜSÜ", "COMPANY WORKSPACE MENU"));
        if (activeAccount.isPersonalAccount()) {
            btnNavSubscriptions.setText(I18n.t("nav.personal.subs", "Aboneliklerim"));
            btnNavAdvisor.setText(I18n.t("nav.personal.payments", "Ödemeler ve Hatırlatıcılar"));
        } else {
            btnNavSubscriptions.setText(I18n.t("nav.company.overview", "Genel Bakış & Abonelikler"));
            btnNavCompanyLicenses.setText(I18n.t("nav.company.licenses", "Lisanslar ve Kullanımlar"));
            btnNavAnalytics.setText(I18n.t("nav.company.reports", "Maliyetler ve Raporlar"));
            btnNavAdvisor.setText(I18n.t("nav.company.renewals", "Yenilemeler ve Hatırlatıcılar"));
            lblFxTitle.setText(I18n.trEn("TCMB Döviz Kurları", "TCMB FX Rates"));
            btnRefreshFx.setText(I18n.trEn("Yenile", "Sync"));
            btnAllRates.setText(I18n.trEn("Tüm Global Kurları Gör (11 Döviz) →", "All Global Currencies (11 FX) →"));
        }
        btnNavSettings.setText(I18n.t("nav.personal.settings", "Ayarlar"));
        lblProfName.setText(I18n.translateWorkspaceName(activeAccount.getWorkspaceName()));
        btnSwitch.setTooltip(new Tooltip(I18n.t("btn.switch.workspace", "Hesap Değiştir")));
        if (btnCmdPalette != null) {
            btnCmdPalette.setText(I18n.trEn("⌘ Hızlı Komut (Ctrl+K)", "⌘ Command Palette (Ctrl+K)"));
        }
        if (menuLangQuick != null) {
            menuLangQuick.setText(I18n.getLanguageBadgeLabel());
            menuLangQuick.setGraphic(FxIcons.globe(13, ThemePalette.fxPrimary()));
        }
        updateActiveNavButton(currentViewName);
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

    private void configureNavButton(Button btn,
                                    String text,
                                    String svgPath,
                                    String targetView,
                                    Consumer<String> onNavigate) {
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
        btn.setOnAction(e -> onNavigate.accept(targetView));
        navButtons.add(btn);
    }

    public void updateActiveNavButton(String viewName) {
        btnScanInvoices.setGraphic(FxIcons.svg(FxIcons.SearchScan, 15, ThemePalette.fxInfo()));
        btnNavSettings.setGraphic(FxIcons.svg(FxIcons.Settings, 16, ThemePalette.fxTextSecondary()));
        btnSwitch.setGraphic(FxIcons.svg(FxIcons.Logout, 14, ThemePalette.fxTextSecondary()));
        if (btnCmdPalette != null) {
            btnCmdPalette.setGraphic(FxIcons.search(13, ThemePalette.fxPrimary()));
        }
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
    }

    public HBox createPageHeader(Label lblPageTitle,
                                 Label lblPageSubtitle,
                                 WorkspaceViewModel workspaceViewModel,
                                 Runnable onOpenAdvisor,
                                 Runnable onOpenCommandPalette) {
        return createPageHeader(lblPageTitle, lblPageSubtitle, workspaceViewModel, onOpenAdvisor, onOpenCommandPalette, null);
    }

    public HBox createPageHeader(Label lblPageTitle,
                                 Label lblPageSubtitle,
                                 WorkspaceViewModel workspaceViewModel,
                                 Runnable onOpenAdvisor,
                                 Runnable onOpenCommandPalette,
                                 Runnable onLanguageChanged) {
        HBox header = new HBox(10);
        header.setAlignment(Pos.CENTER_LEFT);
        VBox titleBox = new VBox(3, lblPageTitle, lblPageSubtitle);
        lblPageTitle.getStyleClass().add("page-title");
        lblPageSubtitle.getStyleClass().add("page-subtitle");
        lblPageSubtitle.setWrapText(true);
        HBox.setHgrow(titleBox, Priority.ALWAYS);

        menuLangQuick = new MenuButton(
                I18n.getLanguageBadgeLabel(),
                FxIcons.globe(13, ThemePalette.fxPrimary())
        );
        menuLangQuick.getStyleClass().add("btn-secondary");
        menuLangQuick.setMinWidth(Region.USE_PREF_SIZE);
        for (I18n.LanguageOption opt : I18n.SUPPORTED_LANGUAGES) {
            MenuItem mi = new MenuItem(opt.nativeName());
            mi.setOnAction(ev -> {
                AppConfigManager.getInstance().setLanguagePreference(opt.code());
                if (onLanguageChanged != null) {
                    onLanguageChanged.run();
                }
            });
            menuLangQuick.getItems().add(mi);
        }

        Button btnUpcomingAlertBadge = new Button();
        btnUpcomingAlertBadge.getStyleClass().add("badge-warning");
        btnUpcomingAlertBadge.setMinWidth(Region.USE_PREF_SIZE);
        btnUpcomingAlertBadge.setStyle("-fx-cursor: hand;");
        btnUpcomingAlertBadge.textProperty().bind(workspaceViewModel.upcomingAlertBadgeTextProperty());
        btnUpcomingAlertBadge.setOnAction(e -> onOpenAdvisor.run());

        btnCmdPalette = new Button(
                I18n.trEn("⌘ Hızlı Komut (Ctrl+K)", "⌘ Command Palette (Ctrl+K)"),
                FxIcons.search(13, ThemePalette.fxPrimary()));
        btnCmdPalette.getStyleClass().add("btn-secondary");
        btnCmdPalette.setMinWidth(Region.USE_PREF_SIZE);
        FxAnimations.attachButtonMicroInteraction(btnCmdPalette);
        btnCmdPalette.setOnAction(e -> onOpenCommandPalette.run());

        header.getChildren().addAll(titleBox, menuLangQuick, btnCmdPalette, btnUpcomingAlertBadge);
        return header;
    }

    public HBox createStatusBar(WorkspaceViewModel workspaceViewModel) {
        Label lblStatusBar = new Label();
        lblStatusBar.getStyleClass().add("card-metric-sub");
        lblStatusBar.textProperty().bind(workspaceViewModel.statusBarTextProperty());
        HBox statusPanel = new HBox(lblStatusBar);
        statusPanel.setAlignment(Pos.CENTER_LEFT);
        statusPanel.setPadding(new Insets(4, 2, 0, 2));
        return statusPanel;
    }

    public void updateHeaderTitleAndSubtitle(String viewName,
                                             boolean isPersonalAccount,
                                             Label lblPageTitle,
                                             Label lblPageSubtitle) {
        switch (viewName) {
            case MainFrame.VIEW_COMPANY_LICENSES -> {
                lblPageTitle.setText(I18n.trEn("Lisanslar ve Departman Kullanımları", "Licenses & Department Usage"));
                lblPageSubtitle.setText(I18n.trEn(
                        "Şirket aboneliklerindeki toplam/kullanılan koltuk kapasitesi ve departman bazlı maliyet dağılımı.",
                        "Total vs. used license seat capacity and department-level cost breakdown."));
            }
            case MainFrame.VIEW_ANALYTICS -> {
                lblPageTitle.setText(I18n.trEn("Maliyetler, Kur Riski ve Kurumsal Raporlar", "Costs, FX Risk & Corporate Reports"));
                lblPageSubtitle.setText(I18n.trEn(
                        "Kategori dağılımı, en yüksek giderler, döviz maruziyeti ve hesap bazlı maliyet kırılımı.",
                        "Category breakdown, top expenses, foreign currency exposure, and account cost distribution."));
            }
            case MainFrame.VIEW_ADVISOR -> {
                lblPageTitle.setText(isPersonalAccount
                        ? I18n.trEn("Ödemeler ve Hatırlatıcılar", "Payments & Reminders")
                        : I18n.trEn("Yenilemeler, İptal Planları ve Tasarruf Danışmanı", "Renewals, Cancellation Plans & Savings Advisor"));
                lblPageSubtitle.setText(I18n.trEn(
                        "Planlanmış iptalleriniz, önümüzdeki 30 günün ödeme takvimi ve yıllık plana geçiş fırsatları.",
                        "Your scheduled cancellations, 30-day billing calendar, and annual billing savings opportunities."));
            }
            default -> {
                lblPageTitle.setText(isPersonalAccount
                        ? I18n.trEn("Aboneliklerim", "My Subscriptions")
                        : I18n.trEn("Şirket Genel Bakış & Abonelikler", "Company Overview & Subscriptions"));
                lblPageSubtitle.setText(isPersonalAccount
                        ? I18n.trEn("Aylık ve yıllık abonelik harcamalarınızı, yaklaşan tahsilatlarınızı ve iptal hatırlatıcılarınızı tek ekranda takip edin.",
                        "Track your monthly and annual subscription spending, upcoming bills, and cancellation reminders in one place.")
                        : I18n.trEn("Kurumsal yazılım aboneliklerinizi, lisans koltuklarını, departmanları ve sözleşme yenilemelerini yönetin.",
                        "Manage corporate software subscriptions, license seats, departments, and contract renewals."));
            }
        }
    }
}
