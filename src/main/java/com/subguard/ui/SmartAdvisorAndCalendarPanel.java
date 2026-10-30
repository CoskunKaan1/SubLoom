package com.subguard.ui;

import com.subguard.exception.BudgetExceededException;
import com.subguard.model.Currency;
import com.subguard.model.FinancialRecord;
import com.subguard.model.MonthlySubscription;
import com.subguard.model.PaymentHistoryEntry;
import com.subguard.model.Subscription;
import com.subguard.pattern.observer.BudgetObserver;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.BudgetAnalysisService.CategoryOverlapWarning;
import com.subguard.service.BudgetAnalysisService.SavingsRecommendation;
import com.subguard.service.ServiceTemplateCatalog;
import com.subguard.util.I18n;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Yaklaşan Ödemeler Takvimi (7x6 Aylık Izgara Takvim + 30 Günlük Liste + Gerçekleşen Tahsilat Defteri) ve
 * Akıllı Tasarruf & Yıllık Plana Geçiş Danışmanı Sayfası (Kullanıcı tarafından genişliği ayarlanabilir SplitPane).
 */
public class SmartAdvisorAndCalendarPanel extends HBox implements BudgetObserver {

    private final BudgetAnalysisService budgetService;
    private final Runnable onDataModifiedCallback;

    private YearMonth displayedMonth = YearMonth.now();
    private final Label lblMonthHeader = new Label();
    private final GridPane monthCalendarGrid = new GridPane();
    private final VBox upcomingListContainer = new VBox(8);
    private final VBox advisorListContainer = new VBox(8);
    private final Label lblTotalSavingsBanner = new Label();
    private final Label lblRealizedLedgerBanner = new Label();
    private final Label lblCalTitle = new Label();
    private final Label lblCalSub = new Label();
    private final Label lblAdvTitle = new Label();
    private final Label lblAdvSub = new Label();

    public SmartAdvisorAndCalendarPanel(BudgetAnalysisService budgetService, Runnable onDataModifiedCallback) {
        super(0);
        this.budgetService = budgetService;
        this.onDataModifiedCallback = onDataModifiedCallback;

        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        VBox leftCard = createUpcomingCalendarCard();
        VBox rightCard = createSmartAdvisorCard();
        leftCard.setMinWidth(320);
        rightCard.setMinWidth(300);

        SplitPane splitPane = new SplitPane(leftCard, rightCard);
        splitPane.setDividerPositions(0.54);
        splitPane.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        HBox.setHgrow(splitPane, Priority.ALWAYS);

        getChildren().add(splitPane);
        refreshContent();
    }

    private VBox createUpcomingCalendarCard() {
        VBox card = new VBox(10);
        card.getStyleClass().add("surface-card");
        card.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        HBox headerRow = new HBox(10);
        headerRow.setAlignment(Pos.CENTER_LEFT);

        VBox header = new VBox(2);
        lblCalTitle.setText(I18n.trEn("ÖDEME TAKVİMİ & TAHSİLAT DEFTERİ", "BILLING CALENDAR & PAYMENT LEDGER"));
        lblCalTitle.getStyleClass().add("section-title");
        lblCalTitle.setWrapText(true);
        lblCalSub.setText(I18n.trEn("Aylık ızgara takvim, yaklaşan tahsilatlar ve gerçekleşen ödeme kayıtları",
                "Monthly calendar grid, upcoming bills, and realized payment ledger"));
        lblCalSub.getStyleClass().add("page-subtitle");
        lblCalSub.setWrapText(true);
        header.getChildren().addAll(lblCalTitle, lblCalSub);
        HBox.setHgrow(header, Priority.ALWAYS);

        Button btnPrevMonth = new Button("◀");
        btnPrevMonth.getStyleClass().add("btn-secondary");
        btnPrevMonth.setMinWidth(Region.USE_PREF_SIZE);
        btnPrevMonth.setOnAction(e -> {
            displayedMonth = displayedMonth.minusMonths(1);
            populateMonthCalendarGrid();
        });

        lblMonthHeader.setStyle("-fx-font-weight: 800; -fx-font-size: 12.5px; -fx-min-width: 110px; -fx-alignment: CENTER;");
        lblMonthHeader.setMinWidth(Region.USE_PREF_SIZE);

        Button btnNextMonth = new Button("▶");
        btnNextMonth.getStyleClass().add("btn-secondary");
        btnNextMonth.setMinWidth(Region.USE_PREF_SIZE);
        btnNextMonth.setOnAction(e -> {
            displayedMonth = displayedMonth.plusMonths(1);
            populateMonthCalendarGrid();
        });

        headerRow.getChildren().addAll(header, btnPrevMonth, lblMonthHeader, btnNextMonth);

        monthCalendarGrid.setHgap(4);
        monthCalendarGrid.setVgap(4);
        monthCalendarGrid.getStyleClass().add("elevated-card");
        monthCalendarGrid.setPadding(new Insets(8));
        for (int c = 0; c < 7; c++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(100.0 / 7.0);
            cc.setHgrow(Priority.ALWAYS);
            monthCalendarGrid.getColumnConstraints().add(cc);
        }

        lblRealizedLedgerBanner.getStyleClass().add("badge-info");
        lblRealizedLedgerBanner.setMaxWidth(Double.MAX_VALUE);
        lblRealizedLedgerBanner.setWrapText(true);
        lblRealizedLedgerBanner.setPadding(new Insets(6, 10, 6, 10));

        ScrollPane scroll = new ScrollPane(upcomingListContainer);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        card.getChildren().addAll(headerRow, monthCalendarGrid, lblRealizedLedgerBanner, scroll);
        return card;
    }

    private VBox createSmartAdvisorCard() {
        VBox card = new VBox(12);
        card.getStyleClass().add("surface-card");
        card.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        VBox header = new VBox(6);
        lblAdvTitle.setText(I18n.trEn("AKILLI TASARRUF & OPTİMİZASYON DANIŞMANI", "SMART SAVINGS & OPTIMIZATION ADVISOR"));
        lblAdvTitle.getStyleClass().add("section-title");
        lblAdvTitle.setWrapText(true);
        lblAdvSub.setText(I18n.trEn("Gerçek katalog yıllık fiyatlarına dayalı tasarruf fırsatları ve çakışan kategori uyarıları",
                "Catalog-verified annual plan savings opportunities and overlapping category warnings"));
        lblAdvSub.getStyleClass().add("page-subtitle");
        lblAdvSub.setWrapText(true);

        lblTotalSavingsBanner.getStyleClass().add("badge-success");
        lblTotalSavingsBanner.setMaxWidth(Double.MAX_VALUE);
        lblTotalSavingsBanner.setWrapText(true);
        lblTotalSavingsBanner.setPadding(new Insets(8, 12, 8, 12));

        header.getChildren().addAll(lblAdvTitle, lblAdvSub, lblTotalSavingsBanner);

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
        lblCalTitle.setText(I18n.trEn("ÖDEME TAKVİMİ & TAHSİLAT DEFTERİ", "BILLING CALENDAR & PAYMENT LEDGER"));
        lblCalSub.setText(I18n.trEn("Aylık ızgara takvim, yaklaşan tahsilatlar ve gerçekleşen ödeme kayıtları",
                "Monthly calendar grid, upcoming bills, and realized payment ledger"));
        lblAdvTitle.setText(I18n.trEn("AKILLI TASARRUF & OPTİMİZASYON DANIŞMANI", "SMART SAVINGS & OPTIMIZATION ADVISOR"));
        lblAdvSub.setText(I18n.trEn("Gerçek katalog yıllık fiyatlarına dayalı tasarruf fırsatları ve çakışan kategori uyarıları",
                "Catalog-verified annual plan savings opportunities and overlapping category warnings"));
        populateMonthCalendarGrid();
        populateUpcomingCalendar();
        populateAdvisorRecommendations();
    }

    private void populateMonthCalendarGrid() {
        monthCalendarGrid.getChildren().clear();
        String monthTitle = displayedMonth.getMonth().getDisplayName(TextStyle.FULL, I18n.getLocale())
                + " " + displayedMonth.getYear();
        lblMonthHeader.setText(monthTitle.substring(0, 1).toUpperCase(I18n.getLocale()) + monthTitle.substring(1));

        String[] dayNamesTr = {"Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz"};
        String[] dayNamesEn = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
        for (int i = 0; i < 7; i++) {
            Label dLbl = new Label(I18n.trEn(dayNamesTr[i], dayNamesEn[i]));
            dLbl.setStyle("-fx-font-weight: 800; -fx-font-size: 10.5px; -fx-text-fill: "
                    + ThemePalette.toHex(ThemePalette.textMuted()) + ";");
            dLbl.setMaxWidth(Double.MAX_VALUE);
            dLbl.setAlignment(Pos.CENTER);
            monthCalendarGrid.add(dLbl, i, 0);
        }

        Map<Integer, List<Subscription>> dueByDay = new HashMap<>();
        LocalDate firstOfMonth = displayedMonth.atDay(1);
        int daysInMonth = displayedMonth.lengthOfMonth();

        for (FinancialRecord rec : budgetService.getAllRecords()) {
            if (rec instanceof Subscription sub && sub.isActive()) {
                LocalDate nextDue = sub.getNextBillingDate(firstOfMonth);
                if (YearMonth.from(nextDue).equals(displayedMonth)) {
                    dueByDay.computeIfAbsent(nextDue.getDayOfMonth(), k -> new ArrayList<>()).add(sub);
                } else if (sub.getPlannedCancellationDate() != null
                        && YearMonth.from(sub.getPlannedCancellationDate()).equals(displayedMonth)) {
                    dueByDay.computeIfAbsent(sub.getPlannedCancellationDate().getDayOfMonth(), k -> new ArrayList<>()).add(sub);
                }
            }
        }

        int startCol = firstOfMonth.getDayOfWeek().getValue() - 1;
        LocalDate today = LocalDate.now();
        Currency baseCurrency = budgetService.getBaseCurrency();
        String baseSym = baseCurrency.getSymbol();

        for (int day = 1; day <= daysInMonth; day++) {
            int cellIndex = startCol + (day - 1);
            int col = cellIndex % 7;
            int row = (cellIndex / 7) + 1;

            LocalDate cellDate = displayedMonth.atDay(day);
            List<Subscription> daySubs = dueByDay.getOrDefault(day, List.of());

            VBox cell = new VBox(1);
            cell.setAlignment(Pos.CENTER);
            cell.setPadding(new Insets(3, 2, 3, 2));
            cell.setMinHeight(34);

            boolean isToday = cellDate.equals(today);
            if (!daySubs.isEmpty()) {
                boolean hasCancel = daySubs.stream().anyMatch(Subscription::isCancellationPlanned);
                String bgHex = hasCancel
                        ? ThemePalette.rgbaCss(ThemePalette.warning(), 0.22)
                        : ThemePalette.rgbaCss(ThemePalette.primary(), 0.22);
                String borderHex = hasCancel
                        ? ThemePalette.toHex(ThemePalette.warning())
                        : ThemePalette.toHex(ThemePalette.primary());
                cell.setStyle("-fx-background-color: " + bgHex + "; -fx-background-radius: 6px; -fx-border-color: "
                        + borderHex + "; -fx-border-radius: 6px; -fx-cursor: hand;");

                Label lblDayNum = new Label(String.valueOf(day));
                lblDayNum.setStyle("-fx-font-weight: 800; -fx-font-size: 11px;");
                Label lblDot = new Label(daySubs.size() + " •");
                lblDot.setStyle("-fx-font-size: 9.5px; -fx-font-weight: 700; -fx-text-fill: " + borderHex + ";");
                cell.getChildren().addAll(lblDayNum, lblDot);

                String tooltipText = daySubs.stream()
                        .map(s -> "• " + s.getTitle() + " ("
                                + I18n.formatAmount(s.getBaseAmount(), s.getCurrency().getSymbol())
                                + " / " + I18n.formatAmount(budgetService.calculateRecordMonthlyCost(s, baseCurrency), baseSym) + ")")
                        .collect(Collectors.joining("\n"));
                Tooltip.install(cell, new Tooltip(I18n.formatDate(cellDate) + "\n" + tooltipText));
            } else {
                if (isToday) {
                    cell.setStyle("-fx-border-color: " + ThemePalette.toHex(ThemePalette.success())
                            + "; -fx-border-radius: 6px; -fx-background-radius: 6px;");
                }
                Label lblDayNum = new Label(String.valueOf(day));
                lblDayNum.setStyle("-fx-font-size: 11px; -fx-text-fill: "
                        + ThemePalette.toHex(isToday ? ThemePalette.success() : ThemePalette.textSecondary()) + ";");
                cell.getChildren().add(lblDayNum);
            }

            monthCalendarGrid.add(cell, col, row);
        }
    }

    private void populateUpcomingCalendar() {
        upcomingListContainer.getChildren().clear();
        LocalDate today = LocalDate.now();
        Currency baseCurrency = budgetService.getBaseCurrency();
        String baseSym = baseCurrency.getSymbol();

        List<PaymentHistoryEntry> ledgerEntries = budgetService.getPaymentHistory();
        BigDecimal totalRealized = budgetService.calculateTotalRealizedPaymentsInBaseCurrency();
        lblRealizedLedgerBanner.setText(I18n.trEn(
                String.format("Gerçekleşen Tahsilat Defteri: %d Kayıt  •  Toplam Nakit Çıkışı: %s",
                        ledgerEntries.size(), I18n.formatAmount(totalRealized, baseSym)),
                String.format("Realized Payment Ledger: %d Entries  •  Total Cash Outflow: %s",
                        ledgerEntries.size(), I18n.formatAmount(totalRealized, baseSym))
        ));

        List<Subscription> plannedCancellations = budgetService.getPlannedCancellations();
        List<Subscription> upcoming = budgetService.getUpcomingSubscriptions(today, 30);
        List<Subscription> noticeWindowSubs = budgetService.getAllRecords().stream()
                .filter(Subscription.class::isInstance)
                .map(Subscription.class::cast)
                .filter(s -> s.isWithinContractNoticeWindow(today))
                .toList();

        if (!noticeWindowSubs.isEmpty()) {
            Label lblNoticeSec = new Label(I18n.trEn(
                    "⏳ SÖZLEŞME YENİLEME İHBAR SÜRESİ YAKLAŞANLAR (" + noticeWindowSubs.size() + ")",
                    "⏳ APPROACHING CONTRACT NOTICE DEADLINES (" + noticeWindowSubs.size() + ")"
            ));
            lblNoticeSec.getStyleClass().add("badge-danger");
            lblNoticeSec.setWrapText(true);
            upcomingListContainer.getChildren().add(lblNoticeSec);

            for (Subscription nSub : noticeWindowSubs) {
                HBox nCard = new HBox(12);
                nCard.getStyleClass().add("elevated-card");
                nCard.setAlignment(Pos.CENTER_LEFT);
                StackPane icon = FxIcons.createServiceBrandAvatar(
                        nSub.getTitle(), 30, ThemePalette.fxCategoryColor(nSub.getCategory()));
                VBox nMid = new VBox(2);
                HBox.setHgrow(nMid, Priority.ALWAYS);
                LocalDate deadline = nSub.getContractNoticeDeadlineDate(today);
                long dLeft = nSub.getDaysUntilContractNoticeDeadline(today);
                Label lT = new Label(nSub.getTitle() + "  •  " + I18n.trEn("Son İhbar Tarihi: ", "Notice Deadline: ") + deadline);
                lT.getStyleClass().add("section-title");
                Label lM = new Label(I18n.trEn(
                        "Yenileme: " + nSub.getNextBillingDate(today) + " (" + nSub.getContractNoticeDays() + " gün önceden bildirim şartı • "
                                + (dLeft < 0 ? "Süre geçti!" : dLeft + " gün kaldı") + ")",
                        "Renewal: " + nSub.getNextBillingDate(today) + " (" + nSub.getContractNoticeDays() + "d prior notice required • "
                                + (dLeft < 0 ? "Deadline passed!" : dLeft + "d left") + ")"
                ));
                lM.getStyleClass().add("card-metric-sub");
                lM.setWrapText(true);
                nMid.getChildren().addAll(lT, lM);
                nCard.getChildren().addAll(icon, nMid);
                upcomingListContainer.getChildren().add(nCard);
            }
        }

        if (!plannedCancellations.isEmpty()) {
            Label lblPlannedSec = new Label(I18n.trEn(
                    "PLANLANMIŞ İPTALLER VE HATIRLATICILAR (" + plannedCancellations.size() + ")",
                    "PLANNED CANCELLATIONS & REMINDERS (" + plannedCancellations.size() + ")"
            ));
            lblPlannedSec.getStyleClass().add("badge-warning");
            lblPlannedSec.setWrapText(true);
            upcomingListContainer.getChildren().add(lblPlannedSec);

            for (Subscription sub : plannedCancellations) {
                HBox pCard = new HBox(12);
                pCard.getStyleClass().add("elevated-card");
                pCard.setAlignment(Pos.CENTER_LEFT);

                StackPane brandIcon = FxIcons.createServiceBrandAvatar(
                        sub.getTitle(), 32, ThemePalette.fxCategoryColor(sub.getCategory()));

                VBox mid = new VBox(3);
                HBox.setHgrow(mid, Priority.ALWAYS);
                Label lblName = new Label(sub.getTitle() + "  •  "
                        + I18n.trEn("Hedef İptal: ", "Target Cancel: ")
                        + sub.getPlannedCancellationDate());
                lblName.getStyleClass().add("section-title");
                lblName.setWrapText(true);

                String reasonText = (sub.getCancellationReason() == null || sub.getCancellationReason().isBlank())
                        ? I18n.trEn("Not yok", "No note")
                        : sub.getCancellationReason();
                Label lblMeta = new Label(I18n.trEn(
                        "Yenilemeden " + sub.getReminderDaysBefore() + " gün önce uyar  |  Not: " + reasonText,
                        "Remind " + sub.getReminderDaysBefore() + " days before  |  Note: " + reasonText
                ));
                lblMeta.getStyleClass().add("card-metric-sub");
                lblMeta.setWrapText(true);
                mid.getChildren().addAll(lblName, lblMeta);

                Button btnManage = new Button(I18n.trEn("Planı Yönet", "Manage Plan"),
                        FxIcons.svg(FxIcons.Bell, 13, ThemePalette.fxWarning()));
                btnManage.getStyleClass().add("btn-warning");
                btnManage.setMinWidth(Region.USE_PREF_SIZE);
                FxAnimations.attachButtonMicroInteraction(btnManage);
                btnManage.setOnAction(e -> {
                    Stage owner = getScene() != null && getScene().getWindow() instanceof Stage s ? s : null;
                    if (CancellationPlanDialog.showFx(owner, sub, budgetService)) {
                        if (onDataModifiedCallback != null) onDataModifiedCallback.run();
                        refreshContent();
                    }
                });

                pCard.getChildren().addAll(brandIcon, mid, btnManage);
                upcomingListContainer.getChildren().add(pCard);
            }
        }

        if (upcoming.isEmpty() && plannedCancellations.isEmpty() && ledgerEntries.isEmpty()) {
            Label empty = new Label(I18n.trEn(
                    "Önümüzdeki 30 gün içinde planlanmış aktif abonelik ödemesi bulunmuyor.",
                    "No active subscription billing scheduled in the next 30 days."));
            empty.getStyleClass().add("page-subtitle");
            empty.setWrapText(true);
            empty.setPadding(new Insets(16, 4, 16, 4));
            upcomingListContainer.getChildren().add(empty);
            return;
        }

        for (Subscription sub : upcoming) {
            long days = sub.getDaysUntilNextBilling(today);
            LocalDate nextDate = sub.getNextBillingDate(today);
            BigDecimal costBase = sub.calculateMonthlyCost(budgetService.getExchangeRateProvider(), baseCurrency);
            boolean alreadyPaid = budgetService.isSubscriptionPaidForCycle(sub, nextDate);

            HBox item = new HBox(12);
            item.getStyleClass().add("elevated-card");
            item.setAlignment(Pos.CENTER_LEFT);

            StackPane brandIcon = FxIcons.createServiceBrandAvatar(
                    sub.getTitle(), 34, ThemePalette.fxCategoryColor(sub.getCategory()));

            String badgeClass = alreadyPaid
                    ? "badge-success"
                    : (days <= 3 ? "badge-danger" : (days <= 7 ? "badge-warning" : "badge-info"));
            String badgeText = alreadyPaid
                    ? I18n.trEn("✓ ÖDENDİ", "✓ PAID")
                    : (days == 0 ? I18n.trEn("BUGÜN", "TODAY") : (days + I18n.trEn(" Gün Kaldı", " Days Left")));

            Label badge = new Label(badgeText);
            badge.getStyleClass().add(badgeClass);
            badge.setMinWidth(Region.USE_PREF_SIZE);
            badge.setAlignment(Pos.CENTER);

            VBox mid = new VBox(3);
            HBox.setHgrow(mid, Priority.ALWAYS);

            HBox titleAndBadge = new HBox(8);
            titleAndBadge.setAlignment(Pos.CENTER_LEFT);
            Label lblName = new Label(sub.getTitle() + "  •  " + sub.getCategory().getDisplayName());
            lblName.getStyleClass().add("section-title");
            lblName.setWrapText(true);
            titleAndBadge.getChildren().addAll(badge, lblName);

            Label lblMeta = new Label(I18n.trEn("Tahsilat: ", "Billing: ") + nextDate
                    + "  |  " + I18n.translatePaymentMethod(sub.getPaymentMethod())
                    + (sub.getAssociatedEmail().isBlank() ? "" : "  |  " + sub.getAssociatedEmail()));
            lblMeta.getStyleClass().add("card-metric-sub");
            lblMeta.setWrapText(true);
            mid.getChildren().addAll(titleAndBadge, lblMeta);

            VBox rightCol = new VBox(5);
            rightCol.setAlignment(Pos.CENTER_RIGHT);
            rightCol.setMinWidth(Region.USE_PREF_SIZE);

            Label lblAmount = new Label(I18n.formatAmount(sub.getBaseAmount(), sub.getCurrency().getSymbol())
                    + " (" + I18n.formatAmount(costBase, baseSym) + I18n.trEn("/ay)", "/mo)"));
            lblAmount.setStyle("-fx-font-weight: 700; -fx-font-size: 12px;");
            lblAmount.setMinWidth(Region.USE_PREF_SIZE);

            Button btnLogPay = new Button(alreadyPaid
                    ? I18n.trEn("✓ Ödendi", "✓ Paid")
                    : I18n.trEn("Tahsilat İşle", "Log Paid"));
            btnLogPay.getStyleClass().add(alreadyPaid ? "badge-success" : "btn-secondary");
            btnLogPay.setMinWidth(Region.USE_PREF_SIZE);
            btnLogPay.setStyle("-fx-font-size: 11px; -fx-padding: 4 10 4 10;");
            btnLogPay.setDisable(alreadyPaid);
            btnLogPay.setOnAction(e -> {
                budgetService.recordSubscriptionPayment(sub, nextDate, "Planlı Tahsilat");
                if (onDataModifiedCallback != null) onDataModifiedCallback.run();
                refreshContent();
            });

            rightCol.getChildren().addAll(lblAmount, btnLogPay);
            item.getChildren().addAll(brandIcon, mid, rightCol);
            upcomingListContainer.getChildren().add(item);
        }

        if (!ledgerEntries.isEmpty()) {
            Label lblLedgerSec = new Label(I18n.trEn("Gerçekleşen Tahsilat ve Ödeme Defteri", "Realized Payment & Billing Ledger")
                    + " (" + ledgerEntries.size() + ")");
            lblLedgerSec.getStyleClass().add("badge-success");
            lblLedgerSec.setWrapText(true);
            upcomingListContainer.getChildren().add(lblLedgerSec);

            int maxShow = Math.min(12, ledgerEntries.size());
            for (int i = 0; i < maxShow; i++) {
                PaymentHistoryEntry pe = ledgerEntries.get(i);
                HBox lRow = new HBox(10);
                lRow.getStyleClass().add("elevated-card");
                lRow.setAlignment(Pos.CENTER_LEFT);

                VBox lInfo = new VBox(2);
                HBox.setHgrow(lInfo, Priority.ALWAYS);
                Label lTitle = new Label("✓ " + pe.getSubscriptionTitle() + " (" + I18n.translatePaymentMethod(pe.getPaymentMethod()) + ")");
                lTitle.setStyle("-fx-font-weight: 700; -fx-font-size: 12px;");
                lTitle.setWrapText(true);
                Label lDate = new Label(I18n.formatDate(pe.getPaymentDate()));
                lDate.getStyleClass().add("card-metric-sub");
                lInfo.getChildren().addAll(lTitle, lDate);

                Label lAmt = new Label(I18n.formatAmount(pe.getAmount(), pe.getCurrency().getSymbol()));
                lAmt.setStyle("-fx-font-weight: 800; -fx-font-size: 12px;");
                lAmt.setMinWidth(Region.USE_PREF_SIZE);

                Button btnRemovePay = new Button(I18n.trEn("Geri Al", "Undo"));
                btnRemovePay.getStyleClass().add("btn-ghost");
                btnRemovePay.setMinWidth(Region.USE_PREF_SIZE);
                btnRemovePay.setStyle("-fx-font-size: 10.5px; -fx-padding: 3 8 3 8;");
                btnRemovePay.setTooltip(new Tooltip(I18n.trEn("Bu tahsilat kaydını sil", "Delete this payment record")));
                btnRemovePay.setOnAction(ev -> {
                    budgetService.removePaymentHistory(pe.getId());
                    if (onDataModifiedCallback != null) onDataModifiedCallback.run();
                    refreshContent();
                });

                lRow.getChildren().addAll(lInfo, lAmt, btnRemovePay);
                upcomingListContainer.getChildren().add(lRow);
            }
        }
    }

    private void populateAdvisorRecommendations() {
        advisorListContainer.getChildren().clear();
        Currency baseCurrency = budgetService.getBaseCurrency();
        String baseSym = baseCurrency.getSymbol();

        List<SavingsRecommendation> recs = budgetService.getAnnualSwitchRecommendations();
        BigDecimal totalPotentialSavings = recs.stream()
                .map(SavingsRecommendation::estimatedAnnualSavingsInBaseCurrency)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        lblTotalSavingsBanner.setText(String.format(
                I18n.trEn("Uygun aylık abonelikleri yıllık plana geçirirseniz yılda ~%s tasarruf edebilirsiniz",
                        "Switching eligible monthly subscriptions to annual could save ~%s/year"),
                I18n.formatAmount(totalPotentialSavings, baseSym)));

        List<CategoryOverlapWarning> overlaps = budgetService.getDuplicateCategoryWarnings();
        for (CategoryOverlapWarning warn : overlaps) {
            VBox warnCard = new VBox(5);
            warnCard.getStyleClass().add("elevated-card");

            String names = warn.activeSubscriptions().stream()
                    .map(Subscription::getTitle)
                    .collect(Collectors.joining(", "));

            Label lblWarnTitle = new Label(I18n.trEn("Kategori Çakışması: ", "Category Overlap: ")
                    + warn.category().getDisplayName()
                    + String.format(I18n.trEn(" (%d Aktif Abonelik)", " (%d Active Subscriptions)"),
                    warn.activeSubscriptions().size()));
            lblWarnTitle.getStyleClass().add("badge-warning");
            lblWarnTitle.setWrapText(true);

            Label lblWarnSub = new Label(String.format(
                    I18n.trEn("Servisler: %s  •  Toplam Aylık Harcama: %s",
                            "Services: %s  •  Total Monthly Cost: %s"),
                    names, I18n.formatAmount(warn.totalCategoryMonthlyCostInBaseCurrency(), baseSym)));
            lblWarnSub.getStyleClass().add("card-metric-sub");
            lblWarnSub.setWrapText(true);

            warnCard.getChildren().addAll(lblWarnTitle, lblWarnSub);
            advisorListContainer.getChildren().add(warnCard);
        }

        for (SavingsRecommendation rec : recs) {
            HBox recCard = new HBox(12);
            recCard.getStyleClass().add("elevated-card");
            recCard.setAlignment(Pos.CENTER_LEFT);

            StackPane brandIcon = FxIcons.createServiceBrandAvatar(
                    rec.subscription().getTitle(), 34, ThemePalette.fxCategoryColor(rec.subscription().getCategory()));

            VBox mid = new VBox(3);
            HBox.setHgrow(mid, Priority.ALWAYS);

            String planTitle = (rec.catalogAnnualPlanTitle() != null && !rec.catalogAnnualPlanTitle().isBlank())
                    ? rec.catalogAnnualPlanTitle()
                    : rec.subscription().getTitle();
            Label lblTitle = new Label(planTitle + "  (%"
                    + rec.suggestedDiscountPercent().setScale(1, RoundingMode.HALF_UP).toPlainString()
                    + I18n.trEn(" İndirim)", " Discount)"));
            lblTitle.getStyleClass().add("section-title");
            lblTitle.setWrapText(true);

            Label lblSub = new Label(I18n.trEn(
                    String.format("Mevcut Yıllık: %s  →  Yıllık Plan: %s  •  Net Kazanç: %s/yıl",
                            I18n.formatAmount(rec.currentAnnualCostInBaseCurrency(), baseSym),
                            I18n.formatAmount(rec.discountedAnnualCostInBaseCurrency(), baseSym),
                            I18n.formatAmount(rec.estimatedAnnualSavingsInBaseCurrency(), baseSym)),
                    String.format("Current Annual: %s  →  Annual Plan: %s  •  Net Savings: %s/yr",
                            I18n.formatAmount(rec.currentAnnualCostInBaseCurrency(), baseSym),
                            I18n.formatAmount(rec.discountedAnnualCostInBaseCurrency(), baseSym),
                            I18n.formatAmount(rec.estimatedAnnualSavingsInBaseCurrency(), baseSym))
            ));
            lblSub.getStyleClass().add("card-metric-sub");
            lblSub.setWrapText(true);
            mid.getChildren().addAll(lblTitle, lblSub);

            Button btnSwitchAnnual = new Button(I18n.trEn("Yıllığa Geçir", "Switch to Annual"));
            btnSwitchAnnual.getStyleClass().add("btn-primary");
            btnSwitchAnnual.setMinWidth(Region.USE_PREF_SIZE);
            FxAnimations.attachButtonMicroInteraction(btnSwitchAnnual);
            btnSwitchAnnual.setOnAction(e -> {
                MonthlySubscription monthly = rec.subscription();
                ServiceTemplateCatalog.findAnnualPlanMapping(monthly).ifPresentOrElse(
                        mapping -> budgetService.convertMonthlyToAnnual(monthly),
                        () -> budgetService.convertMonthlyToAnnualWithDiscount(monthly, rec.suggestedDiscountPercent())
                );
                if (onDataModifiedCallback != null) {
                    onDataModifiedCallback.run();
                }
                refreshContent();
            });

            recCard.getChildren().addAll(brandIcon, mid, btnSwitchAnnual);
            advisorListContainer.getChildren().add(recCard);
        }

        if (overlaps.isEmpty() && recs.isEmpty()) {
            Label empty = new Label(I18n.trEn(
                    "Harika! Şu an için çakışan kategori veya yıllık plana geçiş bekleyen aylık abonelik önerisi bulunmuyor.",
                    "Great! No overlapping categories or pending annual switch recommendations at the moment."));
            empty.getStyleClass().add("page-subtitle");
            empty.setWrapText(true);
            empty.setPadding(new Insets(16, 4, 16, 4));
            advisorListContainer.getChildren().add(empty);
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
