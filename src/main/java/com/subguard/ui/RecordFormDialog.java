package com.subguard.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.subguard.exception.InvalidAmountException;
import com.subguard.model.*;
import com.subguard.pattern.factory.FinancialRecordFactory;
import com.subguard.service.ServiceTemplateCatalog;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Modern Abonelik / Harcama Ekleme ve Düzenleme Diyaloğu.
 * 20+ hazır şablon kataloğu otomatik doldurma destekli, yuvarlatılmış modern form alanları.
 * Düzenleme modunda ID kaybetmeden periyot türünü (Aylık / Yıllık / Tek Seferlik) değiştirebilir.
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
        contentPanel.setBorder(new EmptyBorder(18, 22, 14, 22));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        // Modern FlatLaf input stilleri
        applyInputStyles();

        txtDate.setText(LocalDate.now().toString());
        txtAnnualDiscount.setEnabled(false);

        // Hazır Servis Şablonu Kataloğu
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

        JPanel buttonBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        buttonBar.setBorder(new EmptyBorder(0, 16, 8, 16));

        JButton btnCancel = new JButton("İptal");
        btnCancel.putClientProperty(FlatClientProperties.STYLE, "arc: 10");

        JButton btnSave = new JButton(existingRecord == null ? "+ Kaydı Ekle" : "Değişiklikleri Kaydet");
        btnSave.putClientProperty(FlatClientProperties.STYLE, "arc: 10; buttonType: default");
        btnSave.setFont(btnSave.getFont().deriveFont(Font.BOLD));

        btnCancel.addActionListener(e -> dispose());
        btnSave.addActionListener(e -> onSaveClicked());

        buttonBar.add(btnCancel);
        buttonBar.add(btnSave);

        add(contentPanel, BorderLayout.CENTER);
        add(buttonBar, BorderLayout.SOUTH);

        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    private void applyInputStyles() {
        txtTitle.putClientProperty(FlatClientProperties.STYLE, "arc: 10");
        txtAmount.putClientProperty(FlatClientProperties.STYLE, "arc: 10");
        txtDate.putClientProperty(FlatClientProperties.STYLE, "arc: 10");
        txtEmailOrVendor.putClientProperty(FlatClientProperties.STYLE, "arc: 10");
        txtAnnualDiscount.putClientProperty(FlatClientProperties.STYLE, "arc: 10");
        cmbPresetCatalog.putClientProperty(FlatClientProperties.STYLE, "arc: 10");
        cmbCycle.putClientProperty(FlatClientProperties.STYLE, "arc: 10");
        cmbCurrency.putClientProperty(FlatClientProperties.STYLE, "arc: 10");
        cmbCategory.putClientProperty(FlatClientProperties.STYLE, "arc: 10");
    }

    private void addFormRow(JPanel panel, GridBagConstraints gbc, int row, String labelText, JComponent component) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.0;
        JLabel label = new JLabel(labelText);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 12f));
        label.setForeground(ThemePalette.textSecondary());
        panel.add(label, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        panel.add(component, gbc);
    }

    private void populateFieldsForEdit(FinancialRecord record) {
        txtTitle.setText(record.getTitle());
        txtAmount.setText(record.getBaseAmount().toPlainString());
        cmbCurrency.setSelectedItem(record.getCurrency());
        cmbCategory.setSelectedItem(record.getCategory());

        if (record instanceof Subscription sub) {
            cmbCycle.setSelectedItem(sub.getBillingCycle());
            txtDate.setText(sub.getBillingStartDate().toString());
            txtEmailOrVendor.setText(sub.getAssociatedEmail());
            chkActive.setSelected(sub.isActive());
            if (sub instanceof AnnualSubscription annual) {
                txtAnnualDiscount.setText(annual.getDiscountPercent().toPlainString());
                txtAnnualDiscount.setEnabled(true);
            }
        } else if (record instanceof OneTimeExpense expense) {
            cmbCycle.setSelectedItem(BillingCycle.ONE_TIME);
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

            BigDecimal amount;
            try {
                amount = new BigDecimal(txtAmount.getText().trim().replace(",", "."));
                if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                    throw new InvalidAmountException("Tutar sıfırdan büyük olmalıdır", amount);
                }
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
            BillingCycle cycle = (BillingCycle) cmbCycle.getSelectedItem();
            String emailOrVendor = txtEmailOrVendor.getText().trim();

            BigDecimal discount = BigDecimal.ZERO;
            if (cycle == BillingCycle.ANNUAL) {
                String rawDiscount = txtAnnualDiscount.getText().trim().replace(",", ".");
                if (!rawDiscount.isEmpty()) {
                    try {
                        discount = new BigDecimal(rawDiscount);
                    } catch (NumberFormatException ex) {
                        throw new IllegalArgumentException("Lütfen geçerli bir yıllık indirim yüzdesi girin (0-100).");
                    }
                }
            }

            if (editingRecord != null) {
                String id = editingRecord.getId();
                LocalDate createdAt = editingRecord.getCreatedAt();
                this.resultRecord = switch (cycle) {
                    case MONTHLY -> new MonthlySubscription(
                            id, title, amount, currency, category, createdAt, parsedDate, chkActive.isSelected(), emailOrVendor);
                    case ANNUAL -> new AnnualSubscription(
                            id, title, amount, currency, category, createdAt, parsedDate, chkActive.isSelected(), emailOrVendor, discount);
                    case ONE_TIME -> new OneTimeExpense(
                            id, title, amount, currency, category, createdAt, parsedDate, emailOrVendor);
                };
            } else {
                if (cycle == BillingCycle.ANNUAL) {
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
        } catch (IllegalArgumentException | InvalidAmountException ex) {
            showError(ex.getMessage());
        }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Doğrulama Hatası", JOptionPane.ERROR_MESSAGE);
    }

    public FinancialRecord getResultRecord() {
        return resultRecord;
    }
}
