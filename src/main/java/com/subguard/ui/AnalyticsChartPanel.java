package com.subguard.ui;

import com.subguard.exception.BudgetExceededException;
import com.subguard.model.Category;
import com.subguard.model.Currency;
import com.subguard.model.FinancialRecord;
import com.subguard.pattern.observer.BudgetObserver;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.util.I18n;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Gelişmiş 4'lü Görsel Analitik Paneli (2x2 Grid - JavaFX):
 * 1. Kategori Bazlı Harcama Dağılımı
 * 2. En Yüksek Maliyetli 6 Harcama
 * 3. Döviz & Kur Riski Dağılımı (TRY vs USD/EUR/GBP + +%10 Kur Artışı Simülasyonu)
 * 4. E-Posta / Hesap Bazlı Maliyet Dağılımı
 */
public class AnalyticsChartPanel extends GridPane implements BudgetObserver {

    private final BudgetAnalysisService budgetService;

    private final VBox catContainer = new VBox(8);
    private final VBox topContainer = new VBox(8);
    private final VBox fxContainer = new VBox(8);
    private final VBox accContainer = new VBox(8);

    public AnalyticsChartPanel(BudgetAnalysisService budgetService) {
        this.budgetService = budgetService;
        setHgap(14);
        setVgap(14);
        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        ColumnConstraints col1 = new ColumnConstraints();
        col1.setPercentWidth(50);
        col1.setHgrow(Priority.ALWAYS);
        ColumnConstraints col2 = new ColumnConstraints();
        col2.setPercentWidth(50);
        col2.setHgrow(Priority.ALWAYS);
        getColumnConstraints().addAll(col1, col2);

        RowConstraints row1 = new RowConstraints();
        row1.setPercentHeight(50);
        row1.setVgrow(Priority.ALWAYS);
        RowConstraints row2 = new RowConstraints();
        row2.setPercentHeight(50);
        row2.setVgrow(Priority.ALWAYS);
        getRowConstraints().addAll(row1, row2);

        add(createAnalyticsCard(
                I18n.trEn("KATEGORİ BAZLI DAĞILIM", "SPENDING BY CATEGORY"),
                I18n.trEn("Aylık TL cinsinden kategori payları", "Monthly category share in TRY"),
                catContainer), 0, 0);

        add(createAnalyticsCard(
                I18n.trEn("EN YÜKSEK 6 HARCAMA", "TOP 6 EXPENSES"),
                I18n.trEn("Maliyet yükü en yüksek abonelik ve giderler", "Largest subscriptions and recurring expenses"),
                topContainer), 1, 0);

        add(createAnalyticsCard(
                I18n.trEn("DÖVİZ & KUR RİSKİ MARUZİYETİ", "FX & CURRENCY RISK EXPOSURE"),
                I18n.trEn("Para birimi dağılımı ve +%10 kur artışı duyarlılığı", "Currency breakdown and +10% FX shock sensitivity"),
                fxContainer), 0, 1);

        add(createAnalyticsCard(
                I18n.trEn("HESAP / E-POSTA BAZLI DAĞILIM", "BREAKDOWN BY ACCOUNT / EMAIL"),
                I18n.trEn("Hangi e-posta hesabı veya kartta ne kadar harcanıyor?", "Monthly spend distribution by email or card"),
                accContainer), 1, 1);

        refreshCharts();
    }

    private VBox createAnalyticsCard(String title, String subtitle, VBox contentBox) {
        VBox card = new VBox(10);
        card.getStyleClass().add("surface-card");
        card.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        VBox header = new VBox(2);
        Label lblT = new Label(title);
        lblT.getStyleClass().add("section-title");
        Label lblS = new Label(subtitle);
        lblS.getStyleClass().add("page-subtitle");
        header.getChildren().addAll(lblT, lblS);

        ScrollPane scroll = new ScrollPane(contentBox);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        card.getChildren().addAll(header, scroll);
        return card;
    }

    public final void applyThemeStyles() {
        refreshCharts();
    }

    public void refreshCharts() {
        populateCategoryChart();
        populateTopExpensesChart();
        populateFxExposureChart();
        populateAccountBreakdownChart();
    }

    private void populateCategoryChart() {
        catContainer.getChildren().clear();
        Map<Category, BigDecimal> breakdown = budgetService.getCategoryBreakdownInTRY();
        BigDecimal total = budgetService.calculateTotalMonthlyCostInTRY();

        if (total.compareTo(BigDecimal.ZERO) <= 0 || breakdown.isEmpty()) {
            catContainer.getChildren().add(makeEmptyLabel(I18n.trEn("Görselleştirilecek aktif harcama bulunmuyor.", "No active spending to display.")));
            return;
        }

        HBox pieAndLegend = new HBox(18);
        pieAndLegend.setAlignment(Pos.CENTER_LEFT);
        pieAndLegend.setPadding(new javafx.geometry.Insets(6, 4, 6, 4));

        // Sol: Donut / Pasta Grafik Tuvali (JavaFX Canvas)
        double size = 168.0;
        javafx.scene.canvas.Canvas canvas = new javafx.scene.canvas.Canvas(size, size);
        javafx.scene.canvas.GraphicsContext gc = canvas.getGraphicsContext2D();

        double pad = 8.0;
        double diameter = size - pad * 2;
        double startAngle = 90.0;

        for (Map.Entry<Category, BigDecimal> entry : breakdown.entrySet()) {
            double ratio = entry.getValue().doubleValue() / total.doubleValue();
            double sweep = ratio * 360.0;
            gc.setFill(ThemePalette.fxCategoryColor(entry.getKey()));
            gc.fillArc(pad, pad, diameter, diameter, startAngle, -sweep, javafx.scene.shape.ArcType.ROUND);
            startAngle -= sweep;
        }

        // Donut iç boşluğu ve merkezdeki toplam tutar
        double innerDiameter = diameter * 0.58;
        double innerOffset = (size - innerDiameter) / 2.0;
        gc.setFill(ThemePalette.fxBgCard());
        gc.fillOval(innerOffset, innerOffset, innerDiameter, innerDiameter);

        StackPane donutStack = new StackPane();
        donutStack.setMinSize(size, size);
        donutStack.setMaxSize(size, size);

        VBox centerText = new VBox(1);
        centerText.setAlignment(Pos.CENTER);
        centerText.setMouseTransparent(true);
        Label lblTotalTitle = new Label(I18n.trEn("AYLIK", "MONTHLY"));
        lblTotalTitle.setStyle("-fx-font-size: 9.5px; -fx-font-weight: 800; -fx-text-fill: "
                + ThemePalette.toHex(ThemePalette.textMuted()) + ";");
        Label lblTotalVal = new Label(String.format("%.0f ₺", total));
        lblTotalVal.setStyle("-fx-font-size: 14px; -fx-font-weight: 800; -fx-text-fill: "
                + ThemePalette.toHex(ThemePalette.textPrimary()) + ";");
        centerText.getChildren().addAll(lblTotalTitle, lblTotalVal);
        donutStack.getChildren().addAll(canvas, centerText);

        // Sağ: Renkli Lejant ve Kategori Payları
        VBox legendBox = new VBox(8);
        legendBox.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(legendBox, Priority.ALWAYS);

        for (Map.Entry<Category, BigDecimal> entry : breakdown.entrySet()) {
            BigDecimal val = entry.getValue();
            BigDecimal pct = val.multiply(new BigDecimal("100")).divide(total, 1, RoundingMode.HALF_UP);
            String hex = ThemePalette.toHex(ThemePalette.categoryColor(entry.getKey()));

            HBox legRow = new HBox(8);
            legRow.setAlignment(Pos.CENTER_LEFT);

            Region colorDot = new Region();
            colorDot.setMinSize(11, 11);
            colorDot.setMaxSize(11, 11);
            colorDot.setStyle("-fx-background-color: " + hex + "; -fx-background-radius: 3px;");

            Label lblCatName = new Label(entry.getKey().getDisplayName());
            lblCatName.setStyle("-fx-font-weight: 700; -fx-font-size: 12px;");

            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);

            String valText = String.format(
                    I18n.isEnglish() ? "%.2f ₺ (%s%%)" : "%.2f ₺ (%%%s)",
                    val, pct.toPlainString()
            );
            Label lblCatVal = new Label(valText);
            lblCatVal.setStyle("-fx-font-weight: 700; -fx-font-size: 12px; -fx-text-fill: " + hex + ";");

            legRow.getChildren().addAll(colorDot, lblCatName, sp, lblCatVal);
            legendBox.getChildren().add(legRow);
        }

        pieAndLegend.getChildren().addAll(donutStack, legendBox);
        catContainer.getChildren().add(pieAndLegend);
    }

    private void populateTopExpensesChart() {
        topContainer.getChildren().clear();
        List<FinancialRecord> sorted = budgetService.getAllRecords().stream()
                .sorted(Comparator.comparing(
                        (FinancialRecord r) -> r.calculateMonthlyCostInTRY(budgetService.getExchangeRateProvider())
                ).reversed())
                .limit(6)
                .toList();

        if (sorted.isEmpty()) {
            topContainer.getChildren().add(makeEmptyLabel(I18n.trEn("Kayıt bulunamadı.", "No records found.")));
            return;
        }

        BigDecimal maxCost = sorted.get(0).calculateMonthlyCostInTRY(budgetService.getExchangeRateProvider());
        if (maxCost.compareTo(BigDecimal.ZERO) <= 0) maxCost = BigDecimal.ONE;

        int rank = 1;
        for (FinancialRecord rec : sorted) {
            BigDecimal cost = rec.calculateMonthlyCostInTRY(budgetService.getExchangeRateProvider());
            double ratio = cost.doubleValue() / maxCost.doubleValue();
            String hex = ThemePalette.toHex(ThemePalette.categoryColor(rec.getCategory()));

            topContainer.getChildren().add(makeMetricBarRow(
                    rank + ". " + rec.getTitle(),
                    String.format("%.2f ₺", cost),
                    ratio, hex
            ));
            rank++;
        }
    }

    private void populateFxExposureChart() {
        fxContainer.getChildren().clear();
        Map<Currency, BigDecimal> exposure = budgetService.getCurrencyExposureInTRY();
        BigDecimal total = budgetService.calculateTotalMonthlyCostInTRY();

        if (total.compareTo(BigDecimal.ZERO) <= 0 || exposure.isEmpty()) {
            fxContainer.getChildren().add(makeEmptyLabel(I18n.trEn("Kur analizi için aktif harcama bulunmuyor.", "No active spending for FX analysis.")));
            return;
        }

        BigDecimal fxTotal = BigDecimal.ZERO;
        for (Currency cur : Currency.values()) {
            BigDecimal val = exposure.getOrDefault(cur, BigDecimal.ZERO);
            if (val.compareTo(BigDecimal.ZERO) <= 0) continue;
            if (cur != Currency.TRY) {
                fxTotal = fxTotal.add(val);
            }
            double ratio = val.doubleValue() / total.doubleValue();
            int pct = (int) Math.round(ratio * 100);
            String hex = switch (cur) {
                case TRY -> ThemePalette.toHex(ThemePalette.success());
                case USD -> ThemePalette.toHex(ThemePalette.info());
                case EUR -> ThemePalette.toHex(ThemePalette.purple());
                case GBP -> ThemePalette.toHex(ThemePalette.warning());
                default -> ThemePalette.toHex(ThemePalette.primary());
            };
            fxContainer.getChildren().add(makeMetricBarRow(
                    cur.name() + " (" + cur.getSymbol() + ") • %" + pct,
                    String.format("%.2f ₺", val),
                    ratio, hex
            ));
        }

        BigDecimal tenPercentShock = fxTotal.multiply(new BigDecimal("0.10")).setScale(2, RoundingMode.HALF_UP);
        Label shockBadge = new Label(String.format(
                I18n.trEn("Kur Duyarlılığı: Döviz kurları %%10 artarsa aylık yükünüz +%.2f ₺ artar.",
                        "FX Sensitivity: If FX rates increase 10%%, monthly spend rises +%.2f ₺."),
                tenPercentShock));
        shockBadge.getStyleClass().add("badge-warning");
        shockBadge.setWrapText(true);
        shockBadge.setMaxWidth(Double.MAX_VALUE);
        fxContainer.getChildren().add(shockBadge);
    }

    private void populateAccountBreakdownChart() {
        accContainer.getChildren().clear();
        Map<String, BigDecimal> accounts = budgetService.getAccountBreakdownInTRY();
        BigDecimal total = budgetService.calculateTotalMonthlyCostInTRY();

        if (accounts.isEmpty() || total.compareTo(BigDecimal.ZERO) <= 0) {
            accContainer.getChildren().add(makeEmptyLabel(I18n.trEn("Hesap kırılımı için veri yok.", "No account data available.")));
            return;
        }

        String[] hexColors = {
                ThemePalette.toHex(ThemePalette.primary()),
                ThemePalette.toHex(ThemePalette.info()),
                ThemePalette.toHex(ThemePalette.success()),
                ThemePalette.toHex(ThemePalette.purple()),
                ThemePalette.toHex(ThemePalette.warning())
        };

        int idx = 0;
        for (Map.Entry<String, BigDecimal> entry : accounts.entrySet()) {
            if (idx >= 6) break;
            BigDecimal val = entry.getValue();
            double ratio = val.doubleValue() / total.doubleValue();
            int pct = (int) Math.round(ratio * 100);
            accContainer.getChildren().add(makeMetricBarRow(
                    entry.getKey() + " (%" + pct + ")",
                    String.format("%.2f ₺", val),
                    ratio, hexColors[idx % hexColors.length]
            ));
            idx++;
        }
    }

    private VBox makeMetricBarRow(String leftLabel, String rightValue, double ratio, String accentHex) {
        VBox box = new VBox(4);
        HBox top = new HBox(8);
        top.setAlignment(Pos.CENTER_LEFT);
        Label lName = new Label(leftLabel);
        lName.setStyle("-fx-font-weight: 700; -fx-font-size: 12px;");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label lVal = new Label(rightValue);
        lVal.setStyle("-fx-font-weight: 700; -fx-font-size: 12px; -fx-text-fill: " + accentHex + ";");
        top.getChildren().addAll(lName, spacer, lVal);

        ProgressBar bar = new ProgressBar(Math.max(0.02, Math.min(1.0, ratio)));
        bar.setMaxWidth(Double.MAX_VALUE);
        bar.setPrefHeight(7);
        bar.setStyle("-fx-accent: " + accentHex + ";");

        box.getChildren().addAll(top, bar);
        return box;
    }

    private Label makeEmptyLabel(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("page-subtitle");
        return l;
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
}
