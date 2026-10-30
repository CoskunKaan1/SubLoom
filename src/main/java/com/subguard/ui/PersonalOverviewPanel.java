package com.subguard.ui;

import com.subguard.exception.BudgetExceededException;
import com.subguard.model.Category;
import com.subguard.model.FinancialRecord;
import com.subguard.pattern.observer.BudgetObserver;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.util.I18n;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Bireysel Kullanım (AccountType.PERSONAL) için bütçe limitinden tamamen arındırılmış,
 * yalnızca yapılan harcamaların kategori dağılımını kullanıcının baz para biriminde gösteren sade JavaFX özet bileşeni.
 */
public class PersonalOverviewPanel extends VBox implements BudgetObserver {

    private List<FinancialRecord> cachedRecords = new ArrayList<>();
    private BudgetAnalysisService cachedService;
    private final Label catTitle = new Label();
    private final VBox categorySimpleContainer = new VBox(8);

    public PersonalOverviewPanel(Runnable onAddSubscriptionAction, Runnable onNavigateToSubscriptionsAction) {
        super(10);
        getStyleClass().add("surface-card");
        setMaxWidth(Double.MAX_VALUE);

        catTitle.setText(I18n.trEn("KATEGORİ BAZLI AYLIK HARCAMA DAĞILIMI", "MONTHLY SPENDING BY CATEGORY"));
        catTitle.getStyleClass().add("section-title");

        getChildren().addAll(catTitle, categorySimpleContainer);
    }

    public void applyThemeStyles() {
        if (cachedService != null) {
            refreshOverview();
        }
    }

    public void updateOverview(List<FinancialRecord> records, BudgetAnalysisService analysisService) {
        this.cachedRecords = records != null ? records : new ArrayList<>();
        this.cachedService = analysisService;
        refreshOverview();
    }

    private void refreshOverview() {
        catTitle.setText(I18n.trEn("KATEGORİ BAZLI AYLIK HARCAMA DAĞILIMI", "MONTHLY SPENDING BY CATEGORY"));
        if (cachedService == null) return;

        categorySimpleContainer.getChildren().clear();
        String baseSymbol = cachedService.getBaseCurrency().getSymbol();
        Map<Category, Double> byCat = cachedService.getSpendingBreakdownByCategory(cachedRecords);
        double totalCat = byCat.values().stream().mapToDouble(Double::doubleValue).sum();

        if (byCat.isEmpty() || totalCat <= 0) {
            Label emptyCat = new Label(I18n.trEn("Henüz aktif harcama kaydı bulunmuyor.", "No active spending records yet."));
            emptyCat.getStyleClass().add("page-subtitle");
            categorySimpleContainer.getChildren().add(emptyCat);
            return;
        }

        HBox pillsRow = new HBox(12);
        byCat.entrySet().stream()
                .sorted(Map.Entry.<Category, Double>comparingByValue().reversed())
                .limit(5)
                .forEach(entry -> {
                    double val = entry.getValue();
                    double ratio = totalCat > 0 ? val / totalCat : 0.0;
                    int pct = (int) Math.round(ratio * 100);
                    VBox item = createCategoryChip(entry.getKey(), val, baseSymbol, pct, ratio);
                    HBox.setHgrow(item, Priority.ALWAYS);
                    pillsRow.getChildren().add(item);
                });
        categorySimpleContainer.getChildren().add(pillsRow);
    }

    private VBox createCategoryChip(Category cat, double amountBase, String baseSymbol, int pct, double ratio) {
        VBox box = new VBox(4);
        box.getStyleClass().add("elevated-card");
        String hex = ThemePalette.toHex(ThemePalette.categoryColor(cat));

        HBox top = new HBox(6);
        top.setAlignment(Pos.CENTER_LEFT);
        Label nameLbl = new Label(cat.getLocalizedName() + " (%" + pct + ")");
        nameLbl.setWrapText(true);
        nameLbl.setStyle("-fx-font-weight: 700; -fx-font-size: 11.5px;");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label valLbl = new Label(I18n.formatCurrency(amountBase, baseSymbol));
        valLbl.setStyle("-fx-font-weight: 800; -fx-font-size: 11.5px; -fx-text-fill: " + hex + ";");
        top.getChildren().addAll(nameLbl, spacer, valLbl);

        ProgressBar bar = new ProgressBar(Math.max(0.03, Math.min(1.0, ratio)));
        bar.setMaxWidth(Double.MAX_VALUE);
        bar.setPrefHeight(5);
        bar.setStyle("-fx-accent: " + hex + ";");

        box.getChildren().addAll(top, bar);
        return box;
    }

    @Override
    public void onRecordAdded(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        if (cachedService != null) updateOverview(cachedService.getAllRecords(), cachedService);
    }

    @Override
    public void onRecordRemoved(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        if (cachedService != null) updateOverview(cachedService.getAllRecords(), cachedService);
    }

    @Override
    public void onRecordUpdated(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        if (cachedService != null) updateOverview(cachedService.getAllRecords(), cachedService);
    }

    @Override
    public void onBudgetLimitChanged(BigDecimal newLimitInTRY, BigDecimal currentMonthlyTotalInTRY) {
        if (cachedService != null) updateOverview(cachedService.getAllRecords(), cachedService);
    }

    @Override
    public void onExchangeRatesUpdated(BigDecimal currentMonthlyTotalInTRY) {
        if (cachedService != null) updateOverview(cachedService.getAllRecords(), cachedService);
    }

    @Override
    public void onBudgetExceeded(BudgetExceededException exception) {
        if (cachedService != null) updateOverview(cachedService.getAllRecords(), cachedService);
    }
}
