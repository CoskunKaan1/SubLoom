package com.subguard.ui;

import com.subguard.exception.BudgetExceededException;
import com.subguard.model.Category;
import com.subguard.model.FinancialRecord;
import com.subguard.model.Subscription;
import com.subguard.pattern.observer.BudgetObserver;
import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.util.I18n;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Kişisel Kullanım (AccountType.PERSONAL) modu için sadeleştirilmiş,
 * teknik terimlerden arındırılmış "Genel Bakış" ekranı.
 * Hem Açık hem Karanlık modda WCAG uyumlu yüksek kontrast, dinamik tema desteği
 * ve eksiksiz İngilizce/Türkçe yerelleştirme sunar.
 */
public class PersonalOverviewPanel extends JPanel implements BudgetObserver {

    private final Runnable onAddSubscriptionAction;
    private final Runnable onNavigateToSubscriptionsAction;

    private List<FinancialRecord> cachedRecords = new ArrayList<>();
    private BudgetAnalysisService cachedService;

    // UI Bileşenleri — Tema güncellemeleri için saklanır
    private JPanel heroBanner;
    private JLabel heroTitle;
    private JLabel heroSub;
    private JButton quickAddBtn;

    private JPanel cardActive;
    private JLabel lblActiveTitle;
    private JLabel activeCountLabel;
    private JLabel lblActiveSub;

    private JPanel cardMonthly;
    private JLabel lblMonthlyTitle;
    private JLabel monthlyTotalLabel;
    private JLabel lblMonthlySub;

    private JPanel cardAnnual;
    private JLabel lblAnnualTitle;
    private JLabel annualTotalLabel;
    private JLabel lblAnnualSub;

    private JPanel cardNextPayment;
    private JLabel lblNextTitle;
    private JLabel nextPaymentLabel;
    private JLabel nextPaymentSubLabel;

    private JPanel upcomingCard;
    private JLabel upcomingHeaderTitle;
    private JButton viewAllBtn;
    private JPanel upcomingListContainer;

    private JPanel budgetAndCatCard;
    private JPanel budgetBox;
    private JLabel budgetTitle;
    private JProgressBar personalBudgetBar;
    private JLabel personalBudgetInfoLabel;
    private JLabel catTitle;
    private JPanel categorySimpleContainer;

    public PersonalOverviewPanel(Runnable onAddSubscriptionAction, Runnable onNavigateToSubscriptionsAction) {
        this.onAddSubscriptionAction = onAddSubscriptionAction;
        this.onNavigateToSubscriptionsAction = onNavigateToSubscriptionsAction;

        setLayout(new BorderLayout(16, 16));
        setBorder(new EmptyBorder(16, 20, 16, 20));
        initUI();
        applyThemeStyles();
    }

    private void initUI() {
        // 1. Üst Karşılama ve Hızlı "+ Abonelik Ekle" Çubuğu
        heroBanner = new JPanel(new BorderLayout(16, 0));

        JPanel heroText = new JPanel(new BorderLayout(0, 4));
        heroText.setOpaque(false);
        heroTitle = new JLabel(I18n.trEn("Kişisel Abonelik Özeti", "Personal Subscription Summary"));
        heroTitle.setFont(ThemePalette.font(Font.BOLD, 19));

        heroSub = new JLabel(I18n.trEn(
                "Aylık dijital aboneliklerinizi, yaklaşan ödeme günlerinizi ve iptal hatırlatıcılarınızı tek bakışta takip edin.",
                "Track your monthly digital subscriptions, upcoming billing dates, and cancellation reminders at a glance."));
        heroSub.setFont(ThemePalette.font(Font.PLAIN, 12.5f));

        heroText.add(heroTitle, BorderLayout.NORTH);
        heroText.add(heroSub, BorderLayout.SOUTH);

        quickAddBtn = new JButton(I18n.trEn("+ Abonelik Ekle", "+ Add Subscription"));
        quickAddBtn.setFont(ThemePalette.font(Font.BOLD, 12.5f));
        quickAddBtn.setFocusPainted(false);
        quickAddBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        quickAddBtn.setBorder(new EmptyBorder(9, 18, 9, 18));
        quickAddBtn.addActionListener(e -> {
            if (onAddSubscriptionAction != null) onAddSubscriptionAction.run();
        });

        heroBanner.add(heroText, BorderLayout.CENTER);
        heroBanner.add(quickAddBtn, BorderLayout.EAST);

        // 2. Dört Sade KPI Kartı
        JPanel kpiGrid = new JPanel(new GridLayout(1, 4, 14, 0));
        kpiGrid.setOpaque(false);

        activeCountLabel = new JLabel("0");
        monthlyTotalLabel = new JLabel("0.00 ₺");
        annualTotalLabel = new JLabel("0.00 ₺");
        nextPaymentLabel = new JLabel("—");
        nextPaymentSubLabel = new JLabel(I18n.trEn("Yaklaşan ödeme yok", "No upcoming payment"));

        // Kart 1: Aktif Abonelik
        cardActive = new JPanel(new BorderLayout(0, 6));
        lblActiveTitle = new JLabel(I18n.trEn("Aktif Abonelik Sayısı", "Active Subscriptions"));
        lblActiveTitle.setFont(ThemePalette.font(Font.BOLD, 11.5f));
        activeCountLabel.setFont(ThemePalette.font(Font.BOLD, 21));
        lblActiveSub = new JLabel(I18n.trEn("Düzenli takip edilen abonelikler", "Actively tracked subscriptions"));
        lblActiveSub.setFont(ThemePalette.font(Font.PLAIN, 11));
        cardActive.add(lblActiveTitle, BorderLayout.NORTH);
        cardActive.add(activeCountLabel, BorderLayout.CENTER);
        cardActive.add(lblActiveSub, BorderLayout.SOUTH);
        kpiGrid.add(cardActive);

        // Kart 2: Bu Ayki Tahmini Ödeme
        cardMonthly = new JPanel(new BorderLayout(0, 6));
        lblMonthlyTitle = new JLabel(I18n.trEn("Bu Ayki Tahmini Ödeme", "Estimated Monthly Spend"));
        lblMonthlyTitle.setFont(ThemePalette.font(Font.BOLD, 11.5f));
        monthlyTotalLabel.setFont(ThemePalette.font(Font.BOLD, 21));
        lblMonthlySub = new JLabel(I18n.trEn("Aylık ortalama abonelik gideri", "Average monthly subscription cost"));
        lblMonthlySub.setFont(ThemePalette.font(Font.PLAIN, 11));
        cardMonthly.add(lblMonthlyTitle, BorderLayout.NORTH);
        cardMonthly.add(monthlyTotalLabel, BorderLayout.CENTER);
        cardMonthly.add(lblMonthlySub, BorderLayout.SOUTH);
        kpiGrid.add(cardMonthly);

        // Kart 3: Yıllık Tahmini Toplam
        cardAnnual = new JPanel(new BorderLayout(0, 6));
        lblAnnualTitle = new JLabel(I18n.trEn("Yıllık Tahmini Toplam", "Estimated Annual Total"));
        lblAnnualTitle.setFont(ThemePalette.font(Font.BOLD, 11.5f));
        annualTotalLabel.setFont(ThemePalette.font(Font.BOLD, 21));
        lblAnnualSub = new JLabel(I18n.trEn("12 aylık toplam projeksiyon", "12-month projected total"));
        lblAnnualSub.setFont(ThemePalette.font(Font.PLAIN, 11));
        cardAnnual.add(lblAnnualTitle, BorderLayout.NORTH);
        cardAnnual.add(annualTotalLabel, BorderLayout.CENTER);
        cardAnnual.add(lblAnnualSub, BorderLayout.SOUTH);
        kpiGrid.add(cardAnnual);

        // Kart 4: En Yakın Ödeme
        cardNextPayment = new JPanel(new BorderLayout(0, 6));
        lblNextTitle = new JLabel(I18n.trEn("Yaklaşan İlk Ödeme", "Next Upcoming Payment"));
        lblNextTitle.setFont(ThemePalette.font(Font.BOLD, 11.5f));
        nextPaymentLabel.setFont(ThemePalette.font(Font.BOLD, 17));
        nextPaymentSubLabel.setFont(ThemePalette.font(Font.PLAIN, 11));
        cardNextPayment.add(lblNextTitle, BorderLayout.NORTH);
        cardNextPayment.add(nextPaymentLabel, BorderLayout.CENTER);
        cardNextPayment.add(nextPaymentSubLabel, BorderLayout.SOUTH);
        kpiGrid.add(cardNextPayment);

        JPanel topStack = new JPanel(new BorderLayout(0, 14));
        topStack.setOpaque(false);
        topStack.add(heroBanner, BorderLayout.NORTH);
        topStack.add(kpiGrid, BorderLayout.CENTER);

        // 3. Orta Bölüm: Yaklaşan Ödemeler & İptal Hatırlatıcıları (Sol) + Bütçe & Kategori Özeti (Sağ)
        JPanel centerGrid = new JPanel(new GridLayout(1, 2, 16, 0));
        centerGrid.setOpaque(false);

        // Sol Kart: Yaklaşan Ödemeler & Hatırlatıcılar
        upcomingCard = new JPanel(new BorderLayout(0, 12));
        JPanel upcomingHeader = new JPanel(new BorderLayout());
        upcomingHeader.setOpaque(false);
        upcomingHeaderTitle = new JLabel(I18n.trEn("Yaklaşan Ödemeler ve İptal Hatırlatıcıları", "Upcoming Payments & Cancellation Reminders"));
        upcomingHeaderTitle.setFont(ThemePalette.font(Font.BOLD, 14));

        viewAllBtn = new JButton(I18n.trEn("Tümünü Gör →", "View All →"));
        viewAllBtn.setFont(ThemePalette.font(Font.BOLD, 11));
        viewAllBtn.setFocusPainted(false);
        viewAllBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        viewAllBtn.addActionListener(e -> {
            if (onNavigateToSubscriptionsAction != null) onNavigateToSubscriptionsAction.run();
        });
        upcomingHeader.add(upcomingHeaderTitle, BorderLayout.WEST);
        upcomingHeader.add(viewAllBtn, BorderLayout.EAST);

        upcomingListContainer = new JPanel();
        upcomingListContainer.setOpaque(false);
        upcomingListContainer.setLayout(new BoxLayout(upcomingListContainer, BoxLayout.Y_AXIS));

        JScrollPane scrollUpcoming = new JScrollPane(upcomingListContainer);
        scrollUpcoming.setBorder(null);
        scrollUpcoming.setOpaque(false);
        scrollUpcoming.getViewport().setOpaque(false);

        upcomingCard.add(upcomingHeader, BorderLayout.NORTH);
        upcomingCard.add(scrollUpcoming, BorderLayout.CENTER);

        // Sağ Kart: Bütçe ve Kategori Özeti
        budgetAndCatCard = new JPanel(new BorderLayout(0, 14));

        budgetBox = new JPanel(new BorderLayout(0, 8));
        budgetTitle = new JLabel(I18n.trEn("Aylık Abonelik Bütçesi Durumu", "Monthly Subscription Budget"));
        budgetTitle.setFont(ThemePalette.font(Font.BOLD, 12.5f));

        personalBudgetBar = new JProgressBar(0, 100);
        personalBudgetBar.setStringPainted(true);
        personalBudgetBar.setPreferredSize(new Dimension(100, 18));

        personalBudgetInfoLabel = new JLabel();
        personalBudgetInfoLabel.setFont(ThemePalette.font(Font.PLAIN, 11.5f));

        budgetBox.add(budgetTitle, BorderLayout.NORTH);
        budgetBox.add(personalBudgetBar, BorderLayout.CENTER);
        budgetBox.add(personalBudgetInfoLabel, BorderLayout.SOUTH);

        JPanel catSection = new JPanel(new BorderLayout(0, 8));
        catSection.setOpaque(false);
        catTitle = new JLabel(I18n.trEn("Neye Ne Kadar Harcıyorum?", "Spending by Category"));
        catTitle.setFont(ThemePalette.font(Font.BOLD, 13.5f));

        categorySimpleContainer = new JPanel();
        categorySimpleContainer.setOpaque(false);
        categorySimpleContainer.setLayout(new BoxLayout(categorySimpleContainer, BoxLayout.Y_AXIS));

        JScrollPane scrollCat = new JScrollPane(categorySimpleContainer);
        scrollCat.setBorder(null);
        scrollCat.setOpaque(false);
        scrollCat.getViewport().setOpaque(false);

        catSection.add(catTitle, BorderLayout.NORTH);
        catSection.add(scrollCat, BorderLayout.CENTER);

        budgetAndCatCard.add(budgetBox, BorderLayout.NORTH);
        budgetAndCatCard.add(catSection, BorderLayout.CENTER);

        centerGrid.add(upcomingCard);
        centerGrid.add(budgetAndCatCard);

        add(topStack, BorderLayout.NORTH);
        add(centerGrid, BorderLayout.CENTER);
    }

    public void applyThemeStyles() {
        setBackground(ThemePalette.bgBase());

        ThemePalette.styleCard(heroBanner, 16, new Insets(16, 20, 16, 20));
        heroTitle.setForeground(ThemePalette.textPrimary());
        heroSub.setForeground(ThemePalette.textSecondary());
        quickAddBtn.setBackground(ThemePalette.primary());
        quickAddBtn.setForeground(Color.WHITE);

        ThemePalette.styleCard(cardActive, 14, new Insets(14, 16, 14, 16));
        lblActiveTitle.setForeground(ThemePalette.textSecondary());
        activeCountLabel.setForeground(ThemePalette.primary());
        lblActiveSub.setForeground(ThemePalette.textMuted());

        ThemePalette.styleCard(cardMonthly, 14, new Insets(14, 16, 14, 16));
        lblMonthlyTitle.setForeground(ThemePalette.textSecondary());
        monthlyTotalLabel.setForeground(ThemePalette.success());
        lblMonthlySub.setForeground(ThemePalette.textMuted());

        ThemePalette.styleCard(cardAnnual, 14, new Insets(14, 16, 14, 16));
        lblAnnualTitle.setForeground(ThemePalette.textSecondary());
        annualTotalLabel.setForeground(ThemePalette.purple());
        lblAnnualSub.setForeground(ThemePalette.textMuted());

        ThemePalette.styleCard(cardNextPayment, 14, new Insets(14, 16, 14, 16));
        lblNextTitle.setForeground(ThemePalette.textSecondary());
        nextPaymentLabel.setForeground(ThemePalette.warning());
        nextPaymentSubLabel.setForeground(ThemePalette.textMuted());

        ThemePalette.styleCard(upcomingCard, 16, new Insets(16, 18, 16, 18));
        upcomingHeaderTitle.setForeground(ThemePalette.textPrimary());
        ThemePalette.styleTintedButton(viewAllBtn, ThemePalette.primarySoft(), ThemePalette.primaryBorder(), ThemePalette.primary(), 8, new Insets(4, 10, 4, 10));

        ThemePalette.styleCard(budgetAndCatCard, 16, new Insets(16, 18, 16, 18));
        ThemePalette.styleElevatedCard(budgetBox, 12, new Insets(12, 14, 12, 14));
        budgetTitle.setForeground(ThemePalette.textPrimary());
        personalBudgetInfoLabel.setForeground(ThemePalette.textSecondary());
        catTitle.setForeground(ThemePalette.textPrimary());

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
        if (cachedService == null) return;

        long activeSubCount = cachedRecords.stream()
                .filter(r -> r instanceof Subscription && ((Subscription) r).isActive())
                .count();
        double monthlyTry = cachedService.calculateMonthlyFixedBurnRateInTRY(cachedRecords);
        double annualTry = cachedService.calculateAnnualizedSubscriptionCostInTRY(cachedRecords);

        activeCountLabel.setText(String.valueOf(activeSubCount));
        monthlyTotalLabel.setText(I18n.formatCurrency(monthlyTry, "₺"));
        annualTotalLabel.setText(I18n.formatCurrency(annualTry, "₺"));

        // En yakın ödeme
        List<Subscription> upcoming = cachedService.getUpcomingRenewals(cachedRecords, 30);
        Optional<Subscription> nearest = upcoming.stream()
                .min(Comparator.comparing(Subscription::getNextRenewalDate));
        if (nearest.isPresent()) {
            Subscription sub = nearest.get();
            long days = ChronoUnit.DAYS.between(AppConfigManager.getInstance().getReferenceDate(), sub.getNextRenewalDate());
            nextPaymentLabel.setText(sub.getTitle());
            String dayStr = days == 0
                    ? I18n.trEn("Bugün çekilecek", "Due today")
                    : days + " " + I18n.trEn("gün sonra", "days left") + " (" + I18n.formatDate(sub.getNextRenewalDate()) + ")";
            nextPaymentSubLabel.setText(dayStr + " • " + String.format("%.2f %s", sub.getAmount(), sub.getCurrency().getSymbol()));
        } else {
            nextPaymentLabel.setText("—");
            nextPaymentSubLabel.setText(I18n.trEn("30 gün içinde ödeme yok", "No payment in 30 days"));
        }

        // Bütçe çubuğu
        double limit = AppConfigManager.getInstance().getMonthlyBudgetLimitInTRY();
        int pct = limit > 0 ? (int) Math.min(100, Math.round((monthlyTry / limit) * 100.0)) : 0;
        personalBudgetBar.setValue(pct);
        personalBudgetBar.setString(I18n.isEnglish() ? (pct + "%") : ("%" + pct));
        personalBudgetBar.setForeground(monthlyTry > limit ? ThemePalette.danger() : ThemePalette.primary());
        personalBudgetInfoLabel.setText(String.format("%s / %s",
                I18n.formatCurrency(monthlyTry, "₺"),
                I18n.formatCurrency(limit, "₺")));

        // Yaklaşan ödemeler ve planlanan iptaller listesi
        upcomingListContainer.removeAll();
        List<Subscription> plannedCancellations = cachedService.getPlannedCancellations(cachedRecords);
        for (Subscription sub : plannedCancellations) {
            upcomingListContainer.add(createReminderRow(
                    sub.getTitle(),
                    I18n.trEn("İptal Planlandı: ", "Planned Cancel: ") + I18n.formatDate(sub.getPlannedCancellationDate()),
                    String.format("%.2f %s", sub.getAmount(), sub.getCurrency().getSymbol()),
                    ThemePalette.warning()
            ));
            upcomingListContainer.add(Box.createVerticalStrut(8));
        }

        for (Subscription sub : upcoming.stream().limit(6).collect(Collectors.toList())) {
            long days = ChronoUnit.DAYS.between(AppConfigManager.getInstance().getReferenceDate(), sub.getNextRenewalDate());
            upcomingListContainer.add(createReminderRow(
                    sub.getTitle(),
                    I18n.formatDate(sub.getNextRenewalDate()) + " (" + days + " " + I18n.trEn("gün kaldı", "days left") + ")",
                    String.format("%.2f %s", sub.getAmount(), sub.getCurrency().getSymbol()),
                    days <= 3 ? ThemePalette.danger() : ThemePalette.primary()
            ));
            upcomingListContainer.add(Box.createVerticalStrut(8));
        }

        if (plannedCancellations.isEmpty() && upcoming.isEmpty()) {
            JPanel emptyBox = new JPanel(new BorderLayout(0, 6));
            emptyBox.setOpaque(false);
            emptyBox.setBorder(new EmptyBorder(24, 12, 24, 12));
            JLabel emptyLbl = new JLabel(I18n.trEn(
                    "Henüz yaklaşan bir ödeme veya iptal hatırlatıcısı bulunmuyor. '+ Abonelik Ekle' butonuyla ilk aboneliğinizi ekleyebilirsiniz.",
                    "No upcoming payments or cancellation reminders yet. Click '+ Add Subscription' to add your first service."));
            emptyLbl.setFont(ThemePalette.font(Font.PLAIN, 12));
            emptyLbl.setForeground(ThemePalette.textSecondary());
            emptyBox.add(emptyLbl, BorderLayout.CENTER);
            upcomingListContainer.add(emptyBox);
        }

        // Kategori dağılımı
        categorySimpleContainer.removeAll();
        Map<Category, Double> byCat = cachedService.getSpendingBreakdownByCategoryInTRY(cachedRecords);
        double totalCat = byCat.values().stream().mapToDouble(Double::doubleValue).sum();
        byCat.entrySet().stream()
                .sorted(Map.Entry.<Category, Double>comparingByValue().reversed())
                .forEach(entry -> {
                    double val = entry.getValue();
                    int ratio = totalCat > 0 ? (int) Math.round((val / totalCat) * 100.0) : 0;
                    categorySimpleContainer.add(createCategoryRow(entry.getKey().getLocalizedName(), val, ratio, entry.getKey()));
                    categorySimpleContainer.add(Box.createVerticalStrut(6));
                });

        if (byCat.isEmpty()) {
            JLabel emptyCat = new JLabel(I18n.trEn("Henüz kategori verisi yok.", "No category data yet."));
            emptyCat.setFont(ThemePalette.font(Font.PLAIN, 12));
            emptyCat.setForeground(ThemePalette.textSecondary());
            categorySimpleContainer.add(emptyCat);
        }

        revalidate();
        repaint();
    }

    private JPanel createReminderRow(String title, String subInfo, String amountText, Color badgeColor) {
        JPanel row = new JPanel(new BorderLayout(10, 2));
        row.setBackground(ThemePalette.bgElevated());
        ThemePalette.styleElevatedCard(row, 10, new Insets(9, 12, 9, 12));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));

        JPanel left = new JPanel(new BorderLayout(0, 2));
        left.setOpaque(false);
        JLabel tLbl = new JLabel(title);
        tLbl.setFont(ThemePalette.font(Font.BOLD, 12.5f));
        tLbl.setForeground(ThemePalette.textPrimary());

        JLabel sLbl = new JLabel(subInfo);
        sLbl.setFont(ThemePalette.font(Font.PLAIN, 11));
        sLbl.setForeground(badgeColor);

        left.add(tLbl, BorderLayout.NORTH);
        left.add(sLbl, BorderLayout.SOUTH);

        JLabel amtLbl = new JLabel(amountText);
        amtLbl.setFont(ThemePalette.font(Font.BOLD, 12.5f));
        amtLbl.setForeground(ThemePalette.textPrimary());

        row.add(left, BorderLayout.CENTER);
        row.add(amtLbl, BorderLayout.EAST);
        return row;
    }

    private JPanel createCategoryRow(String catName, double amountTry, int pct, Category cat) {
        JPanel row = new JPanel(new BorderLayout(10, 3));
        row.setOpaque(false);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));

        String labelText = I18n.isEnglish() ? String.format("%s (%d%%)", catName, pct) : String.format("%s (%%%d)", catName, pct);
        JLabel nameLbl = new JLabel(labelText);
        nameLbl.setFont(ThemePalette.font(Font.BOLD, 11.5f));
        nameLbl.setForeground(ThemePalette.textPrimary());

        JLabel valLbl = new JLabel(I18n.formatCurrency(amountTry, "₺"));
        valLbl.setFont(ThemePalette.font(Font.BOLD, 11.5f));
        Color catColor = cat != null ? ThemePalette.categoryColor(cat) : ThemePalette.primary();
        valLbl.setForeground(catColor);

        JProgressBar bar = new JProgressBar(0, 100);
        bar.setValue(pct);
        bar.setPreferredSize(new Dimension(100, 7));
        bar.setForeground(catColor);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(nameLbl, BorderLayout.WEST);
        top.add(valLbl, BorderLayout.EAST);

        row.add(top, BorderLayout.NORTH);
        row.add(bar, BorderLayout.SOUTH);
        return row;
    }

    // BudgetObserver Metotları — Veri değiştikçe anında güncellenir
    @Override
    public void onRecordAdded(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        if (cachedService != null) {
            updateOverview(cachedService.getAllRecords(), cachedService);
        }
    }

    @Override
    public void onRecordRemoved(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        if (cachedService != null) {
            updateOverview(cachedService.getAllRecords(), cachedService);
        }
    }

    @Override
    public void onRecordUpdated(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        if (cachedService != null) {
            updateOverview(cachedService.getAllRecords(), cachedService);
        }
    }

    @Override
    public void onBudgetLimitChanged(BigDecimal newLimitInTRY, BigDecimal currentMonthlyTotalInTRY) {
        if (cachedService != null) {
            updateOverview(cachedService.getAllRecords(), cachedService);
        }
    }

    @Override
    public void onExchangeRatesUpdated(BigDecimal currentMonthlyTotalInTRY) {
        if (cachedService != null) {
            updateOverview(cachedService.getAllRecords(), cachedService);
        }
    }

    @Override
    public void onBudgetExceeded(BudgetExceededException exception) {
        if (cachedService != null) {
            updateOverview(cachedService.getAllRecords(), cachedService);
        }
    }
}
