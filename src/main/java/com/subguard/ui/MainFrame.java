package com.subguard.ui;

import com.formdev.flatlaf.FlatClientProperties;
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
import com.subguard.util.I18n;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableColumn;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Çift Modlu (Kişisel Kullanım & Şirket Yönetimi) Modern Masaüstü Ana Penceresi.
 * Kullanıcının hesap türüne göre sol navigasyon menüsünü, ekranları, tablo sütunlarını,
 * adım adım başlangıç rehberini (Tutorial) ve bağımsız Ayarlar penceresini yönetir.
 */
public class MainFrame extends JFrame implements BudgetObserver {

    private static final String VIEW_PERSONAL_OVERVIEW = "PERSONAL_OVERVIEW_VIEW";
    private static final String VIEW_SUBSCRIPTIONS = "SUBSCRIPTIONS_VIEW";
    private static final String VIEW_COMPANY_LICENSES = "COMPANY_LICENSES_VIEW";
    private static final String VIEW_ANALYTICS = "ANALYTICS_VIEW";
    private static final String VIEW_ADVISOR = "ADVISOR_VIEW";

    private final BudgetAnalysisService budgetService;
    private final TcmbLiveExchangeRateProvider rateProvider;
    private final ReportExportService exportService = new ReportExportService();
    private final boolean sqliteActive;
    private final UserAccount activeAccount;
    private final AccountRepository accountRepository;
    private final Runnable onSwitchWorkspaceCallback;

    private final PersonalOverviewPanel personalOverviewPanel;
    private final DashboardSummaryPanel summaryPanel;
    private final CompanyLicenseAndDeptPanel companyLicensePanel;
    private final AnalyticsChartPanel analyticsChartPanel;
    private final SmartAdvisorAndCalendarPanel advisorAndCalendarPanel;
    private final FinancialRecordTableModel tableModel;
    private final JTable recordTable;

    private final CardLayout contentCardLayout = new CardLayout();
    private final JPanel contentCardContainer = new JPanel(contentCardLayout);
    private final List<Runnable> themeUpdaters = new ArrayList<>();
    private final List<JButton> navButtons = new ArrayList<>();
    private String currentView;

    // Navigasyon Butonları
    private final JButton btnNavPersonalOverview = new JButton();
    private final JButton btnNavSubscriptions = new JButton();
    private final JButton btnNavCompanyLicenses = new JButton();
    private final JButton btnNavAnalytics = new JButton();
    private final JButton btnNavAdvisor = new JButton();
    private final JButton btnNavSettings = new JButton();

    // Üst Sayfa Başlığı Bileşenleri
    private final JLabel lblPageTitle = new JLabel();
    private final JLabel lblPageSubtitle = new JLabel();
    private final JButton btnUpcomingAlertBadge = new JButton();

    // Arama ve Filtre Bileşenleri
    private final JTextField txtSearch = new JTextField(16);
    private final JComboBox<Object> cmbCategoryFilter = new JComboBox<>();
    private final JComboBox<String> cmbStatusFilter = new JComboBox<>(new String[]{
            I18n.trEn("Tümü", "All"), I18n.trEn("Aktif", "Active"), I18n.trEn("Pasif", "Paused"),
            I18n.trEn("İptal Planlandı", "Cancel Planned"), I18n.trEn("Tek Seferlik", "One-Time")
    });

    // Bağlamsal Tablo Aksiyon Butonları
    private final JButton btnCancelPlan = new JButton();
    private final JButton btnEdit = new JButton();
    private final JButton btnToggleActive = new JButton();
    private final JButton btnQuickAnnual = new JButton();
    private final JButton btnDelete = new JButton();

    // Yan Menü Alt Bilgi & Kur Kartı Bileşenleri
    private final JLabel lblSidebarUsd = new JLabel("0.00 ₺");
    private final JLabel lblSidebarEur = new JLabel("0.00 ₺");
    private final JLabel lblSidebarGbp = new JLabel("0.00 ₺");
    private final JButton btnBudgetBadge = new JButton();
    private final JLabel lblStatusBar = new JLabel();

    private boolean darkThemeActive;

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
        super("SubGuard — " + activeAccount.getWorkspaceName() + " (" + activeAccount.getAccountType().getDisplayName() + ")");
        this.budgetService = budgetService;
        this.rateProvider = rateProvider;
        this.sqliteActive = sqliteActive;
        this.activeAccount = activeAccount;
        this.accountRepository = accountRepository;
        this.onSwitchWorkspaceCallback = onSwitchWorkspaceCallback;
        this.darkThemeActive = AppConfigManager.getInstance().isDarkThemePreferred();

        this.summaryPanel = new DashboardSummaryPanel(budgetService);
        this.personalOverviewPanel = new PersonalOverviewPanel(
                this::onAddRecordClicked,
                () -> switchNavigation(VIEW_SUBSCRIPTIONS)
        );
        this.companyLicensePanel = new CompanyLicenseAndDeptPanel(budgetService, this::refreshTableData);
        this.analyticsChartPanel = new AnalyticsChartPanel(budgetService);
        this.advisorAndCalendarPanel = new SmartAdvisorAndCalendarPanel(budgetService, this::refreshTableData);
        this.tableModel = new FinancialRecordTableModel(budgetService);
        this.tableModel.setAccountType(activeAccount.getAccountType());
        this.recordTable = new JTable(tableModel);

        this.budgetService.addObserver(summaryPanel);
        this.budgetService.addObserver(personalOverviewPanel);
        this.budgetService.addObserver(companyLicensePanel);
        this.budgetService.addObserver(analyticsChartPanel);
        this.budgetService.addObserver(advisorAndCalendarPanel);
        this.budgetService.addObserver(this);

        this.currentView = activeAccount.isPersonalAccount() ? VIEW_PERSONAL_OVERVIEW : VIEW_SUBSCRIPTIONS;

        initFrameSettings();
        initComponents();
        applyLocalizedTexts();
        applyThemeStyles();
        refreshTableData();
        updateLiveBadges();
        notifySystemTrayIfUpcomingBills();

        // İlk girişte Tutorial tamamlanmamışsa otomatik başlat
        if (!activeAccount.isTutorialCompleted()) {
            SwingUtilities.invokeLater(this::openTutorialDialog);
        }
    }

    private static UserAccount createDefaultFallbackAccount() {
        String salt = AccountSecurityService.generateSalt();
        String hash = AccountSecurityService.hashPassword("1234", salt);
        UserAccount acc = new UserAccount(
                AccountType.COMPANY,
                "Varsayılan Kullanıcı",
                "kullanici@subguard.local",
                "Varsayılan Çalışma Alanı",
                hash, salt, Currency.TRY, "Europe/Istanbul"
        );
        acc.setTutorialCompleted(true);
        return acc;
    }

    private void initFrameSettings() {
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                onWindowClosingSaveAndExit();
            }
        });
        setSize(1380, 840);
        setMinimumSize(new Dimension(1150, 700));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(0, 0));
    }

    private void initComponents() {
        add(createSidebar(), BorderLayout.WEST);

        JPanel mainWorkspace = new JPanel(new BorderLayout(0, 14));
        mainWorkspace.setBorder(new EmptyBorder(16, 22, 12, 22));
        themeUpdaters.add(() -> mainWorkspace.setBackground(ThemePalette.bgBase()));

        mainWorkspace.add(createPageHeader(), BorderLayout.NORTH);

        contentCardContainer.setOpaque(false);
        contentCardContainer.add(personalOverviewPanel, VIEW_PERSONAL_OVERVIEW);
        contentCardContainer.add(createSubscriptionsManagementPage(), VIEW_SUBSCRIPTIONS);
        contentCardContainer.add(companyLicensePanel, VIEW_COMPANY_LICENSES);
        contentCardContainer.add(analyticsChartPanel, VIEW_ANALYTICS);
        contentCardContainer.add(advisorAndCalendarPanel, VIEW_ADVISOR);

        mainWorkspace.add(contentCardContainer, BorderLayout.CENTER);
        mainWorkspace.add(createStatusBar(), BorderLayout.SOUTH);

        add(mainWorkspace, BorderLayout.CENTER);
        switchNavigation(currentView);
    }

    private void applyLocalizedTexts() {
        setTitle("SubGuard — " + activeAccount.getWorkspaceName() + " (" + activeAccount.getAccountType().getDisplayName() + ")");

        if (activeAccount.isPersonalAccount()) {
            btnNavPersonalOverview.setText(I18n.t("nav.personal.overview", "Genel Bakış"));
            btnNavSubscriptions.setText(I18n.t("nav.personal.subs", "Aboneliklerim"));
            btnNavAdvisor.setText(I18n.t("nav.personal.payments", "Ödemeler ve Hatırlatıcılar"));
            btnNavSettings.setText(I18n.t("nav.personal.settings", "Ayarlar"));
        } else {
            btnNavSubscriptions.setText(I18n.t("nav.company.overview", "Genel Bakış & Abonelikler"));
            btnNavCompanyLicenses.setText(I18n.t("nav.company.licenses", "Lisanslar ve Kullanımlar"));
            btnNavAnalytics.setText(I18n.t("nav.company.reports", "Maliyetler ve Raporlar"));
            btnNavAdvisor.setText(I18n.t("nav.company.renewals", "Yenilemeler ve Hatırlatıcılar"));
            btnNavSettings.setText(I18n.t("nav.company.settings", "Ayarlar"));
        }

        btnCancelPlan.setText(I18n.t("btn.cancel.plan", "İptal Planla / Hatırlatıcı"));
        btnEdit.setText(I18n.t("btn.edit", "Düzenle"));
        btnToggleActive.setText(I18n.t("btn.toggle", "Duraklat / Aktif"));
        btnQuickAnnual.setText(I18n.t("btn.annual", "Yıllığa Geçir (%17)"));
        btnDelete.setText(I18n.t("btn.delete", "Sil"));

        txtSearch.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT,
                I18n.t("search.placeholder", "Abonelik adı, e-posta veya sağlayıcı ara..."));
        tableModel.setAccountType(activeAccount.getAccountType());
        hideTechnicalIdColumn();
        configureColumnWidthsAndRenderers();
    }

    private JPanel createSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout(0, 12));
        sidebar.setPreferredSize(new Dimension(266, 0));

        JPanel topBox = new JPanel(new GridBagLayout());
        topBox.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.NORTHWEST;

        // Marka ve Aktif Çalışma Alanı Rozeti
        JPanel brandRow = new JPanel(new BorderLayout(12, 0));
        brandRow.setOpaque(false);
        brandRow.setBorder(new EmptyBorder(0, 2, 12, 2));

        JComponent shieldIcon = createBrandShieldIcon();
        JPanel brandText = new JPanel(new GridLayout(2, 1, 0, 1));
        brandText.setOpaque(false);
        JLabel lblBrand = new JLabel(activeAccount.getWorkspaceName());
        lblBrand.setFont(lblBrand.getFont().deriveFont(Font.BOLD, 15.5f));
        JLabel lblTag = new JLabel((activeAccount.isCompanyAccount() ? "" : "")
                + activeAccount.getAccountType().getDisplayName());
        lblTag.setFont(lblTag.getFont().deriveFont(Font.BOLD, 11.5f));
        brandText.add(lblBrand);
        brandText.add(lblTag);

        brandRow.add(shieldIcon, BorderLayout.WEST);
        brandRow.add(brandText, BorderLayout.CENTER);

        int gridRow = 0;
        gbc.gridy = gridRow++;
        gbc.insets = new Insets(0, 0, 4, 0);
        topBox.add(brandRow, gbc);

        // İkincil Aksiyon: Fatura & Ekstre Tara
        JButton btnScanInvoices = new JButton(I18n.t("btn.scan.invoices", "Fatura & Ekstre Tara"));
        btnScanInvoices.setFont(btnScanInvoices.getFont().deriveFont(Font.BOLD, 12f));
        btnScanInvoices.setToolTipText(I18n.trEn(
                "Gmail (OAuth), EML, CSV Kredi Kartı Ekstresi veya PDF Fatura/Ekstre tara",
                "Scan Gmail (OAuth), EML, CSV Card Statement, or PDF Invoice"));
        btnScanInvoices.addActionListener(e -> onScanInvoicesClicked());

        gbc.gridy = gridRow++;
        gbc.insets = new Insets(0, 0, 14, 0);
        topBox.add(btnScanInvoices, gbc);

        // Navigasyon Bölüm Başlığı
        JLabel lblMenuSection = new JLabel(activeAccount.isPersonalAccount()
                ? I18n.trEn("KİŞİSEL MENÜ", "PERSONAL MENU")
                : I18n.trEn("ŞİRKET YÖNETİM MENÜSÜ", "COMPANY WORKSPACE MENU"));
        lblMenuSection.setFont(lblMenuSection.getFont().deriveFont(Font.BOLD, 10.5f));
        lblMenuSection.setBorder(new EmptyBorder(0, 6, 4, 0));

        gbc.gridy = gridRow++;
        gbc.insets = new Insets(0, 0, 4, 0);
        topBox.add(lblMenuSection, gbc);

        navButtons.clear();
        if (activeAccount.isPersonalAccount()) {
            // Kişisel Kullanım Menüsü: 1. Genel Bakış, 2. Aboneliklerim, 3. Ödemeler ve Hatırlatıcılar, 4. Ayarlar
            styleSidebarNavButton(btnNavPersonalOverview, VIEW_PERSONAL_OVERVIEW);
            styleSidebarNavButton(btnNavSubscriptions, VIEW_SUBSCRIPTIONS);
            styleSidebarNavButton(btnNavAdvisor, VIEW_ADVISOR);

            gbc.gridy = gridRow++;
            topBox.add(btnNavPersonalOverview, gbc);
            gbc.gridy = gridRow++;
            topBox.add(btnNavSubscriptions, gbc);
            gbc.gridy = gridRow++;
            topBox.add(btnNavAdvisor, gbc);
        } else {
            // Şirket Yönetimi Menüsü: 1. Genel Bakış & Abonelikler, 2. Lisanslar ve Kullanımlar, 3. Maliyetler ve Raporlar, 4. Yenilemeler ve Hatırlatıcılar, 5. Ayarlar
            styleSidebarNavButton(btnNavSubscriptions, VIEW_SUBSCRIPTIONS);
            styleSidebarNavButton(btnNavCompanyLicenses, VIEW_COMPANY_LICENSES);
            styleSidebarNavButton(btnNavAnalytics, VIEW_ANALYTICS);
            styleSidebarNavButton(btnNavAdvisor, VIEW_ADVISOR);

            gbc.gridy = gridRow++;
            topBox.add(btnNavSubscriptions, gbc);
            gbc.gridy = gridRow++;
            topBox.add(btnNavCompanyLicenses, gbc);
            gbc.gridy = gridRow++;
            topBox.add(btnNavAnalytics, gbc);
            gbc.gridy = gridRow++;
            topBox.add(btnNavAdvisor, gbc);
        }

        // Ayarlar Butonu (Ayrı Kategorili Pencere Açar)
        btnNavSettings.setHorizontalAlignment(SwingConstants.LEFT);
        btnNavSettings.setFont(btnNavSettings.getFont().deriveFont(Font.PLAIN, 12.5f));
        btnNavSettings.addActionListener(e -> openSettingsDialog());
        gbc.gridy = gridRow;
        gbc.insets = new Insets(4, 0, 0, 0);
        topBox.add(btnNavSettings, gbc);

        // Alt Kısım: TCMB Kur Kartı + Bütçe + Yedekleme + Hesap Değiştir
        JPanel bottomBox = new JPanel(new GridBagLayout());
        bottomBox.setOpaque(false);
        GridBagConstraints bGbc = new GridBagConstraints();
        bGbc.gridx = 0;
        bGbc.weightx = 1.0;
        bGbc.fill = GridBagConstraints.HORIZONTAL;

        JPanel fxCard = new JPanel(new BorderLayout(0, 6));
        JPanel fxTop = new JPanel(new BorderLayout(6, 0));
        fxTop.setOpaque(false);
        JLabel lblFxTitle = new JLabel(I18n.trEn("TCMB Döviz Kurları", "TCMB FX Rates"));
        lblFxTitle.setFont(lblFxTitle.getFont().deriveFont(Font.BOLD, 11.5f));

        JButton btnRefreshFx = new JButton(I18n.trEn("Yenile", "Sync"));
        btnRefreshFx.putClientProperty(FlatClientProperties.STYLE, "arc: 8; margin: 2,8,2,8");
        btnRefreshFx.setFont(btnRefreshFx.getFont().deriveFont(Font.PLAIN, 10.5f));
        btnRefreshFx.addActionListener(e -> onFetchLiveRatesClicked(btnRefreshFx));

        fxTop.add(lblFxTitle, BorderLayout.WEST);
        fxTop.add(btnRefreshFx, BorderLayout.EAST);

        JPanel fxGrid = new JPanel(new GridLayout(3, 1, 0, 3));
        fxGrid.setOpaque(false);
        JLabel lblUsdKey = new JLabel("$  USD");
        JLabel lblEurKey = new JLabel("€  EUR");
        JLabel lblGbpKey = new JLabel("£  GBP");

        fxGrid.add(createRateRow(lblUsdKey, lblSidebarUsd));
        fxGrid.add(createRateRow(lblEurKey, lblSidebarEur));
        fxGrid.add(createRateRow(lblGbpKey, lblSidebarGbp));

        fxCard.add(fxTop, BorderLayout.NORTH);
        fxCard.add(fxGrid, BorderLayout.CENTER);

        bGbc.gridy = 0;
        bGbc.insets = new Insets(0, 0, 8, 0);
        bottomBox.add(fxCard, bGbc);

        // Bütçe Limiti Butonu
        btnBudgetBadge.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 6,10,6,10");
        btnBudgetBadge.addActionListener(e -> onUpdateBudgetLimitClicked());
        bGbc.gridy = 1;
        bGbc.insets = new Insets(0, 0, 6, 0);
        bottomBox.add(btnBudgetBadge, bGbc);

        // Yedekleme & İçe/Dışa Aktarma Menüsü
        JButton btnBackupMenu = new JButton(I18n.trEn("Yedekle / İçe Aktar ▾", "Backup / Export ▾"));
        btnBackupMenu.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 6,10,6,10");

        JPopupMenu backupPopup = new JPopupMenu();
        JMenuItem itemExportCsv = new JMenuItem(I18n.trEn("CSV Raporu Olarak Dışa Aktar (.csv)", "Export as CSV Report (.csv)"));
        itemExportCsv.addActionListener(e -> onExportClicked(true));
        JMenuItem itemExportJson = new JMenuItem(I18n.trEn("JSON Raporu Olarak Dışa Aktar (.json)", "Export as JSON Report (.json)"));
        itemExportJson.addActionListener(e -> onExportClicked(false));
        JMenuItem itemImportCsv = new JMenuItem(I18n.trEn("CSV Yedeğinden Geri Yükle (.csv)", "Restore from CSV Backup (.csv)"));
        itemImportCsv.addActionListener(e -> onImportClicked(true));
        JMenuItem itemImportJson = new JMenuItem(I18n.trEn("JSON Yedeğinden Geri Yükle (.json)", "Restore from JSON Backup (.json)"));
        itemImportJson.addActionListener(e -> onImportClicked(false));

        backupPopup.add(itemExportCsv);
        backupPopup.add(itemExportJson);
        backupPopup.addSeparator();
        backupPopup.add(itemImportCsv);
        backupPopup.add(itemImportJson);
        btnBackupMenu.addActionListener(e -> backupPopup.show(btnBackupMenu, 0, -backupPopup.getPreferredSize().height));

        bGbc.gridy = 2;
        bGbc.insets = new Insets(0, 0, 6, 0);
        bottomBox.add(btnBackupMenu, bGbc);

        // Çalışma Alanı / Hesap Değiştir Butonu
        JButton btnSwitchAccount = new JButton(I18n.t("btn.switch.workspace", "Hesap / Çalışma Alanı Değiştir"));
        btnSwitchAccount.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 6,10,6,10");
        btnSwitchAccount.addActionListener(e -> switchOrLogoutWorkspace());
        bGbc.gridy = 3;
        bGbc.insets = new Insets(0, 0, 0, 0);
        bottomBox.add(btnSwitchAccount, bGbc);

        sidebar.add(topBox, BorderLayout.NORTH);
        sidebar.add(bottomBox, BorderLayout.SOUTH);

        themeUpdaters.add(() -> {
            sidebar.putClientProperty(FlatClientProperties.STYLE,
                    "background: " + ThemePalette.toHex(ThemePalette.bgSidebar()));
            sidebar.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 0, 1, ThemePalette.borderColor()),
                    new EmptyBorder(18, 16, 16, 16)
            ));
            lblBrand.setForeground(ThemePalette.textPrimary());
            lblTag.setForeground(activeAccount.isCompanyAccount() ? ThemePalette.purple() : ThemePalette.primary());
            lblMenuSection.setForeground(ThemePalette.textMuted());
            ThemePalette.styleTintedButton(btnScanInvoices, 12, ThemePalette.info(), "8,12,8,12");
            ThemePalette.styleElevatedCard(fxCard, 14, 10, 12, 10, 12);
            lblFxTitle.setForeground(ThemePalette.textPrimary());
            lblUsdKey.setForeground(ThemePalette.textMuted());
            lblEurKey.setForeground(ThemePalette.textMuted());
            lblGbpKey.setForeground(ThemePalette.textMuted());
            lblSidebarUsd.setForeground(ThemePalette.textPrimary());
            lblSidebarEur.setForeground(ThemePalette.textPrimary());
            lblSidebarGbp.setForeground(ThemePalette.textPrimary());
        });

        return sidebar;
    }

    private JPanel createRateRow(JLabel keyLabel, JLabel valLabel) {
        JPanel row = new JPanel(new BorderLayout());
        row.setOpaque(false);
        keyLabel.setFont(keyLabel.getFont().deriveFont(Font.PLAIN, 11.5f));
        valLabel.setFont(valLabel.getFont().deriveFont(Font.BOLD, 11.5f));
        valLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        row.add(keyLabel, BorderLayout.WEST);
        row.add(valLabel, BorderLayout.EAST);
        return row;
    }

    private void styleSidebarNavButton(JButton btn, String targetView) {
        btn.setHorizontalAlignment(SwingConstants.LEFT);
        btn.setFont(btn.getFont().deriveFont(Font.PLAIN, 12.5f));
        btn.putClientProperty("targetView", targetView);
        for (var al : btn.getActionListeners()) {
            btn.removeActionListener(al);
        }
        btn.addActionListener(e -> switchNavigation(targetView));
        navButtons.add(btn);
    }

    private void switchNavigation(String viewName) {
        this.currentView = viewName;
        contentCardLayout.show(contentCardContainer, viewName);

        String activeStyle = "arc: 10; buttonType: default; font: bold; margin: 8,12,8,12";
        String idleStyle = String.format("arc: 10; background: null; borderWidth: 0; margin: 8,12,8,12; foreground: %s",
                ThemePalette.toHex(ThemePalette.textSecondary()));

        for (JButton btn : navButtons) {
            Object target = btn.getClientProperty("targetView");
            btn.putClientProperty(FlatClientProperties.STYLE,
                    viewName.equals(target) ? activeStyle : idleStyle);
        }
        btnNavSettings.putClientProperty(FlatClientProperties.STYLE, idleStyle);

        switch (viewName) {
            case VIEW_PERSONAL_OVERVIEW -> {
                lblPageTitle.setText(I18n.trEn("Genel Bakış", "Personal Overview"));
                lblPageSubtitle.setText(I18n.trEn(
                        "Aktif aboneliklerinizin aylık/yıllık maliyet özeti, yaklaşan ödemeleriniz ve iptal hatırlatıcılarınız.",
                        "Your active subscription summary, upcoming billing dates, and cancellation reminders."));
                personalOverviewPanel.updateOverview(budgetService.getAllRecords(), budgetService);
            }
            case VIEW_SUBSCRIPTIONS -> {
                if (activeAccount.isPersonalAccount()) {
                    lblPageTitle.setText(I18n.trEn("Aboneliklerim", "My Subscriptions"));
                    lblPageSubtitle.setText(I18n.trEn(
                            "Tüm kişisel aboneliklerinizi görüntüleyin, düzenleyin veya iptal hatırlatıcısı planlayın.",
                            "View, edit, or schedule cancellation reminders for all your personal subscriptions."));
                } else {
                    lblPageTitle.setText(I18n.trEn("Şirket Genel Bakış & Abonelikler", "Company Overview & Subscriptions"));
                    lblPageSubtitle.setText(I18n.trEn(
                            "Kurumsal yazılım aboneliklerinizi, lisans koltuklarını, departmanları ve sözleşme yenilemelerini yönetin.",
                            "Manage corporate software subscriptions, license seats, departments, and contract renewals."));
                }
            }
            case VIEW_COMPANY_LICENSES -> {
                lblPageTitle.setText(I18n.trEn("Lisanslar ve Departman Kullanımları", "Licenses & Department Usage"));
                lblPageSubtitle.setText(I18n.trEn(
                        "Şirket aboneliklerindeki toplam/kullanılan koltuk kapasitesi ve departman bazlı bütçe dağılımı.",
                        "Total vs. used license seat capacity and department-level cost breakdown."));
                companyLicensePanel.refreshContent();
            }
            case VIEW_ANALYTICS -> {
                lblPageTitle.setText(I18n.trEn("Maliyetler, Kur Riski ve Kurumsal Raporlar", "Costs, FX Risk & Corporate Reports"));
                lblPageSubtitle.setText(I18n.trEn(
                        "Kategori dağılımı, en yüksek giderler, döviz maruziyeti ve hesap bazlı maliyet kırılımı.",
                        "Category breakdown, top expenses, foreign currency exposure, and account cost distribution."));
                analyticsChartPanel.refreshCharts();
            }
            case VIEW_ADVISOR -> {
                lblPageTitle.setText(activeAccount.isPersonalAccount()
                        ? I18n.trEn("Ödemeler ve Hatırlatıcılar", "Payments & Reminders")
                        : I18n.trEn("Yenilemeler, İptal Planları ve Tasarruf Danışmanı", "Renewals, Cancellation Plans & Savings Advisor"));
                lblPageSubtitle.setText(I18n.trEn(
                        "Planlanmış iptalleriniz, önümüzdeki 30 günün ödeme takvimi ve yıllık plana geçiş fırsatları.",
                        "Your scheduled cancellations, 30-day billing calendar, and annual billing savings opportunities."));
                advisorAndCalendarPanel.refreshContent();
            }
        }
    }

    /**
     * Üst Başlık Çubuğu: Sağ üst köşede yazısız tek bir Ay İkonu () ve Ayarlar kısayolu yer alır (Madde 7.5 & 8.1).
     */
    private JPanel createPageHeader() {
        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setOpaque(false);

        JPanel titleBox = new JPanel(new GridLayout(2, 1, 0, 2));
        titleBox.setOpaque(false);
        lblPageTitle.setFont(lblPageTitle.getFont().deriveFont(Font.BOLD, 20f));
        lblPageSubtitle.setFont(lblPageSubtitle.getFont().deriveFont(Font.PLAIN, 12f));
        titleBox.add(lblPageTitle);
        titleBox.add(lblPageSubtitle);

        JPanel rightBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        rightBox.setOpaque(false);

        btnUpcomingAlertBadge.setFont(btnUpcomingAlertBadge.getFont().deriveFont(Font.BOLD, 11.5f));
        btnUpcomingAlertBadge.setToolTipText(I18n.trEn(
                "Yaklaşan ödemeleri ve iptal hatırlatıcılarını görüntülemek için tıklayın",
                "Click to view upcoming payments and cancellation reminders"));
        btnUpcomingAlertBadge.addActionListener(e -> switchNavigation(VIEW_ADVISOR));

        rightBox.add(btnUpcomingAlertBadge);

        header.add(titleBox, BorderLayout.WEST);
        header.add(rightBox, BorderLayout.EAST);

        themeUpdaters.add(() -> {
            lblPageTitle.setForeground(ThemePalette.textPrimary());
            lblPageSubtitle.setForeground(ThemePalette.textMuted());
        });

        return header;
    }

    /**
     * Abonelik Listesi ve Yönetim Ekranı (Şirket modunda üstte KPI şeridiyle birlikte,
     * Kişisel modda sadeleştirilmiş liste olarak gösterilir).
     */
    private JPanel createSubscriptionsManagementPage() {
        JPanel page = new JPanel(new BorderLayout(0, 6));
        page.setOpaque(false);

        if (activeAccount.isCompanyAccount()) {
            page.add(summaryPanel, BorderLayout.NORTH);
        }

        JPanel tableCard = new JPanel(new BorderLayout(0, 12));

        // Araç & Filtre Çubuğu
        JPanel toolbar = new JPanel(new BorderLayout(10, 0));
        toolbar.setOpaque(false);
        toolbar.setBorder(new EmptyBorder(0, 0, 4, 0));

        JPanel filterBox = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filterBox.setOpaque(false);

        txtSearch.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        txtSearch.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 4,8,4,8");
        txtSearch.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) { refreshTableData(); }
            @Override
            public void removeUpdate(DocumentEvent e) { refreshTableData(); }
            @Override
            public void changedUpdate(DocumentEvent e) { refreshTableData(); }
        });

        cmbCategoryFilter.putClientProperty(FlatClientProperties.STYLE, "arc: 10");
        cmbCategoryFilter.addItem(I18n.t("filter.all.categories", "Tüm Kategoriler"));
        for (Category cat : Category.values()) {
            cmbCategoryFilter.addItem(cat);
        }
        cmbCategoryFilter.addActionListener(e -> refreshTableData());

        cmbStatusFilter.putClientProperty(FlatClientProperties.STYLE, "arc: 10");
        cmbStatusFilter.addActionListener(e -> refreshTableData());

        filterBox.add(txtSearch);
        filterBox.add(cmbCategoryFilter);
        filterBox.add(cmbStatusFilter);

        // Sağ: Bağlamsal Satır İşlemleri (İptal Planla / Hatırlatıcı + Düzenle + Duraklat + Yıllığa Geçir + Sil)
        JPanel actionBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actionBox.setOpaque(false);

        btnCancelPlan.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 5,10,5,10");
        btnCancelPlan.setToolTipText(I18n.trEn(
                "Seçili abonelik için iptal tarihi, yenileme öncesi hatırlatıcı ve resmi iptal bağlantısı açar",
                "Schedule a target cancellation date, renewal reminder, and open official provider link"));
        btnCancelPlan.addActionListener(e -> onPlanCancellationClicked());

        btnEdit.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 5,10,5,10");
        btnEdit.addActionListener(e -> onEditSelectedRecordClicked());

        btnToggleActive.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 5,10,5,10");
        btnToggleActive.addActionListener(e -> onToggleActiveClicked());

        btnQuickAnnual.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 5,10,5,10");
        btnQuickAnnual.setToolTipText(I18n.trEn(
                "Seçili aylık aboneliği %17 indirimli yıllık plana dönüştürür",
                "Convert selected monthly subscription to a 17% discounted annual plan"));
        btnQuickAnnual.addActionListener(e -> onQuickConvertAnnualClicked());

        btnDelete.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 5,10,5,10");
        btnDelete.addActionListener(e -> onDeleteSelectedRecordClicked());

        JButton btnAddInline = new JButton(activeAccount.isCompanyAccount()
                ? I18n.trEn("+ Abonelik Ekle", "+ Add Subscription")
                : I18n.trEn("+ Abonelik Ekle", "+ Add Subscription"));
        btnAddInline.putClientProperty(FlatClientProperties.STYLE, "arc: 10; buttonType: default; margin: 5,12,5,12");
        btnAddInline.addActionListener(e -> onAddRecordClicked());
        actionBox.add(btnAddInline);
        actionBox.add(btnCancelPlan);
        actionBox.add(btnEdit);
        actionBox.add(btnToggleActive);
        if (activeAccount.isCompanyAccount()) {
            actionBox.add(btnQuickAnnual);
        }
        actionBox.add(btnDelete);

        toolbar.add(filterBox, BorderLayout.WEST);
        toolbar.add(actionBox, BorderLayout.EAST);

        configureTableAppearance();
        JScrollPane scrollPane = new JScrollPane(recordTable);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());

        tableCard.add(toolbar, BorderLayout.NORTH);
        tableCard.add(scrollPane, BorderLayout.CENTER);

        themeUpdaters.add(() -> {
            ThemePalette.styleCard(tableCard, 16, 16, 18, 14, 18);
            ThemePalette.styleTintedButton(btnCancelPlan, 10, ThemePalette.warning(), "5,10,5,10");
            scrollPane.getViewport().setBackground(ThemePalette.bgCard());
            recordTable.setBackground(ThemePalette.bgCard());
            recordTable.setForeground(ThemePalette.textPrimary());
            recordTable.setGridColor(ThemePalette.borderColor());
            recordTable.setSelectionBackground(ThemePalette.selectionBg());
            recordTable.setSelectionForeground(ThemePalette.selectionFg());
            recordTable.getTableHeader().setBackground(ThemePalette.bgElevated());
            recordTable.getTableHeader().setForeground(ThemePalette.textSecondary());
        });

        page.add(tableCard, BorderLayout.CENTER);
        return page;
    }

    private void configureTableAppearance() {
        recordTable.setRowHeight(40);
        recordTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        recordTable.setAutoCreateRowSorter(true);
        recordTable.setShowVerticalLines(false);
        recordTable.setIntercellSpacing(new Dimension(0, 1));
        recordTable.setFillsViewportHeight(true);
        recordTable.getTableHeader().setFont(recordTable.getTableHeader().getFont().deriveFont(Font.BOLD, 12f));
        recordTable.getTableHeader().setPreferredSize(new Dimension(0, 38));
        recordTable.setRowSorter(new TableRowSorter<>(tableModel));

        recordTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateContextButtonsState();
            }
        });

        recordTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && recordTable.getSelectedRow() != -1) {
                    onEditSelectedRecordClicked();
                }
            }
        });

        hideTechnicalIdColumn();
        configureColumnWidthsAndRenderers();
    }

    /**
     * Teknik ID sütununu kullanıcıya göstermeden modelde tutar (Madde 7.3).
     */
    private void hideTechnicalIdColumn() {
        if (recordTable.getColumnModel().getColumnCount() > 0) {
            TableColumn idCol = recordTable.getColumnModel().getColumn(0);
            idCol.setMinWidth(0);
            idCol.setMaxWidth(0);
            idCol.setPreferredWidth(0);
            idCol.setResizable(false);
        }
    }

    private void configureColumnWidthsAndRenderers() {
        if (recordTable.getColumnModel().getColumnCount() < 9) return;

        recordTable.getColumnModel().getColumn(1).setPreferredWidth(195);
        recordTable.getColumnModel().getColumn(2).setPreferredWidth(155);
        recordTable.getColumnModel().getColumn(3).setPreferredWidth(145);
        recordTable.getColumnModel().getColumn(4).setPreferredWidth(105);
        recordTable.getColumnModel().getColumn(5).setPreferredWidth(115);
        recordTable.getColumnModel().getColumn(6).setPreferredWidth(155);
        recordTable.getColumnModel().getColumn(7).setPreferredWidth(175);
        recordTable.getColumnModel().getColumn(8).setPreferredWidth(115);

        DefaultTableCellRenderer secondaryCenterRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                l.setHorizontalAlignment(SwingConstants.CENTER);
                if (!isSelected) {
                    l.setForeground(ThemePalette.textSecondary());
                }
                return l;
            }
        };
        for (int col : new int[]{2, 4, 7}) {
            recordTable.getColumnModel().getColumn(col).setCellRenderer(secondaryCenterRenderer);
        }

        DefaultTableCellRenderer boldTitleRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                l.setFont(l.getFont().deriveFont(Font.BOLD, 12.5f));
                l.setBorder(new EmptyBorder(0, 10, 0, 4));
                if (!isSelected) {
                    l.setForeground(ThemePalette.textPrimary());
                }
                return l;
            }
        };
        recordTable.getColumnModel().getColumn(1).setCellRenderer(boldTitleRenderer);
        recordTable.getColumnModel().getColumn(3).setCellRenderer(new CategoryPillRenderer());

        DefaultTableCellRenderer boldCostRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                l.setFont(l.getFont().deriveFont(Font.BOLD, 12f));
                l.setHorizontalAlignment(SwingConstants.CENTER);
                if (!isSelected) {
                    l.setForeground(ThemePalette.textPrimary());
                }
                return l;
            }
        };
        recordTable.getColumnModel().getColumn(5).setCellRenderer(boldCostRenderer);
        recordTable.getColumnModel().getColumn(6).setCellRenderer(new NextPaymentBadgeRenderer());
        recordTable.getColumnModel().getColumn(8).setCellRenderer(new StatusPillRenderer());
    }

    private void updateContextButtonsState() {
        int selectedRow = recordTable.getSelectedRow();
        boolean hasSelection = selectedRow != -1;
        btnEdit.setEnabled(hasSelection);
        btnToggleActive.setEnabled(hasSelection);
        btnDelete.setEnabled(hasSelection);

        boolean isSubscription = false;
        boolean isMonthlyActive = false;
        if (hasSelection) {
            int modelIdx = recordTable.convertRowIndexToModel(selectedRow);
            FinancialRecord rec = tableModel.getRecordAt(modelIdx);
            isSubscription = rec instanceof Subscription;
            isMonthlyActive = (rec instanceof MonthlySubscription m) && m.isActive();
        }
        btnCancelPlan.setEnabled(isSubscription);
        btnQuickAnnual.setEnabled(isMonthlyActive);
    }

    private JPanel createStatusBar() {
        JPanel statusPanel = new JPanel(new BorderLayout());
        statusPanel.setOpaque(false);
        statusPanel.setBorder(new EmptyBorder(4, 2, 0, 2));

        lblStatusBar.setFont(lblStatusBar.getFont().deriveFont(Font.PLAIN, 11.5f));
        lblStatusBar.setText(I18n.trEn("Çalışma Alanı: ", "Workspace: ") + activeAccount.getWorkspaceName()
                + " (" + activeAccount.getAccountType().getDisplayName() + ") • "
                + (sqliteActive ? "SQLite" : "Memory")
                + " • " + rateProvider.getProviderName());

        statusPanel.add(lblStatusBar, BorderLayout.WEST);
        themeUpdaters.add(() -> lblStatusBar.setForeground(ThemePalette.textMuted()));
        return statusPanel;
    }

    private void applyThemeStyles() {
        for (Runnable r : themeUpdaters) {
            r.run();
        }
        personalOverviewPanel.applyThemeStyles();
        switchNavigation(currentView);
        updateLiveBadges();
    }

    private void updateLiveBadges() {
        lblSidebarUsd.setText(String.format("%.2f ₺", rateProvider.getRateToTRY(Currency.USD)));
        lblSidebarEur.setText(String.format("%.2f ₺", rateProvider.getRateToTRY(Currency.EUR)));
        lblSidebarGbp.setText(String.format("%.2f ₺", rateProvider.getRateToTRY(Currency.GBP)));

        btnBudgetBadge.setText(String.format("%s: %.0f ₺",
                I18n.trEn("Bütçe Limiti", "Budget Limit"), budgetService.getMonthlyBudgetLimitTRY()));

        List<Subscription> upcoming7 = budgetService.getUpcomingSubscriptions(LocalDate.now(), 7);
        int plannedCount = budgetService.getPlannedCancellations().size();
        int count = upcoming7.size();
        String alertText = count > 0
                ? "" + count + I18n.trEn(" Yaklaşan Ödeme", " Upcoming")
                : I18n.trEn("Yaklaşan Ödeme Yok", "No Upcoming Bills");
        if (plannedCount > 0) {
            alertText += " • " + plannedCount + I18n.trEn(" İptal Planı", " Cancel Plan");
        }
        btnUpcomingAlertBadge.setText(alertText);
        if (count > 0 || plannedCount > 0) {
            ThemePalette.styleTintedButton(btnUpcomingAlertBadge, 999, ThemePalette.warning(), "6,14,6,14");
        } else {
            ThemePalette.styleTintedButton(btnUpcomingAlertBadge, 999, ThemePalette.textMuted(), "6,14,6,14");
        }
    }

    private void refreshTableData() {
        String query = txtSearch.getText();
        Object selectedCat = cmbCategoryFilter.getSelectedItem();
        Category categoryFilter = (selectedCat instanceof Category cat) ? cat : null;
        String statusFilter = (String) cmbStatusFilter.getSelectedItem();

        List<FinancialRecord> filtered = budgetService.searchRecords(query, categoryFilter, statusFilter);
        tableModel.setRecords(filtered);
        hideTechnicalIdColumn();
        updateContextButtonsState();
        updateLiveBadges();
        personalOverviewPanel.updateOverview(budgetService.getAllRecords(), budgetService);
        companyLicensePanel.refreshContent();
    }

    private void onAddRecordClicked() {
        RecordFormDialog dialog = new RecordFormDialog(this, null, activeAccount.getAccountType());
        dialog.setVisible(true);
        FinancialRecord newRecord = dialog.getResultRecord();
        if (newRecord != null) {
            newRecord.setWorkspaceId(activeAccount.getId());
            budgetService.addRecord(newRecord);
            refreshTableData();
            try {
                budgetService.verifyBudgetCompliance();
            } catch (BudgetExceededException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(),
                        I18n.trEn("Bütçe Uyarısı", "Budget Warning"), JOptionPane.WARNING_MESSAGE);
            }
        }
    }

    private void onEditSelectedRecordClicked() {
        int selectedRow = recordTable.getSelectedRow();
        if (selectedRow == -1) return;

        int modelIndex = recordTable.convertRowIndexToModel(selectedRow);
        FinancialRecord selectedRecord = tableModel.getRecordAt(modelIndex);
        if (selectedRecord == null) return;

        RecordFormDialog dialog = new RecordFormDialog(this, selectedRecord, activeAccount.getAccountType());
        dialog.setVisible(true);
        FinancialRecord updatedRecord = dialog.getResultRecord();
        if (updatedRecord != null) {
            updatedRecord.setWorkspaceId(activeAccount.getId());
            budgetService.updateRecord(updatedRecord);
            refreshTableData();
            try {
                budgetService.verifyBudgetCompliance();
            } catch (BudgetExceededException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(),
                        I18n.trEn("Bütçe Uyarısı", "Budget Warning"), JOptionPane.WARNING_MESSAGE);
            }
        }
    }

    private void onPlanCancellationClicked() {
        int selectedRow = recordTable.getSelectedRow();
        if (selectedRow == -1) return;

        int modelIndex = recordTable.convertRowIndexToModel(selectedRow);
        FinancialRecord selectedRecord = tableModel.getRecordAt(modelIndex);
        if (selectedRecord instanceof Subscription sub) {
            CancellationPlanDialog dialog = new CancellationPlanDialog(this, sub, budgetService);
            dialog.setVisible(true);
            if (dialog.isSaved()) {
                refreshTableData();
                lblStatusBar.setText(I18n.trEn(
                        "İptal planı ve hatırlatıcı güncellendi: " + sub.getTitle(),
                        "Cancellation plan and reminder updated: " + sub.getTitle()));
            }
        }
    }

    private void onToggleActiveClicked() {
        int selectedRow = recordTable.getSelectedRow();
        if (selectedRow == -1) return;

        int modelIndex = recordTable.convertRowIndexToModel(selectedRow);
        FinancialRecord selectedRecord = tableModel.getRecordAt(modelIndex);
        if (selectedRecord instanceof Subscription sub) {
            sub.setActive(!sub.isActive());
            budgetService.updateRecord(sub);
            refreshTableData();
        }
    }

    private void onQuickConvertAnnualClicked() {
        int selectedRow = recordTable.getSelectedRow();
        if (selectedRow == -1) return;

        int modelIndex = recordTable.convertRowIndexToModel(selectedRow);
        FinancialRecord selectedRecord = tableModel.getRecordAt(modelIndex);
        if (selectedRecord instanceof MonthlySubscription monthly) {
            budgetService.convertMonthlyToAnnualWithDiscount(monthly, new BigDecimal("17"));
            refreshTableData();
            lblStatusBar.setText("'" + monthly.getTitle() + "' %17 indirimli yıllık plana dönüştürüldü.");
        }
    }

    private void onDeleteSelectedRecordClicked() {
        int selectedRow = recordTable.getSelectedRow();
        if (selectedRow == -1) return;

        int modelIndex = recordTable.convertRowIndexToModel(selectedRow);
        FinancialRecord selectedRecord = tableModel.getRecordAt(modelIndex);
        if (selectedRecord == null) return;

        int confirm = JOptionPane.showConfirmDialog(this,
                "'" + selectedRecord.getTitle() + "' " + I18n.trEn("kaydını silmek istiyor musunuz?", "record will be deleted. Continue?"),
                I18n.trEn("Kaydı Sil", "Delete Record"), JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);

        if (confirm == JOptionPane.YES_OPTION) {
            budgetService.removeRecord(selectedRecord.getId());
            refreshTableData();
        }
    }

    private void openTutorialDialog() {
        TutorialDialog dialog = new TutorialDialog(
                this,
                activeAccount,
                accountRepository,
                this::onAddRecordClicked,
                () -> switchNavigation(VIEW_ADVISOR)
        );
        dialog.setVisible(true);
    }

    private void openSettingsDialog() {
        SettingsDialog dialog = new SettingsDialog(
                this,
                activeAccount,
                accountRepository,
                () -> SwingUtilities.invokeLater(this::rebuildFrame),
                this::openTutorialDialog,
                () -> onExportClicked(true),
                this::switchOrLogoutWorkspace,
                this::deleteCurrentAccountAndSwitch
        );
        dialog.setVisible(true);
    }

    private void rebuildFrame() {
        budgetService.removeObserver(summaryPanel);
        budgetService.removeObserver(personalOverviewPanel);
        budgetService.removeObserver(companyLicensePanel);
        budgetService.removeObserver(analyticsChartPanel);
        budgetService.removeObserver(advisorAndCalendarPanel);
        budgetService.removeObserver(this);
        ThemePalette.setupTheme(AppConfigManager.getInstance().isDarkThemePreferred());
        Rectangle bounds = getBounds();
        int state = getExtendedState();
        dispose();
        MainFrame fresh = new MainFrame(budgetService, rateProvider, sqliteActive,
                activeAccount, accountRepository, onSwitchWorkspaceCallback);
        fresh.setBounds(bounds);
        fresh.setExtendedState(state);
        fresh.setVisible(true);
    }

    private void switchOrLogoutWorkspace() {
        AppConfigManager.getInstance().clearActiveSession();
        dispose();
        if (onSwitchWorkspaceCallback != null) {
            onSwitchWorkspaceCallback.run();
        }
    }

    private void deleteCurrentAccountAndSwitch() {
        accountRepository.deleteAccountAndData(activeAccount.getId());
        AppConfigManager.getInstance().clearActiveSession();
        dispose();
        if (onSwitchWorkspaceCallback != null) {
            onSwitchWorkspaceCallback.run();
        }
    }

    private void onUpdateBudgetLimitClicked() {
        String currentLimit = budgetService.getMonthlyBudgetLimitTRY().toPlainString();
        String input = JOptionPane.showInputDialog(this,
                I18n.trEn("Yeni aylık bütçe limitinizi girin (TL):", "Enter new monthly budget limit (TRY):"),
                currentLimit);

        if (input != null && !input.isBlank()) {
            try {
                BigDecimal newLimit = new BigDecimal(input.trim().replace(",", "."));
                budgetService.setMonthlyBudgetLimitTRY(newLimit);
                AppConfigManager.getInstance().setSavedMonthlyBudgetLimitForWorkspace(activeAccount.getId(), newLimit);
                refreshTableData();
            } catch (NumberFormatException | InvalidAmountException ex) {
                JOptionPane.showMessageDialog(this,
                        I18n.trEn("Lütfen geçerli pozitif bir bütçe tutarı girin.", "Please enter a valid positive amount."),
                        I18n.trEn("Geçersiz Tutar", "Invalid Amount"), JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void onFetchLiveRatesClicked(JButton btn) {
        btn.setEnabled(false);
        lblStatusBar.setText("TCMB sunucusuna bağlanılıyor...");

        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() {
                return rateProvider.refreshRatesFromTcmb();
            }

            @Override
            protected void done() {
                btn.setEnabled(true);
                try {
                    boolean success = get();
                    updateLiveBadges();
                    budgetService.notifyExchangeRatesUpdated();
                    refreshTableData();
                    if (success) {
                        lblStatusBar.setText("TCMB günlük kurları güncellendi: " + rateProvider.getProviderName());
                    } else {
                        lblStatusBar.setText("TCMB servisine ulaşılamadı, önbellekteki kurlar kullanılıyor.");
                    }
                } catch (Exception ex) {
                    lblStatusBar.setText("Kur güncelleme hatası: " + ex.getMessage());
                }
            }
        }.execute();
    }

    private void onScanInvoicesClicked() {
        InvoiceScanDialog dialog = new InvoiceScanDialog(this, budgetService.getAllRecords());
        dialog.setVisible(true);
        int added = 0;
        StringBuilder errors = new StringBuilder();
        for (DetectedSubscription suggestion : dialog.getAcceptedSuggestions()) {
            try {
                FinancialRecord rec = suggestion.toFinancialRecord();
                rec.setWorkspaceId(activeAccount.getId());
                budgetService.addRecord(rec);
                added++;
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
                JOptionPane.showMessageDialog(this, errors.toString(), "Bazı kayıtlar eklenemedi",
                        JOptionPane.WARNING_MESSAGE);
            }
        }
    }

    private void onExportClicked(boolean asCsv) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(asCsv ? "CSV Yedeği / Raporu Olarak Kaydet" : "JSON Yedeği / Raporu Olarak Kaydet");
        chooser.setSelectedFile(new File(asCsv ? "subguard_yedek.csv" : "subguard_yedek.json"));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            try {
                if (asCsv) {
                    exportService.exportToCsv(budgetService.getAllRecords(), rateProvider, file.toPath());
                } else {
                    exportService.exportToJson(budgetService.getAllRecords(), rateProvider, file.toPath());
                }
                lblStatusBar.setText("Yedek / rapor dışa aktarıldı: " + file.getAbsolutePath());
                JOptionPane.showMessageDialog(this,
                        "Dosya başarıyla kaydedildi:\n" + file.getAbsolutePath(),
                        "Dışa Aktarma Başarılı",
                        JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this,
                        "Dışa aktarma hatası: " + ex.getMessage(),
                        "Hata", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void onImportClicked(boolean fromCsv) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(fromCsv ? "CSV Yedeğinden Geri Yükle" : "JSON Yedeğinden Geri Yükle");
        chooser.setFileFilter(new FileNameExtensionFilter(
                fromCsv ? "CSV Yedek Dosyası (*.csv)" : "JSON Yedek Dosyası (*.json)",
                fromCsv ? "csv" : "json"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            try {
                List<FinancialRecord> imported = fromCsv
                        ? exportService.importFromCsv(file.toPath())
                        : exportService.importFromJson(file.toPath());
                for (FinancialRecord record : imported) {
                    record.setWorkspaceId(activeAccount.getId());
                    budgetService.addRecord(record);
                }
                refreshTableData();
                lblStatusBar.setText("Yedekten geri yüklendi: " + imported.size() + " kayıt aktarıldı.");
                JOptionPane.showMessageDialog(this,
                        imported.size() + " kayıt başarıyla bütçeye geri yüklendi.",
                        "İçe Aktarma Başarılı",
                        JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this,
                        "İçe aktarma hatası: " + ex.getMessage(),
                        "Hata", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void notifySystemTrayIfUpcomingBills() {
        List<Subscription> upcoming = budgetService.getUpcomingSubscriptions(LocalDate.now(), 7);
        if (upcoming.isEmpty() || !SystemTray.isSupported()) {
            return;
        }
        try {
            SystemTray tray = SystemTray.getSystemTray();
            BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = img.createGraphics();
            g2.setColor(ThemePalette.primary());
            g2.fillRoundRect(1, 1, 14, 14, 6, 6);
            g2.dispose();

            TrayIcon icon = new TrayIcon(img, "SubGuard");
            icon.setImageAutoSize(true);
            tray.add(icon);

            Subscription nearest = upcoming.get(0);
            long days = nearest.getDaysUntilNextBilling(LocalDate.now());
            icon.displayMessage(
                    "SubGuard • " + upcoming.size() + " Yaklaşan Ödeme",
                    nearest.getTitle() + " ödemesine " + (days == 0 ? "bugün" : days + " gün") + " kaldı.",
                    TrayIcon.MessageType.INFO
            );
        } catch (Exception ignored) {
        }
    }

    private void onWindowClosingSaveAndExit() {
        try {
            for (FinancialRecord record : budgetService.getAllRecords()) {
                budgetService.updateRecord(record);
            }
            AppConfigManager.getInstance().setSavedMonthlyBudgetLimitForWorkspace(
                    activeAccount.getId(), budgetService.getMonthlyBudgetLimitTRY());
            AppConfigManager.getInstance().setDarkThemePreferred(darkThemeActive);
            AppConfigManager.getInstance().saveConfig();
        } catch (Exception ignored) {
        } finally {
            dispose();
            System.exit(0);
        }
    }

    public static void applyTheme(boolean dark) {
        ThemePalette.setupTheme(dark);
    }

    private void toggleLookAndFeel() {
        try {
            darkThemeActive = !darkThemeActive;
            AppConfigManager.getInstance().setDarkThemePreferred(darkThemeActive);
            applyTheme(darkThemeActive);
            SwingUtilities.updateComponentTreeUI(this);
            applyThemeStyles();
            personalOverviewPanel.applyThemeStyles();
            summaryPanel.applyThemeStyles();
            companyLicensePanel.applyThemeStyles();
            analyticsChartPanel.applyThemeStyles();
            advisorAndCalendarPanel.applyThemeStyles();
            recordTable.repaint();
        } catch (Exception ignored) {
        }
    }

    private JComponent createBrandShieldIcon() {
        JComponent icon = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();
                Color c2 = activeAccount.isCompanyAccount() ? ThemePalette.purple() : ThemePalette.info();
                GradientPaint gp = new GradientPaint(0, 0, ThemePalette.primary(), w, h, c2);
                g2.setPaint(gp);
                g2.fill(new RoundRectangle2D.Double(0, 0, w, h, 10, 10));
                g2.setColor(Color.WHITE);
                g2.setFont(getFont().deriveFont(Font.BOLD, 16f));
                FontMetrics fm = g2.getFontMetrics();
                String s = activeAccount.isCompanyAccount() ? "C" : "S";
                g2.drawString(s, (w - fm.stringWidth(s)) / 2, (h + fm.getAscent() - fm.getDescent()) / 2);
                g2.dispose();
            }

            @Override
            public Dimension getPreferredSize() {
                return new Dimension(36, 36);
            }
        };
        icon.setOpaque(false);
        return icon;
    }

    @Override
    public void onRecordAdded(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        lblStatusBar.setText(I18n.trEn("Eklendi: ", "Added: ") + record.getTitle() + " • " + I18n.trEn("Yeni Aylık Toplam: ", "New Monthly Total: ") + newMonthlyTotalInTRY + " ₺");
    }

    @Override
    public void onRecordRemoved(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        lblStatusBar.setText(I18n.trEn("Silindi: ", "Removed: ") + record.getTitle() + " • " + I18n.trEn("Yeni Aylık Toplam: ", "New Monthly Total: ") + newMonthlyTotalInTRY + " ₺");
    }

    @Override
    public void onRecordUpdated(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        lblStatusBar.setText(I18n.trEn("Güncellendi: ", "Updated: ") + record.getTitle() + " • " + I18n.trEn("Aylık Toplam: ", "Monthly Total: ") + newMonthlyTotalInTRY + " ₺");
    }

    @Override
    public void onBudgetLimitChanged(BigDecimal newLimitInTRY, BigDecimal currentMonthlyTotalInTRY) {
        lblStatusBar.setText(I18n.trEn("Bütçe limiti güncellendi: ", "Budget limit updated: ") + newLimitInTRY + " ₺");
    }

    @Override
    public void onExchangeRatesUpdated(BigDecimal currentMonthlyTotalInTRY) {
        lblStatusBar.setText(I18n.trEn("Döviz kurları güncellendi • Aylık Toplam: ", "Exchange rates updated • Monthly Total: ") + currentMonthlyTotalInTRY + " ₺");
    }

    @Override
    public void onBudgetExceeded(BudgetExceededException exception) {
        lblStatusBar.setText(I18n.trEn("BÜTÇE AŞIMI: ", "BUDGET EXCEEDED: ") + exception.getMessage());
    }

    private class CategoryPillRenderer extends DefaultTableCellRenderer {
        private Color pillColor = ThemePalette.textMuted();

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus, int row, int column) {
            JLabel label = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            label.setHorizontalAlignment(SwingConstants.CENTER);
            label.setFont(label.getFont().deriveFont(Font.BOLD, 11f));

            int modelRow = table.convertRowIndexToModel(row);
            FinancialRecord rec = tableModel.getRecordAt(modelRow);
            if (rec != null) {
                pillColor = ThemePalette.categoryColor(rec.getCategory());
            }
            if (!isSelected) {
                label.setForeground(pillColor);
            }
            return label;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            int alpha = ThemePalette.isDark() ? 38 : 26;
            g2.setColor(new Color(pillColor.getRed(), pillColor.getGreen(), pillColor.getBlue(), alpha));
            int pillW = Math.min(w - 14, 136);
            int pillH = 24;
            g2.fill(new RoundRectangle2D.Double((w - pillW) / 2.0, (h - pillH) / 2.0, pillW, pillH, 12, 12));
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private class NextPaymentBadgeRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus, int row, int column) {
            JLabel label = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            label.setHorizontalAlignment(SwingConstants.CENTER);
            label.setFont(label.getFont().deriveFont(Font.PLAIN, 11.5f));

            if (!isSelected) {
                int modelRow = table.convertRowIndexToModel(row);
                FinancialRecord rec = tableModel.getRecordAt(modelRow);
                if (rec instanceof Subscription sub && sub.isActive()) {
                    long days = sub.getDaysUntilNextBilling(LocalDate.now());
                    if (days <= 3) {
                        label.setForeground(ThemePalette.danger());
                        label.setFont(label.getFont().deriveFont(Font.BOLD, 11.5f));
                    } else if (days <= 7) {
                        label.setForeground(ThemePalette.warning());
                        label.setFont(label.getFont().deriveFont(Font.BOLD, 11.5f));
                    } else {
                        label.setForeground(ThemePalette.textSecondary());
                    }
                } else {
                    label.setForeground(ThemePalette.textMuted());
                }
            }
            return label;
        }
    }

    private static class StatusPillRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus, int row, int column) {
            String raw = value == null ? "" : value.toString();
            boolean isActive = raw.equalsIgnoreCase("Aktif") || raw.equalsIgnoreCase("Active");
            boolean isPaused = raw.equalsIgnoreCase("Pasif") || raw.equalsIgnoreCase("Paused");
            boolean isCancelPlanned = raw.contains("İptal") || raw.contains("Cancel");

            String display = isActive ? "● " + raw
                    : (isPaused ? "○ " + raw
                    : (isCancelPlanned ? "▲ " + raw : "◆ " + raw));

            JLabel label = (JLabel) super.getTableCellRendererComponent(table, display, isSelected, hasFocus, row, column);
            label.setHorizontalAlignment(SwingConstants.CENTER);
            label.setFont(label.getFont().deriveFont(Font.BOLD, 11.5f));

            if (!isSelected) {
                if (isActive) {
                    label.setForeground(ThemePalette.success());
                } else if (isCancelPlanned) {
                    label.setForeground(ThemePalette.warning());
                } else if (isPaused) {
                    label.setForeground(ThemePalette.textMuted());
                } else {
                    label.setForeground(ThemePalette.info());
                }
            }
            return label;
        }
    }
}
