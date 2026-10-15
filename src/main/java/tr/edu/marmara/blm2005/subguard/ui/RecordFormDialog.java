package tr.edu.marmara.blm2005.subguard.ui;

import tr.edu.marmara.blm2005.subguard.exception.InvalidAmountException;
import tr.edu.marmara.blm2005.subguard.model.*;
import tr.edu.marmara.blm2005.subguard.pattern.factory.FinancialRecordFactory;
import tr.edu.marmara.blm2005.subguard.service.ServiceTemplateCatalog;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Adım 2 & Adım 3: Hazır Servis Şablonu Kataloğu (20+ popüler servis) ile otomatik doldurma destekli
 * yeni abonelik/harcama ekleme ve düzenleme modal penceresi.
 */
public class RecordFormDialog extends JDialog {

    private final JComboBox<Object> cmbPresetCatalog = new JComboBox<>();
    private final JComboBox<BillingCycle> cmbCycle = new JComboBox<>(BillingCycle.values());
    private final JTextField txtTitle = new JTextField(22);
    private final JTextField txtAmount = new JTextField(12);
    private final JComboBox<Currency> cmbCurrency = new JComboBox<>(Currency.values());
    private final JComboBox<Category> cmbCategory = new JComboBox<>(Category.values());
    private final JTextField txtDate = new JTextField(12);
    private final JTextField txtEmailOrVendor = new JTextField(22);
    private final JTextField txtAnnualDiscount = new JTextField("0", 6);
    private final JCheckBox chkActive = new JCheckBox("Abonelik Aktif", true);

    private FinancialRecord resultRecord = null;
    private final FinancialRecord editingRecord;

    public RecordFormDialog(Frame owner, FinancialRecord existingRecord) {
        super(owner, existingRecord == null ? "Yeni Abonelik / Harcama Ekle" : "Kaydı Düzenle", true);
        this.editingRecord = existingRecord;

        setLayout(new BorderLayout(10, 10));
        JPanel contentPanel = new JPanel(new GridBagLayout());
        contentPanel.setBorder(new EmptyBorder(16, 20, 12, 20));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        txtDate.setText(LocalDate.now().toString());
        txtAnnualDiscount.setEnabled(false);

        // Adım 3: Hazır Servis Şablonu Kataloğu Doldurma
        cmbPresetCatalog.addItem("-- Manuel Giriş veya Listeden Hazır Servis Seçin --");
        for (ServicePreset preset : ServiceTemplateCatalog.getAllPresets()) {
            cmbPresetCatalog.addItem(preset);
        }
        cmbPresetCatalog.addActionListener(e -> {
            Object selected = cmbPresetCatalog.getSelectedItem();
            if (selected instanceof ServicePreset preset) {
                ServicePreset cloned = preset.clone();
                cmbCycle.setSelectedItem(cloned.getCycle());
                txtTitle.setText(cloned.getFullTitle());
                txtAmount.setText(cloned.getDefaultAmount().toPlainString());
                cmbCurrency.setSelectedItem(cloned.getCurrency());
                cmbCategory.setSelectedItem(cloned.getCategory());
            }
        });

        cmbCycle.addActionListener(e -> {
            BillingCycle selected = (BillingCycle) cmbCycle.getSelectedItem();
            boolean isAnnual = (selected == BillingCycle.ANNUAL);
            boolean isOneTime = (selected == BillingCycle.ONE_TIME);
            txtAnnualDiscount.setEnabled(isAnnual);
            chkActive.setEnabled(!isOneTime);
        });

        int row = 0;
        if (existingRecord == null) {
            addFormRow(contentPanel, gbc, row++, "Hazır Şablon Kataloğu:", cmbPresetCatalog);
        }
        addFormRow(contentPanel, gbc, row++, "Kayıt / Periyot Türü:", cmbCycle);
        addFormRow(contentPanel, gbc, row++, "Servis / Harcama Adı:", txtTitle);
        addFormRow(contentPanel, gbc, row++, "Tutar (Örn: 229.99):", txtAmount);
        addFormRow(contentPanel, gbc, row++, "Para Birimi:", cmbCurrency);
        addFormRow(contentPanel, gbc, row++, "Kategori:", cmbCategory);
        addFormRow(contentPanel, gbc, row++, "Başlangıç / İşlem Tarihi (YYYY-AA-GG):", txtDate);
        addFormRow(contentPanel, gbc, row++, "Bağlı E-Posta veya Satıcı:", txtEmailOrVendor);
        addFormRow(contentPanel, gbc, row++, "Yıllık İndirim Oranı (%):", txtAnnualDiscount);
        addFormRow(contentPanel, gbc, row, "Durum:", chkActive);

        if (existingRecord != null) {
            populateFieldsForEdit(existingRecord);
        }

        JPanel buttonBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        JButton btnCancel = new JButton("İptal");
        JButton btnSave = new JButton(existingRecord == null ? "Kaydı Ekle" : "Değişiklikleri Kaydet");
        btnSave.setFont(btnSave.getFont().deriveFont(Font.BOLD));

        btnCancel.addActionListener(e -> dispose());
        btnSave.addActionListener(e -> onSaveClicked());

        buttonBar.add(btnCancel);
        buttonBar.add(btnSave);

        add(contentPanel, BorderLayout.CENTER);
        add(buttonBar, BorderLayout.SOUTH);

        pack();
        setLocationRelativeTo(owner);
    }

    private void addFormRow(JPanel panel, GridBagConstraints gbc, int row, String labelText, JComponent component) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.35;
        JLabel label = new JLabel(labelText);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 12.5f));
        panel.add(label, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.65;
        panel.add(component, gbc);
    }

    private void populateFieldsForEdit(FinancialRecord record) {
        txtTitle.setText(record.getTitle());
        txtAmount.setText(record.getBaseAmount().toPlainString());
        cmbCurrency.setSelectedItem(record.getCurrency());
        cmbCategory.setSelectedItem(record.getCategory());

        if (record instanceof Subscription sub) {
            cmbCycle.setSelectedItem(sub.getBillingCycle());
            cmbCycle.setEnabled(false);
            txtDate.setText(sub.getBillingStartDate().toString());
            txtEmailOrVendor.setText(sub.getAssociatedEmail());
            chkActive.setSelected(sub.isActive());
            if (sub instanceof AnnualSubscription annual) {
                txtAnnualDiscount.setText(annual.getDiscountPercent().toPlainString());
                txtAnnualDiscount.setEnabled(true);
            }
        } else if (record instanceof OneTimeExpense expense) {
            cmbCycle.setSelectedItem(BillingCycle.ONE_TIME);
            cmbCycle.setEnabled(false);
            txtDate.setText(expense.getPurchaseDate().toString());
            txtEmailOrVendor.setText(expense.getVendor());
            chkActive.setEnabled(false);
        }
    }

    private void onSaveClicked() {
        try {
            String title = txtTitle.getText().trim();
            if (title.isEmpty()) {
                throw new IllegalArgumentException("Lütfen bir servis veya harcama adı girin.");
            }

            String amountText = txtAmount.getText().trim().replace(",", ".");
            BigDecimal amount;
            try {
                amount = new BigDecimal(amountText);
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Lütfen geçerli bir sayısal tutar girin (Örn: 229.99).");
            }

            LocalDate parsedDate;
            try {
                parsedDate = LocalDate.parse(txtDate.getText().trim());
            } catch (DateTimeParseException ex) {
                throw new IllegalArgumentException("Tarih formatı YYYY-AA-GG şeklinde olmalıdır (Örn: 2026-10-15).");
            }

            Currency currency = (Currency) cmbCurrency.getSelectedItem();
            Category category = (Category) cmbCategory.getSelectedItem();
            String emailOrVendor = txtEmailOrVendor.getText().trim();

            if (editingRecord != null) {
                editingRecord.setTitle(title);
                editingRecord.setBaseAmount(amount);
                editingRecord.setCurrency(currency);
                editingRecord.setCategory(category);
                if (editingRecord instanceof Subscription sub) {
                    sub.setBillingStartDate(parsedDate);
                    sub.setAssociatedEmail(emailOrVendor);
                    sub.setActive(chkActive.isSelected());
                    if (sub instanceof AnnualSubscription annual) {
                        BigDecimal discount = new BigDecimal(txtAnnualDiscount.getText().trim().replace(",", "."));
                        annual.setDiscountPercent(discount);
                    }
                } else if (editingRecord instanceof OneTimeExpense exp) {
                    exp.setPurchaseDate(parsedDate);
                    exp.setVendor(emailOrVendor);
                }
                this.resultRecord = editingRecord;
            } else {
                BillingCycle cycle = (BillingCycle) cmbCycle.getSelectedItem();
                if (cycle == BillingCycle.ANNUAL) {
                    BigDecimal discount = new BigDecimal(txtAnnualDiscount.getText().trim().replace(",", "."));
                    AnnualSubscription annual = FinancialRecordFactory.createDiscountedAnnualSubscription(
                            title, amount, currency, category, parsedDate, emailOrVendor, discount
                    );
                    annual.setActive(chkActive.isSelected());
                    this.resultRecord = annual;
                } else if (cycle == BillingCycle.MONTHLY) {
                    Subscription monthly = FinancialRecordFactory.createSubscription(
                            BillingCycle.MONTHLY, title, amount, currency, category, parsedDate, emailOrVendor
                    );
                    monthly.setActive(chkActive.isSelected());
                    this.resultRecord = monthly;
                } else {
                    this.resultRecord = FinancialRecordFactory.createOneTimeExpense(
                            title, amount, currency, category, parsedDate, emailOrVendor
                    );
                }
            }

            dispose();
        } catch (InvalidAmountException | IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(
                    this,
                    ex.getMessage(),
                    "Doğrulama Hatası",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    public FinancialRecord getResultRecord() {
        return resultRecord;
    }
}
