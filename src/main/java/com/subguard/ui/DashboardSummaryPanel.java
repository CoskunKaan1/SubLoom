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
import java.awt.geom.RoundRectangle2D;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Yeniden Tasarlanmış Fintech KPI Özet Şeridi:
 * Fazla dikey alan kaplamayan, yüksek kontrastlı 4 finansal gösterge kartı.
 * Hem Karanlık Mod (Midnight Slate) hem Aydınlık Mod (Crisp Daylight) için ThemePalette ile tam uyumludur.
 */
public class DashboardSummaryPanel extends JPanel implements BudgetObserver {

    private final BudgetAnalysisService budgetService;
    private final List<Runnable> themeUpdaters = new ArrayList<>();

    private final JLabel lblMonthlyTotal = new JLabel("0.00 ₺");
    private final JLabel lblAnnualSub = new JLabel("Yıllık: 0.00 ₺");

    private final JLabel lblBudgetRemaining = new JLabel("0.00 ₺");
    private final JLabel lblBudgetLimitSub = new JLabel("Limit: 0.00 ₺ (%0)");
    private final MiniProgressBar miniBudgetBar = new MiniProgressBar();

    private final JLabel lblActiveCount = new JLabel("0 Aktif");
    private final JLabel lblFxExposureSub = new JLabel("Kur Riski: %0 Döviz");

    private final JLabel lblUpcoming = new JLabel("0 Ödeme");
    private final JLabel lblUpcomingSub = new JLabel("7 gün içinde ödeme yok");

    public DashboardSummaryPanel(BudgetAnalysisService budgetService) {
        this.budgetService = budgetService;
        setLayout(new GridLayout(1, 4, 14, 0));
        setBorder(new EmptyBorder(0, 0, 12, 0));
        setOpaque(false);

        add(createMetricCard(() -> I18n.trEn("AYLIK TOPLAM YÜK", "MONTHLY FIXED BURN"), lblMonthlyTotal, lblAnnualSub, null, ThemePalette::info, "₺"));
        add(createMetricCard(() -> I18n.trEn("BÜTÇE DURUMU", "BUDGET HEALTH"), lblBudgetRemaining, lblBudgetLimitSub, miniBudgetBar, ThemePalette::success, "%"));
        add(createMetricCard(() -> I18n.trEn("ABONELİK & KUR RİSKİ", "SUBSCRIPTIONS & FX RISK"), lblActiveCount, lblFxExposureSub, null, ThemePalette::purple, ""));
        add(createMetricCard(() -> I18n.trEn("YAKLAŞAN ÖDEMELER", "UPCOMING PAYMENTS"), lblUpcoming, lblUpcomingSub, null, ThemePalette::warning, ""));

        applyThemeStyles();
        refreshSummaryCards();
    }

    private JPanel createMetricCard(Supplier<String> titleSupplier, JLabel mainVal, JLabel subVal,
                                    JComponent extraBottom, Supplier<Color> accentSupplier, String badgeSymbol) {
        JPanel card = new JPanel(new BorderLayout(0, 6)) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(accentSupplier.get());
                g2.fill(new RoundRectangle2D.Double(6, 14, 4, Math.max(12, getHeight() - 28), 4, 4));
                g2.dispose();
            }
        };

        // Üst Satır: Başlık + İkon Kapsülü
        JPanel top = new JPanel(new BorderLayout(6, 0));
        top.setOpaque(false);

        JLabel lblTitle = new JLabel(titleSupplier.get());
        lblTitle.setFont(lblTitle.getFont().deriveFont(Font.BOLD, 10.5f));

        JLabel badge = new JLabel(badgeSymbol, SwingConstants.CENTER);
        badge.setFont(badge.getFont().deriveFont(Font.BOLD, 11.5f));
        badge.setPreferredSize(new Dimension(28, 24));

        top.add(lblTitle, BorderLayout.WEST);
        top.add(badge, BorderLayout.EAST);

        // Ana Değer
        mainVal.setFont(mainVal.getFont().deriveFont(Font.BOLD, 20.5f));

        // Alt Bilgi + Varsa Mini İlerleme Çubuğu
        JPanel bottomBox = new JPanel(new BorderLayout(0, 5));
        bottomBox.setOpaque(false);
        subVal.setFont(subVal.getFont().deriveFont(Font.PLAIN, 11.5f));
        bottomBox.add(subVal, BorderLayout.NORTH);
        if (extraBottom != null) {
            bottomBox.add(extraBottom, BorderLayout.SOUTH);
        }

        card.add(top, BorderLayout.NORTH);
        card.add(mainVal, BorderLayout.CENTER);
        card.add(bottomBox, BorderLayout.SOUTH);

        themeUpdaters.add(() -> {
            Color accent = accentSupplier.get();
            // Sol 20px boşluk sayesinde dikey vurgu çizgisi ile metinler asla çakışmaz
            ThemePalette.styleCard(card, 16, 14, 20, 14, 16);
            lblTitle.setText(titleSupplier.get());
            lblTitle.setForeground(ThemePalette.textMuted());
            mainVal.setForeground(ThemePalette.textPrimary());
            subVal.setForeground(ThemePalette.textSecondary());
            badge.setForeground(accent);
            ThemePalette.styleTintedBox(badge, 8, accent, 0, 0, 0, 0);
        });

        return card;
    }

    public final void applyThemeStyles() {
        for (Runnable updater : themeUpdaters) {
            updater.run();
        }
        refreshSummaryCards();
    }

    public final void refreshSummaryCards() {
        BigDecimal monthlyTotal = budgetService.calculateTotalMonthlyCostInTRY();
        BigDecimal annualTotal = budgetService.calculateAnnualProjectionInTRY();
        BigDecimal limit = budgetService.getMonthlyBudgetLimitTRY();
        BigDecimal remaining = budgetService.calculateRemainingBudgetInTRY();

        lblMonthlyTotal.setText(String.format("%.2f ₺", monthlyTotal));
        lblMonthlyTotal.setForeground(ThemePalette.textPrimary());
        lblAnnualSub.setText(String.format(I18n.trEn("Yıllık Projeksiyon: %.2f ₺", "Annual Projection: %.2f ₺"), annualTotal));
        lblAnnualSub.setForeground(ThemePalette.textSecondary());

        double percent = 0.0;
        if (limit.compareTo(BigDecimal.ZERO) > 0) {
            percent = monthlyTotal.divide(limit, 4, RoundingMode.HALF_UP).doubleValue() * 100.0;
        }
        long roundedPct = Math.round(percent);

        if (remaining.compareTo(BigDecimal.ZERO) >= 0) {
            lblBudgetRemaining.setText(String.format(I18n.trEn("%.2f ₺ Kalan", "%.2f ₺ Remaining"), remaining));
            lblBudgetRemaining.setForeground(ThemePalette.textPrimary());
        } else {
            lblBudgetRemaining.setText(String.format(I18n.trEn("-%.2f ₺ Aşım!", "-%.2f ₺ Over!"), remaining.abs()));
            lblBudgetRemaining.setForeground(ThemePalette.danger());
        }
        lblBudgetLimitSub.setText(I18n.trEn(
                String.format("Limit: %.0f ₺  •  Doluluk: %%%d", limit, roundedPct),
                String.format("Limit: %.0f ₺  •  Usage: %d%%", limit, roundedPct)
        ));
        lblBudgetLimitSub.setForeground(ThemePalette.textSecondary());

        Color barColor = ThemePalette.success();
        if (percent > 100.0) {
            barColor = ThemePalette.danger();
        } else if (percent >= 80.0) {
            barColor = ThemePalette.warning();
        }
        miniBudgetBar.setProgress(Math.min(1.0, Math.max(0.0, percent / 100.0)), barColor);

        long activeCount = budgetService.getActiveSubscriptionCount();
        int totalCount = budgetService.getAllRecords().size();
        BigDecimal fxShare = budgetService.getForeignCurrencySharePercent();
        lblActiveCount.setText(String.format(I18n.trEn("%d Aktif / %d Kayıt", "%d Active / %d Records"), activeCount, totalCount));
        lblActiveCount.setForeground(ThemePalette.textPrimary());
        lblFxExposureSub.setText(I18n.trEn(
                String.format("Kur Riski: %%%s Döviz Maruziyeti", fxShare.toPlainString()),
                String.format("FX Exposure: %s%% Foreign Currency", fxShare.toPlainString())
        ));
        lblFxExposureSub.setForeground(ThemePalette.textSecondary());

        List<Subscription> upcoming = budgetService.getUpcomingSubscriptions(LocalDate.now(), 7);
        lblUpcoming.setText(String.format(I18n.trEn("%d Ödeme (7 Gün)", "%d Bills (7 Days)"), upcoming.size()));
        lblUpcoming.setForeground(ThemePalette.textPrimary());
        if (upcoming.isEmpty()) {
            lblUpcomingSub.setText(I18n.trEn("Yakın tarihte kritik ödeme yok", "No urgent bills in 7 days"));
            lblUpcomingSub.setForeground(ThemePalette.textSecondary());
        } else {
            Subscription nearest = upcoming.get(0);
            long days = nearest.getDaysUntilNextBilling(LocalDate.now());
            String when = days == 0 ? I18n.trEn("BUGÜN!", "TODAY!") : (days + I18n.trEn(" gün kaldı", " days left"));
            lblUpcomingSub.setText(I18n.trEn("En yakın: ", "Nearest: ") + nearest.getTitle() + " (" + when + ")");
            lblUpcomingSub.setForeground(days <= 3 ? ThemePalette.danger() : ThemePalette.warning());
        }
    }

    @Override
    public void onRecordAdded(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        refreshSummaryCards();
    }

    @Override
    public void onRecordRemoved(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        refreshSummaryCards();
    }

    @Override
    public void onRecordUpdated(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        refreshSummaryCards();
    }

    @Override
    public void onBudgetLimitChanged(BigDecimal newLimitInTRY, BigDecimal currentMonthlyTotalInTRY) {
        refreshSummaryCards();
    }

    @Override
    public void onExchangeRatesUpdated(BigDecimal currentMonthlyTotalInTRY) {
        refreshSummaryCards();
    }

    @Override
    public void onBudgetExceeded(BudgetExceededException exception) {
        refreshSummaryCards();
    }

    /**
     * Kart içinde zarif ince bütçe doluluk çubuğu.
     */
    private static class MiniProgressBar extends JComponent {
        private double ratio = 0.0;
        private Color fillColor = ThemePalette.success();

        MiniProgressBar() {
            setPreferredSize(new Dimension(100, 6));
        }

        void setProgress(double ratio, Color color) {
            this.ratio = ratio;
            this.fillColor = color;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            g2.setColor(ThemePalette.borderColor());
            g2.fillRoundRect(0, 0, w, h, h, h);
            int fillW = (int) Math.round(w * ratio);
            if (fillW > 0) {
                g2.setColor(fillColor);
                g2.fillRoundRect(0, 0, Math.max(h, fillW), h, h, h);
            }
            g2.dispose();
        }
    }
}
