package com.subguard.ui;

import com.subguard.exception.BudgetExceededException;
import com.subguard.model.AccountType;
import com.subguard.model.FinancialRecord;
import com.subguard.model.Subscription;
import com.subguard.pattern.observer.BudgetObserver;
import com.subguard.service.BudgetAnalysisService;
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
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/**
 * Modern JavaFX KPI Özet Şeridi:
 * - Bireysel Kullanım (AccountType.PERSONAL): Bütçe limiti olmadan yalnızca yapılan harcamaları
 *   ve yaklaşan ödemeyi gösteren 3 sade kart (Aylık Toplam Harcama, Yıllık Tahmini Toplam, Sıradaki Ödeme).
 * - Şirket Yönetimi (AccountType.COMPANY): Kurumsal bütçe durumu ve kur riski dahil 4 KPI kartı.
 */
public class DashboardSummaryPanel extends HBox implements BudgetObserver {

    private final BudgetAnalysisService budgetService;
    private final AccountType accountType;

    private final Label lblMonthlyTotal = new Label("0.00 ₺");
    private final Label lblMonthlySub = new Label();

    private final Label lblAnnualOrBudgetMain = new Label("0.00 ₺");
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
        super(14);
        this.budgetService = budgetService;
        this.accountType = accountType;

        setMaxWidth(Double.MAX_VALUE);

        if (accountType == AccountType.PERSONAL) {
            // Bireysel Mod: Bütçe limiti yok, yalnızca harcama özeti (3 sade kart)
            VBox c1 = createCard(
                    I18n.trEn("AYLIK TOPLAM HARCAMA", "MONTHLY TOTAL SPEND"),
                    lblMonthlyTotal, lblMonthlySub, null,
                    FxIcons.Wallet, "badge-primary"
            );
            VBox c2 = createCard(
                    I18n.trEn("YILLIK TAHMİNİ HARCAMA", "ESTIMATED ANNUAL SPEND"),
                    lblAnnualOrBudgetMain, lblAnnualOrBudgetSub, null,
                    FxIcons.ChartPie, "badge-purple"
            );
            VBox c3 = createCard(
                    I18n.trEn("SIRADAKİ ÖDEME", "NEXT UPCOMING PAYMENT"),
                    lblUpcomingMain, lblUpcomingSub, null,
                    FxIcons.Calendar, "badge-warning"
            );
            getChildren().addAll(c1, c2, c3);
        } else {
            // Şirket Modu: 4 Kurumsal KPI Kartı
            companyBudgetBar.setMaxWidth(Double.MAX_VALUE);
            companyBudgetBar.setPrefHeight(6);

            VBox c1 = createCard(
                    I18n.trEn("AYLIK TOPLAM YÜK", "MONTHLY FIXED BURN"),
                    lblMonthlyTotal, lblMonthlySub, null,
                    FxIcons.Wallet, "badge-info"
            );
            VBox c2 = createCard(
                    I18n.trEn("KURUMSAL BÜTÇE DURUMU", "CORPORATE BUDGET HEALTH"),
                    lblAnnualOrBudgetMain, lblAnnualOrBudgetSub, companyBudgetBar,
                    FxIcons.Shield, "badge-success"
            );
            VBox c3 = createCard(
                    I18n.trEn("ABONELİK & KUR RİSKİ", "SUBSCRIPTIONS & FX RISK"),
                    lblThirdMain, lblThirdSub, null,
                    FxIcons.Currency, "badge-purple"
            );
            VBox c4 = createCard(
                    I18n.trEn("YAKLAŞAN ÖDEMELER", "UPCOMING PAYMENTS"),
                    lblUpcomingMain, lblUpcomingSub, null,
                    FxIcons.Calendar, "badge-warning"
            );
            getChildren().addAll(c1, c2, c3, c4);
        }

        refreshSummaryCards();
    }

    private VBox createCard(String title, Label mainVal, Label subVal, Node extraBottom, String svgIcon, String badgeStyle) {
        VBox card = new VBox(6);
        card.getStyleClass().add("surface-card");
        HBox.setHgrow(card, Priority.ALWAYS);
        card.setMaxWidth(Double.MAX_VALUE);

        HBox top = new HBox(8);
        top.setAlignment(Pos.CENTER_LEFT);
        Label lblTitle = new Label(title);
        lblTitle.getStyleClass().add("card-metric-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label iconBadge = new Label();
        iconBadge.setGraphic(FxIcons.svg(svgIcon, 14, ThemePalette.fxPrimary()));
        iconBadge.getStyleClass().add(badgeStyle);
        top.getChildren().addAll(lblTitle, spacer, iconBadge);

        mainVal.getStyleClass().add("card-metric-value");
        subVal.getStyleClass().add("card-metric-sub");

        card.getChildren().addAll(top, mainVal, subVal);
        if (extraBottom != null) {
            card.getChildren().add(extraBottom);
        }
        FxAnimations.attachCardHoverLift(card);
        return card;
    }

    public final void applyThemeStyles() {
        refreshSummaryCards();
    }

    public final void refreshSummaryCards() {
        BigDecimal monthlyTotal = budgetService.calculateTotalMonthlyCostInTRY();
        BigDecimal annualTotal = budgetService.calculateAnnualProjectionInTRY();
        long activeCount = budgetService.getActiveSubscriptionCount();
        int totalCount = budgetService.getAllRecords().size();

        lblMonthlyTotal.setText(String.format("%.2f ₺", monthlyTotal));

        if (accountType == AccountType.PERSONAL) {
            lblMonthlySub.setText(String.format(
                    I18n.trEn("%d aktif abonelik üzerinden aylık toplam", "Monthly total across %d active subscriptions"),
                    activeCount));

            lblAnnualOrBudgetMain.setText(String.format("%.2f ₺", annualTotal));
            lblAnnualOrBudgetSub.setText(I18n.trEn("12 aylık tahmini harcama toplamı", "12-month projected spending total"));
        } else {
            lblMonthlySub.setText(String.format(I18n.trEn("Yıllık Projeksiyon: %.2f ₺", "Annual Projection: %.2f ₺"), annualTotal));

            BigDecimal limit = budgetService.getMonthlyBudgetLimitTRY();
            BigDecimal remaining = budgetService.calculateRemainingBudgetInTRY();
            double percent = limit.compareTo(BigDecimal.ZERO) > 0
                    ? monthlyTotal.divide(limit, 4, RoundingMode.HALF_UP).doubleValue() * 100.0
                    : 0.0;
            long roundedPct = Math.round(percent);

            if (remaining.compareTo(BigDecimal.ZERO) >= 0) {
                lblAnnualOrBudgetMain.setText(String.format(I18n.trEn("%.2f ₺ Kalan", "%.2f ₺ Remaining"), remaining));
            } else {
                lblAnnualOrBudgetMain.setText(String.format(I18n.trEn("-%.2f ₺ Aşım!", "-%.2f ₺ Over!"), remaining.abs()));
            }
            lblAnnualOrBudgetSub.setText(I18n.trEn(
                    String.format("Limit: %.0f ₺  •  Kullanım: %%%d", limit, roundedPct),
                    String.format("Limit: %.0f ₺  •  Usage: %d%%", limit, roundedPct)
            ));
            companyBudgetBar.setProgress(Math.min(1.0, Math.max(0.0, percent / 100.0)));

            BigDecimal fxShare = budgetService.getForeignCurrencySharePercent();
            lblThirdMain.setText(String.format(I18n.trEn("%d Aktif / %d Kayıt", "%d Active / %d Records"), activeCount, totalCount));
            lblThirdSub.setText(I18n.trEn(
                    String.format("Kur Riski: %%%s Döviz Maruziyeti", fxShare.toPlainString()),
                    String.format("FX Exposure: %s%% Foreign Currency", fxShare.toPlainString())
            ));
        }

        List<Subscription> upcoming = budgetService.getUpcomingSubscriptions(LocalDate.now(), 30);
        if (upcoming.isEmpty()) {
            lblUpcomingMain.setText(I18n.trEn("Ödeme Yok", "No Bills"));
            lblUpcomingSub.setText(I18n.trEn("30 gün içinde tahsilat bulunmuyor", "No billing due within 30 days"));
        } else {
            Subscription nearest = upcoming.get(0);
            long days = nearest.getDaysUntilNextBilling(LocalDate.now());
            String when = days == 0 ? I18n.trEn("Bugün", "Today") : (days + I18n.trEn(" gün sonra", " days left"));
            lblUpcomingMain.setText(nearest.getTitle());
            lblUpcomingSub.setText(when + " • " + String.format("%.2f %s", nearest.getBaseAmount(), nearest.getCurrency().getSymbol()));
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
