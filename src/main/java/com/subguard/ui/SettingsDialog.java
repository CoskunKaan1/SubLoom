package com.subguard.ui;

import com.subguard.exception.InvalidAmountException;
import com.subguard.model.AgreementAcceptance;
import com.subguard.model.Currency;
import com.subguard.model.AuditLogEntry;
import com.subguard.model.ExecutiveReportData;
import com.subguard.model.FinancialRecord;
import com.subguard.service.UpdateCheckerService;
import com.subguard.model.UserAccount;
import com.subguard.service.ReportExportService;
import javafx.collections.FXCollections;
import javafx.stage.FileChooser;
import java.io.File;
import java.time.LocalDate;
import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.pattern.strategy.TcmbLiveExchangeRateProvider;
import com.subguard.repository.AccountRepository;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.LegalContractService;
import com.subguard.service.LegalContractService.ContractDocument;
import com.subguard.util.I18n;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * SubLoom Kategorilere Ayrılmış Modern JavaFX Ayarlar Penceresi:
 * 1. Görünüm ve Tema (Açık / Karanlık / Sistem)
 * 2. Dil Tercihleri (6 Dil)
 * 3. Döviz Kurları (TCMB) (Canlı Global Kurlar; yalnızca Şirket modunda Kurumsal Bütçe Limiti)
 * 4. Veri ve Yedekleme (CSV / JSON Dışa Aktarma ve Yedekten Geri Yükleme)
 * 5. Sözleşmeler ve Gizlilik (Kabul edilen sürümler, tam metin okuma, açık kaynak lisansları)
 * 6. Rehber ve Hesap Yönetimi (Hesap bilgileri, rehber turu, hesap değiştirme, hesap silme, SubLoom bilgisi)
 */
public class SettingsDialog {

    private final Stage dialog;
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
    private Runnable pendingAfterCloseAction;

    private final StackPane contentArea = new StackPane();
    private final List<Button> navButtons = new ArrayList<>();

    public static final String TAB_APPEARANCE = "APPEARANCE";
    public static final String TAB_LANGUAGE = "LANGUAGE";
    public static final String TAB_CURRENCY = "CURRENCY";
    public static final String TAB_BACKUP = "BACKUP";
    public static final String TAB_CONTRACTS = "CONTRACTS";
    public static final String TAB_ACCOUNT = "ACCOUNT";

    private final String initialTabKey;

    public static void showFx(Stage owner,
                              UserAccount account,
                              AccountRepository accountRepository,
                              BudgetAnalysisService budgetService,
                              TcmbLiveExchangeRateProvider rateProvider,
                              Runnable onThemeOrLanguageChanged,
                              Runnable onRestartTutorialRequested,
                              Runnable onExportCsvRequested,
                              Runnable onExportJsonRequested,
                              Runnable onImportCsvRequested,
                              Runnable onImportJsonRequested,
                              Runnable onSwitchOrLogoutRequested,
                              Runnable onDeleteAccountRequested) {
        showFx(owner, account, accountRepository, budgetService, rateProvider,
                onThemeOrLanguageChanged, onRestartTutorialRequested,
                onExportCsvRequested, onExportJsonRequested,
                onImportCsvRequested, onImportJsonRequested,
                onSwitchOrLogoutRequested, onDeleteAccountRequested, TAB_APPEARANCE, null, null);
    }

    public static void showFx(Stage owner,
                              UserAccount account,
                              AccountRepository accountRepository,
                              BudgetAnalysisService budgetService,
                              TcmbLiveExchangeRateProvider rateProvider,
                              Runnable onThemeOrLanguageChanged,
                              Runnable onRestartTutorialRequested,
                              Runnable onExportCsvRequested,
                              Runnable onExportJsonRequested,
                              Runnable onImportCsvRequested,
                              Runnable onImportJsonRequested,
                              Runnable onSwitchOrLogoutRequested,
                              Runnable onDeleteAccountRequested,
                              String initialTabKey) {
        showFx(owner, account, accountRepository, budgetService, rateProvider,
                onThemeOrLanguageChanged, onRestartTutorialRequested,
                onExportCsvRequested, onExportJsonRequested,
                onImportCsvRequested, onImportJsonRequested,
                onSwitchOrLogoutRequested, onDeleteAccountRequested, initialTabKey, null, null);
    }

    public static void showFx(Stage owner,
                              UserAccount account,
                              AccountRepository accountRepository,
                              BudgetAnalysisService budgetService,
                              TcmbLiveExchangeRateProvider rateProvider,
                              Runnable onThemeOrLanguageChanged,
                              Runnable onRestartTutorialRequested,
                              Runnable onExportCsvRequested,
                              Runnable onExportJsonRequested,
                              Runnable onImportCsvRequested,
                              Runnable onImportJsonRequested,
                              Runnable onSwitchOrLogoutRequested,
                              Runnable onDeleteAccountRequested,
                              String initialTabKey,
                              Runnable onOpenAddSubscriptionRequested,
                              Runnable onNavigateRemindersRequested) {
        SettingsDialog dlg = new SettingsDialog(
                owner, account, accountRepository, budgetService, rateProvider,
                onThemeOrLanguageChanged, onRestartTutorialRequested,
                onExportCsvRequested, onExportJsonRequested,
                onImportCsvRequested, onImportJsonRequested,
                onSwitchOrLogoutRequested, onDeleteAccountRequested,
                initialTabKey, onOpenAddSubscriptionRequested, onNavigateRemindersRequested
        );
        dlg.dialog.showAndWait();
        if (dlg.pendingAfterCloseAction != null) {
            Platform.runLater(dlg.pendingAfterCloseAction);
        }
    }

    private SettingsDialog(Stage owner,
                           UserAccount account,
                           AccountRepository accountRepository,
                           BudgetAnalysisService budgetService,
                           TcmbLiveExchangeRateProvider rateProvider,
                           Runnable onThemeOrLanguageChanged,
                           Runnable onRestartTutorialRequested,
                           Runnable onExportCsvRequested,
                           Runnable onExportJsonRequested,
                           Runnable onImportCsvRequested,
                           Runnable onImportJsonRequested,
                           Runnable onSwitchOrLogoutRequested,
                           Runnable onDeleteAccountRequested,
                           String initialTabKey,
                           Runnable onOpenAddSubscriptionRequested,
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

        this.dialog = new Stage();
        if (owner != null) {
            dialog.initOwner(owner);
        }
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

        // Sol Sekme Menüsü
        VBox leftNav = new VBox(6);
        leftNav.setPrefWidth(225);
        leftNav.setMinWidth(200);
        leftNav.setPadding(new Insets(4, 14, 4, 0));

        Label lblSection = new Label(I18n.trEn("AYAR KATEGORİLERİ", "SETTINGS CATEGORIES"));
        lblSection.getStyleClass().add("sidebar-section-label");
        leftNav.getChildren().add(lblSection);

        Node tabAppearance = createAppearanceTab();
        Node tabLanguage = createLanguageTab();
        Node tabCurrency = createCurrencyAndBudgetTab();
        Node tabBackup = createBackupAndDataTab();
        Node tabContracts = createContractsTab();
        Node tabAccount = createAccountAndHelpTab();

        Button btnApp = createNavBtn(I18n.trEn("Görünüm ve Tema", "Appearance & Theme"), FxIcons.Sparkles, tabAppearance);
        Button btnLang = createNavBtn(I18n.trEn("Dil Tercihleri", "Language"), FxIcons.Globe, tabLanguage);
        Button btnCur = createNavBtn(
                account.isCompanyAccount()
                        ? I18n.trEn("Döviz Kuru ve Bütçe", "FX Rates & Budget")
                        : I18n.trEn("Döviz Kurları (TCMB)", "Exchange Rates (TCMB)"),
                FxIcons.Currency, tabCurrency);
        Button btnData = createNavBtn(I18n.trEn("Veri ve Yedekleme", "Data & Backup"), FxIcons.Download, tabBackup);
        Button btnLegal = createNavBtn(I18n.trEn("Sözleşmeler ve Gizlilik", "Contracts & Privacy"), FxIcons.Shield, tabContracts);
        Button btnAcc = createNavBtn(I18n.trEn("Rehber ve Hesap", "Guide & Account"), FxIcons.User, tabAccount);

        leftNav.getChildren().addAll(btnApp, btnLang, btnCur, btnData, btnLegal, btnAcc);

        contentArea.setAlignment(Pos.TOP_LEFT);
        ScrollPane centerScroll = new ScrollPane(contentArea);
        centerScroll.setFitToWidth(true);
        centerScroll.setFitToHeight(true);
        centerScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);

        switch (initialTabKey.toUpperCase(java.util.Locale.ROOT)) {
            case TAB_LANGUAGE -> selectTab(btnLang, tabLanguage);
            case TAB_CURRENCY -> selectTab(btnCur, tabCurrency);
            case TAB_BACKUP -> selectTab(btnData, tabBackup);
            case TAB_CONTRACTS -> selectTab(btnLegal, tabContracts);
            case TAB_ACCOUNT -> selectTab(btnAcc, tabAccount);
            default -> selectTab(btnApp, tabAppearance);
        }

        // Alt Kapat Çubuğu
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

        Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
        double w = Math.min(900, Math.max(740, bounds.getWidth() * 0.80));
        double h = Math.min(620, Math.max(500, bounds.getHeight() * 0.82));
        Scene scene = new Scene(root, w, h);
        ThemePalette.applyFxTheme(scene);
        dialog.setScene(scene);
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
            Object svg = b.getProperties().get("svgPath");
            if (svg instanceof String path) {
                b.setGraphic(FxIcons.svg(path, 15, ThemePalette.fxTextSecondary()));
            }
        }
        if (!activeBtn.getStyleClass().contains("nav-button-active")) {
            activeBtn.getStyleClass().add("nav-button-active");
        }
        Object activeSvg = activeBtn.getProperties().get("svgPath");
        if (activeSvg instanceof String path) {
            activeBtn.setGraphic(FxIcons.svg(path, 15, javafx.scene.paint.Color.WHITE));
        }
        contentArea.getChildren().setAll(targetNode);
        FxAnimations.playPageTransition(targetNode);
    }

    private VBox createCardContainer(String title, String subtitle) {
        VBox card = new VBox(14);
        card.getStyleClass().add("surface-card");
        card.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        VBox header = new VBox(4);
        Label lblT = new Label(title);
        lblT.getStyleClass().add("section-title");
        lblT.setStyle("-fx-font-size: 16px;");
        Label lblS = new Label(subtitle);
        lblS.getStyleClass().add("page-subtitle");
        lblS.setWrapText(true);
        header.getChildren().addAll(lblT, lblS);

        card.getChildren().add(header);
        return card;
    }

    private Node createAppearanceTab() {
        VBox card = createCardContainer(
                I18n.trEn("Görünüm ve Tema", "Appearance & Theme"),
                I18n.trEn("SubLoom renk paletini seçin. Değişiklik tüm ekranlara anında uygulanır.",
                        "Select the SubLoom color theme. Changes apply immediately across all screens.")
        );

        String currentMode = AppConfigManager.getInstance().getThemeMode();
        ToggleGroup group = new ToggleGroup();

        RadioButton rbDark = createStyledRadio(
                I18n.trEn("Karanlık Tema (Midnight Slate)", "Dark Theme (Midnight Slate)"),
                I18n.trEn("Derin gece mavisi yüzeyler ve yüksek kontrastlı metinler", "Deep midnight slate surfaces and high-contrast typography"),
                group, "DARK".equalsIgnoreCase(currentMode));

        RadioButton rbLight = createStyledRadio(
                I18n.trEn("Açık Tema (Crisp Daylight Slate)", "Light Theme (Crisp Daylight Slate)"),
                I18n.trEn("Ferah gün ışığı görünümü ve net kart sınırları", "Crisp daylight surfaces and clean borders"),
                group, "LIGHT".equalsIgnoreCase(currentMode));

        RadioButton rbSystem = createStyledRadio(
                I18n.trEn("Sistem Temasını İzle (Windows Ayarı)", "Follow System Theme (OS Setting)"),
                I18n.trEn("İşletim sistemi görünüm tercihine göre otomatik geçiş yapar", "Automatically matches your operating system theme"),
                group, "SYSTEM".equalsIgnoreCase(currentMode));

        rbDark.setOnAction(e -> applyThemeMode("DARK"));
        rbLight.setOnAction(e -> applyThemeMode("LIGHT"));
        rbSystem.setOnAction(e -> applyThemeMode("SYSTEM"));

        VBox options = new VBox(10, rbDark, rbLight, rbSystem);
        card.getChildren().add(options);
        return card;
    }

    private RadioButton createStyledRadio(String title, String subtitle, ToggleGroup group, boolean selected) {
        RadioButton rb = new RadioButton(title + "\n" + subtitle);
        rb.setToggleGroup(group);
        rb.setSelected(selected);
        rb.setWrapText(true);
        rb.setMaxWidth(Double.MAX_VALUE);
        rb.getStyleClass().add("elevated-card");
        rb.setStyle("-fx-font-weight: 700; -fx-font-size: 13px; -fx-cursor: hand;");
        return rb;
    }

    private void applyThemeMode(String mode) {
        AppConfigManager.getInstance().setThemeMode(mode);
        ThemePalette.setupTheme(AppConfigManager.getInstance().isDarkThemePreferred());
        ThemePalette.applyFxTheme(dialog.getScene());
        if (onThemeOrLanguageChanged != null) {
            onThemeOrLanguageChanged.run();
        }
    }

    private Node createLanguageTab() {
        VBox card = createCardContainer(
                I18n.trEn("Dil Tercihleri", "Language Preferences"),
                I18n.trEn("Uygulama arayüz dilini değiştirin. Para biriminiz dil seçiminden bağımsız olarak korunur.",
                        "Change the interface language. Your currency remains independent of language.")
        );

        ToggleGroup group = new ToggleGroup();
        String currentCode = I18n.getLanguageCode();
        VBox langList = new VBox(8);

        for (I18n.LanguageOption opt : I18n.SUPPORTED_LANGUAGES) {
            boolean selected = opt.code().equalsIgnoreCase(currentCode);
            RadioButton rb = createStyledRadio(opt.nativeName(), opt.subtitle(), group, selected);
            rb.setOnAction(e -> changeLanguage(opt.code()));
            langList.getChildren().add(rb);
        }

        ScrollPane scroll = new ScrollPane(langList);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        card.getChildren().add(scroll);
        return card;
    }

    private void changeLanguage(String code) {
        AppConfigManager.getInstance().setLanguageCode(code);
        dialog.close();
        if (onThemeOrLanguageChanged != null) {
            onThemeOrLanguageChanged.run();
        }
    }

    private Node createCurrencyAndBudgetTab() {
        VBox card = createCardContainer(
                account.isCompanyAccount()
                        ? I18n.trEn("TCMB Global Döviz Kurları ve Kurumsal Bütçe", "TCMB Global FX Rates & Corporate Budget")
                        : I18n.trEn("TCMB Canlı Global Döviz Kurları", "TCMB Live Global Exchange Rates"),
                I18n.trEn("Yabancı para birimindeki (USD, EUR, GBP, CHF, CAD, AUD, JPY, CNY, SAR, SEK, RUB) aboneliklerinizin TL karşılığı TCMB günlük kurları üzerinden hesaplanır.",
                        "Subscriptions in global currencies (USD, EUR, GBP, CHF, CAD, AUD, JPY, CNY, SAR, SEK, RUB) are converted to TRY using TCMB live rates.")
        );

        // Kullanıcının Ana / Baz Para Birimi Seçimi (Kişisel ve Kurumsal tüm hesaplarda aktif)
        VBox baseCurBox = new VBox(8);
        baseCurBox.getStyleClass().add("elevated-card");
        Label lblBaseCurTitle = new Label(I18n.get("dashboard.baseCurrency") + " (" + account.getDefaultCurrency().name() + ")");
        lblBaseCurTitle.getStyleClass().add("section-title");
        Label lblBaseCurSub = new Label(I18n.trEn(
                "Finansal özetler, bütçe hesaplamaları, grafikler ve PDF raporları bu para birimi üzerinden gösterilir. Mevcut aboneliklerin kendi para birimleri değiştirilmez.",
                "Financial summaries, budget calculations, charts, and PDF reports use this base currency. Original subscription currencies are never overwritten."
        ));
        lblBaseCurSub.getStyleClass().add("page-subtitle");
        lblBaseCurSub.setWrapText(true);

        HBox baseCurRow = new HBox(10);
        baseCurRow.setAlignment(Pos.CENTER_LEFT);
        ComboBox<Currency> cmbBaseCurrency = new ComboBox<>(FXCollections.observableArrayList(Currency.values()));
        cmbBaseCurrency.setValue(account.getDefaultCurrency());
        Label lblBaseSaved = new Label();
        lblBaseSaved.getStyleClass().add("badge-success");
        lblBaseSaved.setVisible(false);

        Button btnSaveBaseCur = new Button(I18n.trEn("Baz Para Birimini Uygula", "Apply Base Currency"));
        btnSaveBaseCur.getStyleClass().add("btn-primary");
        FxAnimations.attachButtonMicroInteraction(btnSaveBaseCur);
        btnSaveBaseCur.setOnAction(e -> {
            Currency selected = cmbBaseCurrency.getValue();
            if (selected != null) {
                account.setDefaultCurrency(selected);
                accountRepository.updateAccount(account);
                budgetService.setBaseCurrency(selected);
                lblBaseCurTitle.setText(I18n.get("dashboard.baseCurrency") + " (" + selected.name() + ")");
                lblBaseSaved.setText(I18n.trEn("Güncellendi: ", "Updated: ") + selected.name());
                lblBaseSaved.setVisible(true);
                if (onThemeOrLanguageChanged != null) {
                    pendingAfterCloseAction = onThemeOrLanguageChanged;
                }
            }
        });
        baseCurRow.getChildren().addAll(cmbBaseCurrency, btnSaveBaseCur, lblBaseSaved);
        baseCurBox.getChildren().addAll(lblBaseCurTitle, lblBaseCurSub, baseCurRow);
        card.getChildren().add(baseCurBox);

        VBox fxBox = new VBox(12);
        fxBox.getStyleClass().add("elevated-card");

        HBox fxHeader = new HBox(10);
        fxHeader.setAlignment(Pos.CENTER_LEFT);
        Label lblProvider = new Label(rateProvider.getProviderName());
        lblProvider.getStyleClass().add("section-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label lblStatus = new Label("");
        lblStatus.getStyleClass().add("card-metric-sub");

        Map<Currency, Label> rateValueLabels = new java.util.EnumMap<>(Currency.class);
        GridPane ratesGrid = new GridPane();
        ratesGrid.setHgap(10);
        ratesGrid.setVgap(10);

        for (int c = 0; c < 3; c++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(33.33);
            cc.setHgrow(Priority.ALWAYS);
            ratesGrid.getColumnConstraints().add(cc);
        }

        int idx = 0;
        for (Currency cur : Currency.values()) {
            if (cur == Currency.TRY) continue;
            Label valLbl = new Label();
            rateValueLabels.put(cur, valLbl);
            VBox mini = createRateMiniCard(
                    cur.name() + " (" + cur.getSymbol() + ") • " + cur.getDescription(),
                    valLbl
            );
            ratesGrid.add(mini, idx % 3, idx / 3);
            idx++;
        }

        Runnable refreshRateLabels = () -> {
            for (Map.Entry<Currency, Label> entry : rateValueLabels.entrySet()) {
                Currency c = entry.getKey();
                BigDecimal r = rateProvider.getRateToTRY(c);
                String fmt = r.compareTo(BigDecimal.ONE) < 0 ? "%.4f ₺" : "%.2f ₺";
                entry.getValue().setText(String.format(fmt, r));
            }
            lblProvider.setText(rateProvider.getProviderName());
        };
        refreshRateLabels.run();

        Button btnSyncFx = new Button(I18n.trEn("TCMB'den Şimdi Güncelle", "Sync Live from TCMB"),
                FxIcons.svg(FxIcons.Refresh, 14, ThemePalette.fxPrimary()));
        btnSyncFx.getStyleClass().add("btn-secondary");
        FxAnimations.attachButtonMicroInteraction(btnSyncFx);
        btnSyncFx.setOnAction(e -> {
            btnSyncFx.setDisable(true);
            lblStatus.setText(I18n.trEn("TCMB sunucusuna bağlanılıyor...", "Connecting to TCMB..."));
            Thread t = new Thread(() -> {
                boolean ok = rateProvider.refreshRatesFromTcmb();
                Platform.runLater(() -> {
                    btnSyncFx.setDisable(false);
                    refreshRateLabels.run();
                    budgetService.notifyExchangeRatesUpdated();
                    lblStatus.setText(ok
                            ? I18n.trEn("Günlük TCMB global kurları başarıyla güncellendi.", "Daily TCMB global rates updated successfully.")
                            : I18n.trEn("TCMB servisine ulaşılamadı, önbellekteki kurlar kullanılıyor.", "Could not reach TCMB, using cached rates."));
                });
            });
            t.setDaemon(true);
            t.start();
        });

        fxHeader.getChildren().addAll(lblProvider, spacer, btnSyncFx);

        ScrollPane ratesScroll = new ScrollPane(ratesGrid);
        ratesScroll.setFitToWidth(true);
        ratesScroll.setPrefViewportHeight(190);

        fxBox.getChildren().addAll(fxHeader, ratesScroll, lblStatus);
        VBox.setVgrow(fxBox, Priority.ALWAYS);
        card.getChildren().add(fxBox);

        if (account.isCompanyAccount()) {
            VBox budgetBox = new VBox(10);
            budgetBox.getStyleClass().add("elevated-card");

            String bCurCode = budgetService.getBaseCurrency().name();
            Label lblBTitle = new Label(I18n.trEn(
                    "Kurumsal Aylık Bütçe Limiti (" + bCurCode + ")",
                    "Corporate Monthly Budget Limit (" + bCurCode + ")"
            ));
            lblBTitle.getStyleClass().add("section-title");

            Label lblBSub = new Label(I18n.trEn(
                    "Şirket yazılım giderleriniz bu limiti aştığında bütçe uyarısı verilir.",
                    "A budget warning is triggered when corporate software expenses exceed this limit."));
            lblBSub.getStyleClass().add("page-subtitle");
            lblBSub.setWrapText(true);

            HBox inputRow = new HBox(10);
            inputRow.setAlignment(Pos.CENTER_LEFT);
            TextField txtLimit = new TextField(budgetService.getMonthlyBudgetLimitTRY().toPlainString());
            txtLimit.setPrefWidth(180);

            Label lblSavedMsg = new Label();
            lblSavedMsg.getStyleClass().add("badge-success");
            lblSavedMsg.setVisible(false);

            Button btnSaveLimit = new Button(I18n.trEn("Limiti Kaydet", "Save Limit"));
            btnSaveLimit.getStyleClass().add("btn-primary");
            FxAnimations.attachButtonMicroInteraction(btnSaveLimit);
            btnSaveLimit.setOnAction(e -> {
                try {
                    BigDecimal newLimit = new BigDecimal(txtLimit.getText().trim().replace(",", "."));
                    budgetService.setMonthlyBudgetLimitTRY(newLimit);
                    AppConfigManager.getInstance().setSavedMonthlyBudgetLimitForWorkspace(account.getId(), newLimit);
                    lblSavedMsg.setText(I18n.trEn("Kaydedildi", "Saved"));
                    lblSavedMsg.setVisible(true);
                } catch (NumberFormatException | InvalidAmountException ex) {
                    Alert err = new Alert(Alert.AlertType.ERROR,
                            I18n.trEn("Lütfen geçerli pozitif bir tutar girin.", "Please enter a valid positive amount."),
                            ButtonType.OK);
                    err.initOwner(dialog);
                    err.showAndWait();
                }
            });

            inputRow.getChildren().addAll(txtLimit, btnSaveLimit, lblSavedMsg);
            budgetBox.getChildren().addAll(lblBTitle, lblBSub, inputRow);
            card.getChildren().add(budgetBox);
        }

        return card;
    }

    private VBox createRateMiniCard(String currencyLabel, Label valueLabel) {
        VBox box = new VBox(4);
        box.getStyleClass().add("surface-card");
        box.setPadding(new Insets(10, 12, 10, 12));
        box.setMaxWidth(Double.MAX_VALUE);

        Label lTitle = new Label(currencyLabel);
        lTitle.getStyleClass().add("card-metric-title");
        lTitle.setWrapText(true);

        valueLabel.getStyleClass().add("card-metric-value");
        valueLabel.setStyle("-fx-font-size: 16.5px;");

        box.getChildren().addAll(lTitle, valueLabel);
        return box;
    }

    private Node createBackupAndDataTab() {
        VBox card = createCardContainer(
                I18n.trEn("Veri Dışa Aktarma ve Yedekleme", "Data Export & Backup"),
                I18n.trEn("Abonelik kayıtlarınızı CSV veya JSON formatında dışa aktarın ya da önceki bir yedekten geri yükleyin.",
                        "Export your subscription records as CSV or JSON, or restore from a previous backup.")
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
        btnExpEnc.setOnAction(e -> promptEncryptedBackupExport());

        expBtns.getChildren().addAll(btnExpCsv, btnExpJson, btnExpEnc);
        exportBox.getChildren().addAll(lblExpTitle, lblExpSub, expBtns);

        VBox importBox = new VBox(10);
        importBox.getStyleClass().add("elevated-card");
        Label lblImpTitle = new Label(I18n.trEn("Yedekten Geri Yükle (İçe Aktar)", "Restore from Backup (Import)"));
        lblImpTitle.getStyleClass().add("section-title");
        Label lblImpSub = new Label(I18n.trEn("Daha önce aldığınız CSV veya JSON yedeğindeki abonelikleri içe aktarın.",
                "Import subscriptions from a previously saved CSV or JSON backup file."));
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
        btnImpEnc.setOnAction(e -> promptEncryptedBackupImport());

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
                        ok.showAndWait();
                    } catch (Exception ex) {
                        Alert err = new Alert(Alert.AlertType.ERROR,
                                I18n.trEn("PDF raporu oluşturulamadı: ", "Failed to generate PDF report: ") + ex.getMessage(),
                                ButtonType.OK);
                        err.initOwner(dialog);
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

    private Node createContractsTab() {
        VBox card = createCardContainer(
                I18n.trEn("Sözleşmeler ve Gizlilik", "Contracts & Privacy"),
                I18n.trEn("Kabul ettiğiniz sözleşme sürümlerini inceleyin ve tam yasal metinleri görüntüleyin.",
                        "Review your accepted agreement versions and read the full legal texts.")
        );

        VBox listBox = new VBox(8);
        List<AgreementAcceptance> acceptances = accountRepository.findAcceptancesByAccount(account.getId());
        Map<String, AgreementAcceptance> mapByCode = acceptances.stream()
                .collect(Collectors.toMap(AgreementAcceptance::getContractCode, a -> a, (a, b) -> b));

        for (ContractDocument doc : LegalContractService.getContractsForAccountType(account.getAccountType())) {
            AgreementAcceptance acc = mapByCode.get(doc.code());
            HBox row = new HBox(12);
            row.getStyleClass().add("elevated-card");
            row.setAlignment(Pos.CENTER_LEFT);

            VBox info = new VBox(3);
            HBox.setHgrow(info, Priority.ALWAYS);
            Label lblT = new Label(doc.title() + " (" + doc.version() + ")");
            lblT.getStyleClass().add("section-title");
            lblT.setWrapText(true);

            String statusText;
            if (acc != null && acc.isAccepted()) {
                statusText = I18n.trEn("Onaylandı • Sürüm: ", "Accepted • Version: ")
                        + acc.getContractVersion() + " • " + acc.getAcceptedAt().replace('T', ' ');
            } else {
                statusText = doc.mandatory()
                        ? I18n.trEn("Zorunlu Sözleşme", "Mandatory Agreement")
                        : I18n.trEn("İsteğe Bağlı (Onaylanmadı)", "Optional (Not Opted In)");
            }
            Label lblS = new Label(statusText);
            lblS.getStyleClass().add("card-metric-sub");
            info.getChildren().addAll(lblT, lblS);

            Button btnRead = new Button(I18n.trEn("Metni Oku", "Read Text"));
            btnRead.getStyleClass().add("btn-secondary");
            btnRead.setMinWidth(Region.USE_PREF_SIZE);
            btnRead.setOnAction(e -> ContractViewerDialog.showFx(dialog, doc, statusText));

            row.getChildren().addAll(info, btnRead);
            listBox.getChildren().add(row);
        }

        ScrollPane scroll = new ScrollPane(listBox);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        HBox footer = new HBox(10);
        Button btnOss = new Button(I18n.trEn("Açık Kaynak Lisansları", "Open Source Licenses"));
        btnOss.getStyleClass().add("btn-secondary");
        btnOss.setOnAction(e -> showOpenSourceLicenses());
        footer.getChildren().add(btnOss);

        card.getChildren().addAll(scroll, footer);
        return card;
    }

    private void showOpenSourceLicenses() {
        ContractDocument ossDoc = new ContractDocument(
                "OPEN_SOURCE_LICENSES",
                "2026.10",
                false,
                I18n.trEn("Açık Kaynak Bileşenler ve Lisanslar", "Open Source Components & Licenses"),
                "MIT & Apache License 2.0",
                """
                SUBLOOM AÇIK KAYNAK BİLEŞEN LİSANSLARI

                1. SubLoom Core Application — MIT License
                2. OpenJFX (JavaFX UI Toolkit) — GPLv2 with Classpath Exception
                3. SQLite JDBC Driver (Xerial) — Apache License 2.0
                4. Apache PDFBox / FontBox — Apache License 2.0
                5. Google API Client & Gmail API Services — Apache License 2.0
                6. Angus Mail / Jakarta Mail — EPL 2.0 / GPLv2 with Classpath Exception
                7. JUnit 5 (Jupiter) — Eclipse Public License v2.0
                """
        );
        ContractViewerDialog.showFx(dialog, ossDoc, "MIT & Apache 2.0");
    }

    private Node createAccountAndHelpTab() {
        VBox card = createCardContainer(
                I18n.trEn("Rehber, Hesap ve Uygulama Bilgileri", "Guide, Account & About SubLoom"),
                I18n.trEn("5 adımlı interaktif kullanım rehberini inceleyin, aktif hesap bilgilerinizi görüntüleyin veya oturumu yönetin.",
                        "Explore the 5-step interactive guide, view active account details, or manage your session.")
        );

        VBox tutorialSection = new VBox(8);
        Label lblGuideTitle = new Label(I18n.trEn("İnteraktif Başlangıç Rehberi (5 Adım)", "Interactive Quick Start Guide (5 Steps)"));
        lblGuideTitle.getStyleClass().add("section-title");

        VBox embeddedTutorial = TutorialDialog.createEmbeddedGuidePane(
                account.getAccountType(),
                onOpenAddSubscriptionRequested != null ? () -> {
                    pendingAfterCloseAction = onOpenAddSubscriptionRequested;
                    dialog.close();
                } : null,
                onNavigateRemindersRequested != null ? () -> {
                    pendingAfterCloseAction = onNavigateRemindersRequested;
                    dialog.close();
                } : null,
                () -> {
                    pendingAfterCloseAction = onRestartTutorialRequested;
                    dialog.close();
                }
        );
        tutorialSection.getChildren().addAll(lblGuideTitle, embeddedTutorial);

        VBox infoBox = new VBox(6);
        infoBox.getStyleClass().add("elevated-card");
        infoBox.getChildren().addAll(
                makeInfoRow(I18n.trEn("Uygulama:", "Application:"), "SubLoom v" + UpdateCheckerService.CURRENT_VERSION + " (" + UpdateCheckerService.DISTRIBUTION_CHANNEL + ")"),
                makeInfoRow(I18n.trEn("Hesap Türü:", "Account Type:"), account.getAccountType().getDisplayName()),
                makeInfoRow(I18n.trEn("Hesap Sahibi:", "Owner:"), account.getDisplayName() + " (" + account.getEmail() + ")"),
                makeInfoRow(I18n.trEn("Çalışma Alanı:", "Workspace:"), account.getWorkspaceName())
        );

        HBox actionRow = new HBox(10);
        actionRow.setAlignment(Pos.CENTER_LEFT);

        Button btnSwitch = new Button(I18n.trEn("Hesap Değiştir / Oturumu Kapat", "Switch Account / Sign Out"),
                FxIcons.svg(FxIcons.Logout, 14, ThemePalette.fxTextPrimary()));
        btnSwitch.getStyleClass().add("btn-secondary");
        btnSwitch.setMinWidth(Region.USE_PREF_SIZE);
        btnSwitch.setOnAction(e -> {
            pendingAfterCloseAction = onSwitchOrLogoutRequested;
            dialog.close();
        });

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
            Optional<ButtonType> res = confirm.showAndWait();
            if (res.isPresent() && res.get() == ButtonType.YES) {
                pendingAfterCloseAction = onDeleteAccountRequested;
                dialog.close();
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

    private HBox makeInfoRow(String key, String val) {
        HBox row = new HBox(8);
        Label k = new Label(key);
        k.setStyle("-fx-font-weight: 700; -fx-min-width: 120px;");
        Label v = new Label(val);
        v.getStyleClass().add("card-metric-sub");
        row.getChildren().addAll(k, v);
        return row;
    }

    private void promptEncryptedBackupExport() {
        TextInputDialog pwdDlg = new TextInputDialog();
        pwdDlg.initOwner(dialog);
        pwdDlg.setTitle(I18n.trEn("AES-256-GCM Şifreli Yedek", "AES-256-GCM Encrypted Backup"));
        pwdDlg.setHeaderText(I18n.trEn("Yedek dosyasını şifrelemek için en az 4 karakterli bir parola girin:",
                "Enter a passphrase (min 4 chars) to encrypt the backup file:"));
        Optional<String> passOpt = pwdDlg.showAndWait();
        if (passOpt.isEmpty() || passOpt.get().trim().length() < 4) {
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
                        budgetService.getAllRecords(), rateProvider, file.toPath(), passOpt.get().trim()
                );
                Alert ok = new Alert(Alert.AlertType.INFORMATION,
                        I18n.trEn("AES-256-GCM şifreli yedek kaydedildi:\n", "AES-256-GCM encrypted backup saved:\n")
                                + file.getAbsolutePath(),
                        ButtonType.OK);
                ok.initOwner(dialog);
                ok.showAndWait();
            } catch (Exception ex) {
                Alert err = new Alert(Alert.AlertType.ERROR, ex.getMessage(), ButtonType.OK);
                err.initOwner(dialog);
                err.showAndWait();
            }
        }
    }

    private void promptEncryptedBackupImport() {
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
        Optional<String> passOpt = pwdDlg.showAndWait();
        if (passOpt.isEmpty() || passOpt.get().trim().length() < 4) {
            return;
        }
        try {
            List<FinancialRecord> imported = new ReportExportService()
                    .importFromEncryptedBackup(file.toPath(), passOpt.get().trim());
            for (FinancialRecord record : imported) {
                record.setWorkspaceId(account.getId());
                budgetService.addRecord(record);
            }
            if (onThemeOrLanguageChanged != null) {
                pendingAfterCloseAction = onThemeOrLanguageChanged;
            }
            Alert ok = new Alert(Alert.AlertType.INFORMATION,
                    imported.size() + " " + I18n.trEn("kayıt şifreli yedekten başarıyla geri yüklendi.", "records restored from encrypted backup."),
                    ButtonType.OK);
            ok.initOwner(dialog);
            ok.showAndWait();
        } catch (Exception ex) {
            Alert err = new Alert(Alert.AlertType.ERROR, ex.getMessage(), ButtonType.OK);
            err.initOwner(dialog);
            err.showAndWait();
        }
    }
}
