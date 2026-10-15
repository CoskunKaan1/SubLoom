package tr.edu.marmara.blm2005.subguard.ui;

import tr.edu.marmara.blm2005.subguard.exception.BudgetExceededException;
import tr.edu.marmara.blm2005.subguard.exception.InvalidAmountException;
import tr.edu.marmara.blm2005.subguard.model.Category;
import tr.edu.marmara.blm2005.subguard.model.Currency;
import tr.edu.marmara.blm2005.subguard.model.FinancialRecord;
import tr.edu.marmara.blm2005.subguard.model.Subscription;
import tr.edu.marmara.blm2005.subguard.pattern.observer.BudgetObserver;
import tr.edu.marmara.blm2005.subguard.pattern.singleton.AppConfigManager;
import tr.edu.marmara.blm2005.subguard.pattern.strategy.TcmbLiveExchangeRateProvider;
import tr.edu.marmara.blm2005.subguard.scanner.DetectedSubscription;
import tr.edu.marmara.blm2005.subguard.service.BudgetAnalysisService;
import tr.edu.marmara.blm2005.subguard.service.ReportExportService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.math.BigDecimal;
import java.util.List;

/**
 * SubGuard Masaüstü Uygulamasının Ana Penceresi (Adım 1 - Adım 4 Tam Sürüm).
 * Sekmeli yapı (Abonelik Tablosu + Görsel Analitik Grafikler), TCMB Canlı Kur Güncelleme,
 * Hazır Servis Şablonu Kataloğu ve CSV/JSON Rapor Dışa Aktarma özelliklerini içerir.
 */
public class MainFrame extends JFrame implements BudgetObserver {

    private final BudgetAnalysisService budgetService;
    private final TcmbLiveExchangeRateProvider rateProvider;
    private final ReportExportService exportService = new ReportExportService();
    private final boolean sqliteActive;

    private final DashboardSummaryPanel dashboardPanel;
    private final FinancialRecordTableModel tableModel;
    private final JTable recordTable;
    private final AnalyticsChartPanel analyticsChartPanel;

    private final JLabel lblSubtitleRates = new JLabel();
    private final JTextField txtSearch = new JTextField(16);
    private final JComboBox<Object> cmbCategoryFilter = new JComboBox<>();
    private final JLabel lblStatusBar = new JLabel();

    private boolean darkThemeActive;

    public MainFrame(BudgetAnalysisService budgetService,
                     TcmbLiveExchangeRateProvider rateProvider,
                     boolean sqliteActive) {
        super("SubGuard — Abonelik ve Kişisel Bütçe Analizcisi (BLM2005 - Adım 4)");
        this.budgetService = budgetService;
        this.rateProvider = rateProvider;
        this.sqliteActive = sqliteActive;
        this.darkThemeActive = AppConfigManager.getInstance().isDarkThemePreferred();

        this.dashboardPanel = new DashboardSummaryPanel(budgetService);
        this.tableModel = new FinancialRecordTableModel(budgetService);
        this.recordTable = new JTable(tableModel);
        this.analyticsChartPanel = new AnalyticsChartPanel(budgetService);

        // Observer kayıtları
        this.budgetService.addObserver(dashboardPanel);
        this.budgetService.addObserver(analyticsChartPanel);
        this.budgetService.addObserver(this);

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1180, 720));
        setLayout(new BorderLayout(0, 0));

        add(createTopHeaderBar(), BorderLayout.NORTH);

        JPanel centerContainer = new JPanel(new BorderLayout(0, 8));
        centerContainer.add(dashboardPanel, BorderLayout.NORTH);

        JTabbedPane tabbedPane = new JTabbedPane();
        tabbedPane.setBorder(new EmptyBorder(0, 12, 6, 12));
        tabbedPane.addTab("Abonelik ve Harcama Yönetimi (CRUD & Katalog)", createTableSectionPanel());
        tabbedPane.addTab("Görsel Analitik ve Kategori Grafikleri (Graphics2D)", analyticsChartPanel);

        centerContainer.add(tabbedPane, BorderLayout.CENTER);
        add(centerContainer, BorderLayout.CENTER);

        add(createStatusBar(), BorderLayout.SOUTH);

        updateHeaderRatesLabel();
        refreshTableData();
        lblStatusBar.setText("Hazır | Veritabanı: "
                + (sqliteActive ? "SQLite (AppData/Local/SubGuard/subguard.db)" : "Yerel Dosya Yedekli")
                + " | Kur: " + rateProvider.getProviderName());

        pack();
        setLocationRelativeTo(null);
    }

    private JPanel createTopHeaderBar() {
        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setBorder(new EmptyBorder(12, 18, 8, 18));

        JPanel titleBox = new JPanel(new GridLayout(2, 1, 0, 2));
        JLabel lblTitle = new JLabel("SubGuard — Abonelik ve Kişisel Bütçe Analizcisi");
        lblTitle.setFont(lblTitle.getFont().deriveFont(Font.BOLD, 18f));
        lblSubtitleRates.setFont(lblSubtitleRates.getFont().deriveFont(Font.PLAIN, 12f));
        titleBox.add(lblTitle);
        titleBox.add(lblSubtitleRates);

        JPanel rightActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));

        JButton btnLiveRates = new JButton("TCMB Canlı Kur Çek");
        btnLiveRates.setToolTipText("Merkez Bankası (today.xml) üzerinden güncel USD, EUR ve GBP kurlarını çeker");
        btnLiveRates.addActionListener(e -> onFetchLiveRatesClicked(btnLiveRates));

        JButton btnSetLimit = new JButton("Bütçe Limiti (" + budgetService.getMonthlyBudgetLimitTRY() + " ₺)");
        btnSetLimit.addActionListener(e -> {
            onUpdateBudgetLimitClicked();
            btnSetLimit.setText("Bütçe Limiti (" + budgetService.getMonthlyBudgetLimitTRY() + " ₺)");
        });

        JButton btnToggleTheme = new JButton("Aydınlık / Karanlık Tema");
        btnToggleTheme.addActionListener(e -> toggleLookAndFeel());

        rightActions.add(btnLiveRates);
        rightActions.add(btnSetLimit);
        rightActions.add(btnToggleTheme);

        header.add(titleBox, BorderLayout.WEST);
        header.add(rightActions, BorderLayout.EAST);
        return header;
    }

    private void updateHeaderRatesLabel() {
        lblSubtitleRates.setText(String.format(
                "BLM2005 OOP Projesi • Kur Stratejisi: %s | 1$ = %.2f ₺ | 1€ = %.2f ₺ | 1£ = %.2f ₺",
                rateProvider.getProviderName(),
                rateProvider.getRateToTRY(Currency.USD),
                rateProvider.getRateToTRY(Currency.EUR),
                rateProvider.getRateToTRY(Currency.GBP)
        ));
    }

    private JPanel createTableSectionPanel() {
        JPanel section = new JPanel(new BorderLayout(0, 8));
        section.setBorder(new EmptyBorder(8, 8, 8, 8));

        JPanel toolbar = new JPanel(new BorderLayout(10, 0));

        JPanel filterPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filterPanel.add(new JLabel("Ara (Ad / E-Posta):"));
        txtSearch.setToolTipText("Servis adına veya e-posta hesabına göre anlık filtrele");
        txtSearch.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                refreshTableData();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                refreshTableData();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                refreshTableData();
            }
        });
        filterPanel.add(txtSearch);

        filterPanel.add(new JLabel("Kategori:"));
        cmbCategoryFilter.addItem("Tüm Kategoriler");
        for (Category cat : Category.values()) {
            cmbCategoryFilter.addItem(cat);
        }
        cmbCategoryFilter.addActionListener(e -> refreshTableData());
        filterPanel.add(cmbCategoryFilter);

        JPanel crudButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        JButton btnAdd = new JButton("+ Yeni Ekle (Katalog)");
        btnAdd.setFont(btnAdd.getFont().deriveFont(Font.BOLD));
        btnAdd.addActionListener(e -> onAddRecordClicked());

        JButton btnEdit = new JButton("Düzenle");
        btnEdit.addActionListener(e -> onEditSelectedRecordClicked());

        JButton btnToggleActive = new JButton("Aktif / Pasif");
        btnToggleActive.addActionListener(e -> onToggleActiveClicked());

        JButton btnDelete = new JButton("Sil");
        btnDelete.addActionListener(e -> onDeleteSelectedRecordClicked());

        JButton btnExportCsv = new JButton("CSV İndir");
        btnExportCsv.addActionListener(e -> onExportClicked(true));

        JButton btnExportJson = new JButton("JSON İndir");
        btnExportJson.addActionListener(e -> onExportClicked(false));

        JButton btnScanInvoices = new JButton("Fatura Avcısı (E-posta)");
        btnScanInvoices.setToolTipText("Gmail (OAuth) veya .eml dosyalarından abonelikleri otomatik tespit et");
        btnScanInvoices.addActionListener(e -> onScanInvoicesClicked());

        crudButtons.add(btnAdd);
        crudButtons.add(btnScanInvoices);
        crudButtons.add(btnEdit);
        crudButtons.add(btnToggleActive);
        crudButtons.add(btnDelete);
        crudButtons.add(btnExportCsv);
        crudButtons.add(btnExportJson);

        toolbar.add(filterPanel, BorderLayout.WEST);
        toolbar.add(crudButtons, BorderLayout.EAST);

        recordTable.setRowHeight(30);
        recordTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        recordTable.setAutoCreateRowSorter(true);
        recordTable.getTableHeader().setFont(recordTable.getTableHeader().getFont().deriveFont(Font.BOLD, 12f));

        DefaultTableCellRenderer rightRenderer = new DefaultTableCellRenderer();
        rightRenderer.setHorizontalAlignment(SwingConstants.RIGHT);
        recordTable.getColumnModel().getColumn(4).setCellRenderer(rightRenderer);
        recordTable.getColumnModel().getColumn(5).setCellRenderer(rightRenderer);

        recordTable.getColumnModel().getColumn(0).setPreferredWidth(70);
        recordTable.getColumnModel().getColumn(1).setPreferredWidth(185);
        recordTable.getColumnModel().getColumn(2).setPreferredWidth(130);
        recordTable.getColumnModel().getColumn(3).setPreferredWidth(140);
        recordTable.getColumnModel().getColumn(4).setPreferredWidth(100);
        recordTable.getColumnModel().getColumn(5).setPreferredWidth(110);
        recordTable.getColumnModel().getColumn(6).setPreferredWidth(145);
        recordTable.getColumnModel().getColumn(7).setPreferredWidth(175);
        recordTable.getColumnModel().getColumn(8).setPreferredWidth(85);

        recordTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && recordTable.getSelectedRow() != -1) {
                    onEditSelectedRecordClicked();
                }
            }
        });

        JScrollPane scrollPane = new JScrollPane(recordTable);
        section.add(toolbar, BorderLayout.NORTH);
        section.add(scrollPane, BorderLayout.CENTER);
        return section;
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
            lblStatusBar.setText("Fatura Avcısı: " + added + " yeni kayıt eklendi.");
            if (errors.length() > 0) {
                JOptionPane.showMessageDialog(this, errors.toString(), "Bazı kayıtlar eklenemedi",
                        JOptionPane.WARNING_MESSAGE);
            }
        }
    }

    private JPanel createStatusBar() {
        JPanel statusPanel = new JPanel(new BorderLayout());
        statusPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(128, 128, 128, 60)),
                new EmptyBorder(6, 16, 6, 16)
        ));
        lblStatusBar.setFont(lblStatusBar.getFont().deriveFont(Font.PLAIN, 12f));
        statusPanel.add(lblStatusBar, BorderLayout.WEST);
        return statusPanel;
    }

    private void refreshTableData() {
        String query = txtSearch.getText();
        Object selectedCat = cmbCategoryFilter.getSelectedItem();
        Category categoryFilter = (selectedCat instanceof Category cat) ? cat : null;

        List<FinancialRecord> filtered = budgetService.searchRecords(query, categoryFilter);
        tableModel.setRecords(filtered);
    }

    private FinancialRecord getSelectedRecord() {
        int viewRow = recordTable.getSelectedRow();
        if (viewRow == -1) {
            JOptionPane.showMessageDialog(this, "Lütfen önce tablodan bir kayıt seçin.",
                    "Seçim Yapılmadı", JOptionPane.WARNING_MESSAGE);
            return null;
        }
        int modelRow = recordTable.convertRowIndexToModel(viewRow);
        return tableModel.getRecordAt(modelRow);
    }

    private void onAddRecordClicked() {
        RecordFormDialog dialog = new RecordFormDialog(this, null);
        dialog.setVisible(true);
        FinancialRecord created = dialog.getResultRecord();
        if (created != null) {
            budgetService.addRecord(created);
            refreshTableData();
        }
    }

    private void onEditSelectedRecordClicked() {
        FinancialRecord selected = getSelectedRecord();
        if (selected == null) {
            return;
        }
        RecordFormDialog dialog = new RecordFormDialog(this, selected);
        dialog.setVisible(true);
        if (dialog.getResultRecord() != null) {
            budgetService.updateRecord(selected);
            refreshTableData();
        }
    }

    private void onToggleActiveClicked() {
        FinancialRecord selected = getSelectedRecord();
        if (selected == null) {
            return;
        }
        if (selected instanceof Subscription sub) {
            sub.setActive(!sub.isActive());
            budgetService.updateRecord(sub);
            refreshTableData();
        } else {
            JOptionPane.showMessageDialog(this,
                    "Yalnızca düzenli abonelikler aktif/pasif yapılabilir.",
                    "Bilgi", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private void onDeleteSelectedRecordClicked() {
        FinancialRecord selected = getSelectedRecord();
        if (selected == null) {
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "\"" + selected.getTitle() + "\" kaydını kalıcı olarak silmek istediğinize emin misiniz?",
                "Silme Onayı",
                JOptionPane.YES_NO_OPTION
        );
        if (confirm == JOptionPane.YES_OPTION) {
            budgetService.removeRecord(selected.getId());
            refreshTableData();
        }
    }

    private void onUpdateBudgetLimitClicked() {
        String input = JOptionPane.showInputDialog(
                this,
                "Yeni aylık bütçe limitini (₺) girin:",
                budgetService.getMonthlyBudgetLimitTRY().toPlainString()
        );
        if (input != null && !input.isBlank()) {
            try {
                BigDecimal newLimit = new BigDecimal(input.trim().replace(",", "."));
                budgetService.setMonthlyBudgetLimitTRY(newLimit);
                AppConfigManager.getInstance().setSavedMonthlyBudgetLimit(newLimit);
            } catch (NumberFormatException | InvalidAmountException ex) {
                JOptionPane.showMessageDialog(this,
                        "Geçersiz bütçe limiti: " + ex.getMessage(),
                        "Hata", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void onFetchLiveRatesClicked(JButton sourceButton) {
        sourceButton.setEnabled(false);
        sourceButton.setText("TCMB Bağlanıyor...");

        SwingWorker<Boolean, Void> worker = new SwingWorker<>() {
            @Override
            protected Boolean doInBackground() {
                return rateProvider.refreshRatesFromTcmb();
            }

            @Override
            protected void done() {
                sourceButton.setEnabled(true);
                sourceButton.setText("TCMB Canlı Kur Çek");
                try {
                    boolean success = get();
                    updateHeaderRatesLabel();
                    budgetService.notifyExchangeRatesUpdated();
                    refreshTableData();
                    if (success) {
                        JOptionPane.showMessageDialog(MainFrame.this,
                                String.format("TCMB Günlük Kurları başarıyla güncellendi!\n1$ = %.2f ₺ | 1€ = %.2f ₺ | 1£ = %.2f ₺",
                                        rateProvider.getRateToTRY(Currency.USD),
                                        rateProvider.getRateToTRY(Currency.EUR),
                                        rateProvider.getRateToTRY(Currency.GBP)),
                                "Canlı Kur Güncellendi",
                                JOptionPane.INFORMATION_MESSAGE);
                    } else {
                        JOptionPane.showMessageDialog(MainFrame.this,
                                "TCMB servisine şu an ulaşılamadı, çevrimdışı yedek kur stratejisi kullanılıyor.",
                                "Çevrimdışı Kur Modu",
                                JOptionPane.WARNING_MESSAGE);
                    }
                } catch (Exception ex) {
                    lblStatusBar.setText("Kur güncelleme hatası: " + ex.getMessage());
                }
            }
        };
        worker.execute();
    }

    private void onExportClicked(boolean asCsv) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(asCsv ? "CSV Raporu Olarak Kaydet" : "JSON Raporu Olarak Kaydet");
        chooser.setSelectedFile(new File(asCsv ? "subguard_rapor.csv" : "subguard_rapor.json"));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            try {
                if (asCsv) {
                    exportService.exportToCsv(budgetService.getAllRecords(), rateProvider, file.toPath());
                } else {
                    exportService.exportToJson(budgetService.getAllRecords(), rateProvider, file.toPath());
                }
                lblStatusBar.setText("Rapor başarıyla dışa aktarıldı: " + file.getAbsolutePath());
                JOptionPane.showMessageDialog(this,
                        "Rapor başarıyla kaydedildi:\n" + file.getAbsolutePath(),
                        "Dışa Aktarma Başarılı",
                        JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this,
                        "Dışa aktarma hatası: " + ex.getMessage(),
                        "Hata", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void toggleLookAndFeel() {
        darkThemeActive = !darkThemeActive;
        AppConfigManager.getInstance().setDarkThemePreferred(darkThemeActive);
        applyTheme(darkThemeActive);
        SwingUtilities.updateComponentTreeUI(this);
        analyticsChartPanel.refreshCharts();
    }

    public static void applyTheme(boolean dark) {
        try {
            String flatClassName = dark
                    ? "com.formdev.flatlaf.FlatDarkLaf"
                    : "com.formdev.flatlaf.FlatLightLaf";
            UIManager.setLookAndFeel(flatClassName);
        } catch (Exception ex) {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public void onRecordAdded(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        lblStatusBar.setText(String.format("Observer Bildirimi: '%s' veritabanına kaydedildi | Güncel Aylık Toplam: %.2f ₺",
                record.getTitle(), newMonthlyTotalInTRY));
    }

    @Override
    public void onRecordRemoved(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        lblStatusBar.setText(String.format("Observer Bildirimi: '%s' silindi | Güncel Aylık Toplam: %.2f ₺",
                record.getTitle(), newMonthlyTotalInTRY));
    }

    @Override
    public void onRecordUpdated(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        lblStatusBar.setText(String.format("Observer Bildirimi: '%s' güncellendi | Güncel Aylık Toplam: %.2f ₺",
                record.getTitle(), newMonthlyTotalInTRY));
    }

    @Override
    public void onBudgetLimitChanged(BigDecimal newLimitInTRY, BigDecimal currentMonthlyTotalInTRY) {
        lblStatusBar.setText(String.format("Observer Bildirimi: Aylık bütçe limiti %.2f ₺ olarak kaydedildi.",
                newLimitInTRY));
    }

    @Override
    public void onExchangeRatesUpdated(BigDecimal currentMonthlyTotalInTRY) {
        lblStatusBar.setText(String.format("Observer Bildirimi: TCMB döviz kurları güncellendi | Yeni Aylık Toplam: %.2f ₺",
                currentMonthlyTotalInTRY));
    }

    @Override
    public void onBudgetExceeded(BudgetExceededException exception) {
        lblStatusBar.setText("UYARI (BudgetObserver): " + exception.getMessage());
    }
}
