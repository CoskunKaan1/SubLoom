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
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * SubLoom Karşılama, Ubuntu (GDM) Tarzı Kayıtlı Hesap Seçici (Tıklayınca Şifre Soran Widget Listesi)
 * ve 3 Adımlı Yeni Hesap Oluşturma Sihirbazı (JavaFX Stage).
 */
public class WelcomeAuthFrame {

    private static final double WIDGET_WIDTH = 520.0;
    private static Stage activeWelcomeStage;

    private final AccountRepository accountRepository;
    private final Consumer<UserAccount> onAuthenticated;

    private Stage stage;
    private BorderPane rootPane;
    private StackPane contentHolder;

    // Hesap oluşturma sihirbazı durumu
    private int currentViewStep = 0;
    private AccountType selectedAccountType = AccountType.PERSONAL;
    private TextField fullNameField;
    private TextField emailField;
    private TextField companyWorkspaceField;
    private PasswordField passwordField;
    private PasswordField passwordConfirmField;
    private ComboBox<Currency> defaultCurrencyCombo;
    private Label step2ErrorLabel;

    // Adım 3 sözleşme onayları
    private CheckBox termsCheckBox;
    private CheckBox privacyCheckBox;
    private CheckBox companyTermsCheckBox;
    private CheckBox optionalUpdatesCheckBox;
    private Button createAccountBtn;
    private Label step3ErrorLabel;

    public WelcomeAuthFrame(AccountRepository accountRepository, Consumer<UserAccount> onAuthenticated) {
        this.accountRepository = accountRepository;
        this.onAuthenticated = onAuthenticated;
        if (Platform.isFxApplicationThread()) {
            initStage();
        }
    }

    public static void closeAllWelcomeStages() {
        Runnable closeTask = () -> {
            if (activeWelcomeStage != null) {
                try {
                    activeWelcomeStage.hide();
                    activeWelcomeStage.close();
                } catch (Exception ignored) {
                }
                activeWelcomeStage = null;
            }
        };
        if (Platform.isFxApplicationThread()) {
            closeTask.run();
        } else {
            Platform.runLater(closeTask);
        }
    }

    public void setVisible(boolean visible) {
        Runnable task = () -> {
            if (stage == null) {
                initStage();
            }
            if (visible) {
                stage.setMaximized(false);
                stage.show();
                stage.centerOnScreen();
                stage.toFront();
            } else {
                stage.hide();
                stage.close();
            }
        };
        if (Platform.isFxApplicationThread()) {
            task.run();
        } else {
            Platform.runLater(task);
        }
    }

    public void dispose() {
        Runnable task = () -> {
            if (stage != null) {
                stage.hide();
                stage.close();
            }
            if (activeWelcomeStage == stage) {
                activeWelcomeStage = null;
            }
        };
        if (Platform.isFxApplicationThread()) {
            task.run();
        } else {
            Platform.runLater(task);
        }
    }

    public Stage getStage() {
        return stage;
    }

    private void initStage() {
        if (activeWelcomeStage != null && activeWelcomeStage != stage) {
            try {
                activeWelcomeStage.hide();
                activeWelcomeStage.close();
            } catch (Exception ignored) {
            }
        }
        stage = new Stage();
        activeWelcomeStage = stage;
        stage.setTitle("SubLoom — " + I18n.trEn("Oturum Açın", "Sign In"));
        stage.setMinWidth(760);
        stage.setMinHeight(540);
        stage.setMaximized(false);

        rootPane = new BorderPane();
        rootPane.getStyleClass().add("root-pane");
        contentHolder = new StackPane();
        contentHolder.getStyleClass().add("root-pane");

        ScrollPane mainScroll = new ScrollPane(contentHolder);
        mainScroll.setFitToWidth(true);
        mainScroll.setFitToHeight(true);
        mainScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        rootPane.setCenter(mainScroll);

        Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
        double w = Math.min(1040, Math.max(760, bounds.getWidth() * 0.82));
        double h = Math.min(700, Math.max(540, bounds.getHeight() * 0.85));
        Scene scene = new Scene(rootPane, w, h);
        ThemePalette.applyFxTheme(scene);
        stage.setScene(scene);
        stage.centerOnScreen();

        rebuildUI(false);
    }

    private void rebuildUI(boolean openWizardDirectly) {
        stage.setTitle("SubLoom — " + I18n.trEn("Oturum Açın", "Sign In"));
        if (stage.getScene() != null) {
            ThemePalette.applyFxTheme(stage.getScene());
        }

        String savedName = fullNameField != null ? fullNameField.getText() : null;
        String savedEmail = emailField != null ? emailField.getText() : null;
        String savedCompany = companyWorkspaceField != null ? companyWorkspaceField.getText() : null;
        String savedPwd = passwordField != null ? passwordField.getText() : null;
        String savedPwdConfirm = passwordConfirmField != null ? passwordConfirmField.getText() : null;
        Currency savedCurrency = defaultCurrencyCombo != null ? defaultCurrencyCombo.getValue() : null;
        boolean savedTerms = termsCheckBox != null && termsCheckBox.isSelected();
        boolean savedPrivacy = privacyCheckBox != null && privacyCheckBox.isSelected();
        boolean savedCompTerms = companyTermsCheckBox != null && companyTermsCheckBox.isSelected();
        boolean savedOptUpdates = optionalUpdatesCheckBox != null && optionalUpdatesCheckBox.isSelected();

        rootPane.setTop(createTopBar());

        if (openWizardDirectly) {
            showWizardStep1(true);
            return;
        }
        switch (currentViewStep) {
            case 1 -> showWizardStep1(false);
            case 2 -> {
                showWizardStep2(false);
                if (savedName != null && fullNameField != null) fullNameField.setText(savedName);
                if (savedEmail != null && emailField != null) emailField.setText(savedEmail);
                if (savedCompany != null && companyWorkspaceField != null) companyWorkspaceField.setText(savedCompany);
                if (savedPwd != null && passwordField != null) passwordField.setText(savedPwd);
                if (savedPwdConfirm != null && passwordConfirmField != null) passwordConfirmField.setText(savedPwdConfirm);
                if (savedCurrency != null && defaultCurrencyCombo != null) defaultCurrencyCombo.setValue(savedCurrency);
            }
            case 3 -> {
                if (fullNameField == null) fullNameField = new TextField();
                if (emailField == null) emailField = new TextField();
                if (companyWorkspaceField == null) companyWorkspaceField = new TextField();
                if (passwordField == null) passwordField = new PasswordField();
                if (passwordConfirmField == null) passwordConfirmField = new PasswordField();
                if (savedName != null) fullNameField.setText(savedName);
                if (savedEmail != null) emailField.setText(savedEmail);
                if (savedCompany != null) companyWorkspaceField.setText(savedCompany);
                if (savedPwd != null) passwordField.setText(savedPwd);
                if (savedPwdConfirm != null) passwordConfirmField.setText(savedPwdConfirm);
                if (savedCurrency != null && defaultCurrencyCombo != null) defaultCurrencyCombo.setValue(savedCurrency);
                showWizardStep3();
                if (termsCheckBox != null) termsCheckBox.setSelected(savedTerms);
                if (privacyCheckBox != null) privacyCheckBox.setSelected(savedPrivacy);
                if (companyTermsCheckBox != null) companyTermsCheckBox.setSelected(savedCompTerms);
                if (optionalUpdatesCheckBox != null) optionalUpdatesCheckBox.setSelected(savedOptUpdates);
                updateCreateButtonState();
            }
            default -> showUbuntuAccountChooser(false);
        }
    }

    private HBox createTopBar() {
        HBox bar = new HBox(12);
        bar.getStyleClass().add("sg-topbar");
        bar.setPadding(new Insets(14, 28, 14, 28));
        bar.setAlignment(Pos.CENTER_LEFT);

        HBox brandBox = new HBox(10);
        brandBox.setAlignment(Pos.CENTER_LEFT);

        StackPane logoBadge = FxIcons.createBrandBadge(34);

        Label lblBrand = new Label("SubLoom");
        lblBrand.getStyleClass().add("sg-title-lg");

        Label lblVer = new Label("v2.5");
        lblVer.getStyleClass().add("pill-badge-primary");

        brandBox.getChildren().addAll(logoBadge, lblBrand, lblVer);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox rightActions = new HBox(10);
        rightActions.setAlignment(Pos.CENTER_RIGHT);

        MenuButton langMenu = new MenuButton(
                I18n.getLanguageBadgeLabel(),
                FxIcons.globe(15, ThemePalette.fxTextPrimary())
        );
        langMenu.getStyleClass().add("btn-secondary");
        langMenu.setMinWidth(Region.USE_PREF_SIZE);
        for (I18n.LanguageOption opt : I18n.SUPPORTED_LANGUAGES) {
            MenuItem item = new MenuItem(opt.nativeName());
            item.setOnAction(ev -> {
                AppConfigManager.getInstance().setLanguagePreference(opt.code());
                rebuildUI(false);
            });
            langMenu.getItems().add(item);
        }

        String currentMode = AppConfigManager.getInstance().getThemeMode();
        String themeBadgeLabel = "SYSTEM".equalsIgnoreCase(currentMode)
                ? I18n.trEn("Sistem Teması", "System Theme")
                : switch (ThemePalette.getActivePreset()) {
                    case DARK_OBSIDIAN -> I18n.trEn("Obsidyen Karbon", "Obsidian Carbon");
                    case DARK_EMERALD -> I18n.trEn("Zümrüt Gece", "Emerald Night");
                    case LIGHT -> I18n.trEn("Açık Mod", "Crisp Daylight");
                    case LIGHT_WARM -> I18n.trEn("Sıcak Fildişi", "Warm Ivory");
                    case LIGHT_NORDIC -> I18n.trEn("Kuzey Buzulu", "Nordic Breeze");
                    default -> I18n.trEn("Koyu Mod", "Midnight Slate");
                };

        MenuButton themeBtn = new MenuButton(
                themeBadgeLabel,
                ThemePalette.isDark()
                        ? FxIcons.moon(15, ThemePalette.fxPrimary())
                        : FxIcons.sun(15, ThemePalette.fxWarning())
        );
        themeBtn.getStyleClass().add("btn-secondary");
        themeBtn.setMinWidth(Region.USE_PREF_SIZE);
        String[][] themeEntries = {
                {"DARK", I18n.trEn("Karanlık Tema (Midnight Slate)", "Dark Theme (Midnight Slate)")},
                {"DARK_OBSIDIAN", I18n.trEn("Karanlık Tema — Obsidyen Karbon (OLED)", "Dark Theme — Obsidian Carbon (OLED)")},
                {"DARK_EMERALD", I18n.trEn("Karanlık Tema — Zümrüt Gece (Emerald Night)", "Dark Theme — Emerald Night (Nordic Pine)")},
                {"LIGHT", I18n.trEn("Açık Tema (Crisp Daylight Slate)", "Light Theme (Crisp Daylight Slate)")},
                {"LIGHT_WARM", I18n.trEn("Açık Tema — Sıcak Fildişi (Warm Ivory)", "Light Theme — Warm Ivory (Paper & Amber)")},
                {"LIGHT_NORDIC", I18n.trEn("Açık Tema — Kuzey Buzulu (Nordic Breeze)", "Light Theme — Nordic Breeze (Glacier & Ocean)")},
                {"SYSTEM", I18n.trEn("Sistem Temasını İzle (Windows Ayarı)", "Follow System Theme (OS Setting)")}
        };
        for (String[] entry : themeEntries) {
            String modeCode = entry[0];
            MenuItem mi = new MenuItem(entry[1]);
            mi.setOnAction(ev -> {
                AppConfigManager.getInstance().setThemePreference(modeCode);
                ThemePalette.applyLookAndFeel(modeCode);
                rebuildUI(false);
            });
            themeBtn.getItems().add(mi);
        }

        rightActions.getChildren().addAll(langMenu, themeBtn);
        bar.getChildren().addAll(brandBox, spacer, rightActions);
        return bar;
    }

    private void showUbuntuAccountChooser(boolean animateBack) {
        this.currentViewStep = 0;
        VBox outer = new VBox(20);
        outer.setAlignment(Pos.CENTER);
        outer.setPadding(new Insets(24, 24, 24, 24));

        VBox headerBox = new VBox(6);
        headerBox.setAlignment(Pos.CENTER);

        StackPane heroIcon = FxIcons.createBrandBadge(56);

        Label title = new Label(I18n.trEn("Hoş Geldiniz", "Welcome Back"));
        title.getStyleClass().add("sg-title-xl");

        Label subtitle = new Label(I18n.trEn(
                "Oturum açmak için hesabınıza tıklayın veya yeni bir hesap oluşturun.",
                "Click your account to sign in, or create a new profile below."
        ));
        subtitle.getStyleClass().add("sg-subtitle");
        subtitle.setWrapText(true);

        headerBox.getChildren().addAll(heroIcon, title, subtitle);

        VBox cardsColumn = new VBox(10);
        cardsColumn.setAlignment(Pos.CENTER);
        cardsColumn.setMaxWidth(WIDGET_WIDTH);
        cardsColumn.setPrefWidth(WIDGET_WIDTH);

        List<UserAccount> accounts = accountRepository.findAll();
        List<Runnable> collapseOthersCallbacks = new ArrayList<>();

        for (int i = 0; i < accounts.size(); i++) {
            UserAccount acc = accounts.get(i);
            boolean expandFirstByDefault = (accounts.size() == 1 && i == 0);
            VBox accountCard = createUbuntuAccountWidget(acc, collapseOthersCallbacks, expandFirstByDefault);
            cardsColumn.getChildren().add(accountCard);
        }

        HBox createAccountWidget = createNewAccountWidgetCard();
        cardsColumn.getChildren().add(createAccountWidget);

        ScrollPane scroll = new ScrollPane(cardsColumn);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setMaxWidth(WIDGET_WIDTH + 24);
        VBox.setVgrow(scroll, Priority.SOMETIMES);

        outer.getChildren().addAll(headerBox, scroll);

        contentHolder.getChildren().setAll(outer);
        if (animateBack) {
            FxAnimations.playStepSlide(outer, false);
        } else {
            FxAnimations.playPageTransition(outer);
        }
    }

    private void confirmAndRemoveAccount(UserAccount account) {
        String displayTitle = account.isCompanyAccount() ? account.getWorkspaceName() : account.getDisplayName();
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                I18n.trEn(
                        "'" + displayTitle + "' (" + account.getEmail() + ") hesabını ve bu hesaba ait tüm abonelik verilerini kalıcı olarak kaldırmak istiyor musunuz?",
                        "Are you sure you want to permanently remove '" + displayTitle + "' (" + account.getEmail() + ") and all its subscription data?"
                ),
                ButtonType.YES, ButtonType.NO);
        if (stage != null) {
            confirm.initOwner(stage);
        }
        confirm.setTitle(I18n.trEn("Hesabı Kaldır", "Remove Account"));
        confirm.setHeaderText(I18n.trEn("Hesabı Kaldır", "Remove Account"));
        ThemePalette.styleDialog(confirm);

        Optional<ButtonType> res = confirm.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.YES) {
            accountRepository.deleteAccountAndData(account.getId());
            Optional<String> activeId = AppConfigManager.getInstance().getActiveAccountId();
            if (activeId.isPresent() && activeId.get().equals(account.getId())) {
                AppConfigManager.getInstance().clearActiveSession();
            }
            showUbuntuAccountChooser(false);
        }
    }

    private VBox createUbuntuAccountWidget(UserAccount account,
                                           List<Runnable> collapseOthersCallbacks,
                                           boolean startExpanded) {
        VBox card = new VBox(0);
        card.getStyleClass().add(startExpanded ? "sg-card-selected" : "sg-card-interactive");
        card.setPrefWidth(WIDGET_WIDTH);
        card.setMaxWidth(WIDGET_WIDTH);
        card.setPadding(new Insets(14, 18, 14, 18));

        HBox topRow = new HBox(12);
        topRow.setAlignment(Pos.CENTER_LEFT);
        topRow.setMinHeight(46);

        boolean isCompany = account.isCompanyAccount();
        Color accentAwt = isCompany ? ThemePalette.purple() : ThemePalette.primary();

        StackPane avatar = new StackPane();
        avatar.setPrefSize(44, 44);
        avatar.setMinSize(44, 44);
        avatar.setMaxSize(44, 44);
        avatar.setStyle("-fx-background-color: " + ThemePalette.rgbaCss(accentAwt, 0.18)
                + "; -fx-background-radius: 999px; -fx-border-color: " + ThemePalette.rgbaCss(accentAwt, 0.45)
                + "; -fx-border-radius: 999px;");

        String displayTitle = isCompany ? I18n.translateWorkspaceName(account.getWorkspaceName()) : account.getDisplayName();
        Label initialsLbl = new Label(extractInitials(displayTitle));
        initialsLbl.setStyle("-fx-font-weight: bold; -fx-font-size: 15px; -fx-text-fill: " + ThemePalette.toHex(accentAwt) + ";");
        avatar.getChildren().add(initialsLbl);

        VBox infoBox = new VBox(2);
        infoBox.setAlignment(Pos.CENTER_LEFT);
        Label nameLbl = new Label(displayTitle);
        nameLbl.setStyle("-fx-font-size: 14.5px; -fx-font-weight: bold;");

        String subLine = isCompany
                ? (account.getDisplayName() + " • " + account.getEmail())
                : account.getEmail();
        Label emailLbl = new Label(subLine);
        emailLbl.getStyleClass().add("sg-muted");
        infoBox.getChildren().addAll(nameLbl, emailLbl);
        HBox.setHgrow(infoBox, Priority.ALWAYS);

        Label typeBadge = new Label(isCompany
                ? I18n.trEn("Şirket", "Company")
                : I18n.trEn("Bireysel", "Personal"));
        typeBadge.getStyleClass().add(isCompany ? "pill-badge-purple" : "pill-badge-primary");
        typeBadge.setMinWidth(Region.USE_PREF_SIZE);

        Node lockOrArrowIcon = FxIcons.chevronRight(16, ThemePalette.fxTextMuted());
        topRow.getChildren().addAll(avatar, infoBox, typeBadge, lockOrArrowIcon);

        VBox unlockBox = new VBox(10);
        unlockBox.setPadding(new Insets(14, 0, 2, 0));
        unlockBox.setVisible(startExpanded);
        unlockBox.setManaged(startExpanded);

        Separator sep = new Separator();

        HBox passRow = new HBox(10);
        passRow.setAlignment(Pos.CENTER_LEFT);

        PasswordField passField = new PasswordField();
        passField.setPromptText(I18n.trEn("Parolanızı girin...", "Enter password..."));
        HBox.setHgrow(passField, Priority.ALWAYS);

        Button signInBtn = new Button(I18n.trEn("Giriş Yap", "Sign In"),
                FxIcons.chevronRight(15, Color.WHITE));
        signInBtn.setContentDisplay(ContentDisplay.RIGHT);
        signInBtn.getStyleClass().add("btn-primary");
        signInBtn.setMinWidth(Region.USE_PREF_SIZE);
        FxAnimations.attachButtonMicroInteraction(signInBtn);

        passRow.getChildren().addAll(passField, signInBtn);

        HBox optionsRow = new HBox(10);
        optionsRow.setAlignment(Pos.CENTER_LEFT);
        CheckBox rememberCheck = new CheckBox(I18n.trEn("Bu cihazda oturumu açık tut", "Keep me signed in"));
        rememberCheck.setSelected(AppConfigManager.getInstance().isRememberSession());

        Region optSpacer = new Region();
        HBox.setHgrow(optSpacer, Priority.ALWAYS);

        Button removeAccountBtn = new Button(
                I18n.trEn("Hesabı Kaldır", "Remove Account"),
                FxIcons.trash(13, ThemePalette.fxDanger())
        );
        removeAccountBtn.getStyleClass().add("btn-tinted-danger");
        removeAccountBtn.setStyle("-fx-padding: 4 10 4 10; -fx-font-size: 11.5px;");
        removeAccountBtn.setMinWidth(Region.USE_PREF_SIZE);
        removeAccountBtn.setOnAction(ev -> confirmAndRemoveAccount(account));

        Label errorLbl = new Label();
        errorLbl.setStyle("-fx-text-fill: " + ThemePalette.toHex(ThemePalette.danger()) + "; -fx-font-size: 11.5px; -fx-font-weight: bold;");
        errorLbl.setVisible(false);
        errorLbl.setManaged(false);

        optionsRow.getChildren().addAll(rememberCheck, optSpacer, removeAccountBtn);

        Runnable doLogin = () -> {
            String pwd = passField.getText();
            if (pwd == null || pwd.isBlank()) {
                errorLbl.setText(I18n.trEn("Lütfen parolanızı girin.", "Please enter your password."));
                errorLbl.setVisible(true);
                errorLbl.setManaged(true);
                passField.requestFocus();
                return;
            }
            Optional<UserAccount> verified = accountRepository.authenticate(account.getId(), pwd);
            if (verified.isEmpty()) {
                errorLbl.setText(I18n.trEn("Hatalı parola, tekrar deneyin.", "Incorrect password."));
                errorLbl.setVisible(true);
                errorLbl.setManaged(true);
                passField.selectAll();
                passField.requestFocus();
                return;
            }
            UserAccount authAcc = verified.get();
            if (!authAcc.isTutorialCompleted()) {
                authAcc.setTutorialCompleted(true);
                accountRepository.updateAccount(authAcc);
            }
            AppConfigManager.getInstance().setRememberSession(rememberCheck.isSelected());
            AppConfigManager.getInstance().setActiveAccountId(authAcc.getId());
            if (stage != null) {
                stage.hide();
                stage.close();
            }
            closeAllWelcomeStages();
            if (onAuthenticated != null) {
                Platform.runLater(() -> onAuthenticated.accept(authAcc));
            }
        };

        signInBtn.setOnAction(e -> doLogin.run());
        passField.setOnAction(e -> doLogin.run());

        unlockBox.getChildren().addAll(sep, passRow, optionsRow, errorLbl);
        card.getChildren().addAll(topRow, unlockBox);

        Runnable collapseSelf = () -> {
            unlockBox.setVisible(false);
            unlockBox.setManaged(false);
            errorLbl.setVisible(false);
            errorLbl.setManaged(false);
            passField.clear();
            card.getStyleClass().removeAll("sg-card-selected", "sg-card-interactive");
            card.getStyleClass().add("sg-card-interactive");
        };
        collapseOthersCallbacks.add(collapseSelf);

        topRow.setOnMouseClicked(e -> {
            boolean currentlyOpen = unlockBox.isVisible();
            for (Runnable r : collapseOthersCallbacks) {
                r.run();
            }
            if (!currentlyOpen) {
                card.getStyleClass().removeAll("sg-card-selected", "sg-card-interactive");
                card.getStyleClass().add("sg-card-selected");
                unlockBox.setVisible(true);
                unlockBox.setManaged(true);
                FxAnimations.playExpandReveal(unlockBox);
                Platform.runLater(passField::requestFocus);
            }
        });

        if (startExpanded) {
            Platform.runLater(passField::requestFocus);
        }

        return card;
    }

    private HBox createNewAccountWidgetCard() {
        HBox card = new HBox(14);
        card.getStyleClass().add("sg-card-interactive");
        card.setPrefWidth(WIDGET_WIDTH);
        card.setMaxWidth(WIDGET_WIDTH);
        card.setMinHeight(74);
        card.setPadding(new Insets(14, 18, 14, 18));
        card.setAlignment(Pos.CENTER_LEFT);

        Color emeraldAwt = ThemePalette.success();
        StackPane plusAvatar = new StackPane(FxIcons.plus(20, ThemePalette.fxSuccess()));
        plusAvatar.setPrefSize(44, 44);
        plusAvatar.setMinSize(44, 44);
        plusAvatar.setMaxSize(44, 44);
        plusAvatar.setStyle("-fx-background-color: " + ThemePalette.rgbaCss(emeraldAwt, 0.16)
                + "; -fx-background-radius: 999px; -fx-border-color: " + ThemePalette.rgbaCss(emeraldAwt, 0.42)
                + "; -fx-border-radius: 999px;");

        VBox textCol = new VBox(2);
        textCol.setAlignment(Pos.CENTER_LEFT);
        Label lblTitle = new Label(I18n.trEn("Yeni Hesap Oluştur", "Create New Account"));
        lblTitle.setStyle("-fx-font-size: 14.5px; -fx-font-weight: bold;");

        Label lblSub = new Label(I18n.trEn(
                "Bireysel kullanım veya şirket yönetimi için yeni profil açın",
                "Set up a new profile for personal use or company management"
        ));
        lblSub.getStyleClass().add("sg-muted");
        lblSub.setWrapText(true);
        textCol.getChildren().addAll(lblTitle, lblSub);
        HBox.setHgrow(textCol, Priority.ALWAYS);

        Node arrow = FxIcons.chevronRight(18, ThemePalette.fxSuccess());
        card.getChildren().addAll(plusAvatar, textCol, arrow);

        FxAnimations.attachCardHoverLift(card);
        card.setOnMouseClicked(e -> showWizardStep1(true));
        return card;
    }

    private String extractInitials(String name) {
        if (name == null || name.isBlank()) return "SL";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        }
        return ("" + parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
    }

    private void showWizardStep1(boolean forward) {
        this.currentViewStep = 1;
        VBox container = new VBox(18);
        container.setAlignment(Pos.CENTER);
        container.setPadding(new Insets(20, 28, 24, 28));
        container.setMaxWidth(860);

        HBox topNav = new HBox(12);
        topNav.setAlignment(Pos.CENTER_LEFT);

        Button backToChooserBtn = new Button(I18n.trEn("Hesap Listesine Dön", "Back to Account List"),
                FxIcons.chevronLeft(15, ThemePalette.fxTextPrimary()));
        backToChooserBtn.getStyleClass().add("btn-secondary");
        FxAnimations.attachButtonMicroInteraction(backToChooserBtn);
        backToChooserBtn.setOnAction(e -> showUbuntuAccountChooser(true));

        Region navSpacer = new Region();
        HBox.setHgrow(navSpacer, Priority.ALWAYS);

        Label stepPill = new Label(I18n.trEn("Adım 1 / 3 • Kullanım Planı Seçimi", "Step 1 / 3 • Select Plan Type"));
        stepPill.getStyleClass().add("pill-badge-primary");

        topNav.getChildren().addAll(backToChooserBtn, navSpacer, stepPill);

        VBox headerBox = new VBox(6);
        headerBox.setAlignment(Pos.CENTER);
        Label title = new Label(I18n.trEn("SubLoom'u Nasıl Kullanacaksınız?", "How Will You Use SubLoom?"));
        title.getStyleClass().add("sg-title-xl");
        Label sub = new Label(I18n.trEn(
                "İhtiyacınıza uygun çalışma planını seçin. İstediğiniz zaman hesaplar arası geçiş yapabilirsiniz.",
                "Choose the plan that fits your needs. You can switch between accounts anytime."
        ));
        sub.getStyleClass().add("sg-subtitle");
        sub.setWrapText(true);
        headerBox.getChildren().addAll(title, sub);

        HBox cardsRow = new HBox(18);
        cardsRow.setAlignment(Pos.CENTER);

        VBox personalCard = createPlanChoiceCard(
                AccountType.PERSONAL,
                I18n.t("welcome.personal.title", "Bireysel Kullanım"),
                I18n.trEn(
                        "Kendi dijital aboneliklerinizi ve aylık harcamalarınızı karmaşık tablolar olmadan sade bir ekranda takip edin.",
                        "Track your personal subscriptions and monthly spending on a clean, distraction-free screen."
                ),
                new String[]{
                        I18n.trEn("İlk ekranda doğrudan abonelik listesi ve harcama özeti", "Direct subscription list and spending summary on main screen"),
                        I18n.trEn("Aylık ve yıllık toplam abonelik harcaması takibi", "Monthly and annual total subscription spend tracking"),
                        I18n.trEn("Yaklaşan ödeme günleri ve iptal hatırlatıcıları", "Upcoming billing dates and cancellation reminders"),
                        I18n.trEn("20+ hazır şablon ve e-posta/ekstre tarama", "20+ service presets and invoice/statement scanner")
                },
                I18n.trEn("Bireysel Hesap Oluştur", "Continue with Personal"),
                ThemePalette.primary(),
                FxIcons.user(24, ThemePalette.fxPrimary())
        );

        VBox companyCard = createPlanChoiceCard(
                AccountType.COMPANY,
                I18n.t("welcome.company.title", "Şirket Yönetimi"),
                I18n.trEn(
                        "Şirketinizin yazılım lisanslarını, koltuk kapasitesini, departman giderlerini ve sözleşme yenilemelerini yönetin.",
                        "Manage corporate software licenses, seat capacity, department expenses, and contract renewals."
                ),
                new String[]{
                        I18n.trEn("Lisans koltuk (seat) doluluk ve atıl kapasite takibi", "License seat utilization and idle capacity tracking"),
                        I18n.trEn("Departman bazlı maliyet kırılımı ve kurumsal bütçe", "Department cost attribution and corporate budgeting"),
                        I18n.trEn("Kur riski analizi ve dışa aktarılabilir raporlar", "FX exposure analytics and exportable reports"),
                        I18n.trEn("Kurumsal sözleşme yenileme ve iptal takvimi", "Corporate contract renewal and cancellation calendar")
                },
                I18n.trEn("Şirket Hesabı Oluştur", "Continue with Company"),
                ThemePalette.purple(),
                FxIcons.building(24, ThemePalette.fxPurple())
        );

        HBox.setHgrow(personalCard, Priority.ALWAYS);
        HBox.setHgrow(companyCard, Priority.ALWAYS);
        cardsRow.getChildren().addAll(personalCard, companyCard);

        container.getChildren().addAll(topNav, headerBox, cardsRow);
        contentHolder.getChildren().setAll(container);
        FxAnimations.playStepSlide(container, forward);
    }

    private VBox createPlanChoiceCard(AccountType type,
                                      String titleText,
                                      String descText,
                                      String[] bullets,
                                      String ctaText,
                                      Color accent,
                                      Node iconNode) {
        VBox card = new VBox(12);
        card.getStyleClass().add("sg-card-interactive");
        card.setPadding(new Insets(18, 20, 18, 20));
        card.setMaxWidth(400);

        HBox topRow = new HBox(12);
        topRow.setAlignment(Pos.CENTER_LEFT);
        StackPane iconWrap = new StackPane(iconNode);
        iconWrap.setPrefSize(46, 46);
        iconWrap.setStyle("-fx-background-color: " + ThemePalette.rgbaCss(accent, 0.16)
                + "; -fx-background-radius: 12px; -fx-border-color: " + ThemePalette.rgbaCss(accent, 0.40)
                + "; -fx-border-radius: 12px;");

        Label lblTitle = new Label(titleText);
        lblTitle.getStyleClass().add("sg-title-lg");
        topRow.getChildren().addAll(iconWrap, lblTitle);

        Label lblDesc = new Label(descText);
        lblDesc.getStyleClass().add("sg-subtitle");
        lblDesc.setWrapText(true);
        lblDesc.setMinHeight(36);

        VBox bulletBox = new VBox(6);
        bulletBox.setPadding(new Insets(4, 0, 6, 0));
        for (String b : bullets) {
            HBox bRow = new HBox(8);
            bRow.setAlignment(Pos.CENTER_LEFT);
            Node checkIcon = FxIcons.check(14, ThemePalette.toFxColor(accent));
            Label bLbl = new Label(b);
            bLbl.setStyle("-fx-font-size: 12.5px;");
            bLbl.setWrapText(true);
            bRow.getChildren().addAll(checkIcon, bLbl);
            bulletBox.getChildren().add(bRow);
        }
        VBox.setVgrow(bulletBox, Priority.ALWAYS);

        Button ctaBtn = new Button(ctaText, FxIcons.chevronRight(15, Color.WHITE));
        ctaBtn.setContentDisplay(ContentDisplay.RIGHT);
        ctaBtn.getStyleClass().add("btn-primary");
        ctaBtn.setMaxWidth(Double.MAX_VALUE);
        if (type == AccountType.COMPANY) {
            ctaBtn.setStyle("-fx-background-color: " + ThemePalette.toHex(accent) + ";");
        }
        FxAnimations.attachButtonMicroInteraction(ctaBtn);

        Runnable selectAction = () -> {
            this.selectedAccountType = type;
            showWizardStep2(true);
        };
        ctaBtn.setOnAction(e -> selectAction.run());
        card.setOnMouseClicked(e -> selectAction.run());
        FxAnimations.attachCardHoverLift(card);

        card.getChildren().addAll(topRow, lblDesc, bulletBox, ctaBtn);
        return card;
    }

    private void showWizardStep2(boolean forward) {
        this.currentViewStep = 2;
        VBox outer = new VBox(16);
        outer.setAlignment(Pos.CENTER);
        outer.setPadding(new Insets(20, 28, 20, 28));
        outer.setMaxWidth(600);

        HBox topNav = new HBox(12);
        topNav.setAlignment(Pos.CENTER_LEFT);
        Button backBtn = new Button(I18n.trEn("Plan Seçimine Dön", "Back to Plan Selection"),
                FxIcons.chevronLeft(15, ThemePalette.fxTextPrimary()));
        backBtn.getStyleClass().add("btn-secondary");
        FxAnimations.attachButtonMicroInteraction(backBtn);
        backBtn.setOnAction(e -> showWizardStep1(false));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        boolean isCompany = selectedAccountType == AccountType.COMPANY;
        Label stepBadge = new Label(isCompany
                ? I18n.trEn("Adım 2 / 3 • Şirket Hesap Bilgileri", "Step 2 / 3 • Company Details")
                : I18n.trEn("Adım 2 / 3 • Bireysel Hesap Bilgileri", "Step 2 / 3 • Personal Details"));
        stepBadge.getStyleClass().add(isCompany ? "pill-badge-purple" : "pill-badge-primary");
        topNav.getChildren().addAll(backBtn, spacer, stepBadge);

        VBox formCard = new VBox(14);
        formCard.getStyleClass().add("sg-card");
        formCard.setPadding(new Insets(22, 24, 22, 24));

        Label formTitle = new Label(isCompany
                ? I18n.trEn("Şirket Çalışma Alanı Oluştur", "Create Company Workspace")
                : I18n.trEn("Bireysel Hesabınızı Oluşturun", "Create Your Personal Account"));
        formTitle.getStyleClass().add("sg-title-lg");

        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(12);
        ColumnConstraints col1 = new ColumnConstraints();
        col1.setHgrow(Priority.ALWAYS);
        col1.setPercentWidth(50);
        ColumnConstraints col2 = new ColumnConstraints();
        col2.setHgrow(Priority.ALWAYS);
        col2.setPercentWidth(50);
        grid.getColumnConstraints().addAll(col1, col2);

        int row = 0;
        companyWorkspaceField = new TextField();
        companyWorkspaceField.setPromptText(I18n.trEn("Örn: Acme Teknoloji A.Ş.", "e.g. Acme Corp"));
        if (isCompany) {
            VBox compBox = createLabeledField(I18n.trEn("Şirket / Çalışma Alanı Adı *", "Company / Workspace Name *"), companyWorkspaceField);
            grid.add(compBox, 0, row++, 2, 1);
        }

        fullNameField = new TextField();
        fullNameField.setPromptText(isCompany ? I18n.trEn("Örn: Kaan Coşkun", "e.g. John Doe") : I18n.trEn("Adınız ve Soyadınız", "Your Full Name"));
        VBox nameBox = createLabeledField(isCompany
                ? I18n.trEn("Yönetici Adı Soyadı *", "Admin Full Name *")
                : I18n.trEn("Ad Soyad / Profil Adı *", "Full Name *"), fullNameField);
        grid.add(nameBox, 0, row++, 2, 1);

        emailField = new TextField();
        emailField.setPromptText(isCompany ? "admin@sirket.com" : "isim@mail.com");
        VBox emailBox = createLabeledField(isCompany
                ? I18n.trEn("Kurumsal E-posta Adresi *", "Work Email Address *")
                : I18n.trEn("E-posta Adresi *", "Email Address *"), emailField);
        grid.add(emailBox, 0, row++, 2, 1);

        passwordField = new PasswordField();
        passwordField.setPromptText(I18n.trEn("En az 8 karakter (Büyük/küçük harf, sayı, özel karakter)", "Min 8 chars (Upper, lower, digit, special)"));
        passwordConfirmField = new PasswordField();
        passwordConfirmField.setPromptText(I18n.trEn("Parolayı tekrar girin", "Repeat password"));

        grid.add(createLabeledField(I18n.trEn("Parola *", "Password *"), passwordField), 0, row);
        grid.add(createLabeledField(I18n.trEn("Parola Tekrar *", "Confirm Password *"), passwordConfirmField), 1, row++);

        defaultCurrencyCombo = new ComboBox<>();
        defaultCurrencyCombo.getItems().addAll(Currency.values());
        defaultCurrencyCombo.setValue(Currency.TRY);
        defaultCurrencyCombo.setMaxWidth(Double.MAX_VALUE);

        if (isCompany) {
            grid.add(createLabeledField(I18n.trEn("Varsayılan Para Birimi", "Default Currency"), defaultCurrencyCombo), 0, row++, 2, 1);
        }

        step2ErrorLabel = new Label();
        step2ErrorLabel.setStyle("-fx-text-fill: " + ThemePalette.toHex(ThemePalette.danger()) + "; -fx-font-weight: bold; -fx-font-size: 12px;");
        step2ErrorLabel.setVisible(false);
        step2ErrorLabel.setManaged(false);

        HBox footer = new HBox(12);
        footer.setAlignment(Pos.CENTER_RIGHT);
        Button nextBtn = new Button(I18n.trEn("Devam Et: Sözleşme Onayı", "Next: Legal Agreements"),
                FxIcons.chevronRight(15, Color.WHITE));
        nextBtn.setContentDisplay(ContentDisplay.RIGHT);
        nextBtn.getStyleClass().add("btn-primary");
        FxAnimations.attachButtonMicroInteraction(nextBtn);
        nextBtn.setOnAction(e -> validateStep2AndProceed());
        footer.getChildren().add(nextBtn);

        formCard.getChildren().addAll(formTitle, grid, step2ErrorLabel, footer);
        outer.getChildren().addAll(topNav, formCard);

        contentHolder.getChildren().setAll(outer);
        FxAnimations.playStepSlide(outer, forward);
        Platform.runLater(() -> (isCompany ? companyWorkspaceField : fullNameField).requestFocus());
    }

    private VBox createLabeledField(String labelText, Control field) {
        VBox box = new VBox(5);
        Label lbl = new Label(labelText);
        lbl.setStyle("-fx-font-weight: bold; -fx-font-size: 12px; -fx-text-fill: " + ThemePalette.toHex(ThemePalette.textSecondary()) + ";");
        box.getChildren().addAll(lbl, field);
        return box;
    }

    private void validateStep2AndProceed() {
        String fullName = fullNameField.getText().trim();
        String email = emailField.getText().trim();
        String pwd = passwordField.getText();
        String pwdConfirm = passwordConfirmField.getText();
        String compName = companyWorkspaceField.getText().trim();

        if (selectedAccountType == AccountType.COMPANY && compName.isBlank()) {
            showStep2Error(I18n.trEn("Lütfen şirket veya çalışma alanı adını girin.", "Please enter a company or workspace name."));
            return;
        }
        if (fullName.isBlank()) {
            showStep2Error(I18n.trEn("Lütfen adınızı girin.", "Please enter your name."));
            return;
        }
        if (email.isBlank() || !email.contains("@")) {
            showStep2Error(I18n.trEn("Lütfen geçerli bir e-posta adresi girin.", "Please enter a valid email address."));
            return;
        }
        if (!com.subguard.service.AccountSecurityService.isPasswordCompliant(pwd)) {
            showStep2Error(I18n.trEn(
                    "Parola en az 8 karakter olmalı; büyük harf, küçük harf, sayı ve özel karakter içermelidir.",
                    "Password must be at least 8 characters and include uppercase, lowercase, digit, and special character."
            ));
            return;
        }
        if (!pwd.equals(pwdConfirm)) {
            showStep2Error(I18n.trEn("Girilen parolalar birbiriyle eşleşmiyor.", "Passwords do not match."));
            return;
        }

        showWizardStep3();
    }

    private void showStep2Error(String msg) {
        step2ErrorLabel.setText(msg);
        step2ErrorLabel.setVisible(true);
        step2ErrorLabel.setManaged(true);
    }

    private void showWizardStep3() {
        this.currentViewStep = 3;
        VBox outer = new VBox(16);
        outer.setAlignment(Pos.CENTER);
        outer.setPadding(new Insets(18, 28, 22, 28));
        outer.setMaxWidth(680);

        HBox topNav = new HBox(12);
        topNav.setAlignment(Pos.CENTER_LEFT);
        Button backBtn = new Button(I18n.trEn("Bilgilere Dön", "Back to Details"),
                FxIcons.chevronLeft(15, ThemePalette.fxTextPrimary()));
        backBtn.getStyleClass().add("btn-secondary");
        FxAnimations.attachButtonMicroInteraction(backBtn);
        backBtn.setOnAction(e -> showWizardStep2(false));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label stepBadge = new Label(I18n.trEn("Adım 3 / 3 • Sözleşmeler ve Onay", "Step 3 / 3 • Agreements & Consent"));
        stepBadge.getStyleClass().add("pill-badge-primary");
        topNav.getChildren().addAll(backBtn, spacer, stepBadge);

        VBox card = new VBox(14);
        card.getStyleClass().add("sg-card");
        card.setPadding(new Insets(20, 24, 20, 24));

        Label title = new Label(I18n.trEn("Kullanım Koşulları ve Gizlilik Onayı", "Terms of Use & Privacy Consent"));
        title.getStyleClass().add("sg-title-lg");

        Label sub = new Label(I18n.trEn(
                "Hesabınızı oluşturmadan önce ilgili sözleşmeleri inceleyip zorunlu onay kutularını işaretleyin.",
                "Please review the agreements and check the mandatory boxes before creating your account."
        ));
        sub.getStyleClass().add("sg-subtitle");
        sub.setWrapText(true);

        termsCheckBox = new CheckBox();
        privacyCheckBox = new CheckBox();
        companyTermsCheckBox = new CheckBox();
        optionalUpdatesCheckBox = new CheckBox();

        VBox agreementsList = new VBox(10);
        agreementsList.getChildren().add(createAgreementRow(LegalContractService.getTermsOfUse(), termsCheckBox));
        agreementsList.getChildren().add(createAgreementRow(LegalContractService.getPrivacyPolicy(), privacyCheckBox));
        if (selectedAccountType == AccountType.COMPANY) {
            agreementsList.getChildren().add(createAgreementRow(LegalContractService.getCompanyWorkspaceTerms(), companyTermsCheckBox));
        }
        agreementsList.getChildren().add(createAgreementRow(LegalContractService.getOptionalNoticeConsent(), optionalUpdatesCheckBox));

        step3ErrorLabel = new Label();
        step3ErrorLabel.setStyle("-fx-text-fill: " + ThemePalette.toHex(ThemePalette.danger()) + "; -fx-font-weight: bold; -fx-font-size: 12px;");
        step3ErrorLabel.setVisible(false);
        step3ErrorLabel.setManaged(false);

        createAccountBtn = new Button(I18n.trEn("Hesabı Oluştur ve Başla", "Create Account & Start"),
                FxIcons.check(16, Color.WHITE));
        createAccountBtn.getStyleClass().add("btn-primary");
        FxAnimations.attachButtonMicroInteraction(createAccountBtn);
        createAccountBtn.setOnAction(e -> completeRegistration());

        updateCreateButtonState();

        HBox footer = new HBox(12);
        footer.setAlignment(Pos.CENTER_RIGHT);
        footer.getChildren().add(createAccountBtn);

        card.getChildren().addAll(title, sub, agreementsList, step3ErrorLabel, footer);
        outer.getChildren().addAll(topNav, card);

        contentHolder.getChildren().setAll(outer);
        FxAnimations.playStepSlide(outer, true);
    }

    private HBox createAgreementRow(ContractDocument doc, CheckBox checkBox) {
        HBox row = new HBox(12);
        row.getStyleClass().add("sg-card-elevated");
        row.setPadding(new Insets(12, 16, 12, 16));
        row.setAlignment(Pos.CENTER_LEFT);

        checkBox.setText(doc.title() + (doc.mandatory()
                ? I18n.trEn(" (Zorunlu)", " (Mandatory)")
                : I18n.trEn(" (İsteğe Bağlı)", " (Optional)")));
        checkBox.setWrapText(true);
        checkBox.setStyle("-fx-font-weight: bold;");
        checkBox.selectedProperty().addListener((obs, oldV, newV) -> updateCreateButtonState());

        VBox textCol = new VBox(3);
        Label sumLbl = new Label(doc.shortSummary());
        sumLbl.getStyleClass().add("sg-muted");
        sumLbl.setWrapText(true);
        textCol.getChildren().addAll(checkBox, sumLbl);
        HBox.setHgrow(textCol, Priority.ALWAYS);

        Button readBtn = new Button(I18n.trEn("Metni Oku", "Read Full Text"));
        readBtn.getStyleClass().add("btn-tinted-primary");
        readBtn.setMinWidth(Region.USE_PREF_SIZE);
        FxAnimations.attachButtonMicroInteraction(readBtn);
        readBtn.setOnAction(e -> ContractViewerDialog.showFx(stage, doc, null, () -> {
            checkBox.setSelected(true);
            updateCreateButtonState();
        }));

        row.getChildren().addAll(textCol, readBtn);
        return row;
    }

    private void updateCreateButtonState() {
        if (createAccountBtn == null) return;
        boolean ok = termsCheckBox.isSelected() && privacyCheckBox.isSelected();
        if (selectedAccountType == AccountType.COMPANY) {
            ok = ok && companyTermsCheckBox.isSelected();
        }
        createAccountBtn.setDisable(!ok);
    }

    private void completeRegistration() {
        try {
            List<AgreementAcceptance> acceptances = new ArrayList<>();
            acceptances.add(new AgreementAcceptance(null, LegalContractService.TERMS_OF_USE, LegalContractService.CURRENT_VERSION, termsCheckBox.isSelected()));
            acceptances.add(new AgreementAcceptance(null, LegalContractService.PRIVACY_POLICY, LegalContractService.CURRENT_VERSION, privacyCheckBox.isSelected()));
            if (selectedAccountType == AccountType.COMPANY) {
                acceptances.add(new AgreementAcceptance(null, LegalContractService.COMPANY_WORKSPACE_TERMS, LegalContractService.CURRENT_VERSION, companyTermsCheckBox.isSelected()));
            }
            acceptances.add(new AgreementAcceptance(null, LegalContractService.OPTIONAL_PRODUCT_UPDATES, LegalContractService.CURRENT_VERSION, optionalUpdatesCheckBox.isSelected()));

            String fullName = fullNameField.getText().trim();
            String email = emailField.getText().trim();
            String pwd = passwordField.getText();
            String workspaceName = selectedAccountType == AccountType.COMPANY
                    ? companyWorkspaceField.getText().trim()
                    : fullName + " — " + I18n.trEn("Bireysel", "Personal");
            Currency curr = defaultCurrencyCombo != null && defaultCurrencyCombo.getValue() != null
                    ? defaultCurrencyCombo.getValue()
                    : Currency.TRY;

            UserAccount created = accountRepository.registerAccount(
                    selectedAccountType,
                    fullName,
                    email,
                    pwd,
                    workspaceName,
                    curr.name(),
                    "Europe/Istanbul",
                    acceptances
            );

            AppConfigManager.getInstance().setActiveAccountId(created.getId());
            if (stage != null) {
                stage.hide();
                stage.close();
            }
            closeAllWelcomeStages();
            if (onAuthenticated != null) {
                Platform.runLater(() -> onAuthenticated.accept(created));
            }
        } catch (Exception ex) {
            step3ErrorLabel.setText(ex.getMessage());
            step3ErrorLabel.setVisible(true);
            step3ErrorLabel.setManaged(true);
        }
    }
}
