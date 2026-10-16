package com.subguard.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.subguard.model.AgreementAcceptance;
import com.subguard.model.UserAccount;
import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.repository.AccountRepository;
import com.subguard.service.LegalContractService;
import com.subguard.service.LegalContractService.ContractDocument;
import com.subguard.util.I18n;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Madde 8: Ana abonelik yönetimi ekranına karışmayan, kategorilere ayrılmış bağımsız Ayarlar Penceresi.
 * 1. Görünüm ve Tema (Açık / Karanlık / Sistem)
 * 2. Dil Tercihleri (Türkçe / İngilizce)
 * 3. Sözleşmeler ve Gizlilik (Kabul edilen sürümler, tarihler, tam metin okuma, açık kaynak lisansları, veri dışa aktarma)
 * 4. Tutorial ve Yardım (Verileri sıfırlamadan turu yeniden başlatma, kullanım rehberi)
 * 5. Hesap ve Çalışma Alanı (Hesap bilgileri, çalışma alanı değiştirme, oturumu kapatma, hesap/veri silme)
 * 6. Uygulama Bilgileri (Sürüm, MIT Lisansı, proje bilgisi)
 */
public class SettingsDialog extends JDialog {

    private final UserAccount account;
    private final AccountRepository accountRepository;
    private final Runnable onThemeOrLanguageChanged;
    private final Runnable onRestartTutorialRequested;
    private final Runnable onExportCsvRequested;
    private final Runnable onSwitchOrLogoutRequested;
    private final Runnable onDeleteAccountRequested;

    public SettingsDialog(Window owner,
                          UserAccount account,
                          AccountRepository accountRepository,
                          Runnable onThemeOrLanguageChanged,
                          Runnable onRestartTutorialRequested,
                          Runnable onExportCsvRequested,
                          Runnable onSwitchOrLogoutRequested,
                          Runnable onDeleteAccountRequested) {
        super(owner, I18n.trEn("Ayarlar", "Settings"), ModalityType.APPLICATION_MODAL);
        this.account = account;
        this.accountRepository = accountRepository;
        this.onThemeOrLanguageChanged = onThemeOrLanguageChanged;
        this.onRestartTutorialRequested = onRestartTutorialRequested;
        this.onExportCsvRequested = onExportCsvRequested;
        this.onSwitchOrLogoutRequested = onSwitchOrLogoutRequested;
        this.onDeleteAccountRequested = onDeleteAccountRequested;

        initUI(owner);
    }

    private void initUI(Window owner) {
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(ThemePalette.bgBase());
        root.setBorder(new EmptyBorder(16, 20, 16, 20));

        JTabbedPane tabs = new JTabbedPane(JTabbedPane.LEFT);
        tabs.setFont(tabs.getFont().deriveFont(Font.BOLD, 12.5f));
        tabs.putClientProperty(FlatClientProperties.STYLE, "tabHeight: 38");

        tabs.addTab(I18n.trEn("Görünüm ve Tema", "Appearance & Theme"), createAppearanceTab());
        tabs.addTab(I18n.trEn("Dil Tercihleri", "Language"), createLanguageTab());
        tabs.addTab(I18n.trEn("Sözleşmeler ve Gizlilik", "Contracts & Privacy"), createContractsTab());
        tabs.addTab(I18n.trEn("Tutorial ve Yardım", "Tutorial & Help"), createTutorialTab());
        tabs.addTab(I18n.trEn("Hesap ve Çalışma Alanı", "Account & Workspace"), createAccountTab());
        tabs.addTab(I18n.trEn("Uygulama Bilgileri", "About Application"), createAboutTab());

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        bottom.setOpaque(false);
        JButton btnClose = new JButton(I18n.trEn("Kapat", "Close"));
        btnClose.putClientProperty(FlatClientProperties.STYLE, "arc: 10; buttonType: default; margin: 7,20,7,20");
        btnClose.setFont(btnClose.getFont().deriveFont(Font.BOLD, 12.5f));
        btnClose.addActionListener(e -> dispose());
        bottom.add(btnClose);

        root.add(tabs, BorderLayout.CENTER);
        root.add(bottom, BorderLayout.SOUTH);

        setContentPane(root);
        setSize(820, 520);
        setMinimumSize(new Dimension(740, 460));
        setLocationRelativeTo(owner);
    }

    private JPanel createTabCard(String title, String subtitle) {
        JPanel wrap = new JPanel(new BorderLayout(0, 14));
        wrap.setBackground(ThemePalette.bgBase());
        wrap.setBorder(new EmptyBorder(4, 14, 4, 4));

        JPanel card = new JPanel(new BorderLayout(0, 14));
        ThemePalette.styleCard(card, 16, 18, 22, 18, 22);

        JPanel header = new JPanel(new GridLayout(2, 1, 0, 2));
        header.setOpaque(false);
        JLabel lblT = new JLabel(title);
        lblT.setFont(lblT.getFont().deriveFont(Font.BOLD, 16f));
        lblT.setForeground(ThemePalette.textPrimary());
        JLabel lblS = new JLabel(subtitle);
        lblS.setFont(lblS.getFont().deriveFont(Font.PLAIN, 12f));
        lblS.setForeground(ThemePalette.textMuted());
        header.add(lblT);
        header.add(lblS);

        card.add(header, BorderLayout.NORTH);
        wrap.add(card, BorderLayout.CENTER);
        return card;
    }

    // 8.1 Görünüm ve Tema
    private JComponent createAppearanceTab() {
        JPanel card = createTabCard(
                I18n.trEn("Görünüm ve Tema", "Appearance & Theme"),
                I18n.trEn("Arayüz renk paletini seçin. Değişiklik anında tüm ekranlara yansıtılır.",
                        "Select the interface color theme. Changes apply immediately across all screens.")
        );

        JPanel body = new JPanel(new GridBagLayout());
        body.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(6, 0, 6, 0);

        String currentMode = AppConfigManager.getInstance().getThemeMode();
        ButtonGroup group = new ButtonGroup();

        JRadioButton rbLight = new JRadioButton(I18n.trEn("Açık Tema (Crisp Daylight Slate)", "Light Theme (Crisp Daylight Slate)"));
        JRadioButton rbDark = new JRadioButton(I18n.trEn("Karanlık Tema (Midnight Slate)", "Dark Theme (Midnight Slate)"));
        JRadioButton rbSystem = new JRadioButton(I18n.trEn("Sistem Temasını İzle (Windows Görünümü)", "Follow System Theme (Windows Setting)"));

        rbLight.setSelected("LIGHT".equalsIgnoreCase(currentMode));
        rbDark.setSelected("DARK".equalsIgnoreCase(currentMode));
        rbSystem.setSelected("SYSTEM".equalsIgnoreCase(currentMode));

        for (JRadioButton rb : new JRadioButton[]{rbLight, rbDark, rbSystem}) {
            rb.setFont(rb.getFont().deriveFont(Font.BOLD, 13f));
            rb.setForeground(ThemePalette.textPrimary());
            rb.setOpaque(false);
            group.add(rb);
        }

        rbLight.addActionListener(e -> applyThemeMode("LIGHT"));
        rbDark.addActionListener(e -> applyThemeMode("DARK"));
        rbSystem.addActionListener(e -> applyThemeMode("SYSTEM"));

        gbc.gridy = 0;
        body.add(rbLight, gbc);
        gbc.gridy = 1;
        body.add(rbDark, gbc);
        gbc.gridy = 2;
        body.add(rbSystem, gbc);

        JLabel hint = new JLabel(I18n.trEn(
                "İpucu: Tema değişikliği anında tüm pencerelere ve kartlara yansıtılır.",
                "Tip: Theme changes apply immediately across all screens and cards."
        ));
        hint.setFont(hint.getFont().deriveFont(Font.PLAIN, 12f));
        hint.setForeground(ThemePalette.textMuted());
        gbc.gridy = 3;
        gbc.insets = new Insets(18, 0, 0, 0);
        body.add(hint, gbc);

        JPanel northWrap = new JPanel(new BorderLayout());
        northWrap.setOpaque(false);
        northWrap.add(body, BorderLayout.NORTH);
        card.add(northWrap, BorderLayout.CENTER);
        return (JComponent) card.getParent();
    }

    private void applyThemeMode(String mode) {
        AppConfigManager.getInstance().setThemeMode(mode);
        ThemePalette.setupTheme(AppConfigManager.getInstance().isDarkThemePreferred());
        if (onThemeOrLanguageChanged != null) {
            onThemeOrLanguageChanged.run();
        }
        SwingUtilities.updateComponentTreeUI(this);
    }

    // 8.2 Dil Tercihleri
    private JComponent createLanguageTab() {
        JPanel card = createTabCard(
                I18n.trEn("Dil Tercihleri", "Language Preferences"),
                I18n.trEn("Uygulama dilini değiştirin. Para biriminiz dil seçiminden bağımsız olarak korunur.",
                        "Change the interface language. Your currency remains independent of language.")
        );

        JPanel body = new JPanel(new GridBagLayout());
        body.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(8, 0, 8, 0);

        ButtonGroup group = new ButtonGroup();
        JRadioButton rbTr = new JRadioButton("Türkçe (Varsayılan)");
        JRadioButton rbEn = new JRadioButton("English (International)");

        rbTr.setSelected(!I18n.isEnglish());
        rbEn.setSelected(I18n.isEnglish());

        for (JRadioButton rb : new JRadioButton[]{rbTr, rbEn}) {
            rb.setFont(rb.getFont().deriveFont(Font.BOLD, 13.5f));
            rb.setForeground(ThemePalette.textPrimary());
            rb.setOpaque(false);
            group.add(rb);
        }

        rbTr.addActionListener(e -> changeLanguage("tr"));
        rbEn.addActionListener(e -> changeLanguage("en"));

        gbc.gridy = 0;
        body.add(rbTr, gbc);
        gbc.gridy = 1;
        body.add(rbEn, gbc);

        JPanel northWrap = new JPanel(new BorderLayout());
        northWrap.setOpaque(false);
        northWrap.add(body, BorderLayout.NORTH);
        card.add(northWrap, BorderLayout.CENTER);
        return (JComponent) card.getParent();
    }

    private void changeLanguage(String code) {
        AppConfigManager.getInstance().setLanguageCode(code);
        if (onThemeOrLanguageChanged != null) {
            onThemeOrLanguageChanged.run();
        }
        dispose();
    }

    // 8.3 Sözleşmeler ve Gizlilik
    private JComponent createContractsTab() {
        JPanel card = createTabCard(
                I18n.trEn("Sözleşmeler ve Gizlilik", "Contracts & Privacy"),
                I18n.trEn("Kabul ettiğiniz sözleşme sürümlerini inceleyin, tam metinleri okuyun veya verilerinizi dışa aktarın.",
                        "Review your accepted contract versions, read full documents, or export your data.")
        );

        JPanel listPanel = new JPanel();
        listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));
        listPanel.setOpaque(false);

        List<AgreementAcceptance> acceptances = accountRepository.findAcceptancesByAccount(account.getId());
        Map<String, AgreementAcceptance> mapByCode = acceptances.stream()
                .collect(Collectors.toMap(AgreementAcceptance::getContractCode, a -> a, (a, b) -> b));

        for (ContractDocument doc : LegalContractService.getContractsForAccountType(account.getAccountType())) {
            AgreementAcceptance acc = mapByCode.get(doc.code());
            JPanel row = new JPanel(new BorderLayout(10, 4));
            ThemePalette.styleElevatedCard(row, 12, 10, 14, 10, 14);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 68));

            JPanel info = new JPanel(new GridLayout(2, 1, 0, 2));
            info.setOpaque(false);
            JLabel lblT = new JLabel(doc.title() + " (" + doc.version() + ")");
            lblT.setFont(lblT.getFont().deriveFont(Font.BOLD, 12.5f));
            lblT.setForeground(ThemePalette.textPrimary());

            String statusText;
            if (acc != null && acc.isAccepted()) {
                statusText = I18n.trEn("Onaylandı • Sürüm: ", "Accepted • Version: ")
                        + acc.getContractVersion() + " • " + acc.getAcceptedAt().replace('T', ' ');
            } else {
                statusText = doc.mandatory()
                        ? I18n.trEn("Zorunlu Sözleşme", "Mandatory Agreement")
                        : I18n.trEn("İsteğe Bağlı (Onaylanmadı)", "Optional (Not Opted In)");
            }
            JLabel lblS = new JLabel(statusText);
            lblS.setFont(lblS.getFont().deriveFont(Font.PLAIN, 11f));
            lblS.setForeground(acc != null && acc.isAccepted() ? ThemePalette.success() : ThemePalette.textMuted());

            info.add(lblT);
            info.add(lblS);

            JButton btnRead = new JButton(I18n.trEn("Metni Oku", "Read Document"));
            btnRead.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 5,12,5,12");
            btnRead.addActionListener(e -> new ContractViewerDialog(this, doc, statusText).setVisible(true));

            row.add(info, BorderLayout.CENTER);
            row.add(btnRead, BorderLayout.EAST);

            listPanel.add(row);
            listPanel.add(Box.createVerticalStrut(8));
        }

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        actions.setOpaque(false);

        JButton btnOpenSource = new JButton(I18n.trEn("Açık Kaynak Lisansları", "Open Source Licenses"));
        btnOpenSource.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 6,12,6,12");
        btnOpenSource.addActionListener(e -> showOpenSourceLicenses());

        JButton btnExport = new JButton(I18n.trEn("Verilerimi Dışa Aktar (.CSV)", "Export My Data (.CSV)"));
        btnExport.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 6,12,6,12");
        btnExport.addActionListener(e -> {
            if (onExportCsvRequested != null) onExportCsvRequested.run();
        });

        actions.add(btnOpenSource);
        actions.add(btnExport);

        card.add(listPanel, BorderLayout.CENTER);
        card.add(actions, BorderLayout.SOUTH);
        return (JComponent) card.getParent();
    }

    private void showOpenSourceLicenses() {
        ContractDocument ossDoc = new ContractDocument(
                "OPEN_SOURCE_LICENSES",
                "2026.10",
                false,
                I18n.trEn("Açık Kaynak Bileşenler ve Lisanslar", "Open Source Components & Licenses"),
                "MIT & Apache License 2.0",
                """
                SUBGUARD AÇIK KAYNAK BİLEŞEN LİSANSLARI

                1. SubGuard Core Application — MIT License
                2. FlatLaf (FormDev Software GmbH) — Apache License 2.0
                3. SQLite JDBC Driver (Xerial) — Apache License 2.0
                4. Apache PDFBox / FontBox — Apache License 2.0
                5. Google API Client & Gmail API Services — Apache License 2.0
                6. AngustMail / Jakarta Mail — EPL 2.0 / GPLv2 with Classpath Exception
                7. JUnit 5 (Jupiter) — Eclipse Public License v2.0
                """
        );
        new ContractViewerDialog(this, ossDoc, "MIT & Apache 2.0").setVisible(true);
    }

    // 8.4 Tutorial ve Yardım
    private JComponent createTutorialTab() {
        JPanel card = createTabCard(
                I18n.trEn("Tutorial ve Yardım", "Tutorial & Help"),
                I18n.trEn("Adım adım başlangıç rehberini mevcut aboneliklerinizi sıfırlamadan yeniden başlatabilirsiniz.",
                        "Restart the step-by-step interactive guide without resetting your existing subscriptions.")
        );

        JPanel body = new JPanel(new BorderLayout(0, 14));
        body.setOpaque(false);

        JPanel guideBox = new JPanel(new BorderLayout(0, 8));
        ThemePalette.styleElevatedCard(guideBox, 12, 14, 16, 14, 16);
        JLabel lblGuide = new JLabel("<html><body style='width: 470px'>" + I18n.trEn(
                "<b>Temel Kullanım Rehberi:</b><br/>"
                        + "• <b>Abonelik Ekleme:</b> Abonelikler ekranından veya genel bakıştan yeni abonelik ekleyebilir, hazır şablon seçebilirsiniz.<br/>"
                        + "• <b>Fatura & Ekstre Tara:</b> EML e-postalarını, CSV banka ekstrelerini veya PDF faturalarını tarayabilirsiniz.<br/>"
                        + "• <b>İptal Planlama:</b> Bir aboneliği seçip 'İptal Planla / Hatırlatıcı' ile yenileme öncesi uyarı kurabilirsiniz.",
                "<b>Quick Usage Guide:</b><br/>"
                        + "• <b>Add Subscription:</b> Add manually from Overview/Subscriptions or pick from 20+ preset templates.<br/>"
                        + "• <b>Scan Invoices & Statements:</b> Scan EML receipts, CSV bank statements, or PDF invoices.<br/>"
                        + "• <b>Cancellation Planning:</b> Schedule reminders before renewal and open official provider links."
        ) + "</body></html>");
        lblGuide.setFont(lblGuide.getFont().deriveFont(Font.PLAIN, 12.5f));
        lblGuide.setForeground(ThemePalette.textSecondary());
        guideBox.add(lblGuide, BorderLayout.CENTER);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        btnPanel.setOpaque(false);
        JButton btnRestart = new JButton(I18n.trEn("Uygulama Turunu (Tutorial) Yeniden Başlat", "Restart Interactive Tutorial"));
        btnRestart.putClientProperty(FlatClientProperties.STYLE, "arc: 10; buttonType: default; margin: 8,16,8,16");
        btnRestart.setFont(btnRestart.getFont().deriveFont(Font.BOLD, 12.5f));
        btnRestart.addActionListener(e -> {
            dispose();
            if (onRestartTutorialRequested != null) {
                onRestartTutorialRequested.run();
            }
        });
        btnPanel.add(btnRestart);

        body.add(guideBox, BorderLayout.NORTH);
        body.add(btnPanel, BorderLayout.CENTER);
        card.add(body, BorderLayout.CENTER);
        return (JComponent) card.getParent();
    }

    // 8.5 Hesap ve Çalışma Alanı
    private JComponent createAccountTab() {
        JPanel card = createTabCard(
                I18n.trEn("Hesap ve Çalışma Alanı", "Account & Workspace"),
                I18n.trEn("Aktif hesap bilgilerinizi görüntüleyin, çalışma alanı değiştirin veya oturumu kapatın.",
                        "View your active account details, switch workspaces, or sign out.")
        );

        JPanel infoBox = new JPanel(new GridLayout(account.isCompanyAccount() ? 5 : 4, 1, 0, 6));
        ThemePalette.styleElevatedCard(infoBox, 12, 14, 16, 14, 16);

        infoBox.add(makeInfoLabel(I18n.trEn("Hesap Türü: ", "Account Type: "), account.getAccountType().getDisplayName()));
        infoBox.add(makeInfoLabel(I18n.trEn("Ad / Hesap Sahibi: ", "Display Name: "), account.getDisplayName()));
        infoBox.add(makeInfoLabel(I18n.trEn("E-Posta Adresi: ", "Email Address: "), account.getEmail()));
        if (account.isCompanyAccount()) {
            infoBox.add(makeInfoLabel(I18n.trEn("Şirket / Çalışma Alanı: ", "Company Workspace: "), account.getWorkspaceName()));
            infoBox.add(makeInfoLabel(I18n.trEn("Varsayılan Birim & Saat Dilimi: ", "Default Currency & Timezone: "),
                    account.getDefaultCurrency().name() + " • " + account.getTimeZone()));
        } else {
            infoBox.add(makeInfoLabel(I18n.trEn("Kayıt Tarihi: ", "Created At: "), account.getCreatedAt().replace('T', ' ')));
        }

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        actions.setOpaque(false);

        JButton btnSwitch = new JButton(I18n.trEn("Hesap Değiştir / Oturumu Kapat", "Switch Account / Sign Out"));
        btnSwitch.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 7,14,7,14");
        btnSwitch.setFont(btnSwitch.getFont().deriveFont(Font.BOLD, 12f));
        btnSwitch.addActionListener(e -> {
            dispose();
            if (onSwitchOrLogoutRequested != null) {
                onSwitchOrLogoutRequested.run();
            }
        });

        JButton btnDeleteAcc = new JButton(I18n.trEn("Bu Hesabı ve Verilerini Sil", "Delete This Account & Data"));
        ThemePalette.styleTintedButton(btnDeleteAcc, 10, ThemePalette.danger(), "7,14,7,14");
        btnDeleteAcc.setFont(btnDeleteAcc.getFont().deriveFont(Font.BOLD, 12f));
        btnDeleteAcc.addActionListener(e -> {
            int confirm = JOptionPane.showConfirmDialog(this,
                    I18n.trEn("'" + account.getWorkspaceName() + "' hesabını ve bu çalışma alanına ait tüm abonelik verilerini kalıcı olarak silmek istiyor musunuz?",
                            "Are you sure you want to permanently delete '" + account.getWorkspaceName() + "' and all its subscription records?"),
                    I18n.trEn("Hesabı Sil", "Delete Account"),
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE);
            if (confirm == JOptionPane.YES_OPTION) {
                dispose();
                if (onDeleteAccountRequested != null) {
                    onDeleteAccountRequested.run();
                }
            }
        });

        actions.add(btnSwitch);
        actions.add(btnDeleteAcc);

        JPanel centerWrap = new JPanel(new BorderLayout(0, 16));
        centerWrap.setOpaque(false);
        centerWrap.add(infoBox, BorderLayout.NORTH);
        centerWrap.add(actions, BorderLayout.CENTER);

        card.add(centerWrap, BorderLayout.CENTER);
        return (JComponent) card.getParent();
    }

    private JLabel makeInfoLabel(String key, String value) {
        JLabel l = new JLabel("<html><b>" + key + "</b> " + value + "</html>");
        l.setFont(l.getFont().deriveFont(Font.PLAIN, 12.5f));
        l.setForeground(ThemePalette.textPrimary());
        return l;
    }

    // 8.6 Uygulama Bilgileri
    private JComponent createAboutTab() {
        JPanel card = createTabCard(
                I18n.trEn("Uygulama Bilgileri", "Application Information"),
                I18n.trEn("SubGuard Abonelik Yönetim Platformu sürüm ve lisans bilgileri.",
                        "SubGuard Subscription Management Platform version and license details.")
        );

        JPanel box = new JPanel(new GridLayout(5, 1, 0, 8));
        ThemePalette.styleElevatedCard(box, 12, 16, 18, 16, 18);

        box.add(makeInfoLabel(I18n.trEn("Uygulama Adı: ", "Application Name: "), "SubGuard — Abonelik Yönetim Platformu"));
        box.add(makeInfoLabel(I18n.trEn("Sürüm Numarası: ", "Version: "), "2.0.0 (Java 17 • FlatLaf • SQLite)"));
        box.add(makeInfoLabel(I18n.trEn("Lisans: ", "License: "), "MIT License (Open Source)"));
        box.add(makeInfoLabel(I18n.trEn("Mimari: ", "Architecture: "), "Local-First • Kişisel Kullanım & Şirket Yönetimi Çift Modlu"));
        box.add(makeInfoLabel(I18n.trEn("Proje Bağlantısı: ", "Project Repository: "), "https://github.com/CoskunKaan1/SubGuard"));

        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(box, BorderLayout.NORTH);
        card.add(wrap, BorderLayout.CENTER);
        return (JComponent) card.getParent();
    }
}
