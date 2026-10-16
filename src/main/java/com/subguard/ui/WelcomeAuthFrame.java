package com.subguard.ui;

import com.subguard.model.AccountType;
import com.subguard.model.AgreementAcceptance;
import com.subguard.model.Currency;
import com.subguard.model.UserAccount;
import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.repository.AccountRepository;
import com.subguard.service.LegalContractService;
import com.subguard.service.LegalContractService.ContractDocument;
import com.subguard.util.I18n;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Uygulama ilk açılış / karşılama, mevcut hesaba giriş ve
 * 3 adımlı hesap oluşturma (Kişisel Kullanım & Şirket Yönetimi) ekranı.
 */
public class WelcomeAuthFrame extends JFrame {

    private final AccountRepository accountRepository;
    private final Consumer<UserAccount> onAuthenticated;

    private CardLayout rootCards;
    private JPanel rootPanel;

    // Seçilen hesap türü (Adım 1 -> Adım 2 -> Adım 3)
    private AccountType selectedAccountType = AccountType.PERSONAL;

    // Adım 2 form alanları
    private JLabel step2TitleLabel;
    private JLabel step2BadgeLabel;
    private JPanel companyNameRow;
    private JTextField companyWorkspaceField;
    private JLabel fullNameLabel;
    private JTextField fullNameField;
    private JLabel emailLabel;
    private JTextField emailField;
    private JPasswordField passwordField;
    private JPasswordField passwordConfirmField;
    private JPanel companySettingsRow;
    private JComboBox<Currency> defaultCurrencyCombo;
    private JComboBox<String> timezoneCombo;

    // Adım 3 sözleşme onay kutuları
    private JLabel step3SubtitleLabel;
    private JCheckBox termsCheckBox;
    private JCheckBox privacyCheckBox;
    private JPanel companyTermsCard;
    private JCheckBox companyTermsCheckBox;
    private JCheckBox optionalUpdatesCheckBox;
    private JButton createAccountBtn;

    // Giriş ekranı alanları
    private JComboBox<UserAccountItem> savedAccountsCombo;
    private JTextField loginEmailField;
    private JPasswordField loginPasswordField;

    public WelcomeAuthFrame(AccountRepository accountRepository, Consumer<UserAccount> onAuthenticated) {
        this.accountRepository = accountRepository;
        this.onAuthenticated = onAuthenticated;

        setTitle("SubGuard — " + I18n.t("Hoş Geldiniz", "Welcome"));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(980, 700);
        setMinimumSize(new Dimension(880, 640));
        setLocationRelativeTo(null);

        initUI();
    }

    private void initUI() {
        JPanel outer = new JPanel(new BorderLayout(0, 0));
        outer.setBackground(ThemePalette.bgBase());
        outer.add(createTopBar(), BorderLayout.NORTH);

        rootCards = new CardLayout();
        rootPanel = new JPanel(rootCards);
        rootPanel.setOpaque(false);

        rootPanel.add(createStep1SelectionView(), "STEP_1");
        rootPanel.add(createStep2FormView(), "STEP_2");
        rootPanel.add(createStep3AgreementsView(), "STEP_3");
        rootPanel.add(createLoginView(), "LOGIN");

        outer.add(rootPanel, BorderLayout.CENTER);
        setContentPane(outer);
        rootCards.show(rootPanel, "STEP_1");
    }

    private JPanel createTopBar() {
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setBackground(ThemePalette.bgCard());
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, ThemePalette.borderSubtle()),
                new EmptyBorder(12, 24, 12, 24)
        ));

        JPanel brandPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        brandPanel.setOpaque(false);
        JLabel logo = new JLabel("SubGuard");
        logo.setFont(ThemePalette.font(Font.BOLD, 17));
        logo.setForeground(ThemePalette.textPrimary());

        JLabel versionTag = new JLabel("v2.0");
        versionTag.setFont(ThemePalette.font(Font.BOLD, 11));
        versionTag.setForeground(ThemePalette.PRIMARY);
        ThemePalette.styleTintedBox(versionTag, ThemePalette.primarySoft(), ThemePalette.primaryBorder(), 10, new Insets(2, 8, 2, 8));

        brandPanel.add(logo);
        brandPanel.add(versionTag);

        JPanel rightActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightActions.setOpaque(false);

        JButton langBtn = new JButton(I18n.isEnglish() ? "EN" : "TR");
        langBtn.setFont(ThemePalette.font(Font.BOLD, 11));
        langBtn.setFocusPainted(false);
        langBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        langBtn.setToolTipText(I18n.t("Dili Değiştir (TR / EN)", "Toggle Language (TR / EN)"));
        ThemePalette.styleTintedButton(langBtn, ThemePalette.bgElevated(), ThemePalette.borderSubtle(), ThemePalette.textPrimary(), 10, new Insets(5, 10, 5, 10));
        langBtn.addActionListener(e -> {
            String next = I18n.isEnglish() ? "tr" : "en";
            AppConfigManager.getInstance().setLanguagePreference(next);
            initUI();
            revalidate();
            repaint();
        });

        // Sağ üst köşede yazısız tek ay ikonu ()
        JButton moonBtn = new JButton(ThemePalette.isDark() ? I18n.trEn("Açık Tema", "Light Theme") : I18n.trEn("Koyu Tema", "Dark Theme"));
        moonBtn.setFont(ThemePalette.font(Font.PLAIN, 15));
        moonBtn.setFocusPainted(false);
        moonBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        moonBtn.setToolTipText(I18n.t("Karanlık / Aydınlık Modu Değiştir", "Toggle Dark / Light Mode"));
        ThemePalette.styleTintedButton(moonBtn, ThemePalette.bgElevated(), ThemePalette.borderSubtle(), ThemePalette.textPrimary(), 10, new Insets(5, 10, 5, 10));
        moonBtn.addActionListener(e -> {
            boolean nextDark = !ThemePalette.isDark();
            AppConfigManager.getInstance().setThemePreference(nextDark ? "DARK" : "LIGHT");
            ThemePalette.applyLookAndFeel(nextDark);
            ThemePalette.refreshAllWindows();
            initUI();
            revalidate();
            repaint();
        });

        rightActions.add(langBtn);
        rightActions.add(moonBtn);

        bar.add(brandPanel, BorderLayout.WEST);
        bar.add(rightActions, BorderLayout.EAST);
        return bar;
    }

    // =========================================================================
    // ADIM 1: Karşılama ve Kullanım Amacı Seçimi (Kişisel vs Şirket)
    // =========================================================================

    private JPanel createStep1SelectionView() {
        JPanel wrapper = new JPanel(new BorderLayout(0, 18));
        wrapper.setOpaque(false);
        wrapper.setBorder(new EmptyBorder(28, 36, 26, 36));

        // Üst Başlık ve Alt Başlık (Düzenleme.md Bölüm 3.1)
        JPanel hero = new JPanel();
        hero.setOpaque(false);
        hero.setLayout(new BoxLayout(hero, BoxLayout.Y_AXIS));

        JLabel stepChip = new JLabel(I18n.t("ADIM 1 / 3  •  KULLANIM AMACI SEÇİMİ", "STEP 1 / 3  •  CHOOSE YOUR PURPOSE"));
        stepChip.setFont(ThemePalette.font(Font.BOLD, 11));
        stepChip.setForeground(ThemePalette.PRIMARY);
        stepChip.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel title = new JLabel(I18n.t(
                "Aboneliklerini yönetmenin daha kolay yolu.",
                "The easier way to manage your subscriptions."));
        title.setFont(ThemePalette.font(Font.BOLD, 26));
        title.setForeground(ThemePalette.textPrimary());
        title.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel subtitle = new JLabel(I18n.t(
                "Kişisel aboneliklerini takip et veya şirketinin aboneliklerini profesyonelce yönet.",
                "Track your personal subscriptions or professionally manage your company's software stack."));
        subtitle.setFont(ThemePalette.font(Font.PLAIN, 14));
        subtitle.setForeground(ThemePalette.textSecondary());
        subtitle.setAlignmentX(Component.CENTER_ALIGNMENT);

        hero.add(stepChip);
        hero.add(Box.createVerticalStrut(8));
        hero.add(title);
        hero.add(Box.createVerticalStrut(6));
        hero.add(subtitle);

        // Yan yana 2 ana kart: A. Kişisel Kullanım | B. Şirket Yönetimi
        JPanel cardsGrid = new JPanel(new GridLayout(1, 2, 22, 0));
        cardsGrid.setOpaque(false);

        cardsGrid.add(createPurposeCard(
                "",
                I18n.t("Kişisel Kullanım", "Personal Use"),
                I18n.t("Sade, hızlı ve günlük kullanıma uygun", "Simple, fast and built for everyday use"),
                I18n.t(
                        "Kendi dijital aboneliklerinizi kolayca takip edin, ödeme günlerini kaçırmayın ve kullanmadığınız abonelikleri kontrol altında tutun.",
                        "Easily track your digital subscriptions, never miss a billing date, and keep unused subscriptions under control."),
                new String[]{
                        I18n.t("• Aylık ve yıllık abonelik gider özeti", "• Monthly and annual subscription summary"),
                        I18n.t("• Yaklaşan ödeme günleri ve iptal hatırlatıcıları", "• Upcoming billing dates and cancellation reminders"),
                        I18n.t("• Karmaşık kurumsal terimler olmadan sade deneyim", "• Clean experience without corporate jargon")
                },
                I18n.t("Kişisel Hesap Oluştur →", "Create Personal Account →"),
                ThemePalette.PRIMARY,
                () -> openStep2For(AccountType.PERSONAL)
        ));

        cardsGrid.add(createPurposeCard(
                "",
                I18n.t("Şirket Yönetimi", "Company Management"),
                I18n.t("Ekipler, lisanslar ve departman bütçeleri için", "For teams, license seats and department budgets"),
                I18n.t(
                        "Şirketinizin kullandığı yazılım aboneliklerini, lisansları, maliyetleri ve yenileme tarihlerini tek merkezden yönetin.",
                        "Manage your company's software subscriptions, license seats, department costs, and renewal schedules from one hub."),
                new String[]{
                        I18n.t("• Departman bazlı yazılım maliyeti ve bütçe kontrolü", "• Department cost breakdown and budget control"),
                        I18n.t("• Lisans / koltuk (kullanılan / toplam) doluluk takibi", "• License seat (used / total) utilization tracking"),
                        I18n.t("• Kur riski analizi, kurumsal raporlama ve yenileme takvimi", "• FX exposure analysis, corporate reports and renewal calendar")
                },
                I18n.t("Şirket Hesabı Oluştur →", "Create Company Account →"),
                ThemePalette.ACCENT_PURPLE,
                () -> openStep2For(AccountType.COMPANY)
        ));

        // Alt Bölüm: Mevcut Hesaba Giriş / Çalışma Alanı Seçimi
        JPanel bottomBar = new JPanel(new BorderLayout(16, 0));
        bottomBar.setBackground(ThemePalette.bgCard());
        ThemePalette.styleCard(bottomBar, 14, new Insets(14, 20, 14, 20));

        List<UserAccount> existingAccounts = accountRepository.findAllAccounts();
        JPanel leftInfo = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        leftInfo.setOpaque(false);

        JLabel existingIcon = new JLabel("");
        existingIcon.setFont(ThemePalette.font(Font.PLAIN, 18));

        String infoText = existingAccounts.isEmpty()
                ? I18n.t("Zaten bir hesabınız var mı? Mevcut çalışma alanınıza giriş yapabilirsiniz.",
                         "Already have an account? Sign in to your existing workspace.")
                : I18n.t("Bu cihazda kayıtlı " + existingAccounts.size() + " çalışma alanı bulundu. Mevcut hesabınızla devam edebilirsiniz.",
                         "Found " + existingAccounts.size() + " workspace(s) on this device. You can continue with an existing account.");
        JLabel existingLabel = new JLabel(infoText);
        existingLabel.setFont(ThemePalette.font(Font.PLAIN, 13));
        existingLabel.setForeground(ThemePalette.textSecondary());

        leftInfo.add(existingIcon);
        leftInfo.add(existingLabel);

        JButton loginViewBtn = new JButton(I18n.t("Mevcut Hesaba Giriş / Çalışma Alanı Seç", "Sign In / Select Existing Workspace"));
        loginViewBtn.setFont(ThemePalette.font(Font.BOLD, 12));
        loginViewBtn.setFocusPainted(false);
        loginViewBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        ThemePalette.styleTintedButton(loginViewBtn, ThemePalette.primarySoft(), ThemePalette.primaryBorder(), ThemePalette.PRIMARY, 10, new Insets(8, 16, 8, 16));
        loginViewBtn.addActionListener(e -> {
            refreshSavedAccountsCombo();
            rootCards.show(rootPanel, "LOGIN");
        });

        bottomBar.add(leftInfo, BorderLayout.WEST);
        bottomBar.add(loginViewBtn, BorderLayout.EAST);

        wrapper.add(hero, BorderLayout.NORTH);
        wrapper.add(cardsGrid, BorderLayout.CENTER);
        wrapper.add(bottomBar, BorderLayout.SOUTH);
        return wrapper;
    }

    private JPanel createPurposeCard(String emoji, String title, String badgeText, String description,
                                     String[] bulletPoints, String ctaText, Color accentColor, Runnable onSelect) {
        JPanel card = new JPanel(new BorderLayout(0, 14));
        card.setBackground(ThemePalette.bgCard());
        ThemePalette.styleCard(card, 18, new Insets(24, 24, 22, 24));

        JPanel topSection = new JPanel();
        topSection.setOpaque(false);
        topSection.setLayout(new BoxLayout(topSection, BoxLayout.Y_AXIS));

        JPanel headerRow = new JPanel(new BorderLayout(10, 0));
        headerRow.setOpaque(false);
        headerRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel iconLabel = new JLabel((emoji == null || emoji.isBlank()) ? title : (emoji + "  " + title));
        iconLabel.setFont(ThemePalette.font(Font.BOLD, 20));
        iconLabel.setForeground(ThemePalette.textPrimary());

        JLabel badge = new JLabel(badgeText);
        badge.setFont(ThemePalette.font(Font.BOLD, 11));
        badge.setForeground(accentColor);

        headerRow.add(iconLabel, BorderLayout.NORTH);
        headerRow.add(badge, BorderLayout.SOUTH);

        JTextArea descArea = new JTextArea(description);
        descArea.setEditable(false);
        descArea.setLineWrap(true);
        descArea.setWrapStyleWord(true);
        descArea.setOpaque(false);
        descArea.setFont(ThemePalette.font(Font.PLAIN, 13));
        descArea.setForeground(ThemePalette.textSecondary());
        descArea.setAlignmentX(Component.LEFT_ALIGNMENT);
        descArea.setBorder(new EmptyBorder(10, 0, 8, 0));

        topSection.add(headerRow);
        topSection.add(descArea);

        JPanel bulletsPanel = new JPanel();
        bulletsPanel.setOpaque(false);
        bulletsPanel.setLayout(new BoxLayout(bulletsPanel, BoxLayout.Y_AXIS));
        bulletsPanel.setBorder(new EmptyBorder(6, 4, 6, 4));
        for (String bp : bulletPoints) {
            JLabel item = new JLabel(bp);
            item.setFont(ThemePalette.font(Font.PLAIN, 12));
            item.setForeground(ThemePalette.textPrimary());
            item.setBorder(new EmptyBorder(4, 0, 4, 0));
            bulletsPanel.add(item);
        }

        JButton actionBtn = new JButton(ctaText);
        actionBtn.setFont(ThemePalette.font(Font.BOLD, 13));
        actionBtn.setBackground(accentColor);
        actionBtn.setForeground(Color.WHITE);
        actionBtn.setFocusPainted(false);
        actionBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        actionBtn.setBorder(new EmptyBorder(12, 18, 12, 18));
        actionBtn.addActionListener(e -> onSelect.run());

        card.add(topSection, BorderLayout.NORTH);
        card.add(bulletsPanel, BorderLayout.CENTER);
        card.add(actionBtn, BorderLayout.SOUTH);
        return card;
    }

    // =========================================================================
    // ADIM 2: Hesap Bilgileri Formu (Kişisel vs Şirket)
    // =========================================================================

    private JPanel createStep2FormView() {
        JPanel wrapper = new JPanel(new BorderLayout(0, 16));
        wrapper.setOpaque(false);
        wrapper.setBorder(new EmptyBorder(24, 140, 24, 140));

        JPanel card = new JPanel(new BorderLayout(0, 16));
        card.setBackground(ThemePalette.bgCard());
        ThemePalette.styleCard(card, 18, new Insets(24, 28, 24, 28));

        JPanel header = new JPanel(new BorderLayout(8, 6));
        header.setOpaque(false);

        step2BadgeLabel = new JLabel();
        step2BadgeLabel.setFont(ThemePalette.font(Font.BOLD, 11));
        step2BadgeLabel.setForeground(ThemePalette.PRIMARY);

        step2TitleLabel = new JLabel();
        step2TitleLabel.setFont(ThemePalette.font(Font.BOLD, 20));
        step2TitleLabel.setForeground(ThemePalette.textPrimary());

        header.add(step2BadgeLabel, BorderLayout.NORTH);
        header.add(step2TitleLabel, BorderLayout.CENTER);

        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));

        // Şirket / Çalışma Alanı Adı (Sadece COMPANY modunda görünür)
        companyWorkspaceField = new JTextField();
        companyNameRow = createLabeledFieldRow(
                I18n.t("Şirket / Çalışma Alanı Adı *", "Company / Workspace Name *"),
                companyWorkspaceField,
                I18n.t("Örn: Acme Teknoloji A.Ş.", "e.g., Acme Technologies Inc."));

        fullNameLabel = new JLabel(I18n.t("Ad Soyad *", "Full Name *"));
        fullNameField = new JTextField();
        JPanel nameRow = createCustomLabeledFieldRow(fullNameLabel, fullNameField);

        emailLabel = new JLabel(I18n.t("E-posta Adresi *", "Email Address *"));
        emailField = new JTextField();
        JPanel emailRow = createCustomLabeledFieldRow(emailLabel, emailField);

        JPanel passGrid = new JPanel(new GridLayout(1, 2, 14, 0));
        passGrid.setOpaque(false);
        passwordField = new JPasswordField();
        passwordConfirmField = new JPasswordField();
        passGrid.add(createLabeledFieldRow(I18n.t("Şifre (En az 4 karakter) *", "Password (Min 4 chars) *"), passwordField, null));
        passGrid.add(createLabeledFieldRow(I18n.t("Şifre Tekrarı *", "Confirm Password *"), passwordConfirmField, null));

        // Varsayılan Para Birimi ve Zaman Dilimi (Şirket hesabında gösterilir)
        companySettingsRow = new JPanel(new GridLayout(1, 2, 14, 0));
        companySettingsRow.setOpaque(false);
        defaultCurrencyCombo = new JComboBox<>(Currency.values());
        timezoneCombo = new JComboBox<>(new String[]{
                "Europe/Istanbul (GMT+3)",
                "Europe/London (GMT+0)",
                "Europe/Berlin (GMT+1)",
                "America/New_York (GMT-5)"
        });
        companySettingsRow.add(createLabeledFieldRow(I18n.t("Varsayılan Para Birimi", "Default Currency"), defaultCurrencyCombo, null));
        companySettingsRow.add(createLabeledFieldRow(I18n.t("Zaman Dilimi", "Timezone"), timezoneCombo, null));

        for (JPanel g : new JPanel[]{passGrid, companySettingsRow}) {
            g.setAlignmentX(Component.LEFT_ALIGNMENT);
            g.setMaximumSize(new Dimension(Integer.MAX_VALUE, g.getPreferredSize().height));
        }
        form.add(companyNameRow);
        form.add(Box.createVerticalStrut(10));
        form.add(nameRow);
        form.add(Box.createVerticalStrut(10));
        form.add(emailRow);
        form.add(Box.createVerticalStrut(10));
        form.add(passGrid);
        form.add(Box.createVerticalStrut(10));
        form.add(companySettingsRow);
        form.add(Box.createVerticalGlue());

        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);

        JButton backBtn = new JButton(I18n.t("← Geri (Kullanım Amacı)", "← Back (Purpose)"));
        backBtn.setFont(ThemePalette.font(Font.BOLD, 12));
        backBtn.setFocusPainted(false);
        ThemePalette.styleTintedButton(backBtn, ThemePalette.bgElevated(), ThemePalette.borderSubtle(), ThemePalette.textPrimary(), 10, new Insets(9, 16, 9, 16));
        backBtn.addActionListener(e -> rootCards.show(rootPanel, "STEP_1"));

        JButton nextBtn = new JButton(I18n.t("Devam Et: Sözleşmeler →", "Continue: Legal Agreements →"));
        nextBtn.setFont(ThemePalette.font(Font.BOLD, 13));
        nextBtn.setBackground(ThemePalette.PRIMARY);
        nextBtn.setForeground(Color.WHITE);
        nextBtn.setFocusPainted(false);
        nextBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        nextBtn.setBorder(new EmptyBorder(10, 20, 10, 20));
        nextBtn.addActionListener(e -> validateStep2AndProceed());

        footer.add(backBtn, BorderLayout.WEST);
        footer.add(nextBtn, BorderLayout.EAST);

        card.add(header, BorderLayout.NORTH);
        card.add(form, BorderLayout.CENTER);
        card.add(footer, BorderLayout.SOUTH);

        wrapper.add(card, BorderLayout.CENTER);
        return wrapper;
    }

    private void openStep2For(AccountType accountType) {
        this.selectedAccountType = accountType;
        boolean isCompany = accountType.isCompany();

        step2BadgeLabel.setText(isCompany
                ? I18n.t("ADIM 2 / 3  •  ŞİRKET ÇALIŞMA ALANI BİLGİLERİ", "STEP 2 / 3  •  COMPANY WORKSPACE DETAILS")
                : I18n.t("ADIM 2 / 3  •  KİŞİSEL HESAP BİLGİLERİ", "STEP 2 / 3  •  PERSONAL ACCOUNT DETAILS"));
        step2TitleLabel.setText(isCompany
                ? I18n.t("Şirket Hesabınızı Oluşturun", "Create Your Company Account")
                : I18n.t("Kişisel Hesabınızı Oluşturun", "Create Your Personal Account"));

        companyNameRow.setVisible(isCompany);
        companySettingsRow.setVisible(isCompany);

        fullNameLabel.setText(isCompany
                ? I18n.t("Yetkili Ad Soyad *", "Authorized Person Full Name *")
                : I18n.t("Ad Soyad *", "Full Name *"));
        emailLabel.setText(isCompany
                ? I18n.t("Kurumsal E-posta Adresi *", "Corporate Email Address *")
                : I18n.t("E-posta Adresi *", "Email Address *"));

        rootCards.show(rootPanel, "STEP_2");
    }

    private void validateStep2AndProceed() {
        boolean isCompany = selectedAccountType.isCompany();
        String workspace = companyWorkspaceField.getText().trim();
        String fullName = fullNameField.getText().trim();
        String email = emailField.getText().trim();
        String pass = new String(passwordField.getPassword());
        String passConfirm = new String(passwordConfirmField.getPassword());

        if (isCompany && workspace.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    I18n.t("Lütfen Şirket / Çalışma Alanı Adını girin.", "Please enter your Company / Workspace Name."),
                    I18n.t("Eksik Bilgi", "Missing Information"), JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (fullName.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    I18n.t("Lütfen Ad Soyad alanını doldurun.", "Please enter your full name."),
                    I18n.t("Eksik Bilgi", "Missing Information"), JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (email.isEmpty() || !email.contains("@")) {
            JOptionPane.showMessageDialog(this,
                    I18n.t("Lütfen geçerli bir e-posta adresi girin.", "Please enter a valid email address."),
                    I18n.t("Geçersiz E-posta", "Invalid Email"), JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (accountRepository.findByEmail(email).isPresent()) {
            JOptionPane.showMessageDialog(this,
                    I18n.t("Bu e-posta adresi ile kayıtlı bir hesap zaten var. Mevcut Hesaba Giriş ekranını kullanabilirsiniz.",
                           "An account with this email already exists. Please use Sign In."),
                    I18n.t("E-posta Kayıtlı", "Email Already Registered"), JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (pass.length() < 4) {
            JOptionPane.showMessageDialog(this,
                    I18n.t("Şifreniz en az 4 karakter olmalıdır.", "Password must be at least 4 characters."),
                    I18n.t("Geçersiz Şifre", "Invalid Password"), JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (!pass.equals(passConfirm)) {
            JOptionPane.showMessageDialog(this,
                    I18n.t("Girdiğiniz şifreler birbiriyle eşleşmiyor.", "Passwords do not match."),
                    I18n.t("Şifre Uyuşmazlığı", "Password Mismatch"), JOptionPane.WARNING_MESSAGE);
            return;
        }

        // Adım 3'ü hazırla: Onay kutuları varsayılan olarak İŞARETSİZ gelir (Düzenleme.md Bölüm 5.2)
        termsCheckBox.setSelected(false);
        privacyCheckBox.setSelected(false);
        companyTermsCheckBox.setSelected(false);
        optionalUpdatesCheckBox.setSelected(false);
        companyTermsCard.setVisible(isCompany);

        step3SubtitleLabel.setText(isCompany
                ? I18n.t("Şirket hesabı oluşturmadan önce zorunlu sözleşmeleri inceleyip onaylamanız gerekmektedir.",
                         "Please review and accept the mandatory agreements before creating your company workspace.")
                : I18n.t("Kişisel hesabınızı oluşturmadan önce zorunlu sözleşmeleri inceleyip onaylamanız gerekmektedir.",
                         "Please review and accept the mandatory agreements before creating your personal account."));

        updateCreateAccountButtonState();
        rootCards.show(rootPanel, "STEP_3");
    }

    // =========================================================================
    // ADIM 3: Sözleşmeleri Görüntüleme ve Onaylama (Düzenleme.md Bölüm 5)
    // =========================================================================

    private JPanel createStep3AgreementsView() {
        JPanel wrapper = new JPanel(new BorderLayout(0, 14));
        wrapper.setOpaque(false);
        wrapper.setBorder(new EmptyBorder(22, 110, 22, 110));

        JPanel card = new JPanel(new BorderLayout(0, 14));
        card.setBackground(ThemePalette.bgCard());
        ThemePalette.styleCard(card, 18, new Insets(22, 26, 22, 26));

        JPanel header = new JPanel(new BorderLayout(0, 4));
        header.setOpaque(false);

        JLabel stepBadge = new JLabel(I18n.t("ADIM 3 / 3  •  SÖZLEŞMELER VE YASAL ONAYLAR", "STEP 3 / 3  •  LEGAL AGREEMENTS & CONSENT"));
        stepBadge.setFont(ThemePalette.font(Font.BOLD, 11));
        stepBadge.setForeground(ThemePalette.PRIMARY);

        JLabel title = new JLabel(I18n.t("Sözleşmeleri İnceleyin ve Onaylayın", "Review and Accept Legal Agreements"));
        title.setFont(ThemePalette.font(Font.BOLD, 20));
        title.setForeground(ThemePalette.textPrimary());

        step3SubtitleLabel = new JLabel();
        step3SubtitleLabel.setFont(ThemePalette.font(Font.PLAIN, 13));
        step3SubtitleLabel.setForeground(ThemePalette.textSecondary());

        header.add(stepBadge, BorderLayout.NORTH);
        header.add(title, BorderLayout.CENTER);
        header.add(step3SubtitleLabel, BorderLayout.SOUTH);

        JPanel agreementsList = new JPanel();
        agreementsList.setOpaque(false);
        agreementsList.setLayout(new BoxLayout(agreementsList, BoxLayout.Y_AXIS));

        ContractDocument termsDoc = LegalContractService.getContract(LegalContractService.TERMS_OF_USE);
        ContractDocument privacyDoc = LegalContractService.getContract(LegalContractService.PRIVACY_POLICY);
        ContractDocument companyDoc = LegalContractService.getContract(LegalContractService.COMPANY_WORKSPACE_TERMS);
        ContractDocument optionalDoc = LegalContractService.getContract(LegalContractService.OPTIONAL_PRODUCT_UPDATES);

        termsCheckBox = new JCheckBox(I18n.t(
                "Kullanım Koşulları'nı okudum ve kabul ediyorum. (Zorunlu)",
                "I have read and agree to the Terms of Use. (Mandatory)"));
        JPanel termsCard = createAgreementItemCard(termsDoc, termsCheckBox, true);

        privacyCheckBox = new JCheckBox(I18n.t(
                "Gizlilik Politikası ve Aydınlatma Metni'ni okudum ve kabul ediyorum. (Zorunlu)",
                "I have read and agree to the Privacy Policy. (Mandatory)"));
        JPanel privacyCard = createAgreementItemCard(privacyDoc, privacyCheckBox, true);

        companyTermsCheckBox = new JCheckBox(I18n.t(
                "Şirket Çalışma Alanı ve Veri Yönetimi Koşulları'nı okudum ve kabul ediyorum. (Zorunlu)",
                "I have read and agree to the Company Workspace & Data Governance Terms. (Mandatory)"));
        companyTermsCard = createAgreementItemCard(companyDoc, companyTermsCheckBox, true);

        optionalUpdatesCheckBox = new JCheckBox(I18n.t(
                "İsteğe Bağlı Ürün Güncellemeleri ve Bilgilendirmeler almayı kabul ediyorum. (İsteğe Bağlı)",
                "I agree to receive optional product updates and tips. (Optional)"));
        JPanel optionalCard = createAgreementItemCard(optionalDoc, optionalUpdatesCheckBox, false);

        agreementsList.add(termsCard);
        agreementsList.add(Box.createVerticalStrut(8));
        agreementsList.add(privacyCard);
        agreementsList.add(Box.createVerticalStrut(8));
        agreementsList.add(companyTermsCard);
        agreementsList.add(Box.createVerticalStrut(8));
        agreementsList.add(optionalCard);

        JScrollPane scrollPane = new JScrollPane(agreementsList);
        scrollPane.setBorder(null);
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);

        JButton backBtn = new JButton(I18n.t("← Geri (Hesap Bilgileri)", "← Back (Account Info)"));
        backBtn.setFont(ThemePalette.font(Font.BOLD, 12));
        backBtn.setFocusPainted(false);
        ThemePalette.styleTintedButton(backBtn, ThemePalette.bgElevated(), ThemePalette.borderSubtle(), ThemePalette.textPrimary(), 10, new Insets(9, 16, 9, 16));
        backBtn.addActionListener(e -> rootCards.show(rootPanel, "STEP_2"));

        createAccountBtn = new JButton(I18n.t("Hesabı Oluştur ve Başla", "Create Account & Start"));
        createAccountBtn.setFont(ThemePalette.font(Font.BOLD, 13));
        createAccountBtn.setBackground(ThemePalette.SUCCESS);
        createAccountBtn.setForeground(Color.WHITE);
        createAccountBtn.setFocusPainted(false);
        createAccountBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        createAccountBtn.setBorder(new EmptyBorder(10, 22, 10, 22));
        createAccountBtn.setEnabled(false);
        createAccountBtn.addActionListener(e -> completeAccountRegistration());

        footer.add(backBtn, BorderLayout.WEST);
        footer.add(createAccountBtn, BorderLayout.EAST);

        card.add(header, BorderLayout.NORTH);
        card.add(scrollPane, BorderLayout.CENTER);
        card.add(footer, BorderLayout.SOUTH);

        wrapper.add(card, BorderLayout.CENTER);
        return wrapper;
    }

    private JPanel createAgreementItemCard(ContractDocument doc, JCheckBox checkBox, boolean mandatory) {
        JPanel item = new JPanel(new BorderLayout(12, 4));
        item.setBackground(ThemePalette.bgElevated());
        ThemePalette.styleElevatedCard(item, 12, new Insets(10, 14, 10, 14));

        checkBox.setOpaque(false);
        checkBox.setSelected(false); // Varsayılan olarak işaretsiz
        checkBox.setFont(ThemePalette.font(Font.BOLD, 12));
        checkBox.setForeground(ThemePalette.textPrimary());
        checkBox.addActionListener(e -> updateCreateAccountButtonState());

        JLabel summary = new JLabel("   " + doc.getSummary() + "  (" + doc.getVersion() + ")");
        summary.setFont(ThemePalette.font(Font.PLAIN, 11));
        summary.setForeground(ThemePalette.textSecondary());

        JPanel left = new JPanel(new BorderLayout(0, 2));
        left.setOpaque(false);
        left.add(checkBox, BorderLayout.NORTH);
        left.add(summary, BorderLayout.SOUTH);

        JButton readBtn = new JButton(I18n.t("Sözleşmeyi Oku", "Read Full Text"));
        readBtn.setFont(ThemePalette.font(Font.BOLD, 11));
        readBtn.setFocusPainted(false);
        readBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        ThemePalette.styleTintedButton(readBtn,
                mandatory ? ThemePalette.primarySoft() : ThemePalette.bgCard(),
                mandatory ? ThemePalette.primaryBorder() : ThemePalette.borderSubtle(),
                mandatory ? ThemePalette.PRIMARY : ThemePalette.textSecondary(),
                8, new Insets(6, 12, 6, 12));
        readBtn.addActionListener(e -> {
            ContractViewerDialog dialog = new ContractViewerDialog(this, doc, () -> {
                checkBox.setSelected(true);
                updateCreateAccountButtonState();
            });
            dialog.setVisible(true);
        });

        item.add(left, BorderLayout.CENTER);
        item.add(readBtn, BorderLayout.EAST);
        return item;
    }

    private void updateCreateAccountButtonState() {
        boolean termsOk = termsCheckBox != null && termsCheckBox.isSelected();
        boolean privacyOk = privacyCheckBox != null && privacyCheckBox.isSelected();
        boolean companyOk = !selectedAccountType.isCompany()
                || (companyTermsCheckBox != null && companyTermsCheckBox.isSelected());

        boolean allMandatoryAccepted = termsOk && privacyOk && companyOk;
        if (createAccountBtn != null) {
            createAccountBtn.setEnabled(allMandatoryAccepted);
        }
    }

    private void completeAccountRegistration() {
        boolean isCompany = selectedAccountType.isCompany();
        String fullName = fullNameField.getText().trim();
        String email = emailField.getText().trim();
        String pass = new String(passwordField.getPassword());
        String workspaceName = isCompany
                ? companyWorkspaceField.getText().trim()
                : fullName + " — " + I18n.t("Kişisel Alan", "Personal Space");
        String defaultCurrency = isCompany && defaultCurrencyCombo.getSelectedItem() != null
                ? ((Currency) defaultCurrencyCombo.getSelectedItem()).name()
                : "TRY";
        String timezone = isCompany && timezoneCombo.getSelectedItem() != null
                ? timezoneCombo.getSelectedItem().toString()
                : "Europe/Istanbul";

        List<AgreementAcceptance> acceptances = new ArrayList<>();
        acceptances.add(new AgreementAcceptance(
                null,
                LegalContractService.TERMS_OF_USE,
                LegalContractService.CURRENT_VERSION,
                termsCheckBox.isSelected()
        ));
        acceptances.add(new AgreementAcceptance(
                null,
                LegalContractService.PRIVACY_POLICY,
                LegalContractService.CURRENT_VERSION,
                privacyCheckBox.isSelected()
        ));
        if (isCompany) {
            acceptances.add(new AgreementAcceptance(
                    null,
                    LegalContractService.COMPANY_WORKSPACE_TERMS,
                    LegalContractService.CURRENT_VERSION,
                    companyTermsCheckBox.isSelected()
            ));
        }
        acceptances.add(new AgreementAcceptance(
                null,
                LegalContractService.OPTIONAL_PRODUCT_UPDATES,
                LegalContractService.CURRENT_VERSION,
                optionalUpdatesCheckBox.isSelected()
        ));

        try {
            UserAccount created = accountRepository.registerAccount(
                    selectedAccountType,
                    fullName,
                    email,
                    pass,
                    workspaceName,
                    defaultCurrency,
                    timezone,
                    acceptances
            );
            AppConfigManager.getInstance().setActiveAccountId(created.getId());
            dispose();
            onAuthenticated.accept(created);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                    ex.getMessage(),
                    I18n.t("Hesap Oluşturulamadı", "Account Creation Failed"),
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    // =========================================================================
    // MEVCUT HESABA GİRİŞ / ÇALIŞMA ALANI SEÇİMİ EKRANI
    // =========================================================================

    private JPanel createLoginView() {
        JPanel wrapper = new JPanel(new BorderLayout(0, 16));
        wrapper.setOpaque(false);
        wrapper.setBorder(new EmptyBorder(40, 180, 40, 180));

        JPanel card = new JPanel(new BorderLayout(0, 18));
        card.setBackground(ThemePalette.bgCard());
        ThemePalette.styleCard(card, 18, new Insets(28, 32, 28, 32));

        JPanel header = new JPanel(new BorderLayout(0, 6));
        header.setOpaque(false);
        JLabel badge = new JLabel(I18n.t("MEVCUT HESAP / ÇALIŞMA ALANI", "EXISTING ACCOUNT / WORKSPACE"));
        badge.setFont(ThemePalette.font(Font.BOLD, 11));
        badge.setForeground(ThemePalette.PRIMARY);

        JLabel title = new JLabel(I18n.t("Hesabınıza Giriş Yapın", "Sign In to Your Account"));
        title.setFont(ThemePalette.font(Font.BOLD, 22));
        title.setForeground(ThemePalette.textPrimary());

        JLabel sub = new JLabel(I18n.t(
                "Bu cihazdaki kayıtlı çalışma alanlarından birini seçin veya e-posta ve şifrenizi girin.",
                "Select one of the saved workspaces on this device or enter your email and password."));
        sub.setFont(ThemePalette.font(Font.PLAIN, 13));
        sub.setForeground(ThemePalette.textSecondary());

        header.add(badge, BorderLayout.NORTH);
        header.add(title, BorderLayout.CENTER);
        header.add(sub, BorderLayout.SOUTH);

        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));

        savedAccountsCombo = new JComboBox<>();
        savedAccountsCombo.addActionListener(e -> {
            UserAccountItem selected = (UserAccountItem) savedAccountsCombo.getSelectedItem();
            if (selected != null && selected.account != null) {
                loginEmailField.setText(selected.account.getEmail());
            }
        });

        loginEmailField = new JTextField();
        loginPasswordField = new JPasswordField();

        form.add(createLabeledFieldRow(
                I18n.t("Kayıtlı Çalışma Alanları (Hızlı Seçim)", "Saved Workspaces (Quick Select)"),
                savedAccountsCombo, null));
        form.add(Box.createVerticalStrut(12));
        form.add(createLabeledFieldRow(I18n.t("E-posta Adresi", "Email Address"), loginEmailField, null));
        form.add(Box.createVerticalStrut(12));
        form.add(createLabeledFieldRow(
                I18n.t("Şifre (Varsayılan yerel çalışma alanı için: subguard)", "Password (Default local workspace: subguard)"),
                loginPasswordField, null));
        form.add(Box.createVerticalGlue());

        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);

        JButton backBtn = new JButton(I18n.t("← Yeni Hesap Oluştur", "← Create New Account"));
        backBtn.setFont(ThemePalette.font(Font.BOLD, 12));
        backBtn.setFocusPainted(false);
        ThemePalette.styleTintedButton(backBtn, ThemePalette.bgElevated(), ThemePalette.borderSubtle(), ThemePalette.textPrimary(), 10, new Insets(9, 16, 9, 16));
        backBtn.addActionListener(e -> rootCards.show(rootPanel, "STEP_1"));

        JButton signInBtn = new JButton(I18n.t("Giriş Yap →", "Sign In →"));
        signInBtn.setFont(ThemePalette.font(Font.BOLD, 13));
        signInBtn.setBackground(ThemePalette.PRIMARY);
        signInBtn.setForeground(Color.WHITE);
        signInBtn.setFocusPainted(false);
        signInBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        signInBtn.setBorder(new EmptyBorder(10, 22, 10, 22));
        signInBtn.addActionListener(e -> performLogin());

        footer.add(backBtn, BorderLayout.WEST);
        footer.add(signInBtn, BorderLayout.EAST);

        card.add(header, BorderLayout.NORTH);
        card.add(form, BorderLayout.CENTER);
        card.add(footer, BorderLayout.SOUTH);

        wrapper.add(card, BorderLayout.CENTER);
        refreshSavedAccountsCombo();
        return wrapper;
    }

    private void refreshSavedAccountsCombo() {
        if (savedAccountsCombo == null) return;
        savedAccountsCombo.removeAllItems();
        List<UserAccount> accounts = accountRepository.findAllAccounts();
        for (UserAccount acc : accounts) {
            savedAccountsCombo.addItem(new UserAccountItem(acc));
        }
        if (!accounts.isEmpty() && loginEmailField != null) {
            loginEmailField.setText(accounts.get(0).getEmail());
        }
    }

    private void performLogin() {
        String email = loginEmailField.getText().trim();
        String pass = new String(loginPasswordField.getPassword());

        accountRepository.authenticate(email, pass).ifPresentOrElse(account -> {
            AppConfigManager.getInstance().setActiveAccountId(account.getId());
            dispose();
            onAuthenticated.accept(account);
        }, () -> JOptionPane.showMessageDialog(this,
                I18n.t("E-posta adresi veya şifre hatalı.", "Invalid email address or password."),
                I18n.t("Giriş Başarısız", "Sign In Failed"),
                JOptionPane.ERROR_MESSAGE));
    }

    private JPanel createLabeledFieldRow(String labelText, JComponent field, String placeholderTooltip) {
        JLabel lbl = new JLabel(labelText);
        if (placeholderTooltip != null && field instanceof JTextField) {
            field.setToolTipText(placeholderTooltip);
        }
        return createCustomLabeledFieldRow(lbl, field);
    }

    private JPanel createCustomLabeledFieldRow(JLabel lbl, JComponent field) {
        JPanel row = new JPanel(new BorderLayout(0, 4));
        row.setOpaque(false);
        lbl.setFont(ThemePalette.font(Font.BOLD, 12));
        lbl.setForeground(ThemePalette.textSecondary());
        field.setFont(ThemePalette.font(Font.PLAIN, 13));
        row.add(lbl, BorderLayout.NORTH);
        row.add(field, BorderLayout.CENTER);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        return row;
    }

    private static class UserAccountItem {
        final UserAccount account;

        UserAccountItem(UserAccount account) {
            this.account = account;
        }

        @Override
        public String toString() {
            String badge = account.isCompanyMode()
                    ? I18n.t("[Şirket]", "[Company]")
                    : I18n.t("[Kişisel]", "[Personal]");
            return badge + " " + account.getWorkspaceName() + " — " + account.getEmail();
        }
    }
}
