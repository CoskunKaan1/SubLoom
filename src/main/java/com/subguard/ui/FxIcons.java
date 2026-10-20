package com.subguard.ui;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

/**
 * SubLoom Vektörel SVG İkon Kütüphanesi (Lucide / Feather tasarım sisteminden uyarlanmış keskin vektörler).
 * Hiçbir emoji veya bozuk Unicode sembol kullanmadan her çözünürlükte net ikonlar üretir.
 */
public final class FxIcons {

    public static final String Sparkles = "M12 3l1.9 5.8a2 2 0 0 0 1.3 1.3L21 12l-5.8 1.9a2 2 0 0 0-1.3 1.3L12 21l-1.9-5.8a2 2 0 0 0-1.3-1.3L3 12l5.8-1.9a2 2 0 0 0 1.3-1.3L12 3z";
    public static final String Globe = "M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20z M2 12h20 M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z";
    public static final String Currency = "M12 1v22 M17 5H9.5a3.5 3.5 0 0 0 0 7h5a3.5 3.5 0 0 1 0 7H6";
    public static final String Download = "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4 M7 10l5 5 5-5 M12 15V3";
    public static final String Folder = "M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z";
    public static final String Shield = "M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z";
    public static final String User = "M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2 M12 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8z";
    public static final String Users = "M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2 M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8z M23 21v-2a4 4 0 0 0-3-3.87 M16 3.13a4 4 0 0 1 0 7.75";
    public static final String Refresh = "M23 4v6h-6 M1 20v-6h6 M3.51 9a9 9 0 0 1 14.85-3.36L23 10 M1 14l4.64 4.36A9 9 0 0 0 20.49 15";
    public static final String Logout = "M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4 M16 17l5-5-5-5 M21 12H9";
    public static final String Trash = "M3 6h18 M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2 M10 11v6 M14 11v6";
    public static final String Bell = "M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9 M13.73 21a2 2 0 0 1-3.46 0";
    public static final String Wallet = "M2 5h20a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H2a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z M0 10h24";
    public static final String ChartPie = "M21.21 15.89A10 10 0 1 1 8 2.83 M22 12A10 10 0 0 0 12 2v10z";
    public static final String Calendar = "M3 4h18a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z M16 2v4 M8 2v4 M1 10h22";
    public static final String SearchScan = "M3 7V5a2 2 0 0 1 2-2h2 M17 3h2a2 2 0 0 1 2 2v2 M21 17v2a2 2 0 0 1-2 2h-2 M7 21H5a2 2 0 0 1-2-2v-2 M7 12h10";
    public static final String CreditCard = "M2 5h20a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H2a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z M0 10h24";
    public static final String Dashboard = "M3 3h7v7H3z M14 3h7v7h-7z M14 14h7v7h-7z M3 14h7v7H3z";
    public static final String Settings = "M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z";
    public static final String Plus = "M12 5v14 M5 12h14";

    private FxIcons() {
    }

    public static Node svg(String pathData, double size, Color color) {
        return svgStroke(pathData, size, color, 2.0);
    }

    public static StackPane createBrandBadge(double size) {
        Rectangle bg = new Rectangle(size, size);
        bg.setArcWidth(12);
        bg.setArcHeight(12);
        bg.setFill(ThemePalette.fxPrimary());

        Node icon = layersLogo(size * 0.56, Color.WHITE);
        StackPane badge = new StackPane(bg, icon);
        badge.setPrefSize(size, size);
        badge.setMinSize(size, size);
        badge.setMaxSize(size, size);
        return badge;
    }

    public static StackPane createAvatarBadge(String initials, double size, Color accentColor) {
        Rectangle bg = new Rectangle(size, size);
        bg.setArcWidth(size * 0.35);
        bg.setArcHeight(size * 0.35);
        bg.setFill(Color.color(accentColor.getRed(), accentColor.getGreen(), accentColor.getBlue(), 0.18));
        bg.setStroke(Color.color(accentColor.getRed(), accentColor.getGreen(), accentColor.getBlue(), 0.45));
        bg.setStrokeWidth(1.2);

        Label lbl = new Label(initials);
        lbl.setStyle(String.format("-fx-font-weight: 800; -fx-font-size: %.1fpx; -fx-text-fill: #%02X%02X%02X;",
                size * 0.42,
                (int) Math.round(accentColor.getRed() * 255),
                (int) Math.round(accentColor.getGreen() * 255),
                (int) Math.round(accentColor.getBlue() * 255)));

        StackPane badge = new StackPane(bg, lbl);
        badge.setPrefSize(size, size);
        badge.setMinSize(size, size);
        badge.setMaxSize(size, size);
        return badge;
    }

    public static Node svgStroke(String pathData, double size, Color color, double strokeWidth) {
        SVGPath path = new SVGPath();
        path.setContent(pathData);
        path.setFill(Color.TRANSPARENT);
        path.setStroke(color);
        path.setStrokeWidth(strokeWidth);
        path.setStrokeLineCap(StrokeLineCap.ROUND);
        path.setStrokeLineJoin(StrokeLineJoin.ROUND);

        double scale = size / 24.0;
        path.setScaleX(scale);
        path.setScaleY(scale);

        StackPane wrap = new StackPane(path);
        wrap.setPrefSize(size, size);
        wrap.setMinSize(size, size);
        wrap.setMaxSize(size, size);
        wrap.setAlignment(Pos.CENTER);
        return wrap;
    }

    public static Node layersLogo(double size, Color color) {
        return svgStroke("M12 2L2 7l10 5 10-5-10-5z M2 17l10 5 10-5 M2 12l10 5 10-5", size, color, 2.2);
    }

    public static Node creditCard(double size, Color color) {
        return svgStroke("M2 5h20a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H2a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z M0 10h24", size, color, 2.0);
    }

    public static Node bell(double size, Color color) {
        return svgStroke("M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9 M13.73 21a2 2 0 0 1-3.46 0", size, color, 2.0);
    }

    public static Node calendar(double size, Color color) {
        return svgStroke("M3 4h18a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z M16 2v4 M8 2v4 M1 10h22", size, color, 2.0);
    }

    public static Node settings(double size, Color color) {
        return svgStroke(Settings, size, color, 1.9);
    }

    public static Node plus(double size, Color color) {
        return svgStroke(Plus, size, color, 2.4);
    }

    public static Node scan(double size, Color color) {
        return svgStroke(SearchScan, size, color, 2.1);
    }

    public static Node search(double size, Color color) {
        return svgStroke("M11 19a8 8 0 1 0 0-16 8 8 0 0 0 0 16z M21 21l-4.35-4.35", size, color, 2.1);
    }

    public static Node user(double size, Color color) {
        return svgStroke(User, size, color, 2.0);
    }

    public static Node building(double size, Color color) {
        return svgStroke("M4 2h16a2 2 0 0 1 2 2v18H2V4a2 2 0 0 1 2-2z M9 22v-4h6v4 M8 6h.01 M16 6h.01 M12 6h.01 M12 10h.01 M12 14h.01 M16 10h.01 M16 14h.01 M8 10h.01 M8 14h.01", size, color, 2.0);
    }

    public static Node lock(double size, Color color) {
        return svgStroke("M5 11h14a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2z M7 11V7a5 5 0 0 1 10 0v4", size, color, 2.0);
    }

    public static Node logOut(double size, Color color) {
        return svgStroke(Logout, size, color, 2.0);
    }

    public static Node edit(double size, Color color) {
        return svgStroke("M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7 M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z", size, color, 2.0);
    }

    public static Node trash(double size, Color color) {
        return svgStroke(Trash, size, color, 2.0);
    }

    public static Node pause(double size, Color color) {
        return svgStroke("M6 4h4v16H6z M14 4h4v16h-4z", size, color, 2.0);
    }

    public static Node play(double size, Color color) {
        return svgStroke("M5 3l14 9-14 9V3z", size, color, 2.0);
    }

    public static Node check(double size, Color color) {
        return svgStroke("M20 6L9 17l-5-5", size, color, 2.4);
    }

    public static Node chevronRight(double size, Color color) {
        return svgStroke("M9 18l6-6-6-6", size, color, 2.2);
    }

    public static Node chevronLeft(double size, Color color) {
        return svgStroke("M15 18l-6-6 6-6", size, color, 2.2);
    }

    public static Node sparkles(double size, Color color) {
        return svgStroke(Sparkles, size, color, 2.0);
    }

    public static Node pieChart(double size, Color color) {
        return svgStroke(ChartPie, size, color, 2.0);
    }

    public static Node shield(double size, Color color) {
        return svgStroke(Shield, size, color, 2.0);
    }

    public static Node refresh(double size, Color color) {
        return svgStroke(Refresh, size, color, 2.0);
    }

    public static Node moon(double size, Color color) {
        return svgStroke("M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z", size, color, 2.0);
    }

    public static Node sun(double size, Color color) {
        return svgStroke("M12 17a5 5 0 1 0 0-10 5 5 0 0 0 0 10z M12 1v2 M12 21v2 M4.22 4.22l1.42 1.42 M18.36 18.36l1.42 1.42 M1 12h2 M21 12h2 M4.22 19.78l1.42-1.42 M18.36 5.64l1.42-1.42", size, color, 2.0);
    }

    public static Node globe(double size, Color color) {
        return svgStroke(Globe, size, color, 1.9);
    }

    public static Node download(double size, Color color) {
        return svgStroke(Download, size, color, 2.0);
    }

    public static Node upload(double size, Color color) {
        return svgStroke("M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4 M17 8l-5-5-5 5 M12 3v12", size, color, 2.0);
    }

    public static Node externalLink(double size, Color color) {
        return svgStroke("M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6 M15 3h6v6 M10 14L21 3", size, color, 2.0);
    }
}
