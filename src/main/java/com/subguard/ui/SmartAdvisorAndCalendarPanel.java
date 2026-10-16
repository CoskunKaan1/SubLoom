package com.subguard.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.subguard.exception.BudgetExceededException;
import com.subguard.model.FinancialRecord;
import com.subguard.model.Subscription;
import com.subguard.pattern.observer.BudgetObserver;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.BudgetAnalysisService.CategoryOverlapWarning;
import com.subguard.service.BudgetAnalysisService.SavingsRecommendation;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Yaklaşan Ödemeler Takvimi (30 Günlük Zaman Çizelgesi) ve
 * Akıllı Tasarruf & Yıllık Plana Geçiş Danışmanı Sayfası.
 */
public class SmartAdvisorAndCalendarPanel extends JPanel implements BudgetObserver {

    private final BudgetAnalysisService budgetService;
    private final Runnable onDataModifiedCallback;
    private final List<Runnable> themeUpdaters = new ArrayList<>();

    private final JPanel upcomingListContainer = new JPanel();
    private final JPanel advisorListContainer = new JPanel();
    private final JLabel lblTotalSavingsBanner = new JLabel("Potansiyel Yıllık Tasarruf: 0.00 ₺");

    public SmartAdvisorAndCalendarPanel(BudgetAnalysisService budgetService, Runnable onDataModifiedCallback) {
        this.budgetService = budgetService;
        this.onDataModifiedCallback = onDataModifiedCallback;

        setLayout(new GridLayout(1, 2, 16, 0));
        setBorder(new EmptyBorder(4, 0, 4, 0));
        setOpaque(false);

        add(createUpcomingCalendarCard());
        add(createSmartAdvisorCard());

        applyThemeStyles();
    }

    private JPanel createUpcomingCalendarCard() {
        JPanel card = new JPanel(new BorderLayout(0, 12));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JLabel title = new JLabel("🔔 YAKLAŞAN ÖDEMELER TAKVİMİ (30 GÜN)");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 13f));
        JLabel sub = new JLabel("Önümüzdeki 30 gün içindeki tahsilat tarihleri ve aciliyet durumu");
        sub.setFont(sub.getFont().deriveFont(Font.PLAIN, 11.5f));

        JPanel titleStack = new JPanel(new GridLayout(2, 1, 0, 2));
        titleStack.setOpaque(false);
        titleStack.add(title);
        titleStack.add(sub);
        header.add(titleStack, BorderLayout.WEST);

        upcomingListContainer.setLayout(new BoxLayout(upcomingListContainer, BoxLayout.Y_AXIS));
        upcomingListContainer.setOpaque(false);

        JScrollPane scroll = new JScrollPane(upcomingListContainer);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(14);

        card.add(header, BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);

        themeUpdaters.add(() -> {
            ThemePalette.styleCard(card, 16, 16, 18, 16, 18);
            title.setForeground(ThemePalette.textPrimary());
            sub.setForeground(ThemePalette.textMuted());
        });

        return card;
    }

    private JPanel createSmartAdvisorCard() {
        JPanel card = new JPanel(new BorderLayout(0, 12));

        JPanel header = new JPanel(new BorderLayout(0, 10));
        header.setOpaque(false);

        JPanel titleStack = new JPanel(new GridLayout(2, 1, 0, 2));
        titleStack.setOpaque(false);
        JLabel title = new JLabel("💡 AKILLI TASARRUF & OPTİMİZASYON DANIŞMANI");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 13f));
        JLabel sub = new JLabel("Yıllık plana geçiş fırsatları ve aynı kategorideki çakışan abonelik uyarıları");
        sub.setFont(sub.getFont().deriveFont(Font.PLAIN, 11.5f));
        titleStack.add(title);
        titleStack.add(sub);

        JPanel savingsBanner = new JPanel(new BorderLayout());
        lblTotalSavingsBanner.setFont(lblTotalSavingsBanner.getFont().deriveFont(Font.BOLD, 12.5f));
        savingsBanner.add(lblTotalSavingsBanner, BorderLayout.WEST);

        header.add(titleStack, BorderLayout.NORTH);
        header.add(savingsBanner, BorderLayout.SOUTH);

        advisorListContainer.setLayout(new BoxLayout(advisorListContainer, BoxLayout.Y_AXIS));
        advisorListContainer.setOpaque(false);

        JScrollPane scroll = new JScrollPane(advisorListContainer);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(14);

        card.add(header, BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);

        themeUpdaters.add(() -> {
            ThemePalette.styleCard(card, 16, 16, 18, 16, 18);
            title.setForeground(ThemePalette.textPrimary());
            sub.setForeground(ThemePalette.textMuted());
            ThemePalette.styleTintedBox(savingsBanner, 12, ThemePalette.success(), 10, 14, 10, 14);
            lblTotalSavingsBanner.setForeground(ThemePalette.success());
        });

        return card;
    }

    public final void applyThemeStyles() {
        for (Runnable r : themeUpdaters) {
            r.run();
        }
        refreshContent();
    }

    public final void refreshContent() {
        populateUpcomingCalendar();
        populateAdvisorRecommendations();
        revalidate();
        repaint();
    }

    private void populateUpcomingCalendar() {
        upcomingListContainer.removeAll();
        LocalDate today = LocalDate.now();
        List<Subscription> upcoming = budgetService.getUpcomingSubscriptions(today, 30);

        if (upcoming.isEmpty()) {
            JLabel empty = new JLabel("Önümüzdeki 30 gün içinde planlanmış aktif abonelik ödemesi bulunmuyor.");
            empty.setForeground(ThemePalette.textMuted());
            empty.setBorder(new EmptyBorder(20, 4, 20, 4));
            upcomingListContainer.add(empty);
            return;
        }

        for (Subscription sub : upcoming) {
            long days = sub.getDaysUntilNextBilling(today);
            LocalDate nextDate = sub.getNextBillingDate(today);
            BigDecimal costTRY = sub.calculateMonthlyCostInTRY(budgetService.getExchangeRateProvider());

            JPanel item = new JPanel(new BorderLayout(12, 4));
            ThemePalette.styleElevatedCard(item, 12, 10, 14, 10, 14);
            item.setMaximumSize(new Dimension(Integer.MAX_VALUE, 68));

            Color urgencyColor = days <= 3 ? ThemePalette.danger()
                    : (days <= 7 ? ThemePalette.warning() : ThemePalette.info());
            String badgeText = days == 0 ? "BUGÜN" : days + " Gün Kaldı";

            JLabel badge = new JLabel(badgeText, SwingConstants.CENTER);
            badge.setFont(badge.getFont().deriveFont(Font.BOLD, 11f));
            badge.setForeground(urgencyColor);
            badge.setPreferredSize(new Dimension(92, 28));
            ThemePalette.styleTintedBox(badge, 999, urgencyColor, 0, 0, 0, 0);

            JPanel mid = new JPanel(new GridLayout(2, 1, 0, 2));
            mid.setOpaque(false);
            JLabel lblName = new JLabel(sub.getTitle() + "  •  " + sub.getCategory().getDisplayName());
            lblName.setFont(lblName.getFont().deriveFont(Font.BOLD, 12.5f));
            lblName.setForeground(ThemePalette.textPrimary());
            JLabel lblMeta = new JLabel("📅 Tahsilat: " + nextDate + "  |  📧 " + sub.getAssociatedEmail());
            lblMeta.setFont(lblMeta.getFont().deriveFont(Font.PLAIN, 11f));
            lblMeta.setForeground(ThemePalette.textMuted());
            mid.add(lblName);
            mid.add(lblMeta);

            JLabel lblAmount = new JLabel(String.format("%.2f %s (%.2f ₺/ay)",
                    sub.getBaseAmount(), sub.getCurrency().getSymbol(), costTRY));
            lblAmount.setFont(lblAmount.getFont().deriveFont(Font.BOLD, 12f));
            lblAmount.setForeground(ThemePalette.textPrimary());

            item.add(badge, BorderLayout.WEST);
            item.add(mid, BorderLayout.CENTER);
            item.add(lblAmount, BorderLayout.EAST);

            upcomingListContainer.add(item);
            upcomingListContainer.add(Box.createVerticalStrut(8));
        }
    }

    private void populateAdvisorRecommendations() {
        advisorListContainer.removeAll();

        List<SavingsRecommendation> recs = budgetService.getAnnualSwitchRecommendations();
        BigDecimal totalPotentialSavings = recs.stream()
                .map(SavingsRecommendation::estimatedAnnualSavingsTRY)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        lblTotalSavingsBanner.setText(String.format(
                "✨ Tüm aylık abonelikleri yıllık plana geçirirseniz yılda ~%.2f ₺ tasarruf edebilirsiniz",
                totalPotentialSavings));

        // 1. Kategori Çakışma Uyarıları
        List<CategoryOverlapWarning> overlaps = budgetService.getDuplicateCategoryWarnings();
        for (CategoryOverlapWarning warn : overlaps) {
            JPanel warnCard = new JPanel(new BorderLayout(8, 4));
            ThemePalette.styleTintedBox(warnCard, 12, ThemePalette.warning(), 10, 14, 10, 14);
            warnCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 68));

            String names = warn.activeSubscriptions().stream()
                    .map(Subscription::getTitle)
                    .collect(Collectors.joining(", "));

            JLabel lblWarnTitle = new JLabel("⚠ Kategori Çakışması: " + warn.category().getDisplayName()
                    + " (" + warn.activeSubscriptions().size() + " Aktif Abonelik)");
            lblWarnTitle.setFont(lblWarnTitle.getFont().deriveFont(Font.BOLD, 12f));
            lblWarnTitle.setForeground(ThemePalette.warning());

            JLabel lblWarnSub = new JLabel(String.format("Servisler: %s  •  Toplam Aylık Yük: %.2f ₺",
                    names, warn.totalCategoryMonthlyCostTRY()));
            lblWarnSub.setFont(lblWarnSub.getFont().deriveFont(Font.PLAIN, 11f));
            lblWarnSub.setForeground(ThemePalette.textSecondary());

            warnCard.add(lblWarnTitle, BorderLayout.NORTH);
            warnCard.add(lblWarnSub, BorderLayout.SOUTH);

            advisorListContainer.add(warnCard);
            advisorListContainer.add(Box.createVerticalStrut(8));
        }

        // 2. Yıllık Plana Geçiş Önerileri
        for (SavingsRecommendation rec : recs) {
            JPanel recCard = new JPanel(new BorderLayout(12, 4));
            ThemePalette.styleElevatedCard(recCard, 12, 10, 14, 10, 14);
            recCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 72));

            JPanel info = new JPanel(new GridLayout(2, 1, 0, 2));
            info.setOpaque(false);
            JLabel lblTitle = new JLabel("💎 " + rec.subscription().getTitle()
                    + "  →  Yılda +" + String.format("%.2f ₺", rec.estimatedAnnualSavingsTRY()) + " Tasarruf");
            lblTitle.setFont(lblTitle.getFont().deriveFont(Font.BOLD, 12.5f));
            lblTitle.setForeground(ThemePalette.textPrimary());

            JLabel lblSub = new JLabel(String.format(
                    "Mevcut Yıllık Maliyet: %.2f ₺  •  %%17 İndirimli Yıllık Plan: %.2f ₺",
                    rec.currentAnnualCostTRY(), rec.discountedAnnualCostTRY()));
            lblSub.setFont(lblSub.getFont().deriveFont(Font.PLAIN, 11f));
            lblSub.setForeground(ThemePalette.textMuted());

            info.add(lblTitle);
            info.add(lblSub);

            JButton btnConvert = new JButton("Yıllığa Geçir (%17)");
            btnConvert.putClientProperty(FlatClientProperties.STYLE, "arc: 10; buttonType: default; margin: 6,12,6,12");
            btnConvert.setFont(btnConvert.getFont().deriveFont(Font.BOLD, 11f));
            btnConvert.addActionListener(e -> {
                budgetService.convertMonthlyToAnnualWithDiscount(rec.subscription(), rec.suggestedDiscountPercent());
                if (onDataModifiedCallback != null) {
                    onDataModifiedCallback.run();
                }
                refreshContent();
            });

            recCard.add(info, BorderLayout.CENTER);
            recCard.add(btnConvert, BorderLayout.EAST);

            advisorListContainer.add(recCard);
            advisorListContainer.add(Box.createVerticalStrut(8));
        }

        if (recs.isEmpty() && overlaps.isEmpty()) {
            JLabel allGood = new JLabel("🎉 Harika! Tüm abonelikleriniz yıllık planda ve kategori çakışması bulunmuyor.");
            allGood.setForeground(ThemePalette.success());
            allGood.setBorder(new EmptyBorder(20, 4, 20, 4));
            advisorListContainer.add(allGood);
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
