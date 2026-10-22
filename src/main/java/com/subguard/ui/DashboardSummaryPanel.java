package com.subguard.ui;

import com.subguard.exception.BudgetExceededException;
import com.subguard.exception.CurrencyConversionException;
import com.subguard.model.AccountType;
import com.subguard.model.Currency;
import com.subguard.model.FinancialRecord;
import com.subguard.model.Subscription;
import com.subguard.pattern.observer.BudgetObserver;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.BudgetAnalysisService.CurrencyExposureSummary;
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
 *   ve yaklaşan ödemeyi kullanıcının seçtiği baz para biriminde (defaultCurrency) gösteren 3 sade kart.
 * - Şirket Yönetimi (AccountType.COMPANY): Kurumsal bütçe durumu ve kur riski dahil 4 KPI kartı.
 */
public class DashboardSummaryPanel extends HBox implements BudgetObserver {

    private final BudgetAnalysisService budgetService;
    private final AccountType accountType;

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
        super(14);
        this.budgetService = budgetService;
        this.accountType = accountType;

        setMaxWidth(Double.MAX_VALUE);

        if (accountType == AccountType.PERSONAL) {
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
        lblTitle.setWrapText(true);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label iconBadge = new Label();
        iconBadge.setGraphic(FxIcons.svg(svgIcon, 14, ThemePalette.fxPrimary()));
        iconBadge.getStyleClass().add(badgeStyle);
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

    public final void applyThemeStyles() {
        refreshSummaryCards();
    }

    public final void refreshSummaryCards() {
        Currency baseCurrency = budgetService.getBaseCurrency();
        String baseSym = baseCurrency.getSymbol();
        try {
            BigDecimal monthlyTotal = budgetService.calculateTotalMonthlyCost();
            BigDecimal annualTotal = budgetService.calculateAnnualProjection();
            long activeCount = budgetService.getActiveSubscriptionCount();
            int totalCount = budgetService.getAllRecords().size();

            lblMonthlyTotal.setText(I18n.formatAmount(monthlyTotal, baseSym));

            if (accountType == AccountType.PERSONAL) {
                lblMonthlySub.setText(String.format(
                        I18n.trEn("%d aktif abonelik üzerinden aylık toplam (%s)",
                                "Monthly total across %d active subscriptions (%s)"),
                        activeCount, baseCurrency.name()));

                lblAnnualOrBudgetMain.setText(I18n.formatAmount(annualTotal, baseSym));
                lblAnnualOrBudgetSub.setText(I18n.trEn("12 aylık tahmini harcama toplamı", "12-month projected spending total"));
            } else {
                lblMonthlySub.setText(I18n.trEn("Yıllık Projeksiyon: ", "Annual Projection: ")
                        + I18n.formatAmount(annualTotal, baseSym));

                BigDecimal limit = budgetService.getMonthlyBudgetLimit();
                BigDecimal remaining = budgetService.calculateRemainingBudget();
                double percent = limit.compareTo(BigDecimal.ZERO) > 0
                        ? monthlyTotal.divide(limit, 4, RoundingMode.HALF_UP).doubleValue() * 100.0
                        : 0.0;
                long roundedPct = Math.round(percent);

                if (remaining.compareTo(BigDecimal.ZERO) >= 0) {
                    lblAnnualOrBudgetMain.setText(I18n.formatAmount(remaining, baseSym)
                            + " " + I18n.trEn("Kalan", "Remaining"));
                } else {
                    lblAnnualOrBudgetMain.setText("-" + I18n.formatAmount(remaining.abs(), baseSym)
                            + " " + I18n.trEn("Aşım!", "Over!"));
                }
                lblAnnualOrBudgetSub.setText(I18n.trEn(
                        String.format("Limit: %s  •  Kullanım: %%%d", I18n.formatAmount(limit, baseSym), roundedPct),
                        String.format("Limit: %s  •  Usage: %d%%", I18n.formatAmount(limit, baseSym), roundedPct)
                ));
                companyBudgetBar.setProgress(Math.min(1.0, Math.max(0.0, percent / 100.0)));

                CurrencyExposureSummary exposure = budgetService.getCurrencyExposureSummary();
                BigDecimal fxShare = exposure.foreignCurrencySharePercent();
                lblThirdMain.setText(String.format(I18n.trEn("%d Aktif / %d Kayıt", "%d Active / %d Records"), activeCount, totalCount));
                if (exposure.highestForeignCurrency() != null && fxShare.compareTo(BigDecimal.ZERO) > 0) {
                    lblThirdSub.setText(I18n.trEn(
                            String.format("Kur Riski: %%%s Döviz (En yüksek: %s %%%s)",
                                    fxShare.toPlainString(),
                                    exposure.highestForeignCurrency().name(),
                                    exposure.highestForeignSharePercent().toPlainString()),
                            String.format("FX Exposure: %s%% Foreign (Top: %s %s%%)",
                                    fxShare.toPlainString(),
                                    exposure.highestForeignCurrency().name(),
                                    exposure.highestForeignSharePercent().toPlainString())
                    ));
                } else {
                    lblThirdSub.setText(I18n.trEn(
                            String.format("Kur Riski: %%%s Döviz Maruziyeti", fxShare.toPlainString()),
                            String.format("FX Exposure: %s%% Foreign Currency", fxShare.toPlainString())
                    ));
                }
            }
        } catch (CurrencyConversionException ex) {
            lblMonthlyTotal.setText(I18n.trEn("Kur Eksik", "Rate Missing"));
            lblMonthlySub.setText(ex.getMessage());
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
            lblUpcomingSub.setText(when + " • " + I18n.formatAmount(nearest.getBaseAmount(), nearest.getCurrency().getSymbol()));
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
