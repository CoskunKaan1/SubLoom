package com.subguard.ui;

import com.subguard.model.AccountType;
import com.subguard.util.I18n;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * SubLoom 5 Adımlı İnteraktif Başlangıç Rehberi (JavaFX Modal).
 * Kişisel Kullanım ve Şirket Yönetimi modları için özelleştirilmiş adım adım rehber sunar.
 */
public class TutorialDialog {

    private record TutorialStep(
            String stepBadge,
            String headline,
            String description,
            String tipText,
            String actionButtonLabel,
            Runnable actionCallback
    ) {}

    public static void showFx(javafx.stage.Window owner,
                              AccountType accountType,
                              Runnable onOpenAddSubscriptionAction,
                              Runnable onNavigateRemindersAction,
                              Consumer<Boolean> onCompleted) {
        Stage stage = new Stage();
        if (owner != null && owner.isShowing()) {
            stage.initOwner(owner);
            stage.initModality(Modality.WINDOW_MODAL);
        } else {
            stage.initModality(Modality.APPLICATION_MODAL);
        }
        stage.setTitle("SubLoom — " + I18n.trEn("Başlangıç Rehberi", "Quick Start Guide"));
        stage.setMinWidth(640);
        stage.setMinHeight(460);

        java.util.concurrent.atomic.AtomicReference<Runnable> pendingAction = new java.util.concurrent.atomic.AtomicReference<>(null);

        VBox root = createInteractiveGuideBox(
                accountType,
                onOpenAddSubscriptionAction != null ? () -> {
                    pendingAction.set(onOpenAddSubscriptionAction);
                    stage.close();
                } : null,
                onNavigateRemindersAction != null ? () -> {
                    pendingAction.set(onNavigateRemindersAction);
                    stage.close();
                } : null,
                true,
                stage::close
        );
        root.getStyleClass().add("root-pane");
        root.setPadding(new Insets(20, 24, 20, 24));

        Scene scene = new Scene(root, 660, 470);
        ThemePalette.applyFxTheme(scene);
        stage.setScene(scene);
        if (onCompleted != null) {
            onCompleted.accept(true);
        }
        stage.showAndWait();

        Runnable next = pendingAction.get();
        if (next != null) {
            javafx.application.Platform.runLater(next);
        }
    }

    /**
     * Ayarlar > Rehber ve Hesap sekmesi içinde doğrudan görüntülenen gömülü interaktif rehber bileşeni.
     */
    public static VBox createEmbeddedGuidePane(AccountType accountType,
                                               Runnable onOpenAddSubscriptionAction,
                                               Runnable onNavigateRemindersAction,
                                               Runnable onOpenPopupTutorial) {
        return createInteractiveGuideBox(
                accountType,
                onOpenAddSubscriptionAction,
                onNavigateRemindersAction,
                false,
                onOpenPopupTutorial
        );
    }

    private static VBox createInteractiveGuideBox(AccountType accountType,
                                                  Runnable onOpenAddSubscriptionAction,
                                                  Runnable onNavigateRemindersAction,
                                                  boolean isStandaloneModal,
                                                  Runnable onFinishOrPopupAction) {
        List<TutorialStep> steps = buildSteps(accountType, onOpenAddSubscriptionAction, onNavigateRemindersAction);
        int[] currentIndex = {0};

        Label lblBadge = new Label();
        lblBadge.getStyleClass().add(accountType == AccountType.COMPANY ? "pill-badge-purple" : "pill-badge-primary");
        lblBadge.setMinWidth(Region.USE_PREF_SIZE);

        ProgressBar progressBar = new ProgressBar(0.2);
        progressBar.setPrefWidth(160);
        progressBar.setPrefHeight(8);

        HBox topRow = new HBox(12);
        topRow.setAlignment(Pos.CENTER_LEFT);
        Region topSpacer = new Region();
        HBox.setHgrow(topSpacer, Priority.ALWAYS);
        topRow.getChildren().addAll(lblBadge, topSpacer, progressBar);

        VBox contentCard = new VBox(12);
        contentCard.getStyleClass().add(isStandaloneModal ? "sg-card" : "elevated-card");
        contentCard.setPadding(new Insets(18, 20, 18, 20));
        VBox.setVgrow(contentCard, Priority.ALWAYS);

        Label lblHeadline = new Label();
        lblHeadline.getStyleClass().add("sg-title-md");
        lblHeadline.setStyle("-fx-font-size: 16.5px; -fx-font-weight: bold;");
        lblHeadline.setWrapText(true);
        lblHeadline.setMaxWidth(Double.MAX_VALUE);
        lblHeadline.setMinHeight(Region.USE_PREF_SIZE);

        Label lblBody = new Label();
        lblBody.getStyleClass().add("sg-subtitle");
        lblBody.setStyle("-fx-font-size: 13px;");
        lblBody.setWrapText(true);
        lblBody.setMaxWidth(Double.MAX_VALUE);
        lblBody.setMinHeight(Region.USE_PREF_SIZE);

        HBox tipBox = new HBox(10);
        tipBox.getStyleClass().add("sg-card-elevated");
        tipBox.setPadding(new Insets(10, 14, 10, 14));
        tipBox.setAlignment(Pos.CENTER_LEFT);
        Label lblTip = new Label();
        lblTip.setWrapText(true);
        lblTip.setMaxWidth(Double.MAX_VALUE);
        lblTip.setMinHeight(Region.USE_PREF_SIZE);
        HBox.setHgrow(lblTip, Priority.ALWAYS);
        lblTip.setStyle("-fx-font-weight: bold; -fx-font-size: 12px; -fx-text-fill: " + ThemePalette.toHex(ThemePalette.primary()) + ";");
        tipBox.getChildren().addAll(FxIcons.sparkles(16, ThemePalette.fxPrimary()), lblTip);

        Button btnInlineAction = new Button();
        btnInlineAction.getStyleClass().add("btn-tinted-primary");
        btnInlineAction.setMinWidth(Region.USE_PREF_SIZE);
        FxAnimations.attachButtonMicroInteraction(btnInlineAction);

        contentCard.getChildren().addAll(lblHeadline, lblBody, btnInlineAction, tipBox);

        // Alt Navigasyon
        Button btnLeft = new Button(
                isStandaloneModal
                        ? I18n.trEn("Atla", "Skip")
                        : I18n.trEn("Ayrı Pencerede Aç", "Open in Popup Window"),
                isStandaloneModal ? null : FxIcons.sparkles(14, ThemePalette.fxPrimary())
        );
        btnLeft.getStyleClass().add(isStandaloneModal ? "btn-ghost" : "btn-secondary");
        btnLeft.setMinWidth(Region.USE_PREF_SIZE);
        btnLeft.setOnAction(e -> {
            if (onFinishOrPopupAction != null) onFinishOrPopupAction.run();
        });

        Button btnPrev = new Button(I18n.trEn("Önceki", "Previous"), FxIcons.chevronLeft(15, ThemePalette.fxTextPrimary()));
        btnPrev.getStyleClass().add("btn-secondary");
        btnPrev.setMinWidth(Region.USE_PREF_SIZE);

        Button btnNext = new Button();
        btnNext.getStyleClass().add("btn-primary");
        btnNext.setMinWidth(Region.USE_PREF_SIZE);

        FxAnimations.attachButtonMicroInteraction(btnPrev);
        FxAnimations.attachButtonMicroInteraction(btnNext);

        Region bottomSpacer = new Region();
        HBox.setHgrow(bottomSpacer, Priority.ALWAYS);

        HBox bottomBar = new HBox(10, btnLeft, bottomSpacer, btnPrev, btnNext);
        bottomBar.setAlignment(Pos.CENTER_LEFT);

        Runnable renderStep = () -> {
            int idx = currentIndex[0];
            TutorialStep step = steps.get(idx);
            lblBadge.setText(step.stepBadge());
            progressBar.setProgress((idx + 1) / (double) steps.size());
            lblHeadline.setText(step.headline());
            lblBody.setText(step.description());
            lblTip.setText(step.tipText());

            if (step.actionButtonLabel() != null && step.actionCallback() != null) {
                btnInlineAction.setText(step.actionButtonLabel());
                btnInlineAction.setVisible(true);
                btnInlineAction.setManaged(true);
                btnInlineAction.setOnAction(ev -> step.actionCallback().run());
            } else {
                btnInlineAction.setVisible(false);
                btnInlineAction.setManaged(false);
            }

            btnPrev.setDisable(idx == 0);
            if (idx == steps.size() - 1) {
                if (isStandaloneModal) {
                    btnNext.setText(I18n.trEn("Rehberi Tamamla", "Finish Guide"));
                    btnNext.setGraphic(FxIcons.check(15, Color.WHITE));
                    btnNext.setContentDisplay(ContentDisplay.LEFT);
                } else {
                    btnNext.setText(I18n.trEn("Başa Dön", "Restart Steps"));
                    btnNext.setGraphic(FxIcons.refresh(14, Color.WHITE));
                    btnNext.setContentDisplay(ContentDisplay.LEFT);
                }
            } else {
                btnNext.setText(I18n.trEn("Sonraki", "Next"));
                btnNext.setGraphic(FxIcons.chevronRight(15, Color.WHITE));
                btnNext.setContentDisplay(ContentDisplay.RIGHT);
            }
        };

        btnPrev.setOnAction(e -> {
            if (currentIndex[0] > 0) {
                currentIndex[0]--;
                renderStep.run();
                FxAnimations.playStepSlide(contentCard, false);
            }
        });

        btnNext.setOnAction(e -> {
            if (currentIndex[0] < steps.size() - 1) {
                currentIndex[0]++;
                renderStep.run();
                FxAnimations.playStepSlide(contentCard, true);
            } else {
                if (isStandaloneModal) {
                    if (onFinishOrPopupAction != null) onFinishOrPopupAction.run();
                } else {
                    currentIndex[0] = 0;
                    renderStep.run();
                    FxAnimations.playStepSlide(contentCard, false);
                }
            }
        });

        renderStep.run();

        return new VBox(12, topRow, contentCard, bottomBar);
    }

    private static List<TutorialStep> buildSteps(AccountType type,
                                                 Runnable onOpenAddSubscriptionAction,
                                                 Runnable onNavigateRemindersAction) {
        List<TutorialStep> list = new ArrayList<>();
        if (type == AccountType.PERSONAL) {
            list.add(new TutorialStep(
                    I18n.trEn("Adım 1 / 5 • SubLoom'a Hoş Geldiniz", "Step 1 / 5 • Welcome to SubLoom"),
                    I18n.trEn("Tüm abonelikleriniz ve harcamalarınız tek bir sade ekranda.", "All your subscriptions and spending on one clean screen."),
                    I18n.trEn(
                            "Bireysel Kullanım planı; Netflix, Spotify, iCloud, YouTube gibi aboneliklerinizi karmaşık tablolar veya "
                                    + "bütçe limiti stresi olmadan doğrudan ilk açılan ekranda takip etmeniz için tasarlandı.",
                            "The Personal plan is designed so you can track Netflix, Spotify, iCloud, and YouTube directly on the opening screen without complex tables or budget clutter."
                    ),
                    I18n.trEn("İpucu: İlk açılan 'Aboneliklerim' ekranında hem harcama özetinizi hem de tüm aboneliklerinizi bir arada görürsünüz.",
                            "Tip: On the opening 'My Subscriptions' screen, you see both your spending summary and your full subscription list together."),
                    null, null
            ));
            list.add(new TutorialStep(
                    I18n.trEn("Adım 2 / 5 • İlk Aboneliğinizi Ekleyin", "Step 2 / 5 • Add Your First Subscription"),
                    I18n.trEn("Saniyeler içinde yeni abonelik ekleyin veya ekstrenizi tarayın.", "Add a subscription in seconds or scan your statement."),
                    I18n.trEn(
                            "Sağ üstteki '+ Abonelik Ekle' butonuyla 4 adımlı sihirbazı açabilir ve 20+ hazır şablondan birini seçebilirsiniz. "
                                    + "Dilerseniz 'Fatura & Ekstre Tara' ile PDF/CSV ekstrelerinizden abonelikleri otomatik yakalayabilirsiniz.",
                            "Click '+ Add Subscription' at the top right to open the 4-step wizard with 20+ presets, or use 'Scan Invoices & Statements' for PDF/CSV detection."
                    ),
                    I18n.trEn("Yabancı para birimli abonelikleriniz TCMB kurlarıyla otomatik olarak TL'ye çevrilir.",
                            "Foreign currency subscriptions are automatically converted using live TCMB exchange rates."),
                    I18n.trEn("+ Abonelik Ekleme Sihirbazını Dene", "+ Try the Add Subscription Wizard"),
                    onOpenAddSubscriptionAction
            ));
            list.add(new TutorialStep(
                    I18n.trEn("Adım 3 / 5 • Otomatik Ödeme Günü Hesabı", "Step 3 / 5 • Automatic Billing Date Tracking"),
                    I18n.trEn("Sıradaki ödeme gününüz otomatik takip edilir.", "Your next billing date is tracked automatically."),
                    I18n.trEn(
                            "Her abonelik kartının üzerinde bir sonraki tahsilat tarihi ve kaç gün kaldığı renkli rozetlerle gösterilir.",
                            "Each subscription card displays the next billing date and remaining days with color-coded urgency badges."
                    ),
                    I18n.trEn("Ödemesine 3 günden az kalan abonelikler kırmızı, 7 günden az kalanlar kehribar rengiyle vurgulanır.",
                            "Subscriptions due within 3 days are highlighted in rose red, and those within 7 days in amber."),
                    null, null
            ));
            list.add(new TutorialStep(
                    I18n.trEn("Adım 4 / 5 • İptal Planı ve Hatırlatıcı", "Step 4 / 5 • Cancellation Reminders"),
                    I18n.trEn("Yenilenmeden önce iptal etmek istediğiniz abonelikleri kaçırmayın.", "Never miss a subscription you want to cancel before renewal."),
                    I18n.trEn(
                            "Bir abonelik kartındaki 'Hatırlatıcı' butonuna tıklayarak yenileme öncesinde uyarı kurabilir ve "
                                    + "sağlayıcının resmi iptal sayfasına doğrudan gidebilirsiniz.",
                            "Click the 'Reminder' button on any subscription card to set a pre-renewal alert and open the provider's official cancellation page."
                    ),
                    I18n.trEn("Hatırlatıcı kurmak aboneliği otomatik iptal etmez; ücret çekilmeden önce sizi uyarır.",
                            "Setting a reminder alerts you before you are charged."),
                    I18n.trEn("Ödemeler ve Hatırlatıcılar Ekranını Gör", "View Payments & Reminders"),
                    onNavigateRemindersAction
            ));
            list.add(new TutorialStep(
                    I18n.trEn("Adım 5 / 5 • Ayarlar ve Döviz Kurları", "Step 5 / 5 • Settings & FX Rates"),
                    I18n.trEn("Tema, dil, döviz kurları ve yedekleme Ayarlar'da.", "Theme, language, FX rates, and backups live in Settings."),
                    I18n.trEn(
                            "Arayüzün sade kalması için TCMB döviz kurları ve CSV/JSON yedekleme araçları sol menüdeki 'Ayarlar' penceresinde toplanmıştır.",
                            "To keep your workspace clean, TCMB exchange rates and CSV/JSON backup tools are neatly organized inside Settings."
                    ),
                    I18n.trEn("Bu rehberi dilediğiniz zaman Ayarlar > Rehber ve Hesap sekmesinden tekrar açabilirsiniz.",
                            "You can restart this guide anytime from Settings > Guide & Account."),
                    null, null
            ));
        } else {
            list.add(new TutorialStep(
                    I18n.trEn("Adım 1 / 5 • Şirket Çalışma Alanı", "Step 1 / 5 • Company Workspace"),
                    I18n.trEn("SubLoom Kurumsal Çalışma Alanına Hoş Geldiniz.", "Welcome to your SubLoom Company Workspace."),
                    I18n.trEn(
                            "Şirket Yönetimi; kurumsal yazılım aboneliklerinizi, lisans koltuk (seat) kapasitenizi, "
                                    + "departman maliyetlerinizi ve sözleşme yenilemelerinizi tek merkezden yönetmenizi sağlar.",
                            "Company Management helps you track corporate software subscriptions, license seat capacity, department costs, and renewals."
                    ),
                    I18n.trEn("Tüm kurumsal verileriniz bireysel hesaplardan tamamen izole olarak saklanır.",
                            "All company workspace data is strictly isolated from personal accounts."),
                    null, null
            ));
            list.add(new TutorialStep(
                    I18n.trEn("Adım 2 / 5 • Kurumsal Abonelik ve Lisans Ekleme", "Step 2 / 5 • Add Corporate Subscriptions"),
                    I18n.trEn("Yazılım lisanslarınızı ve koltuk adetlerinizi kaydedin.", "Register your software licenses and seat counts."),
                    I18n.trEn(
                            "'+ Abonelik Ekle' butonuyla veya 'Fatura & Ekstre Tara' ile kurumsal kredi kartı ekstrenizi (CSV/PDF) tarayarak abonelikleri ekleyebilirsiniz.",
                            "Use '+ Add Subscription' or scan corporate card statements (CSV/PDF) with 'Scan Invoices & Statements'."
                    ),
                    I18n.trEn("JetBrains, GitHub, Figma, Adobe, OpenAI gibi kurumsal şablonlar hazır gelir.",
                            "Presets for JetBrains, GitHub, Figma, Adobe, and OpenAI are built in."),
                    I18n.trEn("+ Şirket Aboneliği Ekleme Sihirbazını Dene", "+ Try Company Subscription Wizard"),
                    onOpenAddSubscriptionAction
            ));
            list.add(new TutorialStep(
                    I18n.trEn("Adım 3 / 5 • Lisans Doluluk ve Atıl Kapasite", "Step 3 / 5 • License Seat Utilization"),
                    I18n.trEn("Atıl lisans koltuklarını tespit edin.", "Identify unused license seats."),
                    I18n.trEn(
                            "'Lisanslar ve Kullanımlar' ekranında her aboneliğin toplam ve kullanılan koltuk sayılarını, doluluk oranlarını ve departman dağılımını izleyebilirsiniz.",
                            "In 'Licenses & Usage', monitor total vs. used seats, utilization rates, and department cost distribution."
                    ),
                    I18n.trEn("Boşta kalan koltuklar otomatik hesaplanarak tasarruf fırsatı olarak vurgulanır.",
                            "Unassigned seats are automatically highlighted for cost optimization."),
                    null, null
            ));
            list.add(new TutorialStep(
                    I18n.trEn("Adım 4 / 5 • Maliyetler ve Kur Riski", "Step 4 / 5 • Costs & FX Exposure"),
                    I18n.trEn("Döviz maruziyetini ve kategori kırılımını analiz edin.", "Analyze foreign currency exposure and category breakdown."),
                    I18n.trEn(
                            "'Maliyetler ve Raporlar' ekranında kategori pasta grafiğini, en yüksek 5 kurumsal gideri ve döviz bazlı bütçe dağılımını inceleyebilirsiniz.",
                            "In 'Costs & Reports', inspect the category donut chart, top 5 expenses, and currency exposure."
                    ),
                    I18n.trEn("CSV ve JSON raporlarıyla verilerinizi muhasebe sistemlerine aktarabilirsiniz.",
                            "Export your data to CSV or JSON reports anytime."),
                    null, null
            ));
            list.add(new TutorialStep(
                    I18n.trEn("Adım 5 / 5 • Yenileme ve İptal Takvimi", "Step 5 / 5 • Renewal & Cancellation Calendar"),
                    I18n.trEn("Yıllık sözleşme yenilemelerini önceden planlayın.", "Plan annual contract renewals ahead of time."),
                    I18n.trEn(
                            "'Yenilemeler ve Hatırlatıcılar' ekranında 30 günlük tahsilat takvimini ve yıllık plana geçişteki %17 tasarruf önerilerini görebilirsiniz.",
                            "In 'Renewals & Reminders', view the 30-day billing calendar and annual plan savings recommendations."
                    ),
                    I18n.trEn("Bu rehberi Ayarlar penceresinden istediğiniz zaman yeniden başlatabilirsiniz.",
                            "You can restart this guide anytime from Settings."),
                    onNavigateRemindersAction != null ? I18n.trEn("Yenilemeler Ekranına Git", "Go to Renewals View") : null,
                    onNavigateRemindersAction
            ));
        }
        return list;
    }
}
