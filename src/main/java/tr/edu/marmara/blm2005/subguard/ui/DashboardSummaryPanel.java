package tr.edu.marmara.blm2005.subguard.ui;

import tr.edu.marmara.blm2005.subguard.exception.BudgetExceededException;
import tr.edu.marmara.blm2005.subguard.model.FinancialRecord;
import tr.edu.marmara.blm2005.subguard.model.Subscription;
import tr.edu.marmara.blm2005.subguard.pattern.observer.BudgetObserver;
import tr.edu.marmara.blm2005.subguard.service.BudgetAnalysisService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/**
 * Ana pencerenin üst kısmında yer alan 4 özet bütçe kartını ve bütçe doluluk çubuğunu barındıran panel.
 * BudgetObserver arayüzünü uygulayarak kayıt veya kur değiştiğinde otomatik yenilenir.
 */
public class DashboardSummaryPanel extends JPanel implements BudgetObserver {

    private final BudgetAnalysisService budgetService;

    private final JLabel lblMonthlyTotalValue = new JLabel("0.00 ₺");
    private final JLabel lblAnnualProjectionSub = new JLabel("Yıllık Projeksiyon: 0.00 ₺");

    private final JLabel lblBudgetLimitValue = new JLabel("0.00 ₺");
    private final JLabel lblRemainingBudgetSub = new JLabel("Kalan: 0.00 ₺");

    private final JLabel lblActiveCountValue = new JLabel("0 Aktif");
    private final JLabel lblTotalRecordsSub = new JLabel("Toplam Kayıt: 0");

    private final JLabel lblUpcomingValue = new JLabel("0 Ödeme");
    private final JLabel lblNearestUpcomingSub = new JLabel("7 gün içinde ödeme yok");

    private final JProgressBar budgetProgressBar = new JProgressBar(0, 100);
    private final JLabel lblBudgetAlertBanner = new JLabel("Bütçe durumu dengeli.");

    public DashboardSummaryPanel(BudgetAnalysisService budgetService) {
        this.budgetService = budgetService;
        setLayout(new BorderLayout(0, 10));
        setBorder(new EmptyBorder(10, 16, 6, 16));

        JPanel cardsGrid = new JPanel(new GridLayout(1, 4, 14, 0));
        cardsGrid.add(createMetricCard("AYLIK TOPLAM MALİYET", lblMonthlyTotalValue, lblAnnualProjectionSub, new Color(59, 130, 246)));
        cardsGrid.add(createMetricCard("AYLIK BÜTÇE LİMİTİ", lblBudgetLimitValue, lblRemainingBudgetSub, new Color(16, 185, 129)));
        cardsGrid.add(createMetricCard("AKTİF ABONELİKLER", lblActiveCountValue, lblTotalRecordsSub, new Color(139, 92, 246)));
        cardsGrid.add(createMetricCard("YAKLAŞAN ÖDEMELER (7 GÜN)", lblUpcomingValue, lblNearestUpcomingSub, new Color(245, 158, 11)));

        JPanel progressContainer = new JPanel(new BorderLayout(12, 4));
        progressContainer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(120, 120, 120, 60), 1, true),
                new EmptyBorder(8, 12, 8, 12)
        ));

        budgetProgressBar.setStringPainted(true);
        budgetProgressBar.setPreferredSize(new Dimension(200, 22));
        lblBudgetAlertBanner.setFont(lblBudgetAlertBanner.getFont().deriveFont(Font.BOLD, 12.5f));

        progressContainer.add(lblBudgetAlertBanner, BorderLayout.WEST);
        progressContainer.add(budgetProgressBar, BorderLayout.CENTER);

        add(cardsGrid, BorderLayout.CENTER);
        add(progressContainer, BorderLayout.SOUTH);

        refreshSummaryCards();
    }

    private JPanel createMetricCard(String headerTitle, JLabel mainValueLabel, JLabel subtitleLabel, Color accentColor) {
        JPanel card = new JPanel(new BorderLayout(0, 6));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(3, 0, 0, 0, accentColor),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(new Color(128, 128, 128, 60), 1),
                        new EmptyBorder(10, 14, 10, 14)
                )
        ));

        JLabel lblHeader = new JLabel(headerTitle);
        lblHeader.setFont(lblHeader.getFont().deriveFont(Font.BOLD, 11f));
        lblHeader.setForeground(new Color(150, 155, 165));

        mainValueLabel.setFont(mainValueLabel.getFont().deriveFont(Font.BOLD, 20f));
        subtitleLabel.setFont(subtitleLabel.getFont().deriveFont(Font.PLAIN, 12f));

        card.add(lblHeader, BorderLayout.NORTH);
        card.add(mainValueLabel, BorderLayout.CENTER);
        card.add(subtitleLabel, BorderLayout.SOUTH);
        return card;
    }

    public final void refreshSummaryCards() {
        BigDecimal monthlyTotal = budgetService.calculateTotalMonthlyCostInTRY();
        BigDecimal annualTotal = budgetService.calculateAnnualProjectionInTRY();
        BigDecimal limit = budgetService.getMonthlyBudgetLimitTRY();
        BigDecimal remaining = budgetService.calculateRemainingBudgetInTRY();

        lblMonthlyTotalValue.setText(String.format("%.2f ₺", monthlyTotal));
        lblAnnualProjectionSub.setText(String.format("Yıllık Projeksiyon: %.2f ₺", annualTotal));

        lblBudgetLimitValue.setText(String.format("%.2f ₺", limit));
        if (remaining.compareTo(BigDecimal.ZERO) >= 0) {
            lblRemainingBudgetSub.setText(String.format("Kalan Bütçe: +%.2f ₺", remaining));
            lblRemainingBudgetSub.setForeground(new Color(34, 197, 94));
        } else {
            lblRemainingBudgetSub.setText(String.format("Limit Aşımı: %.2f ₺", remaining));
            lblRemainingBudgetSub.setForeground(new Color(239, 68, 68));
        }

        long activeSubs = budgetService.getActiveSubscriptionCount();
        int totalRecords = budgetService.getAllRecords().size();
        lblActiveCountValue.setText(activeSubs + " Aktif Abonelik");
        lblTotalRecordsSub.setText("Toplam Kayıt: " + totalRecords);

        LocalDate today = LocalDate.now();
        List<Subscription> upcoming = budgetService.getUpcomingSubscriptions(today, 7);
        lblUpcomingValue.setText(upcoming.size() + " Abonelik");
        if (upcoming.isEmpty()) {
            lblNearestUpcomingSub.setText("7 gün içinde yenilenme yok");
        } else {
            Subscription nearest = upcoming.get(0);
            lblNearestUpcomingSub.setText(String.format("En yakın: %s (%d gün)",
                    nearest.getTitle(), nearest.getDaysUntilNextBilling(today)));
        }

        int usagePercent = 0;
        if (limit.compareTo(BigDecimal.ZERO) > 0) {
            usagePercent = monthlyTotal.multiply(new BigDecimal("100"))
                    .divide(limit, 0, RoundingMode.HALF_UP)
                    .intValue();
        }
        budgetProgressBar.setValue(Math.min(usagePercent, 100));
        budgetProgressBar.setString("Bütçe Kullanımı: %" + usagePercent);

        if (monthlyTotal.compareTo(limit) > 0) {
            BigDecimal exceeded = monthlyTotal.subtract(limit);
            lblBudgetAlertBanner.setText(String.format("UYARI: Aylık bütçe limiti %.2f ₺ aşıldı!", exceeded));
            lblBudgetAlertBanner.setForeground(new Color(239, 68, 68));
            budgetProgressBar.setForeground(new Color(239, 68, 68));
        } else {
            lblBudgetAlertBanner.setText("Bütçe Durumu: Aylık limit dahilinde");
            lblBudgetAlertBanner.setForeground(new Color(34, 197, 94));
            budgetProgressBar.setForeground(new Color(59, 130, 246));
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
}
