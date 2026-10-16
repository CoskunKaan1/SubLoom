package com.subguard.ui;

import com.subguard.exception.BudgetExceededException;
import com.subguard.model.FinancialRecord;
import com.subguard.model.Subscription;
import com.subguard.pattern.observer.BudgetObserver;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.util.I18n;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Şirket Yönetimi (AccountType.COMPANY) Arayüzüne Özel Modül:
 * 1. Kurumsal Lisans Koltukları ve Kullanım Doluluğu (Seat Utilization)
 * 2. Departman / Ekip Bazlı Aylık ve Yıllık Maliyet Dağılımı
 */
public class CompanyLicenseAndDeptPanel extends JPanel implements BudgetObserver {

    private final BudgetAnalysisService budgetService;
    private final Runnable onDataModified;
    private final List<Runnable> themeUpdaters = new ArrayList<>();

    private final JPanel licenseListContainer = new JPanel();
    private final JPanel deptListContainer = new JPanel();
    private final JLabel lblLicenseSummaryBanner = new JLabel();

    public CompanyLicenseAndDeptPanel(BudgetAnalysisService budgetService, Runnable onDataModified) {
        this.budgetService = budgetService;
        this.onDataModified = onDataModified;

        setLayout(new GridLayout(1, 2, 16, 0));
        setBorder(new EmptyBorder(4, 0, 4, 0));
        setOpaque(false);

        add(createLicenseUtilizationCard());
        add(createDepartmentBreakdownCard());

        applyThemeStyles();
    }

    private JPanel createLicenseUtilizationCard() {
        JPanel card = new JPanel(new BorderLayout(0, 12));

        JPanel header = new JPanel(new BorderLayout(0, 8));
        header.setOpaque(false);

        JPanel titleStack = new JPanel(new GridLayout(2, 1, 0, 2));
        titleStack.setOpaque(false);
        JLabel title = new JLabel(I18n.trEn("LİSANS KOLTUKLARI VE KULLANIM DOLULUĞU", "LICENSE SEATS & UTILIZATION"));
        title.setFont(title.getFont().deriveFont(Font.BOLD, 13f));
        JLabel sub = new JLabel(I18n.trEn("Şirket aboneliklerindeki toplam koltuk (seat) kapasitesi ve aktif kullanım durumu",
                "Total license seat capacity and active utilization across company subscriptions"));
        sub.setFont(sub.getFont().deriveFont(Font.PLAIN, 11.5f));
        titleStack.add(title);
        titleStack.add(sub);

        JPanel banner = new JPanel(new BorderLayout());
        lblLicenseSummaryBanner.setFont(lblLicenseSummaryBanner.getFont().deriveFont(Font.BOLD, 12f));
        banner.add(lblLicenseSummaryBanner, BorderLayout.WEST);

        header.add(titleStack, BorderLayout.NORTH);
        header.add(banner, BorderLayout.SOUTH);

        licenseListContainer.setLayout(new BoxLayout(licenseListContainer, BoxLayout.Y_AXIS));
        licenseListContainer.setOpaque(false);

        JScrollPane scroll = new JScrollPane(licenseListContainer);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(14);

        card.add(header, BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);

        themeUpdaters.add(() -> {
            ThemePalette.styleCard(card, 16, 16, 18, 16, 18);
            title.setForeground(ThemePalette.textPrimary());
            sub.setForeground(ThemePalette.textMuted());
            ThemePalette.styleTintedBox(banner, 12, ThemePalette.info(), 10, 14, 10, 14);
            lblLicenseSummaryBanner.setForeground(ThemePalette.info());
        });

        return card;
    }

    private JPanel createDepartmentBreakdownCard() {
        JPanel card = new JPanel(new BorderLayout(0, 12));

        JPanel header = new JPanel(new GridLayout(2, 1, 0, 2));
        header.setOpaque(false);
        JLabel title = new JLabel(I18n.trEn("DEPARTMAN VE EKİP MALİYET DAĞILIMI", "DEPARTMENT & TEAM COST BREAKDOWN"));
        title.setFont(title.getFont().deriveFont(Font.BOLD, 13f));
        JLabel sub = new JLabel(I18n.trEn("Hangi departman veya ekip için aylık ve yıllık ne kadar yazılım bütçesi ayrılıyor?",
                "Monthly and annual software spend breakdown by department or team"));
        sub.setFont(sub.getFont().deriveFont(Font.PLAIN, 11.5f));
        header.add(title);
        header.add(sub);

        deptListContainer.setLayout(new BoxLayout(deptListContainer, BoxLayout.Y_AXIS));
        deptListContainer.setOpaque(false);

        JScrollPane scroll = new JScrollPane(deptListContainer);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(14);

        card.add(header, BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);

        themeUpdaters.add(() -> {
            ThemePalette.styleCard(card, 16, 16, 18, 16, 18);
            title.setForeground(ThemePalette.textPrimary());
            sub.setForeground(ThemePalette.textMuted());
        });

        return card;
    }

    public final void applyThemeStyles() {
        for (Runnable r : themeUpdaters) {
            r.run();
        }
        refreshContent();
    }

    public final void refreshContent() {
        populateLicenses();
        populateDepartments();
        revalidate();
        repaint();
    }

    private void populateLicenses() {
        licenseListContainer.removeAll();
        int totalSeats = budgetService.getTotalLicenseSeats();
        int usedSeats = budgetService.getUsedLicenseSeats();
        int idleSeats = Math.max(0, totalSeats - usedSeats);
        int utilPct = totalSeats > 0 ? Math.round((usedSeats * 100f) / totalSeats) : 0;

        lblLicenseSummaryBanner.setText(I18n.trEn(
                String.format("Toplam Lisans: %d Koltuk  •  Kullanılan: %d (%%%d Doluluk)  •  Boşta: %d Koltuk",
                        totalSeats, usedSeats, utilPct, idleSeats),
                String.format("Total Seats: %d  •  Used: %d (%d%% Utilization)  •  Available: %d Seats",
                        totalSeats, usedSeats, utilPct, idleSeats)
        ));

        List<Subscription> activeSubs = budgetService.getAllRecords().stream()
                .filter(Subscription.class::isInstance)
                .map(Subscription.class::cast)
                .filter(Subscription::isActive)
                .toList();

        if (activeSubs.isEmpty()) {
            JLabel empty = new JLabel(I18n.trEn("Aktif şirket aboneliği bulunmuyor.", "No active company subscriptions."));
            empty.setForeground(ThemePalette.textMuted());
            empty.setBorder(new EmptyBorder(20, 4, 20, 4));
            licenseListContainer.add(empty);
            return;
        }

        for (Subscription sub : activeSubs) {
            JPanel item = new JPanel(new BorderLayout(12, 4));
            ThemePalette.styleElevatedCard(item, 12, 10, 14, 10, 14);
            item.setMaximumSize(new Dimension(Integer.MAX_VALUE, 68));

            int used = sub.getLicenseUsedSeats();
            int total = sub.getLicenseTotalSeats();
            int pct = total > 0 ? Math.round((used * 100f) / total) : 100;
            Color badgeColor = pct < 60 ? ThemePalette.warning() : ThemePalette.success();

            JLabel badge = new JLabel(used + " / " + total + I18n.trEn(" Lisans", " Seats"), SwingConstants.CENTER);
            badge.setFont(badge.getFont().deriveFont(Font.BOLD, 11.5f));
            badge.setForeground(badgeColor);
            badge.setPreferredSize(new Dimension(96, 28));
            ThemePalette.styleTintedBox(badge, 999, badgeColor, 0, 0, 0, 0);

            JPanel mid = new JPanel(new GridLayout(2, 1, 0, 2));
            mid.setOpaque(false);
            JLabel lblName = new JLabel(sub.getTitle() + "  •  " + sub.getDepartment());
            lblName.setFont(lblName.getFont().deriveFont(Font.BOLD, 12.5f));
            lblName.setForeground(ThemePalette.textPrimary());

            BigDecimal monthlyTRY = sub.calculateMonthlyCostInTRY(budgetService.getExchangeRateProvider());
            BigDecimal perSeatTRY = total > 0
                    ? monthlyTRY.divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP)
                    : monthlyTRY;

            JLabel lblMeta = new JLabel(I18n.trEn(
                    String.format("Doluluk: %%%d  |  Koltuk Başına Maliyet: %.2f ₺/ay", pct, perSeatTRY),
                    String.format("Utilization: %d%%  |  Cost per Seat: %.2f ₺/mo", pct, perSeatTRY)
            ));
            lblMeta.setFont(lblMeta.getFont().deriveFont(Font.PLAIN, 11f));
            lblMeta.setForeground(ThemePalette.textMuted());

            mid.add(lblName);
            mid.add(lblMeta);

            JButton btnEditSeats = new JButton(I18n.trEn("Koltuk Düzenle", "Edit Seats"));
            ThemePalette.styleTintedButton(btnEditSeats, 10, ThemePalette.primary(), "5,10,5,10");
            btnEditSeats.setFont(btnEditSeats.getFont().deriveFont(Font.BOLD, 11f));
            btnEditSeats.addActionListener(e -> promptUpdateSeats(sub));

            item.add(badge, BorderLayout.WEST);
            item.add(mid, BorderLayout.CENTER);
            item.add(btnEditSeats, BorderLayout.EAST);

            licenseListContainer.add(item);
            licenseListContainer.add(Box.createVerticalStrut(8));
        }
    }

    private void promptUpdateSeats(Subscription sub) {
        JTextField txtTotal = new JTextField(String.valueOf(sub.getLicenseTotalSeats()), 6);
        JTextField txtUsed = new JTextField(String.valueOf(sub.getLicenseUsedSeats()), 6);
        JPanel p = new JPanel(new GridLayout(2, 2, 8, 8));
        p.add(new JLabel(I18n.trEn("Toplam Lisans Koltuğu:", "Total License Seats:")));
        p.add(txtTotal);
        p.add(new JLabel(I18n.trEn("Kullanılan Lisans Koltuğu:", "Used License Seats:")));
        p.add(txtUsed);

        int res = JOptionPane.showConfirmDialog(this, p,
                sub.getTitle() + " — " + I18n.trEn("Lisans Sayısını Güncelle", "Update License Seats"),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (res == JOptionPane.OK_OPTION) {
            try {
                int total = Integer.parseInt(txtTotal.getText().trim());
                int used = Integer.parseInt(txtUsed.getText().trim());
                sub.setLicenseTotalSeats(total);
                sub.setLicenseUsedSeats(used);
                budgetService.updateRecord(sub);
                if (onDataModified != null) onDataModified.run();
                refreshContent();
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this,
                        I18n.trEn("Lütfen geçerli tam sayılar girin.", "Please enter valid integer seat counts."),
                        I18n.trEn("Hata", "Error"), JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void populateDepartments() {
        deptListContainer.removeAll();
        Map<String, BigDecimal> depts = budgetService.getDepartmentBreakdownInTRY();
        BigDecimal totalMonthly = budgetService.calculateTotalMonthlyCostInTRY();

        if (depts.isEmpty() || totalMonthly.compareTo(BigDecimal.ZERO) <= 0) {
            JLabel empty = new JLabel(I18n.trEn("Departman maliyet verisi bulunmuyor.", "No department cost data available."));
            empty.setForeground(ThemePalette.textMuted());
            empty.setBorder(new EmptyBorder(20, 4, 20, 4));
            deptListContainer.add(empty);
            return;
        }

        for (Map.Entry<String, BigDecimal> entry : depts.entrySet()) {
            String deptName = entry.getKey();
            BigDecimal monthlyCost = entry.getValue();
            BigDecimal annualCost = monthlyCost.multiply(new BigDecimal("12")).setScale(2, RoundingMode.HALF_UP);
            BigDecimal pct = monthlyCost.multiply(new BigDecimal("100")).divide(totalMonthly, 1, RoundingMode.HALF_UP);

            JPanel item = new JPanel(new BorderLayout(12, 4));
            ThemePalette.styleElevatedCard(item, 12, 10, 14, 10, 14);
            item.setMaximumSize(new Dimension(Integer.MAX_VALUE, 68));

            JLabel badge = new JLabel("%" + pct.toPlainString(), SwingConstants.CENTER);
            badge.setFont(badge.getFont().deriveFont(Font.BOLD, 11.5f));
            badge.setForeground(ThemePalette.purple());
            badge.setPreferredSize(new Dimension(68, 28));
            ThemePalette.styleTintedBox(badge, 999, ThemePalette.purple(), 0, 0, 0, 0);

            JPanel mid = new JPanel(new GridLayout(2, 1, 0, 2));
            mid.setOpaque(false);
            JLabel lblDept = new JLabel("" + deptName);
            lblDept.setFont(lblDept.getFont().deriveFont(Font.BOLD, 12.5f));
            lblDept.setForeground(ThemePalette.textPrimary());

            JLabel lblSub = new JLabel(I18n.trEn(
                    String.format("Yıllık Tahmini Yük: %.2f ₺", annualCost),
                    String.format("Estimated Annual Spend: %.2f ₺", annualCost)
            ));
            lblSub.setFont(lblSub.getFont().deriveFont(Font.PLAIN, 11f));
            lblSub.setForeground(ThemePalette.textMuted());

            mid.add(lblDept);
            mid.add(lblSub);

            JLabel lblAmt = new JLabel(String.format(I18n.trEn("%.2f ₺ / ay", "%.2f ₺ / mo"), monthlyCost));
            lblAmt.setFont(lblAmt.getFont().deriveFont(Font.BOLD, 12.5f));
            lblAmt.setForeground(ThemePalette.textPrimary());

            item.add(badge, BorderLayout.WEST);
            item.add(mid, BorderLayout.CENTER);
            item.add(lblAmt, BorderLayout.EAST);

            deptListContainer.add(item);
            deptListContainer.add(Box.createVerticalStrut(8));
        }
    }

    @Override
    public void onRecordAdded(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        refreshContent();
    }

    @Override
    public void onRecordRemoved(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        refreshContent();
    }

    @Override
    public void onRecordUpdated(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        refreshContent();
    }

    @Override
    public void onBudgetLimitChanged(BigDecimal newLimitInTRY, BigDecimal currentMonthlyTotalInTRY) {
        refreshContent();
    }

    @Override
    public void onExchangeRatesUpdated(BigDecimal currentMonthlyTotalInTRY) {
        refreshContent();
    }

    @Override
    public void onBudgetExceeded(BudgetExceededException exception) {
        refreshContent();
    }
}
