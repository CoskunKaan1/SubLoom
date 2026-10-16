package com.subguard.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.subguard.model.BillingCycle;
import com.subguard.model.Category;
import com.subguard.model.Currency;
import com.subguard.model.FinancialRecord;
import com.subguard.model.Subscription;
import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.scanner.*;
import com.subguard.util.I18n;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Modern "Fatura ve Ekstre Tara" Penceresi:
 * Kullanıcı 5 farklı tarama stratejisinden birini seçer:
 * (Google Gmail OAuth / Demo EML / Yerel EML Klasörü / Demo CSV / Banka Ekstresi CSV / Demo PDF / PDF Fatura-Ekstre),
 * bulunan önerilerin tutar, birim, periyot veya kategorisini tabloda doğrudan düzenleyebilir
 * ve onay kutularıyla işaretleyip tek tıkla bütçeye ekler.
 */
public class InvoiceScanDialog extends JDialog {

    private final List<FinancialRecord> existingRecords;
    private final SuggestionTableModel tableModel = new SuggestionTableModel();
    private final JLabel lblStatus = new JLabel(
            "Bir tarama kaynağı seçin. Tablodaki Servis Adı, Tutar, Birim, Periyot ve Kategori hücrelerine çift tıklayarak düzenleyebilirsiniz.");
    private final List<JButton> scanButtons = new ArrayList<>();
    private final List<DetectedSubscription> accepted = new ArrayList<>();

    public InvoiceScanDialog(Frame owner, List<FinancialRecord> existingRecords) {
        super(owner, I18n.trEn(
                "Fatura & Ekstre Tara — Otomatik Abonelik Tespiti (Gmail / EML / CSV / PDF)",
                "Scan Invoices & Statements — Auto Subscription Detection (Gmail / EML / CSV / PDF)"), true);
        this.existingRecords = existingRecords;
        setLayout(new BorderLayout(12, 12));
        ((JComponent) getContentPane()).setBorder(new EmptyBorder(16, 18, 16, 18));

        Path appData = AppConfigManager.getInstance().getAppDataDir();

        // Üst Kısım: Kaynak Seçim Kartı
        JPanel topCard = new JPanel(new BorderLayout(8, 8));
        ThemePalette.styleCard(topCard, 14, 10, 14, 10, 14);

        JPanel sources = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        sources.setOpaque(false);

        JLabel lblSource = new JLabel("Tarama Kaynağı:");
        lblSource.setFont(lblSource.getFont().deriveFont(Font.BOLD, 12f));
        lblSource.setForeground(ThemePalette.textPrimary());
        sources.add(lblSource);

        addScanButton(sources, "Gmail (OAuth)",
                "Tarayıcıda Google onay ekranı açılır (salt-okunur izin)",
                () -> new GoogleOAuthGmailScanner(appData, 50));

        addScanButton(sources, "Demo EML",
                "Uygulamaya gömülü 6 örnek .eml faturasını tarar — internet gerekmez",
                () -> new LocalEmlFileScanner(
                        LocalEmlFileScanner.extractBundledDemoInvoices(appData.resolve("demo_faturalar"))));

        addScanButton(sources, "EML Klasörü...",
                "Bilgisayarınızdaki .eml dosyalarının bulunduğu klasörü tarar",
                () -> {
                    JFileChooser fc = new JFileChooser();
                    fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
                    if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return null;
                    return new LocalEmlFileScanner(fc.getSelectedFile().toPath());
                });

        addScanButton(sources, "Demo CSV Ekstre",
                "Uygulamaya gömülü örnek kredi kartı ekstresini (.csv) tarar ve market/akaryakıt harcamalarını eleyip abonelikleri bulur",
                () -> new CsvBankStatementScanner(
                        CsvBankStatementScanner.extractBundledDemoCsv(appData.resolve("demo_faturalar"))));

        addScanButton(sources, "CSV Ekstre Seç...",
                "Bilgisayarınızdaki kredi kartı/banka ekstresi (.csv) dosyasını tarar",
                () -> {
                    JFileChooser fc = new JFileChooser();
                    fc.setFileFilter(new FileNameExtensionFilter("CSV Banka Ekstresi (*.csv)", "csv"));
                    if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return null;
                    return new CsvBankStatementScanner(fc.getSelectedFile().toPath());
                });

        addScanButton(sources, "Demo PDF Ekstre",
                "Uygulamaya gömülü örnek PDF banka ekstresi / e-fatura belgesini tarar",
                () -> new PdfInvoiceScanner(
                        PdfInvoiceScanner.createBundledDemoPdf(appData.resolve("demo_faturalar"))));

        addScanButton(sources, "PDF Fatura/Ekstre Seç...",
                "Bilgisayarınızdaki .pdf formatlı e-fatura veya kredi kartı ekstresini tarar",
                () -> {
                    JFileChooser fc = new JFileChooser();
                    fc.setFileFilter(new FileNameExtensionFilter("PDF Fatura / Ekstre (*.pdf)", "pdf"));
                    if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return null;
                    return new PdfInvoiceScanner(fc.getSelectedFile().toPath());
                });

        JButton btnSignOut = new JButton("Google Çıkış");
        btnSignOut.putClientProperty(FlatClientProperties.STYLE, "arc: 10");
        btnSignOut.setToolTipText("Kayıtlı Google token'ını siler; sonraki taramada farklı hesap seçebilirsiniz");
        btnSignOut.addActionListener(e -> {
            try {
                new GoogleOAuthGmailScanner(appData, 1).signOut();
                lblStatus.setText("Google oturumu başarıyla kapatıldı.");
            } catch (Exception ex) {
                lblStatus.setText("Çıkış yapılamadı: " + ex.getMessage());
            }
        });
        sources.add(btnSignOut);
        topCard.add(sources, BorderLayout.CENTER);

        // Tablo Tasarımı
        JTable table = new JTable(tableModel);
        table.setRowHeight(36);
        table.setShowVerticalLines(false);
        table.setBackground(ThemePalette.bgCard());
        table.setForeground(ThemePalette.textPrimary());
        table.setGridColor(ThemePalette.borderColor());
        table.setSelectionBackground(ThemePalette.selectionBg());
        table.setSelectionForeground(ThemePalette.selectionFg());
        table.getTableHeader().setBackground(ThemePalette.bgElevated());
        table.getTableHeader().setForeground(ThemePalette.textSecondary());
        table.getTableHeader().setFont(table.getTableHeader().getFont().deriveFont(Font.BOLD, 12f));

        table.getColumnModel().getColumn(0).setMaxWidth(50);
        table.getColumnModel().getColumn(1).setPreferredWidth(165);
        table.getColumnModel().getColumn(2).setPreferredWidth(85);
        table.getColumnModel().getColumn(3).setPreferredWidth(75);
        table.getColumnModel().getColumn(4).setPreferredWidth(120);
        table.getColumnModel().getColumn(5).setPreferredWidth(150);
        table.getColumnModel().getColumn(6).setPreferredWidth(190);
        table.getColumnModel().getColumn(7).setPreferredWidth(210);

        DefaultTableCellRenderer boldServiceRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                l.setFont(l.getFont().deriveFont(Font.BOLD, 12f));
                if (!isSelected) {
                    l.setForeground(ThemePalette.textPrimary());
                }
                return l;
            }
        };
        table.getColumnModel().getColumn(1).setCellRenderer(boldServiceRenderer);

        // Hücre içi açılır menü (ComboBox) düzenleyicileri
        table.getColumnModel().getColumn(3).setCellEditor(new DefaultCellEditor(new JComboBox<>(Currency.values())));
        table.getColumnModel().getColumn(4).setCellEditor(new DefaultCellEditor(new JComboBox<>(BillingCycle.values())));
        table.getColumnModel().getColumn(5).setCellEditor(new DefaultCellEditor(new JComboBox<>(Category.values())));

        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.getViewport().setBackground(ThemePalette.bgCard());
        ThemePalette.styleCard(scrollPane, 12, 1, 1, 1, 1);

        // Alt Bar
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBorder(new EmptyBorder(6, 0, 0, 0));

        lblStatus.setFont(lblStatus.getFont().deriveFont(Font.PLAIN, 12f));
        lblStatus.setForeground(ThemePalette.textMuted());
        bottom.add(lblStatus, BorderLayout.WEST);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton btnCancel = new JButton("Kapat");
        btnCancel.putClientProperty(FlatClientProperties.STYLE, "arc: 10");
        btnCancel.addActionListener(e -> dispose());

        JButton btnAdd = new JButton("+ Seçilenleri Bütçeye Ekle");
        btnAdd.putClientProperty(FlatClientProperties.STYLE, "arc: 10; buttonType: default");
        btnAdd.setFont(btnAdd.getFont().deriveFont(Font.BOLD));
        btnAdd.addActionListener(e -> {
            if (table.isEditing()) {
                table.getCellEditor().stopCellEditing();
            }
            accepted.clear();
            accepted.addAll(tableModel.getSelected());
            if (accepted.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Eklenecek öneri seçilmedi.", "Bilgi",
                        JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            dispose();
        });

        btns.add(btnCancel);
        btns.add(btnAdd);
        bottom.add(btns, BorderLayout.EAST);

        add(topCard, BorderLayout.NORTH);
        add(scrollPane, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        setSize(1200, 520);
        setLocationRelativeTo(owner);
    }

    public List<DetectedSubscription> getAcceptedSuggestions() {
        return accepted;
    }

    @FunctionalInterface
    private interface ScannerSupplier {
        InvoiceScanner get() throws Exception;
    }

    private void addScanButton(JPanel panel, String text, String tooltip, ScannerSupplier supplier) {
        JButton btn = new JButton(text);
        btn.putClientProperty(FlatClientProperties.STYLE, "arc: 10");
        btn.setToolTipText(tooltip);
        btn.addActionListener(e -> {
            InvoiceScanner scanner;
            try {
                scanner = supplier.get();
            } catch (Exception ex) {
                showError(ex.getMessage());
                return;
            }
            if (scanner != null) runScan(scanner);
        });
        scanButtons.add(btn);
        panel.add(btn);
    }

    private void runScan(InvoiceScanner scanner) {
        scanButtons.forEach(b -> b.setEnabled(false));
        lblStatus.setText("Taranıyor: " + scanner.getProviderName() + " ...");
        new SwingWorker<List<DetectedSubscription>, Void>() {
            @Override
            protected List<DetectedSubscription> doInBackground() throws Exception {
                return scanner.scanInvoices();
            }

            @Override
            protected void done() {
                scanButtons.forEach(b -> b.setEnabled(true));
                try {
                    List<DetectedSubscription> found = get();
                    tableModel.setData(found, existingRecords);
                    lblStatus.setText(found.size() + " abonelik tespit edildi • Kaynak: " + scanner.getProviderName());
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    lblStatus.setText("Tarama başarısız.");
                    showError(cause.getMessage());
                }
            }
        }.execute();
    }

    private void showError(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Tarama Hatası", JOptionPane.ERROR_MESSAGE);
    }

    /**
     * Öneri tablosu modeli: Onay kutusu (0), Servis Adı (1), Tutar (2), Birim (3),
     * Periyot (4) ve Kategori (5) sütunları kullanıcı tarafından doğrudan düzenlenebilir.
     */
    private static class SuggestionTableModel extends AbstractTableModel {
        private final String[] cols = {
                "Ekle", "Servis Adı", "Tutar", "Birim", "Periyot", "Kategori", "Tarih / Hesap", "Kaynak / Durum"
        };
        private final List<DetectedSubscription> rows = new ArrayList<>();
        private final List<Boolean> checked = new ArrayList<>();
        private final List<Boolean> duplicate = new ArrayList<>();

        void setData(List<DetectedSubscription> data, List<FinancialRecord> existing) {
            rows.clear();
            checked.clear();
            duplicate.clear();
            for (DetectedSubscription d : data) {
                boolean dup = isAlreadyRegistered(d, existing);
                rows.add(d);
                duplicate.add(dup);
                checked.add(!dup);
            }
            fireTableDataChanged();
        }

        private boolean isAlreadyRegistered(DetectedSubscription d, List<FinancialRecord> existing) {
            String needleTitle = InvoiceTextParser.normalizeForSearch(d.serviceName());
            String needleEmail = InvoiceTextParser.normalizeForSearch(d.accountEmail());

            for (FinancialRecord r : existing) {
                String recTitle = InvoiceTextParser.normalizeForSearch(r.getTitle());
                if (!recTitle.contains(needleTitle)) {
                    continue;
                }
                if (r instanceof Subscription sub) {
                    String recEmail = InvoiceTextParser.normalizeForSearch(sub.getAssociatedEmail());
                    if (!needleEmail.isBlank()
                            && !needleEmail.equals("belirtilmedi")
                            && !needleEmail.contains("ekstre")
                            && !needleEmail.contains("fatura")
                            && !recEmail.equals("belirtilmedi")) {
                        if (recEmail.equals(needleEmail)) {
                            return true;
                        }
                        continue;
                    }
                }
                return true;
            }
            return false;
        }

        List<DetectedSubscription> getSelected() {
            List<DetectedSubscription> list = new ArrayList<>();
            for (int i = 0; i < rows.size(); i++) {
                if (checked.get(i)) list.add(rows.get(i));
            }
            return list;
        }

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return cols.length;
        }

        @Override
        public String getColumnName(int c) {
            return cols[c];
        }

        @Override
        public Class<?> getColumnClass(int c) {
            return c == 0 ? Boolean.class : Object.class;
        }

        @Override
        public boolean isCellEditable(int r, int c) {
            return c >= 0 && c <= 5;
        }

        @Override
        public void setValueAt(Object v, int r, int c) {
            DetectedSubscription current = rows.get(r);
            switch (c) {
                case 0 -> checked.set(r, (Boolean) v);
                case 1 -> {
                    String newName = v == null ? "" : v.toString().trim();
                    if (!newName.isEmpty()) {
                        rows.set(r, new DetectedSubscription(newName, current.amount(), current.currency(),
                                current.category(), current.cycle(), current.invoiceDate(),
                                current.accountEmail(), current.sourceDescription()));
                    }
                }
                case 2 -> {
                    if (v != null) {
                        BigDecimal parsed = InvoiceTextParser.normalizeAmount(v.toString());
                        if (parsed != null) {
                            rows.set(r, new DetectedSubscription(current.serviceName(), parsed, current.currency(),
                                    current.category(), current.cycle(), current.invoiceDate(),
                                    current.accountEmail(), current.sourceDescription()));
                        }
                    }
                }
                case 3 -> {
                    if (v instanceof Currency cur) {
                        rows.set(r, new DetectedSubscription(current.serviceName(), current.amount(), cur,
                                current.category(), current.cycle(), current.invoiceDate(),
                                current.accountEmail(), current.sourceDescription()));
                    }
                }
                case 4 -> {
                    if (v instanceof BillingCycle cyc) {
                        rows.set(r, new DetectedSubscription(current.serviceName(), current.amount(), current.currency(),
                                current.category(), cyc, current.invoiceDate(),
                                current.accountEmail(), current.sourceDescription()));
                    }
                }
                case 5 -> {
                    if (v instanceof Category cat) {
                        rows.set(r, new DetectedSubscription(current.serviceName(), current.amount(), current.currency(),
                                cat, current.cycle(), current.invoiceDate(),
                                current.accountEmail(), current.sourceDescription()));
                    }
                }
                default -> {
                }
            }
            fireTableCellUpdated(r, c);
        }

        @Override
        public Object getValueAt(int r, int c) {
            DetectedSubscription d = rows.get(r);
            return switch (c) {
                case 0 -> checked.get(r);
                case 1 -> d.serviceName();
                case 2 -> d.amount().toPlainString();
                case 3 -> d.currency();
                case 4 -> d.cycle();
                case 5 -> d.category();
                case 6 -> d.invoiceDate() + " • " + d.accountEmail();
                case 7 -> duplicate.get(r) ? "Zaten kayıtlı • " + d.sourceDescription() : d.sourceDescription();
                default -> "";
            };
        }
    }
}
