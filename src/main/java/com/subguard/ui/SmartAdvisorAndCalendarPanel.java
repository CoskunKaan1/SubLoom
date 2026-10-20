package com.subguard.ui;

import com.subguard.exception.BudgetExceededException;
import com.subguard.model.FinancialRecord;
import com.subguard.model.Subscription;
import com.subguard.pattern.observer.BudgetObserver;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.BudgetAnalysisService.CategoryOverlapWarning;
import com.subguard.service.BudgetAnalysisService.SavingsRecommendation;
import com.subguard.util.I18n;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Yaklaşan Ödemeler Takvimi (30 Günlük Zaman Çizelgesi) ve
 * Akıllı Tasarruf & Yıllık Plana Geçiş Danışmanı Sayfası (JavaFX).
 */
public class SmartAdvisorAndCalendarPanel extends HBox implements BudgetObserver {

    private final BudgetAnalysisService budgetService;
    private final Runnable onDataModifiedCallback;

    private final VBox upcomingListContainer = new VBox(8);
    private final VBox advisorListContainer = new VBox(8);
    private final Label lblTotalSavingsBanner = new Label();

    public SmartAdvisorAndCalendarPanel(BudgetAnalysisService budgetService, Runnable onDataModifiedCallback) {
        super(16);
        this.budgetService = budgetService;
        this.onDataModifiedCallback = onDataModifiedCallback;

        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        VBox leftCard = createUpcomingCalendarCard();
        VBox rightCard = createSmartAdvisorCard();
        HBox.setHgrow(leftCard, Priority.ALWAYS);
        HBox.setHgrow(rightCard, Priority.ALWAYS);

        getChildren().addAll(leftCard, rightCard);
        refreshContent();
    }

    private VBox createUpcomingCalendarCard() {
        VBox card = new VBox(12);
        card.getStyleClass().add("surface-card");
        card.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        VBox header = new VBox(3);
        Label title = new Label(I18n.trEn("YAKLAŞAN ÖDEMELER TAKVİMİ (30 GÜN)", "UPCOMING BILLING CALENDAR (30 DAYS)"));
        title.getStyleClass().add("section-title");
        Label sub = new Label(I18n.trEn("Önümüzdeki 30 gün içindeki tahsilat tarihleri ve iptal hatırlatıcıları",
                "Billing dates and cancellation reminders within the next 30 days"));
        sub.getStyleClass().add("page-subtitle");
        header.getChildren().addAll(title, sub);

        ScrollPane scroll = new ScrollPane(upcomingListContainer);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        card.getChildren().addAll(header, scroll);
        return card;
    }

    private VBox createSmartAdvisorCard() {
        VBox card = new VBox(12);
        card.getStyleClass().add("surface-card");
        card.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        VBox header = new VBox(6);
        Label title = new Label(I18n.trEn("AKILLI TASARRUF & OPTİMİZASYON DANIŞMANI", "SMART SAVINGS & OPTIMIZATION ADVISOR"));
        title.getStyleClass().add("section-title");
        Label sub = new Label(I18n.trEn("Yıllık plana geçiş fırsatları ve aynı kategorideki çakışan abonelik uyarıları",
                "Annual plan savings opportunities and overlapping category warnings"));
        sub.getStyleClass().add("page-subtitle");

        lblTotalSavingsBanner.getStyleClass().add("badge-success");
        lblTotalSavingsBanner.setMaxWidth(Double.MAX_VALUE);
        lblTotalSavingsBanner.setPadding(new Insets(8, 12, 8, 12));

        header.getChildren().addAll(title, sub, lblTotalSavingsBanner);

        ScrollPane scroll = new ScrollPane(advisorListContainer);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        card.getChildren().addAll(header, scroll);
        return card;
    }

    public final void applyThemeStyles() {
        refreshContent();
    }

    public final void refreshContent() {
        populateUpcomingCalendar();
        populateAdvisorRecommendations();
    }

    private void populateUpcomingCalendar() {
        upcomingListContainer.getChildren().clear();
        LocalDate today = LocalDate.now();
        List<Subscription> plannedCancellations = budgetService.getPlannedCancellations();
        List<Subscription> upcoming = budgetService.getUpcomingSubscriptions(today, 30);

        if (!plannedCancellations.isEmpty()) {
            Label lblPlannedSec = new Label(I18n.trEn(
                    "PLANLANMIŞ İPTALLER VE HATIRLATICILAR (" + plannedCancellations.size() + ")",
                    "PLANNED CANCELLATIONS & REMINDERS (" + plannedCancellations.size() + ")"
            ));
            lblPlannedSec.getStyleClass().add("badge-warning");
            upcomingListContainer.getChildren().add(lblPlannedSec);

            for (Subscription sub : plannedCancellations) {
                HBox pCard = new HBox(12);
                pCard.getStyleClass().add("elevated-card");
                pCard.setAlignment(Pos.CENTER_LEFT);

                VBox mid = new VBox(3);
                HBox.setHgrow(mid, Priority.ALWAYS);
                Label lblName = new Label(sub.getTitle() + "  •  "
                        + I18n.trEn("Hedef İptal: ", "Target Cancel: ")
                        + sub.getPlannedCancellationDate());
                lblName.getStyleClass().add("section-title");

                String reasonText = (sub.getCancellationReason() == null || sub.getCancellationReason().isBlank())
                        ? I18n.trEn("Not yok", "No note")
                        : sub.getCancellationReason();
                Label lblMeta = new Label(I18n.trEn(
                        "Yenilemeden " + sub.getReminderDaysBefore() + " gün önce uyar  |  Not: " + reasonText,
                        "Remind " + sub.getReminderDaysBefore() + " days before  |  Note: " + reasonText
                ));
                lblMeta.getStyleClass().add("card-metric-sub");
                mid.getChildren().addAll(lblName, lblMeta);

                Button btnManage = new Button(I18n.trEn("Planı Yönet", "Manage Plan"),
                        FxIcons.svg(FxIcons.Bell, 13, ThemePalette.fxWarning()));
                btnManage.getStyleClass().add("btn-warning");
                FxAnimations.attachButtonMicroInteraction(btnManage);
                btnManage.setOnAction(e -> {
                    Stage owner = getScene() != null && getScene().getWindow() instanceof Stage s ? s : null;
                    if (CancellationPlanDialog.showFx(owner, sub, budgetService)) {
                        if (onDataModifiedCallback != null) onDataModifiedCallback.run();
                        refreshContent();
                    }
                });

                pCard.getChildren().addAll(mid, btnManage);
                upcomingListContainer.getChildren().add(pCard);
            }
        }

        if (upcoming.isEmpty() && plannedCancellations.isEmpty()) {
            Label empty = new Label(I18n.trEn(
                    "Önümüzdeki 30 gün içinde planlanmış aktif abonelik ödemesi bulunmuyor.",
                    "No active subscription billing scheduled in the next 30 days."));
            empty.getStyleClass().add("page-subtitle");
            empty.setPadding(new Insets(16, 4, 16, 4));
            upcomingListContainer.getChildren().add(empty);
            return;
        }

        for (Subscription sub : upcoming) {
            long days = sub.getDaysUntilNextBilling(today);
            LocalDate nextDate = sub.getNextBillingDate(today);
            BigDecimal costTRY = sub.calculateMonthlyCostInTRY(budgetService.getExchangeRateProvider());

            HBox item = new HBox(12);
            item.getStyleClass().add("elevated-card");
            item.setAlignment(Pos.CENTER_LEFT);

            String badgeClass = days <= 3 ? "badge-danger" : (days <= 7 ? "badge-warning" : "badge-info");
            String badgeText = days == 0 ? I18n.trEn("BUGÜN", "TODAY") : (days + I18n.trEn(" Gün Kaldı", " Days Left"));

            Label badge = new Label(badgeText);
            badge.getStyleClass().add(badgeClass);
            badge.setMinWidth(92);
            badge.setAlignment(Pos.CENTER);

            VBox mid = new VBox(2);
            HBox.setHgrow(mid, Priority.ALWAYS);
            Label lblName = new Label(sub.getTitle() + "  •  " + sub.getCategory().getDisplayName());
            lblName.getStyleClass().add("section-title");
            Label lblMeta = new Label(I18n.trEn("Tahsilat: ", "Billing: ") + nextDate
                    + (sub.getAssociatedEmail().isBlank() ? "" : "  |  " + sub.getAssociatedEmail()));
            lblMeta.getStyleClass().add("card-metric-sub");
            mid.getChildren().addAll(lblName, lblMeta);

            Label lblAmount = new Label(String.format(I18n.trEn("%.2f %s (%.2f ₺/ay)", "%.2f %s (%.2f ₺/mo)"),
                    sub.getBaseAmount(), sub.getCurrency().getSymbol(), costTRY));
            lblAmount.setStyle("-fx-font-weight: 700; -fx-font-size: 12.5px;");

            item.getChildren().addAll(badge, mid, lblAmount);
            upcomingListContainer.getChildren().add(item);
        }
    }

    private void populateAdvisorRecommendations() {
        advisorListContainer.getChildren().clear();

        List<SavingsRecommendation> recs = budgetService.getAnnualSwitchRecommendations();
        BigDecimal totalPotentialSavings = recs.stream()
                .map(SavingsRecommendation::estimatedAnnualSavingsTRY)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        lblTotalSavingsBanner.setText(String.format(
                I18n.trEn("Tüm aylık abonelikleri yıllık plana geçirirseniz yılda ~%.2f ₺ tasarruf edebilirsiniz",
                        "Switching all monthly subscriptions to annual could save ~%.2f ₺/year"),
                totalPotentialSavings));

        List<CategoryOverlapWarning> overlaps = budgetService.getDuplicateCategoryWarnings();
        for (CategoryOverlapWarning warn : overlaps) {
            VBox warnCard = new VBox(4);
            warnCard.getStyleClass().add("elevated-card");

            String names = warn.activeSubscriptions().stream()
                    .map(Subscription::getTitle)
                    .collect(Collectors.joining(", "));

            Label lblWarnTitle = new Label(I18n.trEn("Kategori Çakışması: ", "Category Overlap: ")
                    + warn.category().getDisplayName()
                    + String.format(I18n.trEn(" (%d Aktif Abonelik)", " (%d Active Subscriptions)"),
                    warn.activeSubscriptions().size()));
            lblWarnTitle.getStyleClass().add("badge-warning");

            Label lblWarnSub = new Label(String.format(
                    I18n.trEn("Servisler: %s  •  Toplam Aylık Harcama: %.2f ₺",
                            "Services: %s  •  Total Monthly Cost: %.2f ₺"),
                    names, warn.totalCategoryMonthlyCostTRY()));
            lblWarnSub.getStyleClass().add("card-metric-sub");

            warnCard.getChildren().addAll(lblWarnTitle, lblWarnSub);
            advisorListContainer.getChildren().add(warnCard);
        }

        for (SavingsRecommendation rec : recs) {
            HBox recCard = new HBox(12);
            recCard.getStyleClass().add("elevated-card");
            recCard.setAlignment(Pos.CENTER_LEFT);

            VBox info = new VBox(3);
            HBox.setHgrow(info, Priority.ALWAYS);
            Label lblTitle = new Label(rec.subscription().getTitle()
                    + I18n.trEn("  →  Yılda +", "  →  +")
                    + String.format("%.2f ₺", rec.estimatedAnnualSavingsTRY())
                    + I18n.trEn(" Tasarruf", " Annual Savings"));
            lblTitle.getStyleClass().add("section-title");

            Label lblSub = new Label(I18n.trEn(
                    String.format("Mevcut Yıllık Maliyet: %.2f ₺  •  %%17 İndirimli Yıllık Plan: %.2f ₺",
                            rec.currentAnnualCostTRY(), rec.discountedAnnualCostTRY()),
                    String.format("Current Annual Cost: %.2f ₺  •  17%% Discounted Annual Plan: %.2f ₺",
                            rec.currentAnnualCostTRY(), rec.discountedAnnualCostTRY())));
            lblSub.getStyleClass().add("card-metric-sub");
            info.getChildren().addAll(lblTitle, lblSub);

            Button btnConvert = new Button(I18n.trEn("Yıllığa Geçir (%17)", "Switch to Annual (17%)"));
            btnConvert.getStyleClass().add("btn-primary");
            FxAnimations.attachButtonMicroInteraction(btnConvert);
            btnConvert.setOnAction(e -> {
                budgetService.convertMonthlyToAnnualWithDiscount(rec.subscription(), rec.suggestedDiscountPercent());
                if (onDataModifiedCallback != null) onDataModifiedCallback.run();
                refreshContent();
            });

            recCard.getChildren().addAll(info, btnConvert);
            advisorListContainer.getChildren().add(recCard);
        }

        if (recs.isEmpty() && overlaps.isEmpty()) {
            Label allGood = new Label(I18n.trEn(
                    "Harika! Tüm abonelikleriniz yıllık planda ve kategori çakışması bulunmuyor.",
                    "Great! All subscriptions are on annual plans and no category overlap found."));
            allGood.getStyleClass().add("badge-success");
            advisorListContainer.getChildren().add(allGood);
        }
    }

    @Override
    public void onRecordAdded(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        refreshContent();
    }

    @Override
    public void onRecordRemoved(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        refreshContent();
    }

    @Override
    public void onRecordUpdated(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        refreshContent();
    }

    @Override
    public void onBudgetLimitChanged(BigDecimal newLimitInTRY, BigDecimal currentMonthlyTotalInTRY) {
        refreshContent();
    }

    @Override
    public void onExchangeRatesUpdated(BigDecimal currentMonthlyTotalInTRY) {
        refreshContent();
    }

    @Override
    public void onBudgetExceeded(BudgetExceededException exception) {
        refreshContent();
    }
}
