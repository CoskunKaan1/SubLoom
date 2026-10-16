package com.subguard.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.subguard.model.AccountType;
import com.subguard.model.UserAccount;
import com.subguard.repository.AccountRepository;
import com.subguard.util.I18n;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * İlk girişte (veya Ayarlar'dan yeniden başlatıldığında) kullanıcının hesap türüne
 * (Kişisel Kullanım veya Şirket Yönetimi) göre adım adım açılan interaktif başlangıç rehberi.
 */
public class TutorialDialog extends JDialog {

    private record TutorialStep(
            String badge,
            String title,
            String description,
            String tipBoxText,
            String actionButtonLabel,
            Runnable contextualAction
    ) {
    }

    private final UserAccount account;
    private final AccountRepository accountRepository;
    private final List<TutorialStep> steps;
    private int currentIndex = 0;

    private final JLabel lblStepBadge = new JLabel();
    private final JLabel lblStepTitle = new JLabel();
    private final JTextArea txtStepDesc = new JTextArea();
    private final JLabel lblTipBox = new JLabel();
    private final JPanel tipPanel = new JPanel(new BorderLayout());
    private final JButton btnContextAction = new JButton();
    private final JProgressBar progressBar = new JProgressBar();

    private final JButton btnPrev = new JButton();
    private final JButton btnSkip = new JButton();
    private final JButton btnNext = new JButton();

    public TutorialDialog(Window owner, UserAccount account, AccountRepository accountRepository,
                          Runnable onOpenAddSubscriptionAction,
                          Runnable onNavigateRemindersAction) {
        super(owner, I18n.trEn("Adım Adım Başlangıç Rehberi", "Step-by-Step Getting Started Guide"), ModalityType.APPLICATION_MODAL);
        this.account = account;
        this.accountRepository = accountRepository;
        this.steps = buildSteps(account.getAccountType(), onOpenAddSubscriptionAction, onNavigateRemindersAction);

        initUI(owner);
        renderCurrentStep();
    }

    private List<TutorialStep> buildSteps(AccountType type,
                                          Runnable onOpenAddSubscriptionAction,
                                          Runnable onNavigateRemindersAction) {
        List<TutorialStep> list = new ArrayList<>();
        if (type == AccountType.PERSONAL) {
            list.add(new TutorialStep(
                    I18n.trEn("Adım 1 / 5 • Hoş Geldin", "Step 1 / 5 • Welcome"),
                    I18n.trEn("Aboneliklerini tek yerde takip etmeye başlayalım.", "Let's start tracking your subscriptions in one place."),
                    I18n.trEn(
                            "Kişisel Kullanım arayüzü; Netflix, Spotify, iCloud, YouTube gibi tüm bireysel aboneliklerinizi "
                                    + "karmaşık finans terimleri olmadan, sade ve anlaşılır bir şekilde takip etmeniz için tasarlandı.",
                            "The Personal Use interface is designed to help you track all your individual subscriptions like Netflix, Spotify, and iCloud cleanly without complex jargon."
                    ),
                    I18n.trEn("İpucu: Sol menüden Genel Bakış, Aboneliklerim ve Ödemeler ekranları arasında tek tıkla geçiş yapabilirsiniz.",
                            "Tip: Use the left menu to switch between Overview, My Subscriptions, and Payments with a single click."),
                    null, null
            ));
            list.add(new TutorialStep(
                    I18n.trEn("Adım 2 / 5 • İlk Aboneliğini Ekle", "Step 2 / 5 • Add Your First Subscription"),
                    I18n.trEn("İlk aboneliğinizi saniyeler içinde ekleyin.", "Add your first subscription in seconds."),
                    I18n.trEn(
                            "Abonelikler sekmesindeki veya Genel Bakış'taki '+ Abonelik Ekle' butonuyla yeni abonelik ekleyebilirsiniz. "
                                    + "Hazır şablon listesinden servis seçtiğinizde fiyat, para birimi ve kategori otomatik doldurulur.",
                            "Click the '+ Add Subscription' button in Subscriptions or Overview to add a subscription. Selecting a preset automatically fills in the price, currency, and category."
                    ),
                    I18n.trEn("Ayrıca 'Fatura & Ekstre Tara' ile e-postalarınızdan veya PDF/CSV ekstrenizden abonelikleri otomatik bulabilirsiniz.",
                            "You can also use 'Scan Invoices & Statements' to automatically detect subscriptions from EML, CSV, or PDF statements."),
                    I18n.trEn("+ Şimdi Örnek Abonelik Ekleme Penceresini Dene", "+ Try Opening the Add Subscription Dialog Now"),
                    onOpenAddSubscriptionAction
            ));
            list.add(new TutorialStep(
                    I18n.trEn("Adım 3 / 5 • Ödeme Tarihini Belirle", "Step 3 / 5 • Track Payment Dates"),
                    I18n.trEn("Bir sonraki ödeme tarihiniz otomatik hesaplanır.", "Your next billing date is calculated automatically."),
                    I18n.trEn(
                            "Aboneliğinizin başlangıç tarihini ve periyodunu (Aylık veya Yıllık) girdiğinizde, "
                                    + "SubGuard bir sonraki tahsilat gününü ve kaç gün kaldığını otomatik olarak hesaplar.",
                            "Once you enter the start date and billing cycle (Monthly or Annual), SubGuard automatically calculates the next billing date and remaining days."
                    ),
                    I18n.trEn("Ödemesine 3 günden az kalan abonelikler kırmızı, 7 günden az kalanlar turuncu renkle vurgulanır.",
                            "Subscriptions due within 3 days are highlighted in red, and those within 7 days in amber."),
                    null, null
            ));
            list.add(new TutorialStep(
                    I18n.trEn("Adım 4 / 5 • Hatırlatıcı ve İptal Planı Kur", "Step 4 / 5 • Set Reminders & Cancellation Plans"),
                    I18n.trEn("Yenileme öncesi hatırlatıcı ve iptal planı oluşturun.", "Set renewal reminders and cancellation plans."),
                    I18n.trEn(
                            "Bir aboneliği yenilenmeden önce iptal etmek istiyorsanız, abonelik listesinden seçip "
                                    + "'İptal Planla / Hatırlatıcı' butonuna tıklayın. Hatırlatma gününü belirleyebilir ve "
                                    + "sağlayıcının resmi iptal sayfasına doğrudan gidebilirsiniz.",
                            "If you want to cancel a subscription before it renews, select it and click 'Plan Cancellation / Reminder'. You can set reminder days and open the provider's official cancellation page."
                    ),
                    I18n.trEn("Önemli: Hatırlatıcı kurmak aboneliği otomatik iptal etmez; ödeme çekilmeden önce sizi uyarır.",
                            "Important: Setting a reminder does not automatically cancel with the provider; it alerts you before you are charged."),
                    I18n.trEn("Ödemeler ve Hatırlatıcılar Ekranını Göster", "Show Payments & Reminders View"),
                    onNavigateRemindersAction
            ));
            list.add(new TutorialStep(
                    I18n.trEn("Adım 5 / 5 • Genel Bakış Ekranı", "Step 5 / 5 • Overview Dashboard"),
                    I18n.trEn("Aylık maliyetinizi ve yaklaşan ödemelerinizi tek bakışta görün.", "See your monthly cost and upcoming payments at a glance."),
                    I18n.trEn(
                            "Genel Bakış ekranında toplam aktif abonelik sayınızı, tahmini aylık/yıllık maliyetinizi, "
                                    + "sıradaki ödemenizi ve planlanmış iptallerinizi her zaman topluca görebilirsiniz.",
                            "On the Overview screen, you can always see your active subscription count, estimated monthly/annual costs, next payment, and planned cancellations."
                    ),
                    I18n.trEn("Bu rehberi dilediğiniz zaman Ayarlar > Tutorial ve Yardım bölümünden tekrar başlatabilirsiniz.",
                            "You can restart this tour anytime from Settings > Tutorial & Help."),
                    null, null
            ));
        } else {
            // Şirket Yönetimi Tutorial Akışı
            list.add(new TutorialStep(
                    I18n.trEn("Adım 1 / 5 • Şirket Çalışma Alanı", "Step 1 / 5 • Company Workspace"),
                    I18n.trEn("Şirket çalışma alanınıza hoş geldiniz.", "Welcome to your Company Workspace."),
                    I18n.trEn(
                            "Şirket Yönetimi arayüzü; kurumsal yazılım aboneliklerinizi, lisans koltuk (seat) "
                                    + "sayılarınızı, departman maliyetlerinizi ve sözleşme yenileme süreçlerinizi profesyonelce yönetmeniz için hazırlandı.",
                            "The Company Management interface is built to manage corporate software subscriptions, license seat counts, department costs, and renewal workflows."
                    ),
                    I18n.trEn("Çalışma alanınızdaki tüm veriler kişisel hesaplardan tamamen izole olarak saklanır.",
                            "All data in your company workspace is strictly isolated from personal accounts."),
                    null, null
            ));
            list.add(new TutorialStep(
                    I18n.trEn("Adım 2 / 5 • İlk Şirket Aboneliğini Ekle", "Step 2 / 5 • Add First Company Subscription"),
                    I18n.trEn("Kurumsal yazılım ve servis aboneliklerinizi kaydedin.", "Register your corporate software and SaaS subscriptions."),
                    I18n.trEn(
                            "Abonelikler sekmesindeki '+ Şirket Aboneliği Ekle' butonuyla veya 'Fatura & Ekstre Tara' ile "
                                    + "şirket kredi kartı ekstrenizi (CSV/PDF) tarayarak abonelikleri hızlıca çalışma alanınıza ekleyebilirsiniz.",
                            "Use '+ Add Company Subscription' or scan corporate card statements (CSV/PDF) with 'Scan Invoices & Statements'."
                    ),
                    I18n.trEn("Katalogdaki kurumsal ve geliştirici araçları (JetBrains, GitHub, Adobe, OpenAI vb.) tek tıkla seçilebilir.",
                            "Preset templates for developer and business tools (JetBrains, GitHub, Adobe, OpenAI) can be selected with one click."),
                    I18n.trEn("+ Şirket Aboneliği Ekleme Formunu Dene", "+ Try Company Subscription Form"),
                    onOpenAddSubscriptionAction
            ));
            list.add(new TutorialStep(
                    I18n.trEn("Adım 3 / 5 • Fiyat, Lisans ve Departman Bilgileri", "Step 3 / 5 • Price, Licenses & Departments"),
                    I18n.trEn("Lisans koltuk sayılarını ve ilgili departmanı tanımlayın.", "Define license seat counts and department attribution."),
                    I18n.trEn(
                            "Şirket aboneliklerini eklerken veya düzenlerken ilgili departmanı (Mühendislik, Tasarım, Pazarlama vb.), "
                                    + "toplam satın alınan lisans sayısını ve aktif kullanılan lisans sayısını kaydedebilirsiniz.",
                            "When adding or editing company subscriptions, you can assign the department (Engineering, Design, Marketing, etc.), total license seats, and used seats."
                    ),
                    I18n.trEn("'Lisanslar ve Kullanımlar' ekranından boşta kalan lisans kapasitesini ve departman yükünü izleyebilirsiniz.",
                            "Track unused license capacity and department spend from the 'Licenses & Usage' view."),
                    null, null
            ));
            list.add(new TutorialStep(
                    I18n.trEn("Adım 4 / 5 • Yaklaşan Yenilemeler ve İptal Planları", "Step 4 / 5 • Upcoming Renewals & Cancellation Plans"),
                    I18n.trEn("Sözleşme yenilemelerini ve iptal hatırlatıcılarını kaçırmayın.", "Never miss contract renewals or cancellation windows."),
                    I18n.trEn(
                            "'Yenilemeler ve Hatırlatıcılar' ekranında önümüzdeki 30 günün yenileme takvimini görebilir, "
                                    + "sonlandırılacak lisanslar için iptal tarihi ve hatırlatıcı planlayabilirsiniz.",
                            "In 'Renewals & Reminders', view the 30-day renewal timeline and schedule cancellation dates and reminders for licenses to be terminated."
                    ),
                    I18n.trEn("İptal planlanan lisanslar tabloda 'İptal Planlandı' rozetiyle işaretlenir ve resmi iptal sayfasına yönlendirilir.",
                            "Subscriptions with scheduled cancellations are badged as 'Cancel Planned' with direct links to vendor management pages."),
                    I18n.trEn("Yenilemeler ve Hatırlatıcılar Ekranını Aç", "Open Renewals & Reminders View"),
                    onNavigateRemindersAction
            ));
            list.add(new TutorialStep(
                    I18n.trEn("Adım 5 / 5 • Maliyet Raporları ve Kur Riski", "Step 5 / 5 • Cost Reports & FX Exposure"),
                    I18n.trEn("Döviz maruziyetini analiz edin ve kurumsal rapor alın.", "Analyze FX exposure and export corporate reports."),
                    I18n.trEn(
                            "'Maliyetler ve Raporlar' ekranında kategori dağılımını, +%10 döviz kur artışı simülasyonunu "
                                    + "ve hesap bazlı harcamaları inceleyebilir; verileri CSV veya JSON olarak dışa aktarabilirsiniz.",
                            "In 'Costs & Reports', review category breakdowns, +10% FX shock simulations, and export data to CSV or JSON."
                    ),
                    I18n.trEn("Ayarlar penceresinden çalışma alanı bilgilerinizi, sözleşmeleri ve dil/tema tercihlerini yönetebilirsiniz.",
                            "Manage workspace details, legal contracts, and language/theme preferences from the Settings window."),
                    null, null
            ));
        }
        return list;
    }

    private void initUI(Window owner) {
        setLayout(new BorderLayout());
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(ThemePalette.bgBase());
        root.setBorder(new EmptyBorder(20, 24, 18, 24));

        // Üst İlerleme Çubuğu ve Rozet
        JPanel top = new JPanel(new BorderLayout(12, 8));
        top.setOpaque(false);

        lblStepBadge.setFont(lblStepBadge.getFont().deriveFont(Font.BOLD, 12f));
        lblStepBadge.setForeground(ThemePalette.primary());

        JLabel lblAccountTag = new JLabel(account.getAccountType().getDisplayName() + " • " + account.getWorkspaceName());
        lblAccountTag.setFont(lblAccountTag.getFont().deriveFont(Font.PLAIN, 11.5f));
        lblAccountTag.setForeground(ThemePalette.textMuted());

        top.add(lblStepBadge, BorderLayout.WEST);
        top.add(lblAccountTag, BorderLayout.EAST);

        progressBar.setMinimum(0);
        progressBar.setMaximum(steps.size());
        progressBar.setPreferredSize(new Dimension(100, 6));
        top.add(progressBar, BorderLayout.SOUTH);

        // Orta İçerik Kartı
        JPanel card = new JPanel(new BorderLayout(0, 14));
        ThemePalette.styleCard(card, 16, 20, 22, 20, 22);

        lblStepTitle.setFont(lblStepTitle.getFont().deriveFont(Font.BOLD, 18f));
        lblStepTitle.setForeground(ThemePalette.textPrimary());

        txtStepDesc.setEditable(false);
        txtStepDesc.setLineWrap(true);
        txtStepDesc.setWrapStyleWord(true);
        txtStepDesc.setOpaque(false);
        txtStepDesc.setFont(txtStepDesc.getFont().deriveFont(Font.PLAIN, 13.5f));
        txtStepDesc.setForeground(ThemePalette.textSecondary());
        txtStepDesc.setBorder(new EmptyBorder(4, 0, 4, 0));

        JPanel centerStack = new JPanel(new BorderLayout(0, 12));
        centerStack.setOpaque(false);
        centerStack.add(txtStepDesc, BorderLayout.CENTER);

        JPanel extraBox = new JPanel(new BorderLayout(0, 10));
        extraBox.setOpaque(false);

        ThemePalette.styleTintedBox(tipPanel, 12, ThemePalette.info(), 10, 14, 10, 14);
        lblTipBox.setFont(lblTipBox.getFont().deriveFont(Font.PLAIN, 12f));
        lblTipBox.setForeground(ThemePalette.textPrimary());
        tipPanel.add(lblTipBox, BorderLayout.CENTER);
        extraBox.add(tipPanel, BorderLayout.CENTER);

        JPanel actionWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        actionWrap.setOpaque(false);
        btnContextAction.setFont(btnContextAction.getFont().deriveFont(Font.BOLD, 12f));
        ThemePalette.styleTintedButton(btnContextAction, 10, ThemePalette.primary(), "6,14,6,14");
        actionWrap.add(btnContextAction);
        extraBox.add(actionWrap, BorderLayout.SOUTH);

        centerStack.add(extraBox, BorderLayout.SOUTH);

        card.add(lblStepTitle, BorderLayout.NORTH);
        card.add(centerStack, BorderLayout.CENTER);

        // Alt Navigasyon Butonları
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);

        btnSkip.setText(I18n.trEn("Atla / Daha Sonra", "Skip / Complete Later"));
        btnSkip.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 6,12,6,12");
        btnSkip.addActionListener(e -> markCompletedAndClose());

        JPanel navBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        navBtns.setOpaque(false);

        btnPrev.setText(I18n.trEn("← Önceki", "← Previous"));
        btnPrev.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 6,14,6,14");
        btnPrev.addActionListener(e -> {
            if (currentIndex > 0) {
                currentIndex--;
                renderCurrentStep();
            }
        });

        btnNext.putClientProperty(FlatClientProperties.STYLE, "arc: 10; buttonType: default; margin: 6,18,6,18");
        btnNext.setFont(btnNext.getFont().deriveFont(Font.BOLD, 12.5f));
        btnNext.addActionListener(e -> {
            if (currentIndex < steps.size() - 1) {
                currentIndex++;
                renderCurrentStep();
            } else {
                markCompletedAndClose();
            }
        });

        navBtns.add(btnPrev);
        navBtns.add(btnNext);

        bottom.add(btnSkip, BorderLayout.WEST);
        bottom.add(navBtns, BorderLayout.EAST);

        root.add(top, BorderLayout.NORTH);
        root.add(card, BorderLayout.CENTER);
        root.add(bottom, BorderLayout.SOUTH);

        setContentPane(root);
        setSize(650, 410);
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    private void renderCurrentStep() {
        TutorialStep step = steps.get(currentIndex);
        lblStepBadge.setText(step.badge());
        lblStepTitle.setText(step.title());
        txtStepDesc.setText(step.description());
        lblTipBox.setText("<html><body style='width: 440px'>" + step.tipBoxText() + "</body></html>");
        progressBar.setValue(currentIndex + 1);

        for (var al : btnContextAction.getActionListeners()) {
            btnContextAction.removeActionListener(al);
        }
        if (step.actionButtonLabel() != null && step.contextualAction() != null) {
            btnContextAction.setText(step.actionButtonLabel());
            btnContextAction.setVisible(true);
            btnContextAction.addActionListener(e -> step.contextualAction().run());
        } else {
            btnContextAction.setVisible(false);
        }

        btnPrev.setEnabled(currentIndex > 0);
        if (currentIndex == steps.size() - 1) {
            btnNext.setText(I18n.trEn("Tamamla ve Başla →", "Finish & Start →"));
        } else {
            btnNext.setText(I18n.trEn("Sonraki →", "Next →"));
        }
    }

    private void markCompletedAndClose() {
        try {
            account.setTutorialCompleted(true);
            accountRepository.updateAccount(account);
        } catch (Exception ignored) {
        }
        dispose();
    }
}
