package tr.edu.marmara.blm2005.subguard.ui;

import tr.edu.marmara.blm2005.subguard.model.FinancialRecord;
import tr.edu.marmara.blm2005.subguard.pattern.singleton.AppConfigManager;
import tr.edu.marmara.blm2005.subguard.scanner.*;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Adım 5: "Fatura Avcısı" penceresi. Kullanıcı tarama stratejisini seçer
 * (Google Gmail OAuth / Gömülü Demo Faturalar / Yerel EML Klasörü), bulunan önerileri
 * onay kutularıyla işaretleyip tek tıkla bütçeye ekler. Tarama SwingWorker ile arka planda yapılır.
 */
public class InvoiceScanDialog extends JDialog {

    private final List<FinancialRecord> existingRecords;
    private final SuggestionTableModel tableModel = new SuggestionTableModel();
    private final JLabel lblStatus = new JLabel("Bir tarama kaynağı seçin.");
    private final List<JButton> scanButtons = new ArrayList<>();
    private final List<DetectedSubscription> accepted = new ArrayList<>();

    public InvoiceScanDialog(Frame owner, List<FinancialRecord> existingRecords) {
        super(owner, "Fatura Avcısı — E-postadan Otomatik Abonelik Tespiti (Adım 5)", true);
        this.existingRecords = existingRecords;
        setLayout(new BorderLayout(8, 8));
        ((JComponent) getContentPane()).setBorder(new EmptyBorder(12, 14, 12, 14));

        Path appData = AppConfigManager.getInstance().getAppDataDir();

        JPanel sources = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        sources.add(new JLabel("Kaynak:"));
        addScanButton(sources, "Google ile Bağlan (Gmail)",
                "Tarayıcıda Google onay ekranı açılır (salt-okunur izin)",
                () -> new GoogleOAuthGmailScanner(appData, 50));
        addScanButton(sources, "Demo Faturaları Tara (Çevrimdışı)",
                "Uygulamaya gömülü örnek .eml faturaları tarar — internet gerekmez",
                () -> new LocalEmlFileScanner(
                        LocalEmlFileScanner.extractBundledDemoInvoices(appData.resolve("demo_faturalar"))));
        addScanButton(sources, "EML Klasörü Seç...",
                "Bilgisayarınızdaki .eml dosyalarının bulunduğu klasörü tarar",
                () -> {
                    JFileChooser fc = new JFileChooser();
                    fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
                    if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return null;
                    return new LocalEmlFileScanner(fc.getSelectedFile().toPath());
                });

        JButton btnSignOut = new JButton("Google Çıkış");
        btnSignOut.setToolTipText("Kayıtlı Google token'ını siler; sonraki taramada farklı hesap seçebilirsiniz");
        btnSignOut.addActionListener(e -> {
            try {
                new GoogleOAuthGmailScanner(appData, 1).signOut();
                lblStatus.setText("Google oturumu kapatıldı.");
            } catch (Exception ex) {
                lblStatus.setText("Çıkış yapılamadı: " + ex.getMessage());
            }
        });
        sources.add(btnSignOut);

        JTable table = new JTable(tableModel);
        table.setRowHeight(28);
        table.getColumnModel().getColumn(0).setMaxWidth(50);
        table.getColumnModel().getColumn(1).setPreferredWidth(170);
        table.getColumnModel().getColumn(7).setPreferredWidth(200);

        JButton btnCancel = new JButton("Kapat");
        btnCancel.addActionListener(e -> dispose());
        JButton btnAdd = new JButton("Seçilenleri Bütçeye Ekle");
        btnAdd.setFont(btnAdd.getFont().deriveFont(Font.BOLD));
        btnAdd.addActionListener(e -> {
            accepted.clear();
            accepted.addAll(tableModel.getSelected());
            if (accepted.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Eklenecek öneri seçilmedi.", "Bilgi",
                        JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            dispose();
        });

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(lblStatus, BorderLayout.WEST);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.add(btnCancel);
        btns.add(btnAdd);
        bottom.add(btns, BorderLayout.EAST);

        add(sources, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        setSize(1050, 460);
        setLocationRelativeTo(owner);
    }

    /** Kullanıcının onayladığı öneriler (pencere kapandıktan sonra okunur). */
    public List<DetectedSubscription> getAcceptedSuggestions() {
        return accepted;
    }

    @FunctionalInterface
    private interface ScannerSupplier {
        InvoiceScanner get() throws Exception;
    }

    private void addScanButton(JPanel panel, String text, String tooltip, ScannerSupplier supplier) {
        JButton btn = new JButton(text);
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

    /** Ağ/OAuth işlemi EDT'yi kilitlemesin diye SwingWorker ile arka planda tarar. */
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
                    lblStatus.setText(found.size() + " fatura tespit edildi • Kaynak: " + scanner.getProviderName());
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    lblStatus.setText("Tarama başarısız.");
                    showError(cause.getMessage());
                }
            }
        }.execute();
    }

    private void showError(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Fatura Tarama Hatası", JOptionPane.ERROR_MESSAGE);
    }

    /** Öneri tablosu: ilk sütun düzenlenebilir onay kutusu. */
    private static class SuggestionTableModel extends AbstractTableModel {
        private final String[] cols = {"Ekle", "Servis", "Tutar", "Birim", "Periyot", "Kategori", "Tarih / Hesap", "Kaynak / Durum"};
        private final List<DetectedSubscription> rows = new ArrayList<>();
        private final List<Boolean> checked = new ArrayList<>();
        private final List<Boolean> duplicate = new ArrayList<>();

        void setData(List<DetectedSubscription> data, List<FinancialRecord> existing) {
            rows.clear();
            checked.clear();
            duplicate.clear();
            for (DetectedSubscription d : data) {
                String needle = d.serviceName().toLowerCase(Locale.ROOT);
                boolean dup = existing.stream()
                        .anyMatch(r -> r.getTitle().toLowerCase(Locale.ROOT).contains(needle));
                rows.add(d);
                duplicate.add(dup);
                checked.add(!dup); // zaten kayıtlıysa varsayılan olarak işaretleme
            }
            fireTableDataChanged();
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
            return c == 0 ? Boolean.class : String.class;
        }

        @Override
        public boolean isCellEditable(int r, int c) {
            return c == 0;
        }

        @Override
        public void setValueAt(Object v, int r, int c) {
            if (c == 0) {
                checked.set(r, (Boolean) v);
                fireTableCellUpdated(r, c);
            }
        }

        @Override
        public Object getValueAt(int r, int c) {
            DetectedSubscription d = rows.get(r);
            return switch (c) {
                case 0 -> checked.get(r);
                case 1 -> d.serviceName();
                case 2 -> d.amount().toPlainString();
                case 3 -> d.currency().name();
                case 4 -> d.cycle().toString();
                case 5 -> d.category().getDisplayName();
                case 6 -> d.invoiceDate() + " • " + d.accountEmail();
                case 7 -> duplicate.get(r) ? "⚠ Zaten kayıtlı • " + d.sourceDescription() : d.sourceDescription();
                default -> "";
            };
        }
    }
}
