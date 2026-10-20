package com.subguard.ui;

import javafx.animation.*;
import javafx.scene.Node;
import javafx.scene.control.ButtonBase;
import javafx.util.Duration;

/**
 * SubLoom JavaFX Animasyon ve Mikro-Etkileşim Motoru.
 * Sayfa geçişleri, sihirbaz adım kaydırmaları, Ubuntu tarzı kart açılmaları ve
 * buton/kart hover-press efektlerini pürüzsüz 60 FPS akıcılıkla çalıştırır.
 */
public final class FxAnimations {

    private FxAnimations() {
    }

    /**
     * Sayfa veya içerik değişiminde yumuşak Fade + yukarı doğru hafif Slide animasyonu oynatır.
     */
    public static void playPageTransition(Node node) {
        if (node == null) return;
        if (node.getScene() == null || node.getScene().getWindow() == null || !node.getScene().getWindow().isShowing()) {
            node.setOpacity(1.0);
            node.setTranslateY(0.0);
            return;
        }
        node.setOpacity(0.15);
        node.setTranslateY(8.0);

        FadeTransition fade = new FadeTransition(Duration.millis(180), node);
        fade.setFromValue(0.15);
        fade.setToValue(1.0);
        fade.setInterpolator(Interpolator.EASE_OUT);

        TranslateTransition slide = new TranslateTransition(Duration.millis(180), node);
        slide.setFromY(8.0);
        slide.setToY(0.0);
        slide.setInterpolator(Interpolator.EASE_OUT);

        ParallelTransition pt = new ParallelTransition(fade, slide);
        pt.setOnFinished(e -> {
            node.setOpacity(1.0);
            node.setTranslateY(0.0);
        });
        pt.play();
    }

    /**
     * Sihirbaz (Wizard) adımları arasında sağdan/soldan kayarak geçiş animasyonu oynatır.
     */
    public static void playStepSlide(Node node, boolean forward) {
        if (node == null) return;
        if (node.getScene() == null || node.getScene().getWindow() == null || !node.getScene().getWindow().isShowing()) {
            node.setOpacity(1.0);
            node.setTranslateX(0.0);
            return;
        }
        double startX = forward ? 18.0 : -18.0;
        node.setOpacity(0.2);
        node.setTranslateX(startX);

        FadeTransition fade = new FadeTransition(Duration.millis(170), node);
        fade.setFromValue(0.2);
        fade.setToValue(1.0);
        fade.setInterpolator(Interpolator.EASE_OUT);

        TranslateTransition slide = new TranslateTransition(Duration.millis(170), node);
        slide.setFromX(startX);
        slide.setToX(0.0);
        slide.setInterpolator(Interpolator.EASE_OUT);

        ParallelTransition pt = new ParallelTransition(fade, slide);
        pt.setOnFinished(e -> {
            node.setOpacity(1.0);
            node.setTranslateX(0.0);
        });
        pt.play();
    }

    /**
     * Ubuntu tarzı giriş kartlarında şifre kutusu açılırken yumuşak genişleme/belirme animasyonu oynatır.
     */
    public static void playExpandReveal(Node node) {
        if (node == null) return;
        if (node.getScene() == null || node.getScene().getWindow() == null || !node.getScene().getWindow().isShowing()) {
            node.setOpacity(1.0);
            node.setTranslateY(0.0);
            return;
        }
        node.setOpacity(0.2);
        node.setTranslateY(-5.0);

        FadeTransition fade = new FadeTransition(Duration.millis(150), node);
        fade.setFromValue(0.2);
        fade.setToValue(1.0);
        fade.setInterpolator(Interpolator.EASE_OUT);

        TranslateTransition slide = new TranslateTransition(Duration.millis(150), node);
        slide.setFromY(-5.0);
        slide.setToY(0.0);
        slide.setInterpolator(Interpolator.EASE_OUT);

        ParallelTransition pt = new ParallelTransition(fade, slide);
        pt.setOnFinished(e -> {
            node.setOpacity(1.0);
            node.setTranslateY(0.0);
        });
        pt.play();
    }

    /**
     * Butonlara fare ile basıldığında (pressed) mikro ölçeklenme ve hover geçişi ekler.
     */
    public static void attachButtonMicroInteraction(ButtonBase button) {
        if (button == null) return;
        button.setOnMousePressed(e -> {
            ScaleTransition st = new ScaleTransition(Duration.millis(90), button);
            st.setToX(0.97);
            st.setToY(0.97);
            st.setInterpolator(Interpolator.EASE_OUT);
            st.play();
        });
        button.setOnMouseReleased(e -> {
            ScaleTransition st = new ScaleTransition(Duration.millis(120), button);
            st.setToX(1.0);
            st.setToY(1.0);
            st.setInterpolator(Interpolator.EASE_OUT);
            st.play();
        });
    }

    /**
     * Kartlara üzerine gelindiğinde (hover) hafif yukarı kalkma (lift) efekti ekler.
     */
    public static void attachCardHoverLift(Node card) {
        if (card == null) return;
        card.setOnMouseEntered(e -> {
            TranslateTransition tt = new TranslateTransition(Duration.millis(140), card);
            tt.setToY(-2.0);
            tt.setInterpolator(Interpolator.EASE_OUT);
            tt.play();
        });
        card.setOnMouseExited(e -> {
            TranslateTransition tt = new TranslateTransition(Duration.millis(140), card);
            tt.setToY(0.0);
            tt.setInterpolator(Interpolator.EASE_OUT);
            tt.play();
        });
    }

    /**
     * Sol menü (Sidebar) navigasyon butonlarına akıcı hover kayması ve ikon renk geçişi ekler.
     */
    public static void attachSidebarNavHover(javafx.scene.control.Button navBtn) {
        if (navBtn == null) return;
        navBtn.setOnMouseEntered(e -> {
            boolean isActive = navBtn.getStyleClass().contains("nav-button-active")
                    || navBtn.getStyleClass().contains("nav-btn-active");
            TranslateTransition tt = new TranslateTransition(Duration.millis(130), navBtn);
            tt.setToX(isActive ? 0.0 : 3.0);
            tt.setInterpolator(Interpolator.EASE_OUT);
            tt.play();

            Object svg = navBtn.getProperties().get("svgPath");
            if (svg instanceof String path) {
                navBtn.setGraphic(FxIcons.svg(path, 16,
                        isActive ? javafx.scene.paint.Color.WHITE : ThemePalette.fxPrimary()));
            }
        });
        navBtn.setOnMouseExited(e -> {
            boolean isActive = navBtn.getStyleClass().contains("nav-button-active")
                    || navBtn.getStyleClass().contains("nav-btn-active");
            TranslateTransition tt = new TranslateTransition(Duration.millis(130), navBtn);
            tt.setToX(0.0);
            tt.setInterpolator(Interpolator.EASE_OUT);
            tt.play();

            Object svg = navBtn.getProperties().get("svgPath");
            if (svg instanceof String path) {
                navBtn.setGraphic(FxIcons.svg(path, 16,
                        isActive ? javafx.scene.paint.Color.WHITE : ThemePalette.fxTextSecondary()));
            }
        });
    }
}
