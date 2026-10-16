package com.subguard.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.subguard.exception.InvalidAmountException;
import com.subguard.model.*;
import com.subguard.pattern.factory.FinancialRecordFactory;
import com.subguard.service.ServiceTemplateCatalog;
import com.subguard.util.I18n;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Adım adım ilerleyen abonelik ekleme / düzenleme sihirbazı.
 * Adım 1: Servis seçimi • Adım 2: Ücret ve ödeme • Adım 3: Detaylar • Adım 4: Özet ve onay.
 * Şirket modunda departman ve lisans koltuk alanları 3. adımda gösterilir.
 */
public class RecordFormDialog extends JDialog {

    private final AccountType accountType;
    private final FinancialRecord editingRecord;
    private FinancialRecord resultRecord = null;

    private final JComboBox<Object> cmbPresetCatalog = new JComboBox<>();
    private final JComboBox<BillingCycle> cmbCycle = new JComboBox<>(BillingCycle.values());
    private final JTextField txtTitle = new JTextField();
    private final JTextField txtAmount = new JTextField();
    private final JComboBox<Currency> cmbCurrency = new JComboBox<>(Currency.values());
    private final JComboBox<Category> cmbCategory = new JComboBox<>(Category.values());
    private final JTextField txtDate = new JTextField();
    private final JTextField txtEmailOrVendor = new JTextField();
    private final JTextField txtAnnualDiscount = new JTextField("0");
    private final JCheckBox chkActive = new JCheckBox(I18n.trEn("Abonelik aktif", "Subscription active"), true);
    private final JComboBox<String> cmbDepartment = new JComboBox<>(new String[]{
            "Genel", "Mühendislik", "Tasarım", "Pazarlama", "Finans", "Operasyon", "İK & İdari"
    });
    private final JSpinner spnTotalSeats = new JSpinner(new SpinnerNumberModel(1, 1, 10000, 1));
    private final JSpinner spnUsedSeats = new JSpinner(new SpinnerNumberModel(1, 0, 10000, 1));

    private final CardLayout cards = new CardLayout();
    private final JPanel cardPanel = new JPanel(cards);
    private final JLabel lblStep = new JLabel();
    private final JLabel lblStepTitle = new JLabel();
    private final JProgressBar progress = new JProgressBar(0, 4);
    private final JTextArea txtSummary = new JTextArea();
    private final JButton btnBack = new JButton();
    private final JButton btnNext = new JButton();
    private int step = 0;

    private static final int STEPS = 4;

    public RecordFormDialog(Frame owner, FinancialRecord existingRecord) {
        this(owner, existingRecord, AccountType.COMPANY);
    }

    public RecordFormDialog(Frame owner, FinancialRecord existingRecord, AccountType accountType) {
        super(owner, existingRecord == null
                ? I18n.trEn("Yeni Abonelik Ekle", "Add New Subscription")
                : I18n.trEn("Aboneliği Düzenle", "Edit Subscription"), true);
        this.editingRecord = existingRecord;
        this.accountType = accountType != null ? accountType : AccountType.PERSONAL;

        cmbDepartment.setEditable(true);
        txtDate.setText(LocalDate.now().toString());
        for (JComponent c : new JComponent[]{txtTitle, txtAmount, txtDate, txtEmailOrVendor, txtAnnualDiscount,
                cmbPresetCatalog, cmbCycle, cmbCurrency, cmbCategory, cmbDepartment}) {
            c.putClientProperty(FlatClientProperties.STYLE, "arc: 10");
        }

        cmbPresetCatalog.addItem(I18n.trEn("Listeden hazır servis seçin (isteğe bağlı)", "Pick a ready-made service (optional)"));
        for (ServicePreset preset : ServiceTemplateCatalog.getAllPresets()) {
            cmbPresetCatalog.addItem(preset);
        }
        cmbPresetCatalog.addActionListener(e -> {
            if (cmbPresetCatalog.getSelectedItem() instanceof ServicePreset preset) {
                ServicePreset p = preset.clone();
                cmbCycle.setSelectedItem(p.getCycle());
                txtTitle.setText(p.getFullTitle());
                txtAmount.setText(p.getDefaultAmount().toPlainString());
                cmbCurrency.setSelectedItem(p.getCurrency());
                cmbCategory.setSelectedItem(p.getCategory());
            }
        });
        cmbCycle.addActionListener(e -> updateCycleDependentFields());

        cardPanel.setOpaque(false);
        cardPanel.add(buildStep(
                I18n.trEn("Hangi servise abonesiniz? Listeden seçebilir veya adını kendiniz yazabilirsiniz.",
                        "Which service is it? Pick from the list or type the name yourself."),
                new String[]{I18n.trEn("Hazır servis", "Ready-made service"), I18n.trEn("Servis adı *", "Service name *"), I18n.trEn("Kategori", "Category")},
                new JComponent[]{cmbPresetCatalog, txtTitle, cmbCategory}), "0");
        cardPanel.add(buildStep(
                I18n.trEn("Ne kadar ödüyorsunuz ve ne sıklıkla?", "How much do you pay, and how often?"),
                new String[]{I18n.trEn("Ödeme periyodu", "Billing cycle"), I18n.trEn("Tutar * (örn. 229.99)", "Amount * (e.g. 229.99)"),
                        I18n.trEn("Para birimi", "Currency"), I18n.trEn("İlk ödeme tarihi (YYYY-AA-GG)", "First billing date (YYYY-MM-DD)")},
                new JComponent[]{cmbCycle, txtAmount, cmbCurrency, txtDate}), "1");

        if (this.accountType.isCompany()) {
            cardPanel.add(buildStep(
                    I18n.trEn("Şirket detayları: departman, lisanslar ve sorumlu kişi.", "Company details: department, seats and owner."),
                    new String[]{I18n.trEn("Departman", "Department"), I18n.trEn("Toplam lisans", "Total seats"),
                            I18n.trEn("Kullanılan lisans", "Used seats"), I18n.trEn("Sorumlu e-posta / tedarikçi", "Owner email / vendor"),
                            I18n.trEn("Yıllık indirim (%)", "Annual discount (%)"), ""},
                    new JComponent[]{cmbDepartment, spnTotalSeats, spnUsedSeats, txtEmailOrVendor, txtAnnualDiscount, chkActive}), "2");
        } else {
            cardPanel.add(buildStep(
                    I18n.trEn("Son birkaç detay (isteğe bağlı).", "A few last details (optional)."),
                    new String[]{I18n.trEn("Hesap e-postası", "Account email"), ""},
                    new JComponent[]{txtEmailOrVendor, chkActive}), "2");
        }

        txtSummary.setEditable(false);
        txtSummary.setLineWrap(true);
        txtSummary.setWrapStyleWord(true);
        txtSummary.setOpaque(false);
        txtSummary.setFont(ThemePalette.font(Font.PLAIN, 14));
        txtSummary.setForeground(ThemePalette.textPrimary());
        JPanel summaryWrap = new JPanel(new BorderLayout());
        summaryWrap.setOpaque(false);
        summaryWrap.add(txtSummary, BorderLayout.NORTH);
        cardPanel.add(summaryWrap, "3");

        if (existingRecord != null) {
            populateFieldsForEdit(existingRecord);
        }
        updateCycleDependentFields();

        // Üst kısım
        JPanel header = new JPanel(new BorderLayout(0, 6));
        header.setOpaque(false);
        lblStep.setFont(ThemePalette.font(Font.BOLD, 12));
        lblStep.setForeground(ThemePalette.primary());
        lblStepTitle.setFont(ThemePalette.font(Font.BOLD, 17));
        lblStepTitle.setForeground(ThemePalette.textPrimary());
        progress.setPreferredSize(new Dimension(100, 6));
        header.add(lblStep, BorderLayout.NORTH);
        header.add(lblStepTitle, BorderLayout.CENTER);
        header.add(progress, BorderLayout.SOUTH);

        // Alt kısım
        JButton btnCancel = new JButton(I18n.trEn("İptal", "Cancel"));
        btnCancel.addActionListener(e -> dispose());
        btnBack.setText(I18n.trEn("← Geri", "← Back"));
        btnBack.addActionListener(e -> go(step - 1));
        btnNext.putClientProperty(FlatClientProperties.STYLE, "arc: 10; buttonType: default; margin: 6,18,6,18");
        btnNext.addActionListener(e -> onNext());

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        right.add(btnBack);
        right.add(btnNext);
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.add(btnCancel, BorderLayout.WEST);
        footer.add(right, BorderLayout.EAST);

        JPanel card = new JPanel(new BorderLayout());
        ThemePalette.styleCard(card, 14, 18, 20, 18, 20);
        card.add(cardPanel, BorderLayout.CENTER);

        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(ThemePalette.bgBase());
        root.setBorder(new EmptyBorder(18, 22, 16, 22));
        root.add(header, BorderLayout.NORTH);
        root.add(card, BorderLayout.CENTER);
        root.add(footer, BorderLayout.SOUTH);
        setContentPane(root);

        go(0);
        setSize(580, 470);
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    /** Etiket + alan çiftlerini doğal yüksekliklerinde, üstten hizalı olarak dizer. */
    private JPanel buildStep(String hint, String[] labels, JComponent[] fields) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.NORTHWEST;
        int y = 0;

        JLabel h = new JLabel("<html><body style='width: 440px'>" + hint + "</body></html>");
        h.setFont(ThemePalette.font(Font.PLAIN, 13));
        h.setForeground(ThemePalette.textSecondary());
        g.gridy = y++;
        g.insets = new Insets(0, 0, 12, 0);
        p.add(h, g);

        for (int i = 0; i < fields.length; i++) {
            if (labels[i] != null && !labels[i].isEmpty()) {
                JLabel l = new JLabel(labels[i]);
                l.setFont(ThemePalette.font(Font.BOLD, 12));
                l.setForeground(ThemePalette.textSecondary());
                g.gridy = y++;
                g.insets = new Insets(4, 0, 3, 0);
                p.add(l, g);
            }
            if (fields[i] instanceof JCheckBox cb) {
                cb.setOpaque(false);
                cb.setForeground(ThemePalette.textPrimary());
            }
            g.gridy = y++;
            g.insets = new Insets(0, 0, 6, 0);
            p.add(fields[i], g);
        }
        g.gridy = y;
        g.weighty = 1;
        p.add(Box.createGlue(), g);
        return p;
    }

    private void updateCycleDependentFields() {
        BillingCycle c = (BillingCycle) cmbCycle.getSelectedItem();
        txtAnnualDiscount.setEnabled(c == BillingCycle.ANNUAL);
        boolean recurring = c != BillingCycle.ONE_TIME;
        chkActive.setEnabled(recurring);
        spnTotalSeats.setEnabled(recurring);
        spnUsedSeats.setEnabled(recurring);
    }

    private void go(int target) {
        step = Math.max(0, Math.min(STEPS - 1, target));
        cards.show(cardPanel, String.valueOf(step));
        progress.setValue(step + 1);
        lblStep.setText(I18n.trEn("Adım ", "Step ") + (step + 1) + " / " + STEPS);
        lblStepTitle.setText(switch (step) {
            case 0 -> I18n.trEn("Servis", "Service");
            case 1 -> I18n.trEn("Ücret ve Ödeme", "Price & Billing");
            case 2 -> accountType.isCompany() ? I18n.trEn("Şirket Detayları", "Company Details") : I18n.trEn("Detaylar", "Details");
            default -> I18n.trEn("Özet ve Onay", "Review & Confirm");
        });
        btnBack.setEnabled(step > 0);
        btnNext.setText(step == STEPS - 1
                ? (editingRecord == null ? I18n.trEn("Aboneliği Kaydet", "Save Subscription") : I18n.trEn("Değişiklikleri Kaydet", "Save Changes"))
                : I18n.trEn("Devam →", "Next →"));
        if (step == STEPS - 1) {
            txtSummary.setText(buildSummary());
        }
    }

    private void onNext() {
        try {
            if (step == 0 && txtTitle.getText().trim().isEmpty()) {
                throw new IllegalArgumentException(I18n.trEn("Lütfen bir servis adı girin.", "Please enter a service name."));
            }
            if (step == 1) {
                parseAmount();
                parseDate();
            }
            if (step == STEPS - 1) {
                save();
                return;
            }
            go(step + 1);
        } catch (IllegalArgumentException | InvalidAmountException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), I18n.trEn("Eksik veya hatalı bilgi", "Missing or invalid info"),
                    JOptionPane.WARNING_MESSAGE);
        }
    }

    private String buildSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append(I18n.trEn("Servis: ", "Service: ")).append(txtTitle.getText().trim()).append('\n');
        sb.append(I18n.trEn("Kategori: ", "Category: ")).append(cmbCategory.getSelectedItem()).append('\n');
        sb.append(I18n.trEn("Periyot: ", "Cycle: ")).append(cmbCycle.getSelectedItem()).append('\n');
        sb.append(I18n.trEn("Tutar: ", "Amount: ")).append(txtAmount.getText().trim()).append(' ')
                .append(((Currency) cmbCurrency.getSelectedItem()).getSymbol()).append('\n');
        sb.append(I18n.trEn("Başlangıç: ", "Start: ")).append(txtDate.getText().trim()).append('\n');
        if (!txtEmailOrVendor.getText().isBlank()) {
            sb.append(I18n.trEn("E-posta: ", "Email: ")).append(txtEmailOrVendor.getText().trim()).append('\n');
        }
        if (accountType.isCompany()) {
            sb.append(I18n.trEn("Departman: ", "Department: ")).append(cmbDepartment.getSelectedItem()).append('\n');
            sb.append(I18n.trEn("Lisans: ", "Seats: ")).append(spnUsedSeats.getValue()).append(" / ").append(spnTotalSeats.getValue()).append('\n');
        }
        sb.append(I18n.trEn("Durum: ", "Status: ")).append(chkActive.isSelected() ? I18n.trEn("Aktif", "Active") : I18n.trEn("Pasif", "Paused"));
        return sb.toString();
    }

    private BigDecimal parseAmount() {
        try {
            BigDecimal amount = new BigDecimal(txtAmount.getText().trim().replace(",", "."));
            if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                throw new InvalidAmountException(I18n.trEn("Tutar sıfırdan büyük olmalıdır.", "Amount must be greater than zero."), amount);
            }
            return amount;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(I18n.trEn("Lütfen geçerli bir tutar girin (örn. 229.99).", "Please enter a valid amount (e.g. 229.99)."));
        }
    }

    private LocalDate parseDate() {
        try {
            return LocalDate.parse(txtDate.getText().trim());
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(I18n.trEn("Tarih YYYY-AA-GG biçiminde olmalıdır.", "Date must be in YYYY-MM-DD format."));
        }
    }

    private void populateFieldsForEdit(FinancialRecord record) {
        txtTitle.setText(record.getTitle());
        txtAmount.setText(record.getBaseAmount().toPlainString());
        cmbCurrency.setSelectedItem(record.getCurrency());
        cmbCategory.setSelectedItem(record.getCategory());
        cmbDepartment.setSelectedItem(record.getDepartment());
        if (record instanceof Subscription sub) {
            cmbCycle.setSelectedItem(sub.getBillingCycle());
            txtDate.setText(sub.getBillingStartDate().toString());
            txtEmailOrVendor.setText(sub.getAssociatedEmail());
            chkActive.setSelected(sub.isActive());
            spnTotalSeats.setValue(sub.getLicenseTotalSeats());
            spnUsedSeats.setValue(sub.getLicenseUsedSeats());
            if (sub instanceof AnnualSubscription annual) {
                txtAnnualDiscount.setText(annual.getDiscountPercent().toPlainString());
            }
        } else if (record instanceof OneTimeExpense expense) {
            cmbCycle.setSelectedItem(BillingCycle.ONE_TIME);
            txtDate.setText(expense.getPurchaseDate().toString());
            txtEmailOrVendor.setText(expense.getVendor());
        }
    }

    private void save() {
        String title = txtTitle.getText().trim();
        BigDecimal amount = parseAmount();
        LocalDate date = parseDate();
        Currency currency = (Currency) cmbCurrency.getSelectedItem();
        Category category = (Category) cmbCategory.getSelectedItem();
        BillingCycle cycle = (BillingCycle) cmbCycle.getSelectedItem();
        String email = txtEmailOrVendor.getText().trim();
        String department = accountType.isCompany() && cmbDepartment.getSelectedItem() != null
                ? cmbDepartment.getSelectedItem().toString().trim()
                : (editingRecord != null ? editingRecord.getDepartment() : "Genel");
        int total = accountType.isCompany() ? (Integer) spnTotalSeats.getValue() : 1;
        int used = accountType.isCompany() ? Math.min(total, (Integer) spnUsedSeats.getValue()) : 1;

        BigDecimal discount = BigDecimal.ZERO;
        if (cycle == BillingCycle.ANNUAL && !txtAnnualDiscount.getText().isBlank()) {
            try {
                discount = new BigDecimal(txtAnnualDiscount.getText().trim().replace(",", "."));
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException(I18n.trEn("Geçerli bir indirim yüzdesi girin (0-100).", "Enter a valid discount (0-100)."));
            }
        }

        if (editingRecord != null) {
            String id = editingRecord.getId();
            LocalDate createdAt = editingRecord.getCreatedAt();
            resultRecord = switch (cycle) {
                case MONTHLY -> new MonthlySubscription(id, title, amount, currency, category, createdAt, date, chkActive.isSelected(), email);
                case ANNUAL -> new AnnualSubscription(id, title, amount, currency, category, createdAt, date, chkActive.isSelected(), email, discount);
                case ONE_TIME -> new OneTimeExpense(id, title, amount, currency, category, createdAt, date, email);
            };
            resultRecord.setWorkspaceId(editingRecord.getWorkspaceId());
        } else if (cycle == BillingCycle.ANNUAL) {
            AnnualSubscription a = FinancialRecordFactory.createDiscountedAnnualSubscription(title, amount, currency, category, date, email, discount);
            a.setActive(chkActive.isSelected());
            resultRecord = a;
        } else if (cycle == BillingCycle.MONTHLY) {
            Subscription m = FinancialRecordFactory.createSubscription(BillingCycle.MONTHLY, title, amount, currency, category, date, email);
            m.setActive(chkActive.isSelected());
            resultRecord = m;
        } else {
            resultRecord = FinancialRecordFactory.createOneTimeExpense(title, amount, currency, category, date, email);
        }

        resultRecord.setDepartment(department);
        if (resultRecord instanceof Subscription s) {
            s.setLicenseTotalSeats(total);
            s.setLicenseUsedSeats(used);
            if (editingRecord instanceof Subscription old && old.isCancellationPlanned()) {
                s.scheduleCancellationPlan(old.getPlannedCancellationDate(), old.getReminderDaysBefore(), old.getCancellationReason());
            }
        }
        dispose();
    }

    public FinancialRecord getResultRecord() {
        return resultRecord;
    }
}
