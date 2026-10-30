package com.subguard.ui;

import com.subguard.exception.BudgetExceededException;
import com.subguard.model.Category;
import com.subguard.model.Currency;
import com.subguard.model.FinancialRecord;
import com.subguard.model.PriceHistoryEntry;
import com.subguard.pattern.observer.BudgetObserver;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.BudgetAnalysisService.CurrencyExposureItem;
import com.subguard.service.BudgetAnalysisService.CurrencyExposureSummary;
import com.subguard.service.BudgetAnalysisService.DepartmentBudgetSummary;
import com.subguard.service.BudgetAnalysisService.PriceChangeAnalysis;
import com.subguard.util.I18n;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Gelişmiş 4'lü Görsel ve Etkileşimli Analitik Paneli (2x2 Grid - JavaFX):
 * 1. Kategori Bazlı Harcama Dağılımı ve En Yüksek Giderler (Tıklanabilir Drill-Down + Tooltip destekli)
 * 2. Fiyat Artışı ve Maliyet Değişimi Analizi (Gerçek subscription_price_history verisiyle, 3/6/12 ay + ilk-güncel farkı)
 * 3. Kur Riski ve Döviz Maruziyeti Analizi (Yabancı para yükümlülüğü, döviz oranı ve en yüksek döviz maruziyeti)
 * 4. Departman Bütçeleri ve Ödeme Yöntemi/Hesap Kırılımı (Kullanılan / Kalan bütçe ve uyarı durumları)
 */
public class AnalyticsChartPanel extends VBox implements BudgetObserver {

    private final BudgetAnalysisService budgetService;
    private Consumer<Category> onCategoryDrillDown;
    private Consumer<String> onDepartmentDrillDown;

    private final VBox catContainer = new VBox(8);
    private final VBox priceHistoryContainer = new VBox(8);
    private final VBox fxContainer = new VBox(8);
    private final VBox deptOrAccountContainer = new VBox(8);
    private final java.util.List<Runnable> headerRefreshTasks = new java.util.ArrayList<>();

    public AnalyticsChartPanel(BudgetAnalysisService budgetService) {
        super(0);
        this.budgetService = budgetService;
        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        VBox card1 = createAnalyticsCard(
                () -> I18n.trEn("KATEGORİ BAZLI DAĞILIM & EN YÜKSEK GİDERLER", "CATEGORY BREAKDOWN & TOP EXPENSES"),
                () -> I18n.trEn("Kategoriye tıklayarak abonelik listesini filtreleyebilirsiniz (Drill-Down)",
                        "Click any category to filter the subscription list (Drill-Down)"),
                catContainer);

        VBox card2 = createAnalyticsCard(
                () -> I18n.trEn("FİYAT ARTIŞI VE MALİYET DEĞİŞİMİ ANALİZİ", "PRICE INCREASE & COST EVOLUTION ANALYSIS"),
                () -> I18n.trEn("Son 3 / 6 / 12 ay ve ilk kayıttan bugüne nominal & yüzdesel maliyet değişimi",
                        "3 / 6 / 12-month and initial-to-current nominal & percentage cost change"),
                priceHistoryContainer);

        VBox card3 = createAnalyticsCard(
                () -> I18n.trEn("KUR RİSKİ VE DÖVİZ MARUZİYETİ ANALİZİ", "FX RISK & CURRENCY EXPOSURE ANALYSIS"),
                () -> I18n.trEn("Mevcut abonelik yükümlülüklerinin para birimi dağılımı ve döviz maruziyeti",
                        "Currency distribution of current subscription obligations and FX exposure"),
                fxContainer);

        VBox card4 = createAnalyticsCard(
                () -> I18n.trEn("DEPARTMAN BÜTÇELERİ VE ÖDEME YÖNTEMİ KIRILIMI", "DEPARTMENT BUDGETS & PAYMENT METHOD BREAKDOWN"),
                () -> I18n.trEn("Departman bütçe kullanımı, kalan limitler ve ödeme yöntemi/hesap dağılımı",
                        "Department budget utilization, remaining limits, and payment method breakdown"),
                deptOrAccountContainer);

        card1.setMinWidth(260);
        card2.setMinWidth(260);
        card3.setMinWidth(260);
        card4.setMinWidth(260);

        javafx.scene.control.SplitPane topSplit = new javafx.scene.control.SplitPane(card1, card2);
        topSplit.setDividerPositions(0.5);

        javafx.scene.control.SplitPane bottomSplit = new javafx.scene.control.SplitPane(card3, card4);
        bottomSplit.setDividerPositions(0.5);

        javafx.scene.control.SplitPane mainVerticalSplit = new javafx.scene.control.SplitPane(topSplit, bottomSplit);
        mainVerticalSplit.setOrientation(javafx.geometry.Orientation.VERTICAL);
        mainVerticalSplit.setDividerPositions(0.5);
        VBox.setVgrow(mainVerticalSplit, Priority.ALWAYS);

        getChildren().add(mainVerticalSplit);
        refreshCharts();
    }

    public void setOnCategoryDrillDown(Consumer<Category> onCategoryDrillDown) {
        this.onCategoryDrillDown = onCategoryDrillDown;
    }

    public void setOnDepartmentDrillDown(Consumer<String> onDepartmentDrillDown) {
        this.onDepartmentDrillDown = onDepartmentDrillDown;
    }

    private VBox createAnalyticsCard(java.util.function.Supplier<String> titleSupplier,
                                     java.util.function.Supplier<String> subtitleSupplier,
                                     VBox contentBox) {
        VBox card = new VBox(10);
        card.getStyleClass().add("surface-card");
        card.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        VBox header = new VBox(2);
        Label lblT = new Label(titleSupplier.get());
        lblT.getStyleClass().add("section-title");
        lblT.setWrapText(true);
        Label lblS = new Label(subtitleSupplier.get());
        lblS.getStyleClass().add("page-subtitle");
        lblS.setWrapText(true);
        headerRefreshTasks.add(() -> {
            lblT.setText(titleSupplier.get());
            lblS.setText(subtitleSupplier.get());
        });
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
        for (Runnable r : headerRefreshTasks) {
            r.run();
        }
        populateCategoryAndTopChart();
        populatePriceHistoryAnalysisChart();
        populateFxExposureChart();
        populateDepartmentBudgetAndAccountChart();
    }

    private void populateCategoryAndTopChart() {
        catContainer.getChildren().clear();
        Currency baseCurrency = budgetService.getBaseCurrency();
        String baseSym = baseCurrency.getSymbol();

        Map<Category, BigDecimal> breakdown = budgetService.getCategoryBreakdown();
        BigDecimal total = budgetService.calculateTotalMonthlyCost();

        if (total.compareTo(BigDecimal.ZERO) <= 0 || breakdown.isEmpty()) {
            catContainer.getChildren().add(makeEmptyLabel(I18n.trEn("Görselleştirilecek aktif harcama bulunmuyor.", "No active spending to display.")));
            return;
        }

        HBox pieAndLegend = new HBox(18);
        pieAndLegend.setAlignment(Pos.CENTER_LEFT);
        pieAndLegend.setPadding(new Insets(6, 4, 6, 4));

        double size = 152.0;
        Canvas canvas = new Canvas(size, size);
        GraphicsContext gc = canvas.getGraphicsContext2D();

        double pad = 6.0;
        double diameter = size - pad * 2;
        double startAngle = 90.0;

        for (Map.Entry<Category, BigDecimal> entry : breakdown.entrySet()) {
            double ratio = entry.getValue().doubleValue() / total.doubleValue();
            double sweep = ratio * 360.0;
            gc.setFill(ThemePalette.fxCategoryColor(entry.getKey()));
            gc.fillArc(pad, pad, diameter, diameter, startAngle, -sweep, javafx.scene.shape.ArcType.ROUND);
            startAngle -= sweep;
        }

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
        Label lblTotalVal = new Label(I18n.formatAmount(total, baseSym));
        lblTotalVal.setStyle("-fx-font-size: 12px; -fx-font-weight: 800; -fx-text-fill: "
                + ThemePalette.toHex(ThemePalette.textPrimary()) + ";");
        centerText.getChildren().addAll(lblTotalTitle, lblTotalVal);
        donutStack.getChildren().addAll(canvas, centerText);

        VBox legendBox = new VBox(6);
        legendBox.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(legendBox, Priority.ALWAYS);

        for (Map.Entry<Category, BigDecimal> entry : breakdown.entrySet()) {
            Category cat = entry.getKey();
            BigDecimal val = entry.getValue();
            BigDecimal annualVal = val.multiply(new BigDecimal("12")).setScale(2, RoundingMode.HALF_UP);
            BigDecimal pct = val.multiply(new BigDecimal("100")).divide(total, 1, RoundingMode.HALF_UP);
            String hex = ThemePalette.toHex(ThemePalette.categoryColor(cat));

            HBox legRow = new HBox(8);
            legRow.setAlignment(Pos.CENTER_LEFT);
            legRow.setPadding(new Insets(3, 6, 3, 6));
            legRow.setStyle("-fx-cursor: hand; -fx-background-radius: 6px;");

            Region colorDot = new Region();
            colorDot.setMinSize(10, 10);
            colorDot.setMaxSize(10, 10);
            colorDot.setStyle("-fx-background-color: " + hex + "; -fx-background-radius: 3px;");

            Label lblCatName = new Label(cat.getDisplayName() + " ↗");
            lblCatName.setStyle("-fx-font-weight: 700; -fx-font-size: 11.5px;");

            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);

            String valText = I18n.formatAmount(val, baseSym) + " (%" + pct.toPlainString() + ")";
            Label lblCatVal = new Label(valText);
            lblCatVal.setStyle("-fx-font-weight: 700; -fx-font-size: 11.5px; -fx-text-fill: " + hex + ";");

            Tooltip.install(legRow, new Tooltip(
                    cat.getDisplayName()
                            + "\n• " + I18n.trEn("Aylık Gider: ", "Monthly Spend: ") + I18n.formatAmount(val, baseSym)
                            + "\n• " + I18n.trEn("Yıllık Projeksiyon: ", "Annual Projection: ") + I18n.formatAmount(annualVal, baseSym)
                            + "\n• " + I18n.trEn("Tıklayarak bu kategoriyi filtreleyin.", "Click to filter by this category.")
            ));
            legRow.setOnMouseClicked(e -> {
                if (onCategoryDrillDown != null) {
                    onCategoryDrillDown.accept(cat);
                }
            });

            legRow.getChildren().addAll(colorDot, lblCatName, sp, lblCatVal);
            legendBox.getChildren().add(legRow);
        }

        pieAndLegend.getChildren().addAll(donutStack, legendBox);
        catContainer.getChildren().add(pieAndLegend);

        List<FinancialRecord> sorted = budgetService.getAllRecords().stream()
                .sorted(Comparator.comparing(
                        (FinancialRecord r) -> r.calculateMonthlyCost(budgetService.getExchangeRateProvider(), baseCurrency)
                ).reversed())
                .limit(3)
                .toList();

        if (!sorted.isEmpty()) {
            BigDecimal maxCost = sorted.get(0).calculateMonthlyCost(budgetService.getExchangeRateProvider(), baseCurrency);
            if (maxCost.compareTo(BigDecimal.ZERO) <= 0) maxCost = BigDecimal.ONE;
            int rank = 1;
            for (FinancialRecord rec : sorted) {
                BigDecimal cost = rec.calculateMonthlyCost(budgetService.getExchangeRateProvider(), baseCurrency);
                double ratio = cost.doubleValue() / maxCost.doubleValue();
                String hex = ThemePalette.toHex(ThemePalette.categoryColor(rec.getCategory()));
                catContainer.getChildren().add(makeMetricBarRow(
                        rank + ". " + rec.getTitle() + " (" + I18n.translatePaymentMethod(rec.getPaymentMethod()) + ")",
                        I18n.formatAmount(cost, baseSym),
                        ratio, hex
                ));
                rank++;
            }
        }
    }

    private void populatePriceHistoryAnalysisChart() {
        priceHistoryContainer.getChildren().clear();
        List<PriceChangeAnalysis> analyses = budgetService.analyzeSubscriptionPriceChanges();

        if (analyses.isEmpty()) {
            priceHistoryContainer.getChildren().add(makeEmptyLabel(I18n.trEn("Henüz kaydedilmiş abonelik fiyat değişimi bulunmuyor.", "No subscription price changes recorded yet.")));
            return;
        }

        PriceChangeAnalysis topChanged = analyses.get(0);
        if (!topChanged.history().isEmpty()) {
            priceHistoryContainer.getChildren().add(createPriceTrendCanvasCard(topChanged));
        }

        for (PriceChangeAnalysis analysis : analyses) {
            VBox card = new VBox(4);
            card.getStyleClass().add("elevated-card");

            HBox top = new HBox(8);
            top.setAlignment(Pos.CENTER_LEFT);
            Label title = new Label(analysis.subscriptionTitle());
            title.getStyleClass().add("section-title");

            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);

            String pctStr = (analysis.latestChangePercent().compareTo(BigDecimal.ZERO) >= 0 ? "+" : "")
                    + analysis.latestChangePercent().toPlainString() + "%";
            Label badge = new Label(pctStr);
            badge.getStyleClass().add(analysis.isSignificantIncreaseWarning() ? "badge-danger" : "badge-info");

            top.getChildren().addAll(title, spacer, badge);

            String summarySentence;
            if (analysis.change12MonthsPercent().compareTo(BigDecimal.ZERO) != 0) {
                summarySentence = I18n.trEn(
                        String.format("%s son 12 ayda %%%s değişti (%s → %s).",
                                analysis.subscriptionTitle(),
                                analysis.change12MonthsPercent().toPlainString(),
                                I18n.formatAmount(analysis.initialRecordedPrice(), analysis.originalCurrency().getSymbol()),
                                I18n.formatAmount(analysis.currentPrice(), analysis.originalCurrency().getSymbol())),
                        String.format("%s changed by %s%% over the last 12 months (%s → %s).",
                                analysis.subscriptionTitle(),
                                analysis.change12MonthsPercent().toPlainString(),
                                I18n.formatAmount(analysis.initialRecordedPrice(), analysis.originalCurrency().getSymbol()),
                                I18n.formatAmount(analysis.currentPrice(), analysis.originalCurrency().getSymbol()))
                );
            } else {
                summarySentence = I18n.trEn(
                        String.format("%s fiyatı %%%s değişti (%s → %s).",
                                analysis.subscriptionTitle(),
                                analysis.latestChangePercent().toPlainString(),
                                I18n.formatAmount(analysis.previousPrice(), analysis.originalCurrency().getSymbol()),
                                I18n.formatAmount(analysis.currentPrice(), analysis.originalCurrency().getSymbol())),
                        String.format("%s price changed by %s%% (%s → %s).",
                                analysis.subscriptionTitle(),
                                analysis.latestChangePercent().toPlainString(),
                                I18n.formatAmount(analysis.previousPrice(), analysis.originalCurrency().getSymbol()),
                                I18n.formatAmount(analysis.currentPrice(), analysis.originalCurrency().getSymbol()))
                );
            }

            Label lblSummary = new Label(summarySentence);
            lblSummary.setStyle("-fx-font-weight: 700; -fx-font-size: 11.5px;");
            lblSummary.setWrapText(true);

            Label lblPeriods = new Label(I18n.trEn(
                    String.format("3 Ay: %%%s  •  6 Ay: %%%s  •  12 Ay: %%%s  •  İlk Kayıttan Fark: %s (%%%s)",
                            analysis.change3MonthsPercent().toPlainString(),
                            analysis.change6MonthsPercent().toPlainString(),
                            analysis.change12MonthsPercent().toPlainString(),
                            I18n.formatAmount(analysis.nominalChangeFromInitial(), analysis.originalCurrency().getSymbol()),
                            analysis.changeFromInitialPercent().toPlainString()),
                    String.format("3M: %s%%  •  6M: %s%%  •  12M: %s%%  •  Total Change: %s (%s%%)",
                            analysis.change3MonthsPercent().toPlainString(),
                            analysis.change6MonthsPercent().toPlainString(),
                            analysis.change12MonthsPercent().toPlainString(),
                            I18n.formatAmount(analysis.nominalChangeFromInitial(), analysis.originalCurrency().getSymbol()),
                            analysis.changeFromInitialPercent().toPlainString())
            ));
            lblPeriods.getStyleClass().add("card-metric-sub");
            lblPeriods.setWrapText(true);

            card.getChildren().addAll(top, lblSummary, lblPeriods);
            priceHistoryContainer.getChildren().add(card);
        }
    }

    private VBox createPriceTrendCanvasCard(PriceChangeAnalysis analysis) {
        VBox box = new VBox(4);
        box.getStyleClass().add("elevated-card");

        Label lblHeader = new Label(analysis.subscriptionTitle() + " — "
                + I18n.trEn("Fiyat Değişim Çizgisi (", "Price Evolution Line (")
                + analysis.originalCurrency().name() + ")");
        lblHeader.setStyle("-fx-font-weight: 700; -fx-font-size: 11.5px;");

        double w = 320.0;
        double h = 76.0;
        Canvas canvas = new Canvas(w, h);
        GraphicsContext gc = canvas.getGraphicsContext2D();

        List<PriceHistoryEntry> history = analysis.history();
        int n = history.size() + 1;
        double[] prices = new double[n];
        prices[0] = history.get(0).getOldPrice().doubleValue();
        for (int i = 0; i < history.size(); i++) {
            prices[i + 1] = history.get(i).getNewPrice().doubleValue();
        }

        double minP = prices[0];
        double maxP = prices[0];
        for (double p : prices) {
            if (p < minP) minP = p;
            if (p > maxP) maxP = p;
        }
        double range = Math.max(1.0, maxP - minP);

        gc.setStroke(ThemePalette.fxPrimary());
        gc.setLineWidth(2.2);

        double padX = 20.0;
        double padY = 14.0;
        double plotW = w - padX * 2;
        double plotH = h - padY * 2;

        for (int i = 0; i < n; i++) {
            double x = padX + (n == 1 ? plotW / 2 : (i * plotW / (n - 1)));
            double y = padY + plotH - ((prices[i] - minP) / range) * plotH;
            if (i > 0) {
                double prevX = padX + ((i - 1) * plotW / (n - 1));
                double prevY = padY + plotH - ((prices[i - 1] - minP) / range) * plotH;
                gc.strokeLine(prevX, prevY, x, y);
            }
            gc.setFill(ThemePalette.fxDanger());
            gc.fillOval(x - 3.5, y - 3.5, 7.0, 7.0);
        }

        box.getChildren().addAll(lblHeader, canvas);
        return box;
    }

    private void populateFxExposureChart() {
        fxContainer.getChildren().clear();
        CurrencyExposureSummary summary = budgetService.getCurrencyExposureSummary();
        Currency baseCurrency = summary.baseCurrency();
        String baseSym = baseCurrency.getSymbol();
        BigDecimal total = summary.totalMonthlyInBaseCurrency();

        if (total.compareTo(BigDecimal.ZERO) <= 0 || summary.items().isEmpty()) {
            fxContainer.getChildren().add(makeEmptyLabel(I18n.trEn("Kur analizi için aktif harcama bulunmuyor.", "No active spending for FX analysis.")));
            return;
        }

        for (CurrencyExposureItem item : summary.items()) {
            Currency cur = item.currency();
            BigDecimal valBase = item.baseCurrencyEquivalentMonthly();
            BigDecimal valOrig = item.originalMonthlyAmount();
            double ratio = item.sharePercent().doubleValue() / 100.0;

            String hex = switch (cur) {
                case TRY -> ThemePalette.toHex(ThemePalette.success());
                case USD -> ThemePalette.toHex(ThemePalette.info());
                case EUR -> ThemePalette.toHex(ThemePalette.purple());
                case GBP -> ThemePalette.toHex(ThemePalette.warning());
                default -> ThemePalette.toHex(ThemePalette.primary());
            };

            String rightLabel = cur == baseCurrency
                    ? I18n.formatAmount(valBase, baseSym)
                    : I18n.formatAmount(valOrig, cur.getSymbol()) + " → " + I18n.formatAmount(valBase, baseSym);

            fxContainer.getChildren().add(makeMetricBarRow(
                    cur.name() + " (" + cur.getSymbol() + ") • %" + item.sharePercent().toPlainString(),
                    rightLabel,
                    ratio, hex
            ));
        }

        String summaryMsg;
        if (summary.highestForeignCurrency() != null && summary.foreignCurrencySharePercent().compareTo(BigDecimal.ZERO) > 0) {
            summaryMsg = I18n.trEn(
                    String.format("Aylık abonelik maliyetlerinin %%%s'i %s bazlı. Toplam yabancı para gideri: %s (%%%s).",
                            summary.highestForeignSharePercent().toPlainString(),
                            summary.highestForeignCurrency().name(),
                            I18n.formatAmount(summary.totalForeignMonthlyInBaseCurrency(), baseSym),
                            summary.foreignCurrencySharePercent().toPlainString()),
                    String.format("%s%% of monthly subscription costs are %s-based. Total foreign currency spend: %s (%s%%).",
                            summary.highestForeignSharePercent().toPlainString(),
                            summary.highestForeignCurrency().name(),
                            I18n.formatAmount(summary.totalForeignMonthlyInBaseCurrency(), baseSym),
                            summary.foreignCurrencySharePercent().toPlainString())
            );
        } else {
            summaryMsg = I18n.trEn(
                    "Tüm aktif abonelikler baz para biriminde (" + baseCurrency.name() + ") işlem görüyor.",
                    "All active subscriptions are billed in your base currency (" + baseCurrency.name() + ")."
            );
        }

        Label exposureBadge = new Label(summaryMsg);
        exposureBadge.getStyleClass().add(summary.foreignCurrencySharePercent().compareTo(BigDecimal.ZERO) > 0 ? "badge-warning" : "badge-success");
        exposureBadge.setWrapText(true);
        exposureBadge.setMaxWidth(Double.MAX_VALUE);
        fxContainer.getChildren().add(exposureBadge);
    }

    private void populateDepartmentBudgetAndAccountChart() {
        deptOrAccountContainer.getChildren().clear();
        Currency baseCurrency = budgetService.getBaseCurrency();
        String baseSym = baseCurrency.getSymbol();

        List<DepartmentBudgetSummary> deptSummaries = budgetService.getDepartmentBudgetSummaries();
        if (!deptSummaries.isEmpty()) {
            for (DepartmentBudgetSummary ds : deptSummaries) {
                String deptDisplay = I18n.translateDepartment(ds.department());
                VBox rowBox;
                if (ds.hasBudgetLimit()) {
                    double ratio = ds.usagePercent().doubleValue() / 100.0;
                    String hex = switch (ds.status()) {
                        case NORMAL -> ThemePalette.toHex(ThemePalette.success());
                        case WARNING -> ThemePalette.toHex(ThemePalette.warning());
                        case EXCEEDED -> ThemePalette.toHex(ThemePalette.danger());
                        case UNSET, UNCONFIGURED -> ThemePalette.toHex(ThemePalette.primary());
                    };
                    String statusText = switch (ds.status()) {
                        case NORMAL -> I18n.trEn("Normal", "Normal");
                        case WARNING -> I18n.trEn("Uyarı", "Warning");
                        case EXCEEDED -> I18n.trEn("Aşım", "Exceeded");
                        case UNSET, UNCONFIGURED -> I18n.trEn("Limitsiz", "No Limit");
                    };
                    String rightText = String.format("%s / %s (%%%s • %s)",
                            I18n.formatAmount(ds.monthlySpendInBaseCurrency(), baseSym),
                            I18n.formatAmount(ds.budgetLimitInBaseCurrency(), baseSym),
                            ds.usagePercent().toPlainString(),
                            statusText);
                    rowBox = makeMetricBarRow(deptDisplay + " ↗", rightText, ratio, hex);
                } else {
                    BigDecimal total = budgetService.calculateTotalMonthlyCost();
                    double ratio = total.compareTo(BigDecimal.ZERO) > 0
                            ? ds.monthlySpendInBaseCurrency().doubleValue() / total.doubleValue()
                            : 0.0;
                    rowBox = makeMetricBarRow(
                            deptDisplay + " ↗",
                            I18n.formatAmount(ds.monthlySpendInBaseCurrency(), baseSym),
                            ratio,
                            ThemePalette.toHex(ThemePalette.primary())
                    );
                }
                rowBox.setStyle("-fx-cursor: hand;");
                Tooltip.install(rowBox, new Tooltip(
                        deptDisplay + " — " + I18n.trEn("Tıklayarak bu departmanı filtreleyin.", "Click to filter by this department.")
                ));
                rowBox.setOnMouseClicked(e -> {
                    if (onDepartmentDrillDown != null) {
                        onDepartmentDrillDown.accept(ds.department());
                    }
                });
                deptOrAccountContainer.getChildren().add(rowBox);
            }
            return;
        }

        Map<String, BigDecimal> accounts = budgetService.getAccountBreakdownInBaseCurrency();
        BigDecimal total = budgetService.calculateTotalMonthlyCost();

        if (accounts.isEmpty() || total.compareTo(BigDecimal.ZERO) <= 0) {
            deptOrAccountContainer.getChildren().add(makeEmptyLabel(I18n.trEn("Departman veya hesap kırılımı için veri yok.", "No department or account data available.")));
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
            deptOrAccountContainer.getChildren().add(makeMetricBarRow(
                    I18n.translatePaymentMethod(entry.getKey()) + " (%" + pct + ")",
                    I18n.formatAmount(val, baseSym),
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
        lName.setWrapText(true);
        HBox.setHgrow(lName, Priority.ALWAYS);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.SOMETIMES);
        Label lVal = new Label(rightValue);
        lVal.setMinWidth(Region.USE_PREF_SIZE);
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
