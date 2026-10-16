package com.subguard.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.subguard.exception.BudgetExceededException;
import com.subguard.exception.InvalidAmountException;
import com.subguard.model.Category;
import com.subguard.model.Currency;
import com.subguard.model.FinancialRecord;
import com.subguard.model.MonthlySubscription;
import com.subguard.model.Subscription;
import com.subguard.pattern.observer.BudgetObserver;
import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.pattern.strategy.TcmbLiveExchangeRateProvider;
import com.subguard.scanner.DetectedSubscription;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.ReportExportService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableCellRenderer;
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
 * Yeniden Tasarlanmış Modern Fintech Masaüstü Ana Penceresi (Sidebar Mimarisi):
 * Sol navigasyon menüsü, kompakt KPI şeridi, 2x2 görsel analitik & kur riski paneli,
 * akıllı tasarruf danışmanı, 30 günlük ödeme takvimi, PDF/CSV/EML/Gmail avcısı ve yedekten geri yükleme.
 */
public class MainFrame extends JFrame implements BudgetObserver {

    private static final String VIEW_OVERVIEW = "OVERVIEW_VIEW";
    private static final String VIEW_ANALYTICS = "ANALYTICS_VIEW";
    private static final String VIEW_ADVISOR = "ADVISOR_VIEW";

    private final BudgetAnalysisService budgetService;
    private final TcmbLiveExchangeRateProvider rateProvider;
    private final ReportExportService exportService = new ReportExportService();
    private final boolean sqliteActive;

    private final DashboardSummaryPanel summaryPanel;
    private final AnalyticsChartPanel analyticsChartPanel;
    private final SmartAdvisorAndCalendarPanel advisorAndCalendarPanel;
    private final FinancialRecordTableModel tableModel;
    private final JTable recordTable;

    private final CardLayout contentCardLayout = new CardLayout();
    private final JPanel contentCardContainer = new JPanel(contentCardLayout);
    private final List<Runnable> themeUpdaters = new ArrayList<>();
    private String currentView = VIEW_OVERVIEW;

    // Sol Navigasyon Menüsü Butonları
    private final JButton btnNavOverview = new JButton("📊   Genel Bakış & Kayıtlar");
    private final JButton btnNavAnalytics = new JButton("📈   Görsel Analitik & Kur Riski");
    private final JButton btnNavAdvisor = new JButton("💡   Tasarruf & Ödeme Takvimi");

    // Üst Sayfa Başlığı Bileşenleri
    private final JLabel lblPageTitle = new JLabel("Genel Bakış & Abonelikler");
    private final JLabel lblPageSubtitle = new JLabel("Tüm dijital aboneliklerinizi, dövizli giderlerinizi ve ödeme takviminizi tek ekrandan yönetin.");
    private final JButton btnUpcomingAlertBadge = new JButton("🔔 0 Yaklaşan Ödeme");

    // Arama ve Filtre Bileşenleri
    private final JTextField txtSearch = new JTextField(18);
    private final JComboBox<Object> cmbCategoryFilter = new JComboBox<>();
    private final JComboBox<String> cmbStatusFilter = new JComboBox<>(new String[]{
            "Tümü", "Aktif", "Pasif", "Tek Seferlik"
    });

    // Bağlamsal Tablo Aksiyon Butonları
    private final JButton btnEdit = new JButton("✏️ Düzenle");
    private final JButton btnToggleActive = new JButton("⏯️ Duraklat / Aktif");
    private final JButton btnQuickAnnual = new JButton("✨ Yıllığa Geçir (%17)");
    private final JButton btnDelete = new JButton("🗑️ Sil");

    // Yan Menü Alt Bilgi & Kur Kartı Bileşenleri
    private final JLabel lblSidebarUsd = new JLabel("0.00 ₺");
    private final JLabel lblSidebarEur = new JLabel("0.00 ₺");
    private final JLabel lblSidebarGbp = new JLabel("0.00 ₺");
    private final JButton btnBudgetBadge = new JButton("🎯 Bütçe Limiti");
    private final JButton btnThemeToggle = new JButton("🌙 Karanlık Mod");
    private final JLabel lblStatusBar = new JLabel();

    private boolean darkThemeActive;

    public MainFrame(BudgetAnalysisService budgetService,
                     TcmbLiveExchangeRateProvider rateProvider,
                     boolean sqliteActive) {
        super("SubGuard — Akıllı Abonelik ve Kişisel Bütçe Analizcisi");
        this.budgetService = budgetService;
        this.rateProvider = rateProvider;
        this.sqliteActive = sqliteActive;
        this.darkThemeActive = AppConfigManager.getInstance().isDarkThemePreferred();

        this.summaryPanel = new DashboardSummaryPanel(budgetService);
        this.analyticsChartPanel = new AnalyticsChartPanel(budgetService);
        this.advisorAndCalendarPanel = new SmartAdvisorAndCalendarPanel(budgetService, this::refreshTableData);
        this.tableModel = new FinancialRecordTableModel(budgetService);
        this.recordTable = new JTable(tableModel);

        this.budgetService.addObserver(summaryPanel);
        this.budgetService.addObserver(analyticsChartPanel);
        this.budgetService.addObserver(advisorAndCalendarPanel);
        this.budgetService.addObserver(this);

        initFrameSettings();
        initComponents();
        applyThemeStyles();
        refreshTableData();
        updateLiveBadges();
        notifySystemTrayIfUpcomingBills();
    }

    private void initFrameSettings() {
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                onWindowClosingSaveAndExit();
            }
        });
        setSize(1360, 830);
        setMinimumSize(new Dimension(1140, 690));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(0, 0));
    }

    private void initComponents() {
        // Sol: Modern Fintech Sidebar
        add(createSidebar(), BorderLayout.WEST);

        // Sağ Ana Gövde: Üst Sayfa Başlığı + Değişken İçerik Alanı + Alt Durum Çubuğu
        JPanel mainWorkspace = new JPanel(new BorderLayout(0, 14));
        mainWorkspace.setBorder(new EmptyBorder(18, 22, 12, 22));
        themeUpdaters.add(() -> mainWorkspace.setBackground(ThemePalette.bgBase()));

        mainWorkspace.add(createPageHeader(), BorderLayout.NORTH);

        contentCardContainer.setOpaque(false);
        contentCardContainer.add(createOverviewPage(), VIEW_OVERVIEW);
        contentCardContainer.add(analyticsChartPanel, VIEW_ANALYTICS);
        contentCardContainer.add(advisorAndCalendarPanel, VIEW_ADVISOR);

        mainWorkspace.add(contentCardContainer, BorderLayout.CENTER);
        mainWorkspace.add(createStatusBar(), BorderLayout.SOUTH);

        add(mainWorkspace, BorderLayout.CENTER);
        switchNavigation(VIEW_OVERVIEW);
    }

    /**
     * Sol Navigasyon Menüsü (Sidebar): GridBagLayout ile tüm buton ve kartların tam genişlikte hizalandığı,
     * iç boşlukları (padding) korunan modern Fintech yan menüsü.
     */
    private JPanel createSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout(0, 14));
        sidebar.setPreferredSize(new Dimension(262, 0));

        // 1. Üst Kısım: Marka + Birincil Aksiyonlar + Sayfa Navigasyonu
        JPanel topBox = new JPanel(new GridBagLayout());
        topBox.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.NORTHWEST;

        // Marka Başlığı
        JPanel brandRow = new JPanel(new BorderLayout(12, 0));
        brandRow.setOpaque(false);
        brandRow.setBorder(new EmptyBorder(0, 2, 14, 2));

        JComponent shieldIcon = createBrandShieldIcon();
        JPanel brandText = new JPanel(new GridLayout(2, 1, 0, 1));
        brandText.setOpaque(false);
        JLabel lblBrand = new JLabel("SubGuard");
        lblBrand.setFont(lblBrand.getFont().deriveFont(Font.BOLD, 18.5f));
        JLabel lblTag = new JLabel("Kişisel Finans & Analitik");
        lblTag.setFont(lblTag.getFont().deriveFont(Font.PLAIN, 11.5f));
        brandText.add(lblBrand);
        brandText.add(lblTag);

        brandRow.add(shieldIcon, BorderLayout.WEST);
        brandRow.add(brandText, BorderLayout.CENTER);

        gbc.gridy = 0;
        gbc.insets = new Insets(0, 0, 4, 0);
        topBox.add(brandRow, gbc);

        // Birincil Aksiyon: Yeni Abonelik Ekle
        JButton btnAddPrimary = new JButton("+ Yeni Abonelik / Gider");
        btnAddPrimary.putClientProperty(FlatClientProperties.STYLE, "arc: 12; buttonType: default; margin: 8,12,8,12");
        btnAddPrimary.setFont(btnAddPrimary.getFont().deriveFont(Font.BOLD, 12.5f));
        btnAddPrimary.addActionListener(e -> onAddRecordClicked());

        gbc.gridy = 1;
        gbc.insets = new Insets(0, 0, 8, 0);
        topBox.add(btnAddPrimary, gbc);

        // İkincil Aksiyon: Fatura & Ekstre Avcısı
        JButton btnHunter = new JButton("⚡ Fatura & Ekstre Avcısı");
        btnHunter.setFont(btnHunter.getFont().deriveFont(Font.BOLD, 12f));
        btnHunter.setToolTipText("Gmail (OAuth), EML, CSV Kredi Kartı Ekstresi veya PDF Fatura/Ekstre tara");
        btnHunter.addActionListener(e -> onScanInvoicesClicked());

        gbc.gridy = 2;
        gbc.insets = new Insets(0, 0, 18, 0);
        topBox.add(btnHunter, gbc);

        // Navigasyon Bölüm Başlığı
        JLabel lblMenuSection = new JLabel("MENÜ & ANALİZLER");
        lblMenuSection.setFont(lblMenuSection.getFont().deriveFont(Font.BOLD, 10.5f));
        lblMenuSection.setBorder(new EmptyBorder(0, 6, 4, 0));

        gbc.gridy = 3;
        gbc.insets = new Insets(0, 0, 4, 0);
        topBox.add(lblMenuSection, gbc);

        styleSidebarNavButton(btnNavOverview, VIEW_OVERVIEW);
        styleSidebarNavButton(btnNavAnalytics, VIEW_ANALYTICS);
        styleSidebarNavButton(btnNavAdvisor, VIEW_ADVISOR);

        gbc.gridy = 4;
        gbc.insets = new Insets(0, 0, 4, 0);
        topBox.add(btnNavOverview, gbc);

        gbc.gridy = 5;
        topBox.add(btnNavAnalytics, gbc);

        gbc.gridy = 6;
        gbc.insets = new Insets(0, 0, 0, 0);
        topBox.add(btnNavAdvisor, gbc);

        // 2. Alt Kısım: Canlı TCMB Kur Kartı + Bütçe / Yedekleme / Tema Araçları
        JPanel bottomBox = new JPanel(new GridBagLayout());
        bottomBox.setOpaque(false);
        GridBagConstraints bGbc = new GridBagConstraints();
        bGbc.gridx = 0;
        bGbc.weightx = 1.0;
        bGbc.fill = GridBagConstraints.HORIZONTAL;

        JPanel fxCard = new JPanel(new BorderLayout(0, 8));

        JPanel fxTop = new JPanel(new BorderLayout(6, 0));
        fxTop.setOpaque(false);
        JLabel lblFxTitle = new JLabel("💱 TCMB Döviz Kurları");
        lblFxTitle.setFont(lblFxTitle.getFont().deriveFont(Font.BOLD, 11.5f));

        JButton btnRefreshFx = new JButton("⟳ Yenile");
        btnRefreshFx.putClientProperty(FlatClientProperties.STYLE, "arc: 8; margin: 2,8,2,8");
        btnRefreshFx.setFont(btnRefreshFx.getFont().deriveFont(Font.PLAIN, 10.5f));
        btnRefreshFx.setToolTipText("TCMB sunucusundan canlı kurları çek");
        btnRefreshFx.addActionListener(e -> onFetchLiveRatesClicked(btnRefreshFx));

        fxTop.add(lblFxTitle, BorderLayout.WEST);
        fxTop.add(btnRefreshFx, BorderLayout.EAST);

        JPanel fxGrid = new JPanel(new GridLayout(3, 1, 0, 4));
        fxGrid.setOpaque(false);

        JLabel lblUsdKey = new JLabel("$  USD (ABD Doları)");
        JLabel lblEurKey = new JLabel("€  EUR (Euro)");
        JLabel lblGbpKey = new JLabel("£  GBP (İngiliz Sterlini)");

        fxGrid.add(createRateRow(lblUsdKey, lblSidebarUsd));
        fxGrid.add(createRateRow(lblEurKey, lblSidebarEur));
        fxGrid.add(createRateRow(lblGbpKey, lblSidebarGbp));

        fxCard.add(fxTop, BorderLayout.NORTH);
        fxCard.add(fxGrid, BorderLayout.CENTER);

        bGbc.gridy = 0;
        bGbc.insets = new Insets(0, 0, 10, 0);
        bottomBox.add(fxCard, bGbc);

        // Bütçe Limiti Butonu
        btnBudgetBadge.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 6,10,6,10");
        btnBudgetBadge.addActionListener(e -> onUpdateBudgetLimitClicked());
        bGbc.gridy = 1;
        bGbc.insets = new Insets(0, 0, 6, 0);
        bottomBox.add(btnBudgetBadge, bGbc);

        // Yedekleme & İçe/Dışa Aktarma Menüsü
        JButton btnBackupMenu = new JButton("📂 Yedekle / İçe Aktar ▾");
        btnBackupMenu.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 6,10,6,10");

        JPopupMenu backupPopup = new JPopupMenu();
        JMenuItem itemExportCsv = new JMenuItem("📤 CSV Raporu Olarak Dışa Aktar (.csv)");
        itemExportCsv.addActionListener(e -> onExportClicked(true));
        JMenuItem itemExportJson = new JMenuItem("📤 JSON Raporu Olarak Dışa Aktar (.json)");
        itemExportJson.addActionListener(e -> onExportClicked(false));
        JMenuItem itemImportCsv = new JMenuItem("📥 CSV Yedeğinden Geri Yükle (.csv)");
        itemImportCsv.addActionListener(e -> onImportClicked(true));
        JMenuItem itemImportJson = new JMenuItem("📥 JSON Yedeğinden Geri Yükle (.json)");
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

        // Tema Değiştirme Butonu
        btnThemeToggle.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 6,10,6,10");
        btnThemeToggle.addActionListener(e -> toggleLookAndFeel());

        bGbc.gridy = 3;
        bGbc.insets = new Insets(0, 0, 0, 0);
        bottomBox.add(btnThemeToggle, bGbc);

        sidebar.add(topBox, BorderLayout.NORTH);
        sidebar.add(bottomBox, BorderLayout.SOUTH);

        themeUpdaters.add(() -> {
            sidebar.putClientProperty(FlatClientProperties.STYLE,
                    "background: " + ThemePalette.toHex(ThemePalette.bgSidebar()));
            sidebar.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 0, 1, ThemePalette.borderColor()),
                    new EmptyBorder(20, 16, 18, 16)
            ));
            lblBrand.setForeground(ThemePalette.textPrimary());
            lblTag.setForeground(ThemePalette.textMuted());
            lblMenuSection.setForeground(ThemePalette.textMuted());
            ThemePalette.styleTintedButton(btnHunter, 12, ThemePalette.info(), "8,12,8,12");
            ThemePalette.styleElevatedCard(fxCard, 14, 12, 14, 12, 14);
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
        btn.addActionListener(e -> switchNavigation(targetView));
    }

    private void switchNavigation(String viewName) {
        this.currentView = viewName;
        contentCardLayout.show(contentCardContainer, viewName);

        String activeStyle = "arc: 10; buttonType: default; font: bold; margin: 8,12,8,12";
        String idleStyle = String.format("arc: 10; background: null; borderWidth: 0; margin: 8,12,8,12; foreground: %s",
                ThemePalette.toHex(ThemePalette.textSecondary()));

        btnNavOverview.putClientProperty(FlatClientProperties.STYLE,
                VIEW_OVERVIEW.equals(viewName) ? activeStyle : idleStyle);
        btnNavAnalytics.putClientProperty(FlatClientProperties.STYLE,
                VIEW_ANALYTICS.equals(viewName) ? activeStyle : idleStyle);
        btnNavAdvisor.putClientProperty(FlatClientProperties.STYLE,
                VIEW_ADVISOR.equals(viewName) ? activeStyle : idleStyle);

        switch (viewName) {
            case VIEW_OVERVIEW -> {
                lblPageTitle.setText("Genel Bakış & Abonelikler");
                lblPageSubtitle.setText("Tüm aboneliklerinizi, dövizli giderlerinizi ve ödeme durumlarını yönetin (Düzenlemek için satıra çift tıklayın).");
            }
            case VIEW_ANALYTICS -> {
                lblPageTitle.setText("Görsel Analitik & Kur Riski");
                lblPageSubtitle.setText("Kategori dağılımı, en yüksek giderler, döviz maruziyeti ve e-posta hesabı bazlı maliyet kırılımı.");
                analyticsChartPanel.refreshCharts();
            }
            case VIEW_ADVISOR -> {
                lblPageTitle.setText("Akıllı Tasarruf Danışmanı & Ödeme Takvimi");
                lblPageSubtitle.setText("Önümüzdeki 30 günün ödeme takvimi, kategori çakışma uyarıları ve tek tıkla yıllık plana geçiş fırsatları.");
                advisorAndCalendarPanel.refreshContent();
            }
        }
    }

    private JPanel createPageHeader() {
        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setOpaque(false);

        JPanel titleBox = new JPanel(new GridLayout(2, 1, 0, 2));
        titleBox.setOpaque(false);
        lblPageTitle.setFont(lblPageTitle.getFont().deriveFont(Font.BOLD, 20f));
        lblPageSubtitle.setFont(lblPageSubtitle.getFont().deriveFont(Font.PLAIN, 12f));
        titleBox.add(lblPageTitle);
        titleBox.add(lblPageSubtitle);

        JPanel rightBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 4));
        rightBox.setOpaque(false);

        btnUpcomingAlertBadge.setFont(btnUpcomingAlertBadge.getFont().deriveFont(Font.BOLD, 11.5f));
        btnUpcomingAlertBadge.setToolTipText("Yaklaşan ödemeleri ve tasarruf fırsatlarını görüntülemek için tıklayın");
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
     * Sayfa 1: Genel Bakış (KPI Şeridi + Filtre Çubuğu + Modern Abonelik Tablosu).
     */
    private JPanel createOverviewPage() {
        JPanel page = new JPanel(new BorderLayout(0, 4));
        page.setOpaque(false);

        page.add(summaryPanel, BorderLayout.NORTH);

        JPanel tableCard = new JPanel(new BorderLayout(0, 12));

        // Araç & Filtre Çubuğu
        JPanel toolbar = new JPanel(new BorderLayout(10, 0));
        toolbar.setOpaque(false);
        toolbar.setBorder(new EmptyBorder(0, 0, 4, 0));

        JPanel filterBox = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filterBox.setOpaque(false);

        txtSearch.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "🔍 Servis adı, e-posta veya satıcı ara...");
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
        cmbCategoryFilter.addItem("Tüm Kategoriler");
        for (Category cat : Category.values()) {
            cmbCategoryFilter.addItem(cat);
        }
        cmbCategoryFilter.addActionListener(e -> refreshTableData());

        cmbStatusFilter.putClientProperty(FlatClientProperties.STYLE, "arc: 10");
        cmbStatusFilter.addActionListener(e -> refreshTableData());

        filterBox.add(txtSearch);
        filterBox.add(cmbCategoryFilter);
        filterBox.add(cmbStatusFilter);

        // Sağ: Bağlamsal Satır İşlemleri
        JPanel actionBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actionBox.setOpaque(false);

        btnEdit.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 5,10,5,10");
        btnEdit.addActionListener(e -> onEditSelectedRecordClicked());

        btnToggleActive.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 5,10,5,10");
        btnToggleActive.addActionListener(e -> onToggleActiveClicked());

        btnQuickAnnual.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 5,10,5,10");
        btnQuickAnnual.setToolTipText("Seçili aylık aboneliği %17 indirimli yıllık plana dönüştürür");
        btnQuickAnnual.addActionListener(e -> onQuickConvertAnnualClicked());

        btnDelete.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 5,10,5,10");
        btnDelete.addActionListener(e -> onDeleteSelectedRecordClicked());

        actionBox.add(btnEdit);
        actionBox.add(btnToggleActive);
        actionBox.add(btnQuickAnnual);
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

        // Çift tıklama ile doğrudan düzenleme penceresini aç
        recordTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && recordTable.getSelectedRow() != -1) {
                    onEditSelectedRecordClicked();
                }
            }
        });

        recordTable.getColumnModel().getColumn(0).setPreferredWidth(68);
        recordTable.getColumnModel().getColumn(0).setMaxWidth(85);
        recordTable.getColumnModel().getColumn(1).setPreferredWidth(185);
        recordTable.getColumnModel().getColumn(2).setPreferredWidth(125);
        recordTable.getColumnModel().getColumn(3).setPreferredWidth(145);
        recordTable.getColumnModel().getColumn(4).setPreferredWidth(105);
        recordTable.getColumnModel().getColumn(5).setPreferredWidth(115);
        recordTable.getColumnModel().getColumn(6).setPreferredWidth(155);
        recordTable.getColumnModel().getColumn(7).setPreferredWidth(175);
        recordTable.getColumnModel().getColumn(8).setPreferredWidth(95);

        DefaultTableCellRenderer secondaryCenterRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                l.setHorizontalAlignment(SwingConstants.CENTER);
                if (!isSelected) {
                    l.setForeground(column == 0 ? ThemePalette.textMuted() : ThemePalette.textSecondary());
                }
                return l;
            }
        };
        for (int col : new int[]{0, 2, 4, 7}) {
            recordTable.getColumnModel().getColumn(col).setCellRenderer(secondaryCenterRenderer);
        }

        DefaultTableCellRenderer boldTitleRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                l.setFont(l.getFont().deriveFont(Font.BOLD, 12.5f));
                l.setBorder(new EmptyBorder(0, 8, 0, 4));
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

        // Sonraki Ödeme Sütunu: 3 günden az kalanları kırmızı, 7 günden az kalanları turuncu vurgular
        recordTable.getColumnModel().getColumn(6).setCellRenderer(new NextPaymentBadgeRenderer());
        recordTable.getColumnModel().getColumn(8).setCellRenderer(new StatusPillRenderer());
    }

    private void updateContextButtonsState() {
        int selectedRow = recordTable.getSelectedRow();
        boolean hasSelection = selectedRow != -1;
        btnEdit.setEnabled(hasSelection);
        btnToggleActive.setEnabled(hasSelection);
        btnDelete.setEnabled(hasSelection);

        boolean isMonthlyActive = false;
        if (hasSelection) {
            int modelIdx = recordTable.convertRowIndexToModel(selectedRow);
            FinancialRecord rec = tableModel.getRecordAt(modelIdx);
            isMonthlyActive = (rec instanceof MonthlySubscription m) && m.isActive();
        }
        btnQuickAnnual.setEnabled(isMonthlyActive);
    }

    private JPanel createStatusBar() {
        JPanel statusPanel = new JPanel(new BorderLayout());
        statusPanel.setOpaque(false);
        statusPanel.setBorder(new EmptyBorder(4, 2, 0, 2));

        lblStatusBar.setFont(lblStatusBar.getFont().deriveFont(Font.PLAIN, 11.5f));
        lblStatusBar.setText("Hazır • Veritabanı: "
                + (sqliteActive ? "SQLite (subguard.db)" : "Yerel Bellek")
                + " • Kur Kaynağı: " + rateProvider.getProviderName());

        statusPanel.add(lblStatusBar, BorderLayout.WEST);
        themeUpdaters.add(() -> lblStatusBar.setForeground(ThemePalette.textMuted()));
        return statusPanel;
    }

    private void applyThemeStyles() {
        for (Runnable r : themeUpdaters) {
            r.run();
        }
        switchNavigation(currentView);
        updateLiveBadges();
    }

    private void updateLiveBadges() {
        lblSidebarUsd.setText(String.format("%.2f ₺", rateProvider.getRateToTRY(Currency.USD)));
        lblSidebarEur.setText(String.format("%.2f ₺", rateProvider.getRateToTRY(Currency.EUR)));
        lblSidebarGbp.setText(String.format("%.2f ₺", rateProvider.getRateToTRY(Currency.GBP)));

        btnBudgetBadge.setText(String.format("🎯 Bütçe Limiti: %.0f ₺", budgetService.getMonthlyBudgetLimitTRY()));
        btnThemeToggle.setText(darkThemeActive ? "☀️ Aydınlık Mod" : "🌙 Karanlık Mod");

        List<Subscription> upcoming7 = budgetService.getUpcomingSubscriptions(LocalDate.now(), 7);
        int count = upcoming7.size();
        btnUpcomingAlertBadge.setText(count > 0
                ? "🔔 " + count + " Yaklaşan Ödeme (7 Gün)"
                : "🔔 Yaklaşan Ödeme Yok");
        if (count > 0) {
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
        updateContextButtonsState();
        updateLiveBadges();
    }

    private void onAddRecordClicked() {
        RecordFormDialog dialog = new RecordFormDialog(this, null);
        dialog.setVisible(true);
        FinancialRecord newRecord = dialog.getResultRecord();
        if (newRecord != null) {
            budgetService.addRecord(newRecord);
            refreshTableData();
            try {
                budgetService.verifyBudgetCompliance();
            } catch (BudgetExceededException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Bütçe Uyarısı", JOptionPane.WARNING_MESSAGE);
            }
        }
    }

    private void onEditSelectedRecordClicked() {
        int selectedRow = recordTable.getSelectedRow();
        if (selectedRow == -1) return;

        int modelIndex = recordTable.convertRowIndexToModel(selectedRow);
        FinancialRecord selectedRecord = tableModel.getRecordAt(modelIndex);
        if (selectedRecord == null) return;

        RecordFormDialog dialog = new RecordFormDialog(this, selectedRecord);
        dialog.setVisible(true);
        FinancialRecord updatedRecord = dialog.getResultRecord();
        if (updatedRecord != null) {
            budgetService.updateRecord(updatedRecord);
            refreshTableData();
            try {
                budgetService.verifyBudgetCompliance();
            } catch (BudgetExceededException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Bütçe Uyarısı", JOptionPane.WARNING_MESSAGE);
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
        } else {
            JOptionPane.showMessageDialog(this, "Tek seferlik harcamaların aktiflik durumu değiştirilemez.", "Bilgi", JOptionPane.INFORMATION_MESSAGE);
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
                "'" + selectedRecord.getTitle() + "' kaydını kalıcı olarak silmek istiyor musunuz?",
                "Kaydı Sil", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);

        if (confirm == JOptionPane.YES_OPTION) {
            budgetService.removeRecord(selectedRecord.getId());
            refreshTableData();
        }
    }

    private void onUpdateBudgetLimitClicked() {
        String currentLimit = budgetService.getMonthlyBudgetLimitTRY().toPlainString();
        String input = JOptionPane.showInputDialog(this,
                "Yeni aylık bütçe limitinizi girin (TL):", currentLimit);

        if (input != null && !input.isBlank()) {
            try {
                BigDecimal newLimit = new BigDecimal(input.trim().replace(",", "."));
                budgetService.setMonthlyBudgetLimitTRY(newLimit);
                AppConfigManager.getInstance().setSavedMonthlyBudgetLimit(newLimit);
                updateLiveBadges();
            } catch (NumberFormatException | InvalidAmountException ex) {
                JOptionPane.showMessageDialog(this,
                        "Lütfen geçerli pozitif bir bütçe tutarı girin.", "Geçersiz Tutar", JOptionPane.ERROR_MESSAGE);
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
                        lblStatusBar.setText("TCMB günlük kurları güncellendi ve önbelleğe kaydedildi: " + rateProvider.getProviderName());
                    } else {
                        lblStatusBar.setText("TCMB servisine ulaşılamadı, önbellekteki/yedek kur stratejisi kullanılıyor.");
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
                budgetService.addRecord(suggestion.toFinancialRecord());
                added++;
            } catch (RuntimeException ex) {
                errors.append("• ").append(suggestion.serviceName()).append(": ").append(ex.getMessage()).append('\n');
            }
        }
        if (added > 0 || errors.length() > 0) {
            refreshTableData();
            lblStatusBar.setText("Fatura & Ekstre Avcısı: " + added + " yeni kayıt eklendi.");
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

    /**
     * Windows Bildirim Tepsisi (SystemTray) üzerinden yaklaşan ödemeleri bildirir.
     */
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
            AppConfigManager.getInstance().setSavedMonthlyBudgetLimit(budgetService.getMonthlyBudgetLimitTRY());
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
            summaryPanel.applyThemeStyles();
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
                GradientPaint gp = new GradientPaint(0, 0, ThemePalette.primary(), w, h, ThemePalette.info());
                g2.setPaint(gp);
                g2.fill(new RoundRectangle2D.Double(0, 0, w, h, 10, 10));
                g2.setColor(Color.WHITE);
                g2.setFont(getFont().deriveFont(Font.BOLD, 16f));
                FontMetrics fm = g2.getFontMetrics();
                String s = "S";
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
        lblStatusBar.setText("Eklendi: " + record.getTitle() + " • Yeni Aylık Toplam: " + newMonthlyTotalInTRY + " ₺");
    }

    @Override
    public void onRecordRemoved(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        lblStatusBar.setText("Silindi: " + record.getTitle() + " • Yeni Aylık Toplam: " + newMonthlyTotalInTRY + " ₺");
    }

    @Override
    public void onRecordUpdated(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        lblStatusBar.setText("Güncellendi: " + record.getTitle() + " • Aylık Toplam: " + newMonthlyTotalInTRY + " ₺");
    }

    @Override
    public void onBudgetLimitChanged(BigDecimal newLimitInTRY, BigDecimal currentMonthlyTotalInTRY) {
        lblStatusBar.setText("Bütçe limiti güncellendi: " + newLimitInTRY + " ₺");
    }

    @Override
    public void onExchangeRatesUpdated(BigDecimal currentMonthlyTotalInTRY) {
        lblStatusBar.setText("Döviz kurları güncellendi • Aylık Toplam: " + currentMonthlyTotalInTRY + " ₺");
    }

    @Override
    public void onBudgetExceeded(BudgetExceededException exception) {
        lblStatusBar.setText("⚠ BÜTÇE AŞIMI: " + exception.getMessage());
    }

    /**
     * Kategori sütunu için yuvarlatılmış renkli hap rozeti (Pill Badge) çizen renderer.
     */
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

    /**
     * Sonraki Ödeme sütununda yaklaşan tahsilatları aciliyet rengine göre vurgulayan renderer.
     */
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

    /**
     * Durum sütunu için noktalı rozet renderer'ı (● Aktif / ○ Pasif / ◆ Tek Seferlik).
     */
    private static class StatusPillRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus, int row, int column) {
            String raw = value == null ? "" : value.toString();
            String display = switch (raw) {
                case "Aktif" -> "● Aktif";
                case "Pasif" -> "○ Pasif";
                default -> "◆ " + raw;
            };
            JLabel label = (JLabel) super.getTableCellRendererComponent(table, display, isSelected, hasFocus, row, column);
            label.setHorizontalAlignment(SwingConstants.CENTER);
            label.setFont(label.getFont().deriveFont(Font.BOLD, 11.5f));

            if (!isSelected) {
                if ("Aktif".equals(raw)) {
                    label.setForeground(ThemePalette.success());
                } else if ("Pasif".equals(raw)) {
                    label.setForeground(ThemePalette.textMuted());
                } else {
                    label.setForeground(ThemePalette.info());
                }
            }
            return label;
        }
    }
}
