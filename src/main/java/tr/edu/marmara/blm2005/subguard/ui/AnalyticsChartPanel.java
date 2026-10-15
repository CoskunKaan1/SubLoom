package tr.edu.marmara.blm2005.subguard.ui;

import tr.edu.marmara.blm2005.subguard.exception.BudgetExceededException;
import tr.edu.marmara.blm2005.subguard.model.Category;
import tr.edu.marmara.blm2005.subguard.model.FinancialRecord;
import tr.edu.marmara.blm2005.subguard.pattern.observer.BudgetObserver;
import tr.edu.marmara.blm2005.subguard.service.BudgetAnalysisService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.RoundRectangle2D;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Adım 4: Graphics2D ile özel çizimli (Custom Painting) Kategori Harcama Pasta/Donut Grafiği
 * ve En Yüksek Maliyetli Kayıtlar Yatay Sütun Grafiği paneli.
 * BudgetObserver arayüzünü uygulayarak veri değiştiğinde grafikleri anlık yeniden çizer.
 */
public class AnalyticsChartPanel extends JPanel implements BudgetObserver {

    private final BudgetAnalysisService budgetService;
    private final PieChartCanvas pieCanvas = new PieChartCanvas();
    private final BarChartCanvas barCanvas = new BarChartCanvas();

    public AnalyticsChartPanel(BudgetAnalysisService budgetService) {
        this.budgetService = budgetService;
        setLayout(new GridLayout(1, 2, 16, 0));
        setBorder(new EmptyBorder(12, 16, 16, 16));

        add(createChartCard("KATEGORİ BAZLI AYLIK HARCAMA DAĞILIMI (DONUT GRAFİK)", pieCanvas));
        add(createChartCard("AYLIK TL MALİYETİ EN YÜKSEK İLK 6 KAYIT (SÜTUN GRAFİK)", barCanvas));
    }

    private JPanel createChartCard(String title, JComponent canvas) {
        JPanel card = new JPanel(new BorderLayout(0, 8));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(128, 128, 128, 60), 1),
                new EmptyBorder(12, 14, 12, 14)
        ));
        JLabel lblTitle = new JLabel(title);
        lblTitle.setFont(lblTitle.getFont().deriveFont(Font.BOLD, 12.5f));
        card.add(lblTitle, BorderLayout.NORTH);
        card.add(canvas, BorderLayout.CENTER);
        return card;
    }

    public void refreshCharts() {
        pieCanvas.repaint();
        barCanvas.repaint();
    }

    @Override
    public void onRecordAdded(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        refreshCharts();
    }

    @Override
    public void onRecordRemoved(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        refreshCharts();
    }

    @Override
    public void onRecordUpdated(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        refreshCharts();
    }

    @Override
    public void onBudgetLimitChanged(BigDecimal newLimitInTRY, BigDecimal currentMonthlyTotalInTRY) {
        refreshCharts();
    }

    @Override
    public void onExchangeRatesUpdated(BigDecimal currentMonthlyTotalInTRY) {
        refreshCharts();
    }

    @Override
    public void onBudgetExceeded(BudgetExceededException exception) {
        refreshCharts();
    }

    /**
     * Kategori bazlı Donut/Pasta grafiği çizen iç sınıf.
     */
    private class PieChartCanvas extends JPanel {
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            Map<Category, BigDecimal> breakdown = budgetService.getCategoryBreakdownInTRY();
            BigDecimal total = budgetService.calculateTotalMonthlyCostInTRY();

            int w = getWidth();
            int h = getHeight();

            if (total.compareTo(BigDecimal.ZERO) <= 0 || breakdown.isEmpty()) {
                g2.setFont(getFont().deriveFont(Font.ITALIC, 13f));
                g2.drawString("Görselleştirilecek aktif harcama kaydı bulunmuyor.", 30, h / 2);
                g2.dispose();
                return;
            }

            int diameter = Math.min(w / 2 - 20, h - 40);
            diameter = Math.max(diameter, 120);
            int pieX = 20;
            int pieY = (h - diameter) / 2;

            double startAngle = 90.0;
            for (Map.Entry<Category, BigDecimal> entry : breakdown.entrySet()) {
                double ratio = entry.getValue().doubleValue() / total.doubleValue();
                double arcAngle = ratio * 360.0;

                g2.setColor(entry.getKey().getChartColor());
                g2.fill(new Arc2D.Double(pieX, pieY, diameter, diameter, startAngle, -arcAngle, Arc2D.PIE));
                startAngle -= arcAngle;
            }

            // Donut iç boşluğu
            int innerDiameter = (int) (diameter * 0.54);
            int innerX = pieX + (diameter - innerDiameter) / 2;
            int innerY = pieY + (diameter - innerDiameter) / 2;
            g2.setColor(getBackground());
            g2.fillOval(innerX, innerY, innerDiameter, innerDiameter);

            // Merkezde toplam tutar yazısı
            g2.setColor(getForeground());
            g2.setFont(getFont().deriveFont(Font.BOLD, 13f));
            String centerText = String.format("%.0f ₺", total);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(centerText, pieX + (diameter - fm.stringWidth(centerText)) / 2, pieY + diameter / 2 + 5);

            // Sağ tarafta Lejant (Renk kutuları, kategori adı, tutar ve yüzde)
            int legendX = pieX + diameter + 24;
            int legendY = Math.max(30, pieY + 10);
            g2.setFont(getFont().deriveFont(Font.PLAIN, 12f));

            for (Map.Entry<Category, BigDecimal> entry : breakdown.entrySet()) {
                BigDecimal pct = entry.getValue().multiply(new BigDecimal("100"))
                        .divide(total, 1, RoundingMode.HALF_UP);

                g2.setColor(entry.getKey().getChartColor());
                g2.fillRoundRect(legendX, legendY - 11, 13, 13, 4, 4);

                g2.setColor(getForeground());
                String label = String.format("%s: %.2f ₺ (%%%s)",
                        entry.getKey().getDisplayName(), entry.getValue(), pct.toPlainString());
                g2.drawString(label, legendX + 20, legendY);
                legendY += 26;
            }

            g2.dispose();
        }
    }

    /**
     * En yüksek maliyetli ilk 6 kaydı yatay bar grafiği olarak çizen iç sınıf.
     */
    private class BarChartCanvas extends JPanel {
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            List<FinancialRecord> sorted = budgetService.getAllRecords().stream()
                    .sorted(Comparator.comparing(
                            (FinancialRecord r) -> r.calculateMonthlyCostInTRY(budgetService.getExchangeRateProvider())
                    ).reversed())
                    .limit(6)
                    .collect(Collectors.toList());

            int w = getWidth();
            int h = getHeight();

            if (sorted.isEmpty()) {
                g2.drawString("Kayıt yok.", 30, h / 2);
                g2.dispose();
                return;
            }

            BigDecimal maxCost = sorted.get(0).calculateMonthlyCostInTRY(budgetService.getExchangeRateProvider());
            if (maxCost.compareTo(BigDecimal.ZERO) <= 0) {
                maxCost = BigDecimal.ONE;
            }

            int startY = 24;
            int rowHeight = Math.min(44, Math.max(30, (h - 30) / Math.max(1, sorted.size())));
            int labelWidth = 155;
            int maxBarWidth = Math.max(80, w - labelWidth - 115);

            g2.setFont(getFont().deriveFont(Font.PLAIN, 12f));

            for (FinancialRecord rec : sorted) {
                BigDecimal cost = rec.calculateMonthlyCostInTRY(budgetService.getExchangeRateProvider());
                double ratio = cost.doubleValue() / maxCost.doubleValue();
                int barWidth = Math.max(6, (int) (ratio * maxBarWidth));

                // Başlık
                g2.setColor(getForeground());
                String title = rec.getTitle();
                if (title.length() > 20) {
                    title = title.substring(0, 18) + "..";
                }
                g2.drawString(title, 10, startY + 15);

                // Çubuk
                g2.setColor(rec.getCategory().getChartColor());
                g2.fill(new RoundRectangle2D.Double(labelWidth, startY, barWidth, 20, 8, 8));

                // Tutar etiketi
                g2.setColor(getForeground());
                g2.drawString(String.format("%.2f ₺", cost), labelWidth + barWidth + 8, startY + 15);

                startY += rowHeight;
            }

            g2.dispose();
        }
    }
}
