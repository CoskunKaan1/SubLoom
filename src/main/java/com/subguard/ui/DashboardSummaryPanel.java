package com.subguard.ui;

import com.subguard.exception.BudgetExceededException;
import com.subguard.model.AccountType;
import com.subguard.model.FinancialRecord;
import com.subguard.pattern.observer.BudgetObserver;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.ui.viewmodel.DashboardKpiViewModel;
import com.subguard.util.I18n;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;

/**
 * Modern JavaFX KPI Özet Şeridi (MVVM View):
 * Verilerini reaktif olarak {@link DashboardKpiViewModel} üzerinden bağlar.
 * - Bireysel Kullanım ({@link AccountType#PERSONAL}): Bütçe limiti olmadan 3 sade harcama/ödeme kartı.
 * - Şirket Yönetimi ({@link AccountType#COMPANY}): Kurumsal bütçe durumu ve kur riski dahil 4 KPI kartı.
 */
public class DashboardSummaryPanel extends HBox implements BudgetObserver {

    private final DashboardKpiViewModel kpiViewModel;
    private final java.util.List<Runnable> iconRefreshTasks = new java.util.ArrayList<>();

    private final Label lblMonthlyTotal = new Label();
    private final Label lblMonthlySub = new Label();

    private final Label lblAnnualOrBudgetMain = new Label();
    private final Label lblAnnualOrBudgetSub = new Label();
    private final ProgressBar companyBudgetBar = new ProgressBar(0);

    private final Label lblThirdMain = new Label();
    private final Label lblThirdSub = new Label();

    private final Label lblUpcomingMain = new Label();
    private final Label lblUpcomingSub = new Label();

    public DashboardSummaryPanel(BudgetAnalysisService budgetService) {
        this(budgetService, AccountType.COMPANY);
    }

    public DashboardSummaryPanel(BudgetAnalysisService budgetService, AccountType accountType) {
        this(new DashboardKpiViewModel(budgetService, accountType), accountType);
    }

    public DashboardSummaryPanel(DashboardKpiViewModel kpiViewModel, AccountType accountType) {
        super(14);
        this.kpiViewModel = kpiViewModel;

        setMaxWidth(Double.MAX_VALUE);

        lblMonthlyTotal.textProperty().bind(kpiViewModel.monthlyTotalFormattedProperty());
        lblMonthlySub.textProperty().bind(kpiViewModel.monthlySubtitleProperty());
        lblAnnualOrBudgetMain.textProperty().bind(kpiViewModel.annualOrBudgetMainProperty());
        lblAnnualOrBudgetSub.textProperty().bind(kpiViewModel.annualOrBudgetSubtitleProperty());
        companyBudgetBar.progressProperty().bind(kpiViewModel.companyBudgetProgressProperty());
        lblThirdMain.textProperty().bind(kpiViewModel.fxRiskMainProperty());
        lblThirdSub.textProperty().bind(kpiViewModel.fxRiskSubtitleProperty());
        lblUpcomingMain.textProperty().bind(kpiViewModel.nextPaymentDueFormattedProperty());
        lblUpcomingSub.textProperty().bind(kpiViewModel.nextPaymentSubtitleProperty());

        if (accountType == AccountType.PERSONAL) {
            VBox c1 = createCard(
                    () -> I18n.trEn("AYLIK TOPLAM HARCAMA", "MONTHLY TOTAL SPEND"),
                    lblMonthlyTotal, lblMonthlySub, null,
                    FxIcons.Wallet, "badge-primary"
            );
            VBox c2 = createCard(
                    () -> I18n.trEn("YILLIK TAHMİNİ HARCAMA", "ESTIMATED ANNUAL SPEND"),
                    lblAnnualOrBudgetMain, lblAnnualOrBudgetSub, null,
                    FxIcons.ChartPie, "badge-purple"
            );
            VBox c3 = createCard(
                    () -> I18n.trEn("SIRADAKİ ÖDEME", "NEXT UPCOMING PAYMENT"),
                    lblUpcomingMain, lblUpcomingSub, null,
                    FxIcons.Calendar, "badge-warning"
            );
            getChildren().addAll(c1, c2, c3);
        } else {
            companyBudgetBar.setMaxWidth(Double.MAX_VALUE);
            companyBudgetBar.setPrefHeight(6);

            VBox c1 = createCard(
                    () -> I18n.trEn("AYLIK TOPLAM YÜK", "MONTHLY FIXED BURN"),
                    lblMonthlyTotal, lblMonthlySub, null,
                    FxIcons.Wallet, "badge-info"
            );
            VBox c2 = createCard(
                    () -> I18n.trEn("KURUMSAL BÜTÇE DURUMU", "CORPORATE BUDGET HEALTH"),
                    lblAnnualOrBudgetMain, lblAnnualOrBudgetSub, companyBudgetBar,
                    FxIcons.Shield, "badge-success"
            );
            VBox c3 = createCard(
                    () -> I18n.trEn("ABONELİK & KUR RİSKİ", "SUBSCRIPTIONS & FX RISK"),
                    lblThirdMain, lblThirdSub, null,
                    FxIcons.Currency, "badge-purple"
            );
            VBox c4 = createCard(
                    () -> I18n.trEn("YAKLAŞAN ÖDEMELER", "UPCOMING PAYMENTS"),
                    lblUpcomingMain, lblUpcomingSub, null,
                    FxIcons.Calendar, "badge-warning"
            );
            getChildren().addAll(c1, c2, c3, c4);
        }

        refreshSummaryCards();
    }

    private VBox createCard(java.util.function.Supplier<String> titleSupplier, Label mainVal, Label subVal, Node extraBottom, String svgIcon, String badgeStyle) {
        VBox card = new VBox(6);
        card.getStyleClass().add("surface-card");
        HBox.setHgrow(card, Priority.ALWAYS);
        card.setMaxWidth(Double.MAX_VALUE);

        HBox top = new HBox(8);
        top.setAlignment(Pos.CENTER_LEFT);
        Label lblTitle = new Label(titleSupplier.get());
        lblTitle.getStyleClass().add("card-metric-title");
        lblTitle.setWrapText(true);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label iconBadge = new Label();
        iconBadge.setGraphic(FxIcons.svg(svgIcon, 14, ThemePalette.fxPrimary()));
        iconBadge.getStyleClass().add(badgeStyle);
        iconRefreshTasks.add(() -> {
            lblTitle.setText(titleSupplier.get());
            iconBadge.setGraphic(FxIcons.svg(svgIcon, 14, ThemePalette.fxPrimary()));
        });
        top.getChildren().addAll(lblTitle, spacer, iconBadge);

        mainVal.getStyleClass().add("card-metric-value");
        mainVal.setWrapText(true);
        subVal.getStyleClass().add("card-metric-sub");
        subVal.setWrapText(true);

        card.getChildren().addAll(top, mainVal, subVal);
        if (extraBottom != null) {
            card.getChildren().add(extraBottom);
        }
        FxAnimations.attachCardHoverLift(card);
        return card;
    }

    public DashboardKpiViewModel getKpiViewModel() {
        return kpiViewModel;
    }

    public final void applyThemeStyles() {
        refreshSummaryCards();
    }

    public final void refreshSummaryCards() {
        for (Runnable r : iconRefreshTasks) {
            r.run();
        }
        kpiViewModel.refreshKpis();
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
