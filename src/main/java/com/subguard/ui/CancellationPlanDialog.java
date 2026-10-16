package com.subguard.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.subguard.model.Subscription;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.ServiceTemplateCatalog;
import com.subguard.util.I18n;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.net.URI;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Abonelik İptal Planlama ve Yenileme Öncesi Hatırlatıcı Diyaloğu (Madde 9).
 * İptal planlaması ile gerçek sağlayıcı iptalini açıkça birbirinden ayırır ve
 * sağlayıcının resmi iptal sayfasına yönlendirme bağlantısı sunar.
 */
public class CancellationPlanDialog extends JDialog {

    private final Subscription subscription;
    private final BudgetAnalysisService budgetService;
    private boolean saved = false;

    private final JCheckBox chkEnablePlan = new JCheckBox();
    private final JTextField txtCancelDate = new JTextField(14);
    private final JComboBox<String> cmbReminderDays = new JComboBox<>();
    private final JTextField txtReason = new JTextField(24);

    public CancellationPlanDialog(Window owner, Subscription subscription, BudgetAnalysisService budgetService) {
        super(owner, I18n.trEn("İptal Planlama ve Hatırlatıcı — ", "Cancellation Plan & Reminder — ") + subscription.getTitle(),
                ModalityType.APPLICATION_MODAL);
        this.subscription = subscription;
        this.budgetService = budgetService;

        initUI(owner);
    }

    private void initUI(Window owner) {
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(ThemePalette.bgBase());
        root.setBorder(new EmptyBorder(18, 22, 18, 22));

        // 1. Önemli Bilgilendirme Kutusu: İptal Planı vs Gerçek İptal Ayrımı
        JPanel warningBanner = new JPanel(new BorderLayout(10, 6));
        ThemePalette.styleTintedBox(warningBanner, 12, ThemePalette.warning(), 12, 14, 12, 14);

        JLabel lblWarnTitle = new JLabel(I18n.trEn(
                "İptal Planlaması ile Gerçek İptal İşlemi Farklıdır",
                "Cancellation Planning vs. Actual Provider Cancellation"
        ));
        lblWarnTitle.setFont(lblWarnTitle.getFont().deriveFont(Font.BOLD, 12.5f));
        lblWarnTitle.setForeground(ThemePalette.warning());

        JLabel lblWarnBody = new JLabel("<html><body style='width: 480px'>" + I18n.trEn(
                "Burada oluşturacağınız iptal planı ve hatırlatıcı, ödeme çekilmeden önce sizi SubGuard üzerinden uyarır; "
                        + "ancak sağlayıcı (Netflix, Spotify, Adobe vb.) üzerindeki aboneliğinizi <b>otomatik olarak iptal etmez</b>. "
                        + "Gerçek iptal işlemi için aşağıdaki resmi sağlayıcı bağlantısını kullanabilirsiniz.",
                "Creating a cancellation plan or reminder here alerts you inside SubGuard before renewal, "
                        + "but <b>does NOT automatically cancel</b> your subscription with the provider. "
                        + "Use the official provider link below to complete the actual cancellation."
        ) + "</body></html>");
        lblWarnBody.setFont(lblWarnBody.getFont().deriveFont(Font.PLAIN, 11.5f));
        lblWarnBody.setForeground(ThemePalette.textSecondary());

        warningBanner.add(lblWarnTitle, BorderLayout.NORTH);
        warningBanner.add(lblWarnBody, BorderLayout.CENTER);

        String officialUrl = ServiceTemplateCatalog.getOfficialCancellationUrl(subscription.getTitle());
        if (officialUrl != null) {
            JButton btnOpenProvider = new JButton(I18n.trEn(
                    "Sağlayıcının Resmi İptal / Hesap Sayfasına Git (" + officialUrl + ")",
                    "Open Provider's Official Cancellation Page (" + officialUrl + ")"
            ));
            ThemePalette.styleTintedButton(btnOpenProvider, 10, ThemePalette.info(), "6,12,6,12");
            btnOpenProvider.setFont(btnOpenProvider.getFont().deriveFont(Font.BOLD, 11.5f));
            btnOpenProvider.addActionListener(e -> openUrl(officialUrl));
            warningBanner.add(btnOpenProvider, BorderLayout.SOUTH);
        }

        // 2. Form Alanları Kartı
        JPanel formCard = new JPanel(new GridBagLayout());
        ThemePalette.styleCard(formCard, 14, 16, 18, 16, 18);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        LocalDate nextBilling = subscription.getNextBillingDate(LocalDate.now());
        JLabel lblNextBillingInfo = new JLabel(I18n.trEn(
                "Sıradaki Yenileme Tarihi: " + nextBilling + " (" + subscription.getDaysUntilNextBilling(LocalDate.now()) + " gün kaldı)",
                "Next Renewal Date: " + nextBilling + " (" + subscription.getDaysUntilNextBilling(LocalDate.now()) + " days left)"
        ));
        lblNextBillingInfo.setFont(lblNextBillingInfo.getFont().deriveFont(Font.BOLD, 12.5f));
        lblNextBillingInfo.setForeground(ThemePalette.info());

        chkEnablePlan.setText(I18n.trEn("Bu abonelik için İptal Planı takibini etkinleştir", "Enable Cancellation Plan tracking for this subscription"));
        chkEnablePlan.setFont(chkEnablePlan.getFont().deriveFont(Font.BOLD, 12.5f));
        chkEnablePlan.setForeground(ThemePalette.textPrimary());
        chkEnablePlan.setOpaque(false);
        chkEnablePlan.setSelected(subscription.isCancellationPlanned());

        LocalDate defaultCancelDate = subscription.getPlannedCancellationDate() != null
                ? subscription.getPlannedCancellationDate()
                : nextBilling.minusDays(2);
        txtCancelDate.setText(defaultCancelDate.toString());
        txtCancelDate.putClientProperty(FlatClientProperties.STYLE, "arc: 10");

        cmbReminderDays.addItem("1 " + I18n.trEn("gün önce hatırlat", "day before"));
        cmbReminderDays.addItem("3 " + I18n.trEn("gün önce hatırlat", "days before"));
        cmbReminderDays.addItem("7 " + I18n.trEn("gün önce hatırlat", "days before"));
        cmbReminderDays.addItem("14 " + I18n.trEn("gün önce hatırlat", "days before"));
        cmbReminderDays.putClientProperty(FlatClientProperties.STYLE, "arc: 10");
        int rem = subscription.getReminderDaysBefore();
        if (rem == 1) cmbReminderDays.setSelectedIndex(0);
        else if (rem == 7) cmbReminderDays.setSelectedIndex(2);
        else if (rem == 14) cmbReminderDays.setSelectedIndex(3);
        else cmbReminderDays.setSelectedIndex(1);

        txtReason.setText(subscription.getCancellationReason());
        txtReason.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT,
                I18n.trEn("Örn: Deneme süresi bitiyor / Kullanılmıyor / Yıllık plana geçilecek", "e.g., Trial ending / Underutilized"));
        txtReason.putClientProperty(FlatClientProperties.STYLE, "arc: 10");

        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        formCard.add(lblNextBillingInfo, gbc);

        gbc.gridy = 1;
        formCard.add(chkEnablePlan, gbc);

        gbc.gridwidth = 1;
        addRow(formCard, gbc, 2, I18n.trEn("Planlanan İptal Tarihi (YYYY-AA-GG):", "Target Cancellation Date (YYYY-MM-DD):"), txtCancelDate);
        addRow(formCard, gbc, 3, I18n.trEn("Yenileme / İptal Hatırlatıcısı:", "Renewal / Cancel Reminder:"), cmbReminderDays);
        addRow(formCard, gbc, 4, I18n.trEn("İptal Notu / Nedeni:", "Cancellation Note / Reason:"), txtReason);

        // 3. Alt Aksiyon Çubuğu
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);

        JButton btnClearPlan = new JButton(I18n.trEn("İptal Planını Kaldır", "Remove Cancellation Plan"));
        ThemePalette.styleTintedButton(btnClearPlan, 10, ThemePalette.danger(), "6,12,6,12");
        btnClearPlan.setVisible(subscription.isCancellationPlanned());
        btnClearPlan.addActionListener(e -> {
            subscription.setCancellationPlanned(false);
            subscription.setPlannedCancellationDate(null);
            subscription.setCancellationReason("");
            budgetService.updateRecord(subscription);
            saved = true;
            dispose();
        });

        JPanel rightBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightBtns.setOpaque(false);

        JButton btnCancel = new JButton(I18n.trEn("Vazgeç", "Close"));
        btnCancel.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 6,14,6,14");
        btnCancel.addActionListener(e -> dispose());

        JButton btnSave = new JButton(I18n.trEn("Planı ve Hatırlatıcıyı Kaydet", "Save Plan & Reminder"));
        btnSave.putClientProperty(FlatClientProperties.STYLE, "arc: 10; buttonType: default; margin: 6,16,6,16");
        btnSave.setFont(btnSave.getFont().deriveFont(Font.BOLD, 12.5f));
        btnSave.addActionListener(e -> onSave());

        rightBtns.add(btnCancel);
        rightBtns.add(btnSave);

        bottom.add(btnClearPlan, BorderLayout.WEST);
        bottom.add(rightBtns, BorderLayout.EAST);

        root.add(warningBanner, BorderLayout.NORTH);
        root.add(formCard, BorderLayout.CENTER);
        root.add(bottom, BorderLayout.SOUTH);

        setContentPane(root);
        pack();
        setMinimumSize(new Dimension(600, 420));
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    private void addRow(JPanel panel, GridBagConstraints gbc, int row, String labelText, JComponent comp) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.0;
        JLabel l = new JLabel(labelText);
        l.setFont(l.getFont().deriveFont(Font.BOLD, 12f));
        l.setForeground(ThemePalette.textSecondary());
        panel.add(l, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        panel.add(comp, gbc);
    }

    private void onSave() {
        try {
            LocalDate parsedDate = LocalDate.parse(txtCancelDate.getText().trim());
            int[] daysMap = {1, 3, 7, 14};
            int selectedRem = daysMap[Math.max(0, cmbReminderDays.getSelectedIndex())];

            subscription.setCancellationPlanned(chkEnablePlan.isSelected());
            subscription.setPlannedCancellationDate(chkEnablePlan.isSelected() ? parsedDate : null);
            subscription.setReminderDaysBefore(selectedRem);
            subscription.setCancellationReason(txtReason.getText().trim());

            budgetService.updateRecord(subscription);
            saved = true;
            dispose();
        } catch (DateTimeParseException ex) {
            JOptionPane.showMessageDialog(this,
                    I18n.trEn("Lütfen geçerli bir tarih girin (Örn: 2026-10-25).", "Please enter a valid date (YYYY-MM-DD)."),
                    I18n.trEn("Tarih Hatası", "Date Error"),
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private void openUrl(String url) {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(URI.create(url));
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                    I18n.trEn("Tarayıcı açılamadı. Bağlantı: ", "Could not open browser. Link: ") + url,
                    I18n.trEn("Bilgi", "Info"),
                    JOptionPane.INFORMATION_MESSAGE);
        }
    }

    public boolean isSaved() {
        return saved;
    }
}
