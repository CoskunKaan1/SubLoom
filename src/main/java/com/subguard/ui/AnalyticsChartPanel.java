package com.subguard.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.subguard.exception.BudgetExceededException;
import com.subguard.model.Category;
import com.subguard.model.Currency;
import com.subguard.model.FinancialRecord;
import com.subguard.pattern.observer.BudgetObserver;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.util.I18n;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.RoundRectangle2D;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Gelişmiş 4'lü Görsel Analitik Paneli (2x2 Grid):
 * 1. Kategori Bazlı Harcama Dağılımı (Donut)
 * 2. En Yüksek Maliyetli 6 Harcama (Yatay Sütun)
 * 3. Döviz & Kur Riski Dağılımı (TRY vs USD/EUR/GBP + +%10 Kur Artışı Simülasyonu)
 * 4. E-Posta / Hesap Bazlı Maliyet Dağılımı
 */
public class AnalyticsChartPanel extends JPanel implements BudgetObserver {

    private final BudgetAnalysisService budgetService;
    private final PieChartCanvas pieCanvas = new PieChartCanvas();
    private final BarChartCanvas barCanvas = new BarChartCanvas();
    private final CurrencyExposureCanvas fxCanvas = new CurrencyExposureCanvas();
    private final AccountBreakdownCanvas accountCanvas = new AccountBreakdownCanvas();
    private final List<Runnable> themeUpdaters = new ArrayList<>();

    public AnalyticsChartPanel(BudgetAnalysisService budgetService) {
        this.budgetService = budgetService;
        setLayout(new GridLayout(2, 2, 14, 14));
        setBorder(new EmptyBorder(4, 0, 4, 0));
        setOpaque(false);

        add(createChartCard(
                () -> I18n.trEn("KATEGORİ BAZLI DAĞILIM", "SPENDING BY CATEGORY"),
                () -> I18n.trEn("Aylık TL cinsinden kategori payları", "Monthly category share in TRY"),
                pieCanvas));
        add(createChartCard(
                () -> I18n.trEn("EN YÜKSEK 6 HARCAMA", "TOP 6 EXPENSES"),
                () -> I18n.trEn("Bütçe yükü en yüksek abonelik ve giderler", "Largest subscriptions and recurring expenses"),
                barCanvas));
        add(createChartCard(
                () -> I18n.trEn("DÖVİZ & KUR RİSKİ MARUZİYETİ", "FX & CURRENCY RISK EXPOSURE"),
                () -> I18n.trEn("Para birimi dağılımı ve +%10 kur artışı duyarlılığı", "Currency breakdown and +10% FX shock sensitivity"),
                fxCanvas));
        add(createChartCard(
                () -> I18n.trEn("HESAP / E-POSTA BAZLI DAĞILIM", "BREAKDOWN BY ACCOUNT / EMAIL"),
                () -> I18n.trEn("Hangi e-posta hesabı veya kartta ne kadar harcanıyor?", "Monthly spend distribution by email or card"),
                accountCanvas));

        applyThemeStyles();
    }

    private JPanel createChartCard(Supplier<String> titleSupplier, Supplier<String> subtitleSupplier, JComponent canvas) {
        JPanel card = new JPanel(new BorderLayout(0, 8));

        JPanel header = new JPanel(new GridLayout(2, 1, 0, 2));
        header.setOpaque(false);

        JLabel lblTitle = new JLabel(titleSupplier.get());
        lblTitle.setFont(lblTitle.getFont().deriveFont(Font.BOLD, 12.5f));

        JLabel lblSub = new JLabel(subtitleSupplier.get());
        lblSub.setFont(lblSub.getFont().deriveFont(Font.PLAIN, 11f));

        header.add(lblTitle);
        header.add(lblSub);

        card.add(header, BorderLayout.NORTH);
        card.add(canvas, BorderLayout.CENTER);

        themeUpdaters.add(() -> {
            ThemePalette.styleCard(card, 16, 14, 18, 14, 18);
            lblTitle.setText(titleSupplier.get());
            lblSub.setText(subtitleSupplier.get());
            lblTitle.setForeground(ThemePalette.textPrimary());
            lblSub.setForeground(ThemePalette.textMuted());
        });

        return card;
    }

    public final void applyThemeStyles() {
        for (Runnable r : themeUpdaters) {
            r.run();
        }
        refreshCharts();
    }

    public void refreshCharts() {
        pieCanvas.repaint();
        barCanvas.repaint();
        fxCanvas.repaint();
        accountCanvas.repaint();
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
     * 1. Kategori bazlı Donut grafik tuvali.
     */
    private class PieChartCanvas extends JPanel {
        PieChartCanvas() {
            setOpaque(false);
        }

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
                drawEmptyState(g2, h, I18n.trEn("Görselleştirilecek aktif harcama bulunmuyor.", "No active spending to display."));
                g2.dispose();
                return;
            }

            int diameter = Math.min(w / 2 - 20, h - 20);
            diameter = Math.max(diameter, 100);
            int pieX = 12;
            int pieY = (h - diameter) / 2;

            double startAngle = 90.0;
            for (Map.Entry<Category, BigDecimal> entry : breakdown.entrySet()) {
                double ratio = entry.getValue().doubleValue() / total.doubleValue();
                double arcAngle = ratio * 360.0;
                g2.setColor(ThemePalette.categoryColor(entry.getKey()));
                g2.fill(new Arc2D.Double(pieX, pieY, diameter, diameter, startAngle, -arcAngle, Arc2D.PIE));
                startAngle -= arcAngle;
            }

            int innerDiameter = (int) (diameter * 0.60);
            int innerX = pieX + (diameter - innerDiameter) / 2;
            int innerY = pieY + (diameter - innerDiameter) / 2;

            g2.setColor(ThemePalette.bgCard());
            g2.fillOval(innerX, innerY, innerDiameter, innerDiameter);

            g2.setColor(ThemePalette.textPrimary());
            g2.setFont(getFont().deriveFont(Font.BOLD, 13f));
            String centerText = String.format("%.0f ₺", total);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(centerText, pieX + (diameter - fm.stringWidth(centerText)) / 2, pieY + diameter / 2 + 5);

            int legendX = pieX + diameter + 18;
            int legendY = Math.max(20, pieY + 12);
            g2.setFont(getFont().deriveFont(Font.PLAIN, 11.5f));

            for (Map.Entry<Category, BigDecimal> entry : breakdown.entrySet()) {
                BigDecimal pct = entry.getValue().multiply(new BigDecimal("100"))
                        .divide(total, 1, RoundingMode.HALF_UP);
                g2.setColor(ThemePalette.categoryColor(entry.getKey()));
                g2.fillRoundRect(legendX, legendY - 10, 10, 10, 4, 4);
                g2.setColor(ThemePalette.textSecondary());
                String label = String.format(I18n.isEnglish() ? "%s: %.2f ₺ (%s%%)" : "%s: %.2f ₺ (%%%s)",
                        entry.getKey().getDisplayName(), entry.getValue(), pct.toPlainString());
                g2.drawString(label, legendX + 16, legendY);
                legendY += 22;
            }
            g2.dispose();
        }
    }

    /**
     * 2. En yüksek maliyetli 6 kaydı çizen yatay bar grafiği.
     */
    private class BarChartCanvas extends JPanel {
        BarChartCanvas() {
            setOpaque(false);
        }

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
                drawEmptyState(g2, h, I18n.trEn("Kayıt bulunamadı.", "No records found."));
                g2.dispose();
                return;
            }

            BigDecimal maxCost = sorted.get(0).calculateMonthlyCostInTRY(budgetService.getExchangeRateProvider());
            if (maxCost.compareTo(BigDecimal.ZERO) <= 0) maxCost = BigDecimal.ONE;

            int startY = 10;
            int rowHeight = Math.min(34, Math.max(24, (h - 14) / Math.max(1, sorted.size())));
            int labelWidth = 140;
            int maxBarWidth = Math.max(60, w - labelWidth - 105);

            int rank = 1;
            for (FinancialRecord rec : sorted) {
                BigDecimal cost = rec.calculateMonthlyCostInTRY(budgetService.getExchangeRateProvider());
                double ratio = cost.doubleValue() / maxCost.doubleValue();
                int barWidth = Math.max(8, (int) (ratio * maxBarWidth));

                g2.setFont(getFont().deriveFont(Font.PLAIN, 11.5f));
                g2.setColor(ThemePalette.textSecondary());

                String title = rank + ". " + rec.getTitle();
                if (title.length() > 19) title = title.substring(0, 17) + "..";
                g2.drawString(title, 6, startY + 13);

                g2.setColor(ThemePalette.categoryColor(rec.getCategory()));
                g2.fill(new RoundRectangle2D.Double(labelWidth, startY, barWidth, 16, 8, 8));

                g2.setColor(ThemePalette.textPrimary());
                g2.setFont(getFont().deriveFont(Font.BOLD, 11f));
                g2.drawString(String.format("%.2f ₺", cost), labelWidth + barWidth + 8, startY + 13);

                startY += rowHeight;
                rank++;
            }
            g2.dispose();
        }
    }

    /**
     * 3. Döviz ve Kur Riski Dağılımı Tuvali (TRY vs USD/EUR/GBP + +%10 Kur Artışı Simülasyonu).
     */
    private class CurrencyExposureCanvas extends JPanel {
        CurrencyExposureCanvas() {
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            Map<Currency, BigDecimal> exposure = budgetService.getCurrencyExposureInTRY();
            BigDecimal total = budgetService.calculateTotalMonthlyCostInTRY();
            int w = getWidth();
            int h = getHeight();

            if (total.compareTo(BigDecimal.ZERO) <= 0 || exposure.isEmpty()) {
                drawEmptyState(g2, h, I18n.trEn("Kur analizi için aktif harcama bulunmuyor.", "No active spending for FX analysis."));
                g2.dispose();
                return;
            }

            // Üstte Yığılmış (Stacked) Yatay Kur Riski Çubuğu
            int barX = 12;
            int barY = 16;
            int barW = w - 24;
            int barH = 22;

            int currentX = barX;
            for (Currency cur : Currency.values()) {
                BigDecimal val = exposure.getOrDefault(cur, BigDecimal.ZERO);
                if (val.compareTo(BigDecimal.ZERO) <= 0) continue;
                int segW = (int) Math.round((val.doubleValue() / total.doubleValue()) * barW);
                segW = Math.max(6, segW);
                if (currentX + segW > barX + barW) {
                    segW = (barX + barW) - currentX;
                }
                g2.setColor(getCurrencyColor(cur));
                g2.fillRoundRect(currentX, barY, Math.max(0, segW), barH, 8, 8);
                currentX += segW;
            }

            // Para birimi kırılım listesi
            int rowY = barY + barH + 26;
            g2.setFont(getFont().deriveFont(Font.PLAIN, 11.5f));
            BigDecimal fxTotal = BigDecimal.ZERO;

            for (Currency cur : Currency.values()) {
                BigDecimal val = exposure.getOrDefault(cur, BigDecimal.ZERO);
                if (val.compareTo(BigDecimal.ZERO) <= 0) continue;
                if (cur != Currency.TRY) {
                    fxTotal = fxTotal.add(val);
                }
                BigDecimal pct = val.multiply(new BigDecimal("100")).divide(total, 1, RoundingMode.HALF_UP);
                g2.setColor(getCurrencyColor(cur));
                g2.fillRoundRect(barX, rowY - 10, 10, 10, 4, 4);
                g2.setColor(ThemePalette.textSecondary());
                g2.drawString(String.format(I18n.isEnglish() ? "%s (%s): %.2f ₺  •  %s%%" : "%s (%s): %.2f ₺  •  %%%s",
                        cur.name(), cur.getSymbol(), val, pct.toPlainString()), barX + 16, rowY);
                rowY += 22;
            }

            // Alt Kutu: Kur Duyarlılık Simülasyonu (+%10 döviz artışı etkisi)
            BigDecimal tenPercentShock = fxTotal.multiply(new BigDecimal("0.10")).setScale(2, RoundingMode.HALF_UP);
            int boxY = Math.min(rowY + 4, h - 34);
            Color warn = ThemePalette.warning();
            g2.setColor(new Color(warn.getRed(), warn.getGreen(), warn.getBlue(), ThemePalette.isDark() ? 32 : 24));
            g2.fillRoundRect(barX, boxY, barW, 28, 10, 10);
            g2.setColor(warn);
            g2.setFont(getFont().deriveFont(Font.BOLD, 11.5f));
            g2.drawString(String.format(I18n.trEn("Kur Duyarlılığı: Döviz kurları %%10 artarsa aylık yükünüz +%.2f ₺ artar.", "FX Sensitivity: If FX rates increase 10%%, monthly spend rises +%.2f ₺."), tenPercentShock),
                    barX + 10, boxY + 18);

            g2.dispose();
        }

        private Color getCurrencyColor(Currency c) {
            return switch (c) {
                case TRY -> ThemePalette.success();
                case USD -> ThemePalette.info();
                case EUR -> ThemePalette.purple();
                case GBP -> ThemePalette.warning();
            };
        }
    }

    /**
     * 4. E-Posta / Hesap Bazlı Maliyet Dağılımı Tuvali.
     */
    private class AccountBreakdownCanvas extends JPanel {
        AccountBreakdownCanvas() {
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            Map<String, BigDecimal> accounts = budgetService.getAccountBreakdownInTRY();
            BigDecimal total = budgetService.calculateTotalMonthlyCostInTRY();
            int w = getWidth();
            int h = getHeight();

            if (accounts.isEmpty() || total.compareTo(BigDecimal.ZERO) <= 0) {
                drawEmptyState(g2, h, I18n.trEn("Hesap kırılımı için veri yok.", "No account data available."));
                g2.dispose();
                return;
            }

            Color[] accountPalette = {
                    ThemePalette.primary(),
                    ThemePalette.info(),
                    ThemePalette.success(),
                    ThemePalette.purple(),
                    ThemePalette.warning(),
                    ThemePalette.danger()
            };

            BigDecimal maxVal = accounts.values().iterator().next();
            if (maxVal.compareTo(BigDecimal.ZERO) <= 0) maxVal = BigDecimal.ONE;

            int startY = 12;
            int rowHeight = Math.min(34, Math.max(24, (h - 16) / Math.max(1, Math.min(5, accounts.size()))));
            int labelWidth = 175;
            int maxBarWidth = Math.max(60, w - labelWidth - 110);

            int idx = 0;
            for (Map.Entry<String, BigDecimal> entry : accounts.entrySet()) {
                if (idx >= 5) break;
                String acc = entry.getKey();
                if (acc.length() > 24) acc = acc.substring(0, 22) + "..";
                BigDecimal val = entry.getValue();
                double ratio = val.doubleValue() / maxVal.doubleValue();
                int barW = Math.max(8, (int) (ratio * maxBarWidth));

                Color color = accountPalette[idx % accountPalette.length];
                g2.setFont(getFont().deriveFont(Font.PLAIN, 11.5f));
                g2.setColor(ThemePalette.textSecondary());
                g2.drawString("" + acc, 6, startY + 13);

                g2.setColor(color);
                g2.fill(new RoundRectangle2D.Double(labelWidth, startY, barW, 16, 8, 8));

                BigDecimal pct = val.multiply(new BigDecimal("100")).divide(total, 0, RoundingMode.HALF_UP);
                g2.setColor(ThemePalette.textPrimary());
                g2.setFont(getFont().deriveFont(Font.BOLD, 11f));
                g2.drawString(String.format("%.2f ₺ (%%%s)", val, pct.toPlainString()), labelWidth + barW + 8, startY + 13);

                startY += rowHeight;
                idx++;
            }
            g2.dispose();
        }
    }

    private void drawEmptyState(Graphics2D g2, int h, String text) {
        g2.setFont(getFont().deriveFont(Font.ITALIC, 12.5f));
        g2.setColor(ThemePalette.textMuted());
        g2.drawString(text, 16, h / 2);
    }
}
