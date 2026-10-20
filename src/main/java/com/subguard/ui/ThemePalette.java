package com.subguard.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.ui.FlatLineBorder;
import com.subguard.model.Category;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.stage.Window;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.ColorUIResource;
import java.awt.*;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * SubLoom Modern Fintech Renk Paleti ve Tema Yöneticisi (Tailwind Slate + Indigo + Emerald Tasarım Sistemi).
 * Hem Karanlık Mod (Midnight Slate) hem Aydınlık Mod (Crisp Daylight) için WCAG yüksek kontrastlı
 * yüzey, kenarlık, vurgu ve metin renklerini hem JavaFX (CSS + Paint) hem Swing katmanında merkezi olarak yönetir.
 */
public final class ThemePalette {

    private static boolean dark = true;
    private static String cachedDarkCssUri;
    private static String cachedLightCssUri;

    private ThemePalette() {
    }

    public static boolean isDark() {
        return dark;
    }

    /**
     * Aktif temayı ayarlar ve hem açık JavaFX sahnelerini hem de varsa Swing pencerelerini günceller.
     */
    public static void setupTheme(boolean isDarkMode) {
        dark = isDarkMode;
        try {
            if (dark) {
                FlatDarkLaf.setup();
            } else {
                FlatLightLaf.setup();
            }

            UIManager.put("Button.arc", 10);
            UIManager.put("Component.arc", 10);
            UIManager.put("TextComponent.arc", 10);
            UIManager.put("ScrollBar.thumbArc", 999);
            UIManager.put("ScrollBar.width", 10);
            UIManager.put("Table.showHorizontalLines", true);
            UIManager.put("Table.showVerticalLines", false);

            Color bgBase = bgBase();
            Color bgCard = bgCard();
            Color bgElevated = bgElevated();
            Color textPri = textPrimary();
            Color textSec = textSecondary();
            Color primary = primary();
            Color border = borderColor();

            UIManager.put("Panel.background", new ColorUIResource(bgBase));
            UIManager.put("Viewport.background", new ColorUIResource(bgCard));
            UIManager.put("ScrollPane.background", new ColorUIResource(bgCard));

            UIManager.put("Label.foreground", new ColorUIResource(textPri));
            UIManager.put("Button.background", new ColorUIResource(bgElevated));
            UIManager.put("Button.foreground", new ColorUIResource(textPri));
            UIManager.put("Button.default.background", new ColorUIResource(primary));
            UIManager.put("Button.default.foreground", new ColorUIResource(Color.WHITE));
            UIManager.put("Button.default.focusedBackground", new ColorUIResource(primaryHover()));
            UIManager.put("Button.default.hoverBackground", new ColorUIResource(primaryHover()));

            UIManager.put("TextField.background", new ColorUIResource(bgElevated));
            UIManager.put("TextField.foreground", new ColorUIResource(textPri));
            UIManager.put("TextField.placeholderForeground", new ColorUIResource(textMuted()));
            UIManager.put("ComboBox.background", new ColorUIResource(bgElevated));
            UIManager.put("ComboBox.foreground", new ColorUIResource(textPri));
            UIManager.put("ComboBox.buttonBackground", new ColorUIResource(bgElevated));

            UIManager.put("Table.background", new ColorUIResource(bgCard));
            UIManager.put("Table.foreground", new ColorUIResource(textPri));
            UIManager.put("Table.gridColor", new ColorUIResource(border));
            UIManager.put("Table.selectionBackground", new ColorUIResource(selectionBg()));
            UIManager.put("Table.selectionForeground", new ColorUIResource(selectionFg()));
            UIManager.put("TableHeader.background", new ColorUIResource(bgElevated));
            UIManager.put("TableHeader.foreground", new ColorUIResource(textSec));
            UIManager.put("TableHeader.bottomSeparatorColor", new ColorUIResource(border));

            UIManager.put("PopupMenu.background", new ColorUIResource(bgCard));
            UIManager.put("MenuItem.background", new ColorUIResource(bgCard));
            UIManager.put("MenuItem.foreground", new ColorUIResource(textPri));
            UIManager.put("Component.focusColor", new ColorUIResource(primary));
            UIManager.put("Component.borderColor", new ColorUIResource(border));

            FlatLaf.updateUI();
        } catch (Exception ignored) {
        }
    }

    // ==================== YÜZEY (BACKGROUND / SURFACE) RENKLERİ ====================

    /** Ana uygulama tuvali arka planı (Dark: #0B0F19 Midnight Slate | Light: #F1F5F9 Cool Daylight Slate) */
    public static Color bgBase() {
        return dark ? new Color(0x0B, 0x0F, 0x19) : new Color(0xF1, 0xF5, 0xF9);
    }

    /** Sol Navigasyon (Sidebar) arka planı (Dark: #0F172A Slate 900 | Light: #FFFFFF Pure White) */
    public static Color bgSidebar() {
        return dark ? new Color(0x0F, 0x17, 0x2A) : new Color(0xFF, 0xFF, 0xFF);
    }

    /** Kart ve Tablo yüzeyi (Dark: #131C2E Deep Slate Card | Light: #FFFFFF Pure White) */
    public static Color bgCard() {
        return dark ? new Color(0x13, 0x1C, 0x2E) : new Color(0xFF, 0xFF, 0xFF);
    }

    /** Kart içi yükseltilmiş kutular ve input alanları (Dark: #1E293B Slate 800 | Light: #F8FAFC Slate 50) */
    public static Color bgElevated() {
        return dark ? new Color(0x1E, 0x29, 0x3B) : new Color(0xF8, 0xFA, 0xFC);
    }

    /** İnce kenarlık ve ayırıcı çizgi rengi (Dark: #26334D | Light: #E2E8F0 Slate 200) */
    public static Color borderColor() {
        return dark ? new Color(0x26, 0x33, 0x4D) : new Color(0xE2, 0xE8, 0xF0);
    }

    /** Tablo seçili satır arka planı */
    public static Color selectionBg() {
        return dark ? new Color(0x31, 0x2E, 0x81) : new Color(0xEE, 0xF2, 0xFF);
    }

    /** Tablo seçili satır yazı rengi */
    public static Color selectionFg() {
        return dark ? new Color(0xF8, 0xFA, 0xFC) : new Color(0x31, 0x2E, 0x81);
    }

    // ==================== YAZI / TİPOGRAFİ RENKLERİ (YÜKSEK KONTRAST) ====================

    /** Ana başlıklar, tutarlar ve tablo ana metinleri (Dark: #F8FAFC Slate 50 | Light: #0F172A Slate 900) */
    public static Color textPrimary() {
        return dark ? new Color(0xF8, 0xFA, 0xFC) : new Color(0x0F, 0x17, 0x2A);
    }

    /** İkincil açıklamalar, lejant metinleri ve alt başlıklar (Dark: #CBD5E1 Slate 300 | Light: #334155 Slate 700) */
    public static Color textSecondary() {
        return dark ? new Color(0xCB, 0xD5, 0xE1) : new Color(0x33, 0x41, 0x55);
    }

    /** Yardımcı etiketler, tarih/meta bilgiler (Dark: #94A3B8 Slate 400 | Light: #64748B Slate 500) */
    public static Color textMuted() {
        return dark ? new Color(0x94, 0xA3, 0xB8) : new Color(0x64, 0x74, 0x8B);
    }

    // ==================== ANLAMSAL (SEMANTIC) VURGU RENKLERİ ====================

    /** Ana Marka Vurgusu — Indigo (Dark: #6366F1 Indigo 500 | Light: #4F46E5 Indigo 600) */
    public static Color primary() {
        return dark ? new Color(0x63, 0x66, 0xF1) : new Color(0x4F, 0x46, 0xE5);
    }

    public static Color primaryHover() {
        return dark ? new Color(0x81, 0x8C, 0xF8) : new Color(0x43, 0x38, 0xCA);
    }

    /** Başarı / Aktif — Emerald (Dark: #34D399 Emerald 400 | Light: #059669 Emerald 600) */
    public static Color success() {
        return dark ? new Color(0x34, 0xD3, 0x99) : new Color(0x05, 0x96, 0x69);
    }

    /** Uyarı / Yaklaşan Ödeme — Amber (Dark: #FBBF24 Amber 400 | Light: #D97706 Amber 600) */
    public static Color warning() {
        return dark ? new Color(0xFB, 0xBF, 0x24) : new Color(0xD9, 0x77, 0x06);
    }

    /** Tehlike / Kritik Ödeme — Rose (Dark: #FB7185 Rose 400 | Light: #E11D48 Rose 600) */
    public static Color danger() {
        return dark ? new Color(0xFB, 0x71, 0x85) : new Color(0xE1, 0x1D, 0x48);
    }

    /** Bilgi / Döviz / Aylık Yük — Sky Blue (Dark: #38BDF8 Sky 400 | Light: #0284C7 Sky 600) */
    public static Color info() {
        return dark ? new Color(0x38, 0xBD, 0xF8) : new Color(0x02, 0x84, 0xC7);
    }

    /** Mor / Abonelik Vurgusu — Violet (Dark: #C084FC Purple 400 | Light: #7C3AED Violet 600) */
    public static Color purple() {
        return dark ? new Color(0xC0, 0x84, 0xFC) : new Color(0x7C, 0x3A, 0xED);
    }

    public static Color categoryColor(Category category) {
        if (category == null) {
            return textMuted();
        }
        return switch (category) {
            case STREAMING -> dark ? new Color(0xFB, 0x71, 0x85) : new Color(0xE1, 0x1D, 0x48); // Rose
            case SOFTWARE  -> dark ? new Color(0x60, 0xA5, 0xFA) : new Color(0x25, 0x63, 0xEB); // Blue
            case CLOUD     -> dark ? new Color(0x34, 0xD3, 0x99) : new Color(0x05, 0x96, 0x69); // Emerald
            case GAMING    -> dark ? new Color(0xC0, 0x84, 0xFC) : new Color(0x7C, 0x3A, 0xED); // Violet
            case EDUCATION -> dark ? new Color(0xFB, 0xBF, 0x24) : new Color(0xD9, 0x77, 0x06); // Amber
            case UTILITY   -> dark ? new Color(0x22, 0xD3, 0xEE) : new Color(0x08, 0x91, 0xB2); // Cyan
            case OTHER     -> dark ? new Color(0x94, 0xA3, 0xB8) : new Color(0x47, 0x55, 0x69); // Slate
        };
    }

    // ==================== JAVAFX RENK VE CSS STİL MOTORU ====================

    public static javafx.scene.paint.Color toFxColor(Color awtColor) {
        return javafx.scene.paint.Color.rgb(
                awtColor.getRed(),
                awtColor.getGreen(),
                awtColor.getBlue(),
                awtColor.getAlpha() / 255.0
        );
    }

    public static javafx.scene.paint.Color fxBgBase() { return toFxColor(bgBase()); }
    public static javafx.scene.paint.Color fxBgSidebar() { return toFxColor(bgSidebar()); }
    public static javafx.scene.paint.Color fxBgCard() { return toFxColor(bgCard()); }
    public static javafx.scene.paint.Color fxBgElevated() { return toFxColor(bgElevated()); }
    public static javafx.scene.paint.Color fxBorder() { return toFxColor(borderColor()); }
    public static javafx.scene.paint.Color fxTextPrimary() { return toFxColor(textPrimary()); }
    public static javafx.scene.paint.Color fxTextSecondary() { return toFxColor(textSecondary()); }
    public static javafx.scene.paint.Color fxTextMuted() { return toFxColor(textMuted()); }
    public static javafx.scene.paint.Color fxPrimary() { return toFxColor(primary()); }
    public static javafx.scene.paint.Color fxSuccess() { return toFxColor(success()); }
    public static javafx.scene.paint.Color fxWarning() { return toFxColor(warning()); }
    public static javafx.scene.paint.Color fxDanger() { return toFxColor(danger()); }
    public static javafx.scene.paint.Color fxInfo() { return toFxColor(info()); }
    public static javafx.scene.paint.Color fxPurple() { return toFxColor(purple()); }
    public static javafx.scene.paint.Color fxCategoryColor(Category cat) { return toFxColor(categoryColor(cat)); }

    public static String rgbaCss(Color c, double alpha) {
        return String.format(java.util.Locale.US, "rgba(%d, %d, %d, %.2f)", c.getRed(), c.getGreen(), c.getBlue(), alpha);
    }

    /**
     * JavaFX sahnesine aktif temanın (Karanlık / Aydınlık) CSS kurallarını uygular.
     */
    public static void applyFxTheme(Scene scene) {
        if (scene == null) return;
        scene.getStylesheets().clear();
        scene.getStylesheets().add(getCssDataUri());
        scene.setFill(fxBgBase());
    }

    public static String getCssDataUri() {
        if (dark) {
            if (cachedDarkCssUri == null) {
                cachedDarkCssUri = buildCssDataUri(true);
            }
            return cachedDarkCssUri;
        } else {
            if (cachedLightCssUri == null) {
                cachedLightCssUri = buildCssDataUri(false);
            }
            return cachedLightCssUri;
        }
    }

    private static String buildCssDataUri(boolean isDarkTheme) {
        String bgBase = isDarkTheme ? "#0B0F19" : "#F1F5F9";
        String bgSidebar = isDarkTheme ? "#0F172A" : "#FFFFFF";
        String bgCard = isDarkTheme ? "#131C2E" : "#FFFFFF";
        String bgElevated = isDarkTheme ? "#1E293B" : "#F8FAFC";
        String bgHover = isDarkTheme ? "#263449" : "#F1F5F9";
        String border = isDarkTheme ? "#26334D" : "#E2E8F0";
        String textPri = isDarkTheme ? "#F8FAFC" : "#0F172A";
        String textSec = isDarkTheme ? "#CBD5E1" : "#334155";
        String textMuted = isDarkTheme ? "#94A3B8" : "#64748B";
        String primary = isDarkTheme ? "#6366F1" : "#4F46E5";
        String primaryHover = isDarkTheme ? "#818CF8" : "#4338CA";
        String primarySoft = isDarkTheme ? "rgba(99, 102, 241, 0.16)" : "rgba(79, 70, 229, 0.10)";
        String primaryBorder = isDarkTheme ? "rgba(99, 102, 241, 0.45)" : "rgba(79, 70, 229, 0.35)";
        String success = isDarkTheme ? "#34D399" : "#059669";
        String successSoft = isDarkTheme ? "rgba(52, 211, 153, 0.15)" : "rgba(5, 150, 105, 0.10)";
        String warning = isDarkTheme ? "#FBBF24" : "#D97706";
        String warningSoft = isDarkTheme ? "rgba(251, 191, 36, 0.15)" : "rgba(217, 119, 6, 0.10)";
        String danger = isDarkTheme ? "#FB7185" : "#E11D48";
        String dangerSoft = isDarkTheme ? "rgba(251, 113, 133, 0.15)" : "rgba(225, 29, 72, 0.10)";
        String info = isDarkTheme ? "#38BDF8" : "#0284C7";
        String infoSoft = isDarkTheme ? "rgba(56, 189, 248, 0.15)" : "rgba(2, 132, 199, 0.10)";
        String purple = isDarkTheme ? "#C084FC" : "#7C3AED";
        String purpleSoft = isDarkTheme ? "rgba(192, 132, 252, 0.15)" : "rgba(124, 58, 237, 0.10)";
        String selBg = isDarkTheme ? "#312E81" : "#EEF2FF";
        String selFg = isDarkTheme ? "#F8FAFC" : "#312E81";
        String shadowColor = isDarkTheme ? "rgba(0, 0, 0, 0.35)" : "rgba(15, 23, 42, 0.06)";

        String css = String.format("""
                .root {
                    -fx-font-family: "Segoe UI", "Inter", "SF Pro Display", system-ui, sans-serif;
                    -fx-font-size: 13px;
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                }
                .label {
                    -fx-text-fill: %s;
                }
                .sg-title-xl {
                    -fx-font-size: 24px;
                    -fx-font-weight: bold;
                    -fx-text-fill: %s;
                }
                .sg-title-lg {
                    -fx-font-size: 20px;
                    -fx-font-weight: bold;
                    -fx-text-fill: %s;
                }
                .sg-title-md {
                    -fx-font-size: 15px;
                    -fx-font-weight: bold;
                    -fx-text-fill: %s;
                }
                .sg-subtitle {
                    -fx-font-size: 12.5px;
                    -fx-text-fill: %s;
                }
                .sg-muted {
                    -fx-font-size: 11.5px;
                    -fx-text-fill: %s;
                }
                .sg-section-header {
                    -fx-font-size: 10.5px;
                    -fx-font-weight: bold;
                    -fx-text-fill: %s;
                }
                .sg-sidebar {
                    -fx-background-color: %s;
                    -fx-border-color: transparent %s transparent transparent;
                    -fx-border-width: 0 1 0 0;
                }
                .sg-topbar {
                    -fx-background-color: %s;
                    -fx-border-color: transparent transparent %s transparent;
                    -fx-border-width: 0 0 1 0;
                }
                .sg-card {
                    -fx-background-color: %s;
                    -fx-background-radius: 14px;
                    -fx-border-color: %s;
                    -fx-border-radius: 14px;
                    -fx-border-width: 1px;
                    -fx-effect: dropshadow(one-pass-box, %s, 4, 0.0, 0, 1);
                }
                .sg-card-elevated {
                    -fx-background-color: %s;
                    -fx-background-radius: 12px;
                    -fx-border-color: %s;
                    -fx-border-radius: 12px;
                    -fx-border-width: 1px;
                }
                .sg-card-interactive {
                    -fx-background-color: %s;
                    -fx-background-radius: 14px;
                    -fx-border-color: %s;
                    -fx-border-radius: 14px;
                    -fx-border-width: 1.2px;
                    -fx-cursor: hand;
                    -fx-effect: dropshadow(one-pass-box, %s, 4, 0.0, 0, 1);
                }
                .sg-card-interactive:hover {
                    -fx-border-color: %s;
                    -fx-background-color: %s;
                }
                .sg-card-selected {
                    -fx-background-color: %s;
                    -fx-background-radius: 14px;
                    -fx-border-color: %s;
                    -fx-border-radius: 14px;
                    -fx-border-width: 2px;
                    -fx-effect: dropshadow(one-pass-box, %s, 5, 0.0, 0, 1);
                }
                .sg-sub-row {
                    -fx-background-color: %s;
                    -fx-background-radius: 13px;
                    -fx-border-color: %s;
                    -fx-border-radius: 13px;
                    -fx-border-width: 1px;
                }
                .sg-sub-row:hover {
                    -fx-border-color: %s;
                    -fx-background-color: %s;
                }
                .btn-primary {
                    -fx-background-color: %s;
                    -fx-text-fill: #FFFFFF;
                    -fx-font-weight: bold;
                    -fx-font-size: 12.5px;
                    -fx-background-radius: 10px;
                    -fx-border-radius: 10px;
                    -fx-padding: 8 16 8 16;
                    -fx-cursor: hand;
                }
                .btn-primary:hover {
                    -fx-background-color: %s;
                }
                .btn-primary:disabled {
                    -fx-opacity: 0.45;
                }
                .btn-secondary {
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                    -fx-font-weight: bold;
                    -fx-font-size: 12px;
                    -fx-background-radius: 10px;
                    -fx-border-color: %s;
                    -fx-border-radius: 10px;
                    -fx-border-width: 1px;
                    -fx-padding: 7 14 7 14;
                    -fx-cursor: hand;
                }
                .btn-secondary:hover {
                    -fx-background-color: %s;
                    -fx-border-color: %s;
                }
                .btn-ghost {
                    -fx-background-color: transparent;
                    -fx-text-fill: %s;
                    -fx-font-weight: bold;
                    -fx-font-size: 12px;
                    -fx-background-radius: 9px;
                    -fx-padding: 6 10 6 10;
                    -fx-cursor: hand;
                }
                .btn-ghost:hover {
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                }
                .btn-tinted-primary {
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                    -fx-font-weight: bold;
                    -fx-font-size: 12px;
                    -fx-background-radius: 10px;
                    -fx-border-color: %s;
                    -fx-border-radius: 10px;
                    -fx-border-width: 1px;
                    -fx-padding: 7 13 7 13;
                    -fx-cursor: hand;
                }
                .btn-tinted-primary:hover {
                    -fx-background-color: %s;
                    -fx-text-fill: #FFFFFF;
                }
                .btn-tinted-info {
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                    -fx-font-weight: bold;
                    -fx-font-size: 12px;
                    -fx-background-radius: 10px;
                    -fx-border-color: %s;
                    -fx-border-radius: 10px;
                    -fx-border-width: 1px;
                    -fx-padding: 8 14 8 14;
                    -fx-cursor: hand;
                }
                .btn-tinted-info:hover {
                    -fx-border-color: %s;
                }
                .btn-tinted-warning {
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                    -fx-font-weight: bold;
                    -fx-font-size: 11.5px;
                    -fx-background-radius: 9px;
                    -fx-border-color: %s;
                    -fx-border-radius: 9px;
                    -fx-border-width: 1px;
                    -fx-padding: 6 11 6 11;
                    -fx-cursor: hand;
                }
                .btn-tinted-danger {
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                    -fx-font-weight: bold;
                    -fx-font-size: 11.5px;
                    -fx-background-radius: 9px;
                    -fx-border-color: %s;
                    -fx-border-radius: 9px;
                    -fx-border-width: 1px;
                    -fx-padding: 6 11 6 11;
                    -fx-cursor: hand;
                }
                .btn-tinted-success {
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                    -fx-font-weight: bold;
                    -fx-font-size: 11.5px;
                    -fx-background-radius: 9px;
                    -fx-border-color: %s;
                    -fx-border-radius: 9px;
                    -fx-border-width: 1px;
                    -fx-padding: 6 11 6 11;
                    -fx-cursor: hand;
                }
                .nav-btn {
                    -fx-background-color: transparent;
                    -fx-text-fill: %s;
                    -fx-font-size: 13px;
                    -fx-font-weight: bold;
                    -fx-alignment: CENTER_LEFT;
                    -fx-background-radius: 10px;
                    -fx-padding: 10 14 10 14;
                    -fx-cursor: hand;
                }
                .nav-btn:hover {
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                }
                .nav-btn-active {
                    -fx-background-color: %s;
                    -fx-text-fill: #FFFFFF;
                    -fx-font-size: 13px;
                    -fx-font-weight: bold;
                    -fx-alignment: CENTER_LEFT;
                    -fx-background-radius: 10px;
                    -fx-padding: 10 14 10 14;
                    -fx-cursor: hand;
                }
                .text-field, .password-field, .text-area {
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                    -fx-prompt-text-fill: %s;
                    -fx-background-radius: 10px;
                    -fx-border-color: %s;
                    -fx-border-radius: 10px;
                    -fx-border-width: 1px;
                    -fx-padding: 7 12 7 12;
                    -fx-font-size: 13px;
                }
                .text-field:focused, .password-field:focused, .text-area:focused {
                    -fx-border-color: %s;
                    -fx-background-color: %s;
                }
                .text-area .content {
                    -fx-background-color: %s;
                    -fx-background-radius: 10px;
                }
                .combo-box-base {
                    -fx-background-color: %s;
                    -fx-background-radius: 10px;
                    -fx-border-color: %s;
                    -fx-border-radius: 10px;
                    -fx-border-width: 1px;
                    -fx-padding: 2 6 2 6;
                    -fx-cursor: hand;
                }
                .combo-box-base:hover, .combo-box-base:focused {
                    -fx-border-color: %s;
                }
                .combo-box .list-cell {
                    -fx-text-fill: %s;
                    -fx-background-color: transparent;
                    -fx-padding: 5 8 5 8;
                }
                .combo-box-popup .list-view {
                    -fx-background-color: %s;
                    -fx-border-color: %s;
                    -fx-background-radius: 10px;
                    -fx-border-radius: 10px;
                }
                .combo-box-popup .list-view .list-cell {
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                    -fx-padding: 7 12 7 12;
                }
                .combo-box-popup .list-view .list-cell:hover,
                .combo-box-popup .list-view .list-cell:filled:selected {
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                }
                .check-box, .radio-button {
                    -fx-text-fill: %s;
                    -fx-font-size: 12.5px;
                    -fx-cursor: hand;
                }
                .check-box .box, .radio-button .radio {
                    -fx-background-color: %s;
                    -fx-border-color: %s;
                    -fx-border-radius: 5px;
                    -fx-background-radius: 5px;
                }
                .radio-button .radio {
                    -fx-border-radius: 99px;
                    -fx-background-radius: 99px;
                }
                .check-box:selected .box, .radio-button:selected .radio {
                    -fx-background-color: %s;
                    -fx-border-color: %s;
                }
                .check-box:selected .mark {
                    -fx-background-color: #FFFFFF;
                }
                .radio-button:selected .dot {
                    -fx-background-color: #FFFFFF;
                }
                .scroll-pane {
                    -fx-background-color: transparent;
                    -fx-background: transparent;
                    -fx-border-color: transparent;
                }
                .scroll-pane > .viewport {
                    -fx-background-color: transparent;
                }
                .scroll-bar:vertical, .scroll-bar:horizontal {
                    -fx-background-color: transparent;
                }
                .scroll-bar .thumb {
                    -fx-background-color: %s;
                    -fx-background-radius: 999px;
                }
                .scroll-bar .increment-button, .scroll-bar .decrement-button {
                    -fx-background-color: transparent;
                    -fx-padding: 0;
                }
                .scroll-bar .increment-arrow, .scroll-bar .decrement-arrow {
                    -fx-shape: "";
                    -fx-padding: 0;
                }
                .table-view {
                    -fx-background-color: %s;
                    -fx-border-color: %s;
                    -fx-background-radius: 12px;
                    -fx-border-radius: 12px;
                }
                .table-view .column-header-background {
                    -fx-background-color: %s;
                    -fx-background-radius: 12px 12px 0 0;
                    -fx-border-color: transparent transparent %s transparent;
                }
                .table-view .column-header {
                    -fx-background-color: transparent;
                    -fx-size: 38px;
                }
                .table-view .column-header .label {
                    -fx-text-fill: %s;
                    -fx-font-weight: bold;
                    -fx-font-size: 11.5px;
                    -fx-alignment: CENTER;
                    -fx-text-alignment: CENTER;
                }
                .table-row-cell {
                    -fx-background-color: %s;
                    -fx-border-color: transparent transparent %s transparent;
                    -fx-cell-size: 42px;
                }
                .table-row-cell:odd {
                    -fx-background-color: %s;
                }
                .table-row-cell:selected {
                    -fx-background-color: %s;
                }
                .table-row-cell:selected .text, .table-row-cell:selected .label {
                    -fx-fill: %s;
                    -fx-text-fill: %s;
                }
                .table-cell {
                    -fx-text-fill: %s;
                    -fx-alignment: CENTER;
                    -fx-text-alignment: CENTER;
                    -fx-padding: 0 10 0 10;
                    -fx-border-color: transparent;
                }
                .progress-bar {
                    -fx-background-color: transparent;
                }
                .progress-bar > .track {
                    -fx-background-color: %s;
                    -fx-background-radius: 999px;
                }
                .progress-bar > .bar {
                    -fx-background-color: %s;
                    -fx-background-radius: 999px;
                    -fx-padding: 4px;
                }
                .separator *.line {
                    -fx-border-color: %s;
                    -fx-border-width: 1 0 0 0;
                }
                .pill-badge-primary {
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                    -fx-background-radius: 999px;
                    -fx-border-color: %s;
                    -fx-border-radius: 999px;
                    -fx-padding: 3 10 3 10;
                    -fx-font-size: 11px;
                    -fx-font-weight: bold;
                }
                .pill-badge-purple {
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                    -fx-background-radius: 999px;
                    -fx-padding: 3 10 3 10;
                    -fx-font-size: 11px;
                    -fx-font-weight: bold;
                }
                .pill-badge-success {
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                    -fx-background-radius: 999px;
                    -fx-padding: 3 10 3 10;
                    -fx-font-size: 11px;
                    -fx-font-weight: bold;
                }
                .pill-badge-warning {
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                    -fx-background-radius: 999px;
                    -fx-padding: 3 10 3 10;
                    -fx-font-size: 11px;
                    -fx-font-weight: bold;
                }
                .pill-badge-danger, .badge-danger {
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                    -fx-background-radius: 999px;
                    -fx-padding: 3 10 3 10;
                    -fx-font-size: 11px;
                    -fx-font-weight: bold;
                }
                """,
                bgBase, textPri,
                textPri,
                textPri, textPri, textPri,
                textSec, textMuted, textMuted,
                bgSidebar, border,
                bgCard, border,
                bgCard, border, shadowColor,
                bgElevated, border,
                bgCard, border, shadowColor, primary, bgElevated,
                bgElevated, primary, shadowColor,
                bgCard, border, primaryBorder, bgElevated,
                primary, primaryHover,
                bgElevated, textPri, border, bgHover, primaryBorder,
                textSec, bgElevated, textPri,
                primarySoft, primary, primaryBorder, primary,
                infoSoft, info, border, info,
                warningSoft, warning, warningSoft,
                dangerSoft, danger, dangerSoft,
                successSoft, success, successSoft,
                textSec, bgElevated, textPri,
                primary,
                bgElevated, textPri, textMuted, border, primary, bgCard, bgElevated,
                bgElevated, border, primary, textPri, bgCard, border, bgCard, textPri, selBg, selFg,
                textPri, bgElevated, border, primary, primary,
                border,
                bgCard, border, bgElevated, border, textSec, bgCard, border, bgCard, selBg, selFg, selFg, textPri,
                bgElevated, primary,
                border,
                primarySoft, primary, primaryBorder,
                purpleSoft, purple,
                successSoft, success,
                warningSoft, warning,
                dangerSoft, danger
        );

        String extraAliases = String.format("""
                .root-pane { -fx-background-color: %s; }
                .sidebar-pane { -fx-background-color: %s; -fx-border-color: transparent %s transparent transparent; -fx-border-width: 0 1 0 0; -fx-padding: 18 16 16 16; }
                .sidebar-section-label { -fx-font-size: 10.5px; -fx-font-weight: bold; -fx-text-fill: %s; -fx-padding: 6 4 2 4; }
                .surface-card { -fx-background-color: %s; -fx-background-radius: 14px; -fx-border-color: %s; -fx-border-radius: 14px; -fx-border-width: 1px; -fx-padding: 16 18 16 18; -fx-effect: dropshadow(one-pass-box, %s, 4, 0.0, 0, 1); }
                .elevated-card { -fx-background-color: %s; -fx-background-radius: 12px; -fx-border-color: %s; -fx-border-radius: 12px; -fx-border-width: 1px; -fx-padding: 12 14 12 14; }
                .account-card { -fx-background-color: %s; -fx-background-radius: 13px; -fx-border-color: %s; -fx-border-radius: 13px; -fx-border-width: 1px; -fx-cursor: hand; }
                .account-card:hover { -fx-border-color: %s; -fx-background-color: %s; }
                .account-card-selected { -fx-background-color: %s; -fx-background-radius: 13px; -fx-border-color: %s; -fx-border-radius: 13px; -fx-border-width: 2px; -fx-cursor: hand; }
                .page-title { -fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: %s; }
                .page-subtitle { -fx-font-size: 12px; -fx-text-fill: %s; }
                .section-title { -fx-font-size: 13.5px; -fx-font-weight: bold; -fx-text-fill: %s; }
                .card-metric-title { -fx-font-size: 10.5px; -fx-font-weight: bold; -fx-text-fill: %s; }
                .card-metric-value { -fx-font-size: 21px; -fx-font-weight: bold; -fx-text-fill: %s; }
                .card-metric-sub { -fx-font-size: 11.5px; -fx-text-fill: %s; }
                .nav-button { -fx-background-color: transparent; -fx-background-insets: 0; -fx-border-color: transparent; -fx-border-width: 1px; -fx-border-radius: 10px; -fx-text-fill: %s; -fx-font-size: 13px; -fx-font-weight: bold; -fx-alignment: CENTER_LEFT; -fx-background-radius: 10px; -fx-padding: 10 14 10 14; -fx-cursor: hand; }
                .nav-button:hover { -fx-background-color: %s; -fx-background-insets: 0; -fx-border-color: %s; -fx-border-width: 1px; -fx-border-radius: 10px; -fx-text-fill: %s; }
                .nav-button-active, .nav-button.nav-button-active { -fx-background-color: %s; -fx-background-insets: 0; -fx-border-color: transparent; -fx-text-fill: #FFFFFF; -fx-font-size: 13px; -fx-font-weight: bold; -fx-alignment: CENTER_LEFT; -fx-background-radius: 10px; -fx-padding: 10 14 10 14; -fx-cursor: hand; -fx-effect: dropshadow(gaussian, %s, 10, 0.0, 0, 2); }
                .nav-button-active:hover, .nav-button.nav-button-active:hover { -fx-background-color: %s; -fx-background-insets: 0; -fx-border-color: transparent; -fx-text-fill: #FFFFFF; }
                .btn-warning { -fx-background-color: %s; -fx-text-fill: %s; -fx-font-weight: bold; -fx-font-size: 12px; -fx-background-radius: 10px; -fx-border-color: %s; -fx-border-radius: 10px; -fx-border-width: 1px; -fx-padding: 7 13 7 13; -fx-cursor: hand; }
                .btn-danger { -fx-background-color: %s; -fx-text-fill: %s; -fx-font-weight: bold; -fx-font-size: 12px; -fx-background-radius: 10px; -fx-border-color: %s; -fx-border-radius: 10px; -fx-border-width: 1px; -fx-padding: 7 13 7 13; -fx-cursor: hand; }
                .badge-primary { -fx-background-color: %s; -fx-text-fill: %s; -fx-background-radius: 999px; -fx-padding: 3 10 3 10; -fx-font-size: 11px; -fx-font-weight: bold; }
                .badge-purple { -fx-background-color: %s; -fx-text-fill: %s; -fx-background-radius: 999px; -fx-padding: 3 10 3 10; -fx-font-size: 11px; -fx-font-weight: bold; }
                .badge-success { -fx-background-color: %s; -fx-text-fill: %s; -fx-background-radius: 999px; -fx-padding: 3 10 3 10; -fx-font-size: 11px; -fx-font-weight: bold; }
                .badge-warning { -fx-background-color: %s; -fx-text-fill: %s; -fx-background-radius: 999px; -fx-padding: 3 10 3 10; -fx-font-size: 11px; -fx-font-weight: bold; }
                .badge-info { -fx-background-color: %s; -fx-text-fill: %s; -fx-background-radius: 999px; -fx-padding: 3 10 3 10; -fx-font-size: 11px; -fx-font-weight: bold; }
                """,
                bgBase,
                bgSidebar, border,
                textMuted,
                bgCard, border, shadowColor,
                bgElevated, border,
                bgCard, border,
                primaryBorder, bgElevated,
                bgElevated, primary,
                textPri, textMuted, textPri, textMuted, textPri, textSec,
                textSec, primarySoft, primaryBorder, textPri, primary, primarySoft, primaryHover,
                warningSoft, warning, warningSoft,
                dangerSoft, danger, dangerSoft,
                primarySoft, primary,
                purpleSoft, purple,
                successSoft, success,
                warningSoft, warning,
                infoSoft, info
        );

        css = css + "\n" + extraAliases;
        String base64 = Base64.getEncoder().encodeToString(css.getBytes(StandardCharsets.UTF_8));
        return "data:text/css;base64," + base64;
    }

    // ==================== SWING GERİYE UYUMLULUK YARDIMCILARI ====================

    public static void styleCard(JComponent comp, int arc, int top, int left, int bottom, int right) {
        comp.putClientProperty(FlatClientProperties.STYLE,
                String.format("arc: %d; background: %s", arc, toHex(bgCard())));
        comp.setBorder(new FlatLineBorder(new Insets(top, left, bottom, right), borderColor(), 1f, arc));
    }

    public static void styleElevatedCard(JComponent comp, int arc, int top, int left, int bottom, int right) {
        comp.putClientProperty(FlatClientProperties.STYLE,
                String.format("arc: %d; background: %s", arc, toHex(bgElevated())));
        comp.setBorder(new FlatLineBorder(new Insets(top, left, bottom, right), borderColor(), 1f, arc));
    }

    public static void styleTintedBox(JComponent comp, int arc, Color accent, int top, int left, int bottom, int right) {
        int bgAlpha = dark ? 38 : 24;
        int borderAlpha = dark ? 95 : 75;
        Color borderCol = new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), borderAlpha);
        comp.putClientProperty(FlatClientProperties.STYLE,
                String.format("arc: %d; background: rgba(%d,%d,%d,%d)",
                        arc, accent.getRed(), accent.getGreen(), accent.getBlue(), bgAlpha));
        if (top > 0 || left > 0 || bottom > 0 || right > 0) {
            comp.setBorder(new FlatLineBorder(new Insets(top, left, bottom, right), borderCol, 1f, arc));
        } else {
            comp.setBorder(new EmptyBorder(0, 0, 0, 0));
        }
    }

    public static void styleTintedButton(AbstractButton btn, int arc, Color accent, String margin) {
        int bgAlpha = dark ? 38 : 22;
        int borderAlpha = dark ? 110 : 85;
        btn.setForeground(accent);
        btn.putClientProperty(FlatClientProperties.STYLE,
                String.format("arc: %d; background: rgba(%d,%d,%d,%d); borderColor: rgba(%d,%d,%d,%d); borderWidth: 1; margin: %s",
                        arc,
                        accent.getRed(), accent.getGreen(), accent.getBlue(), bgAlpha,
                        accent.getRed(), accent.getGreen(), accent.getBlue(), borderAlpha,
                        margin));
    }

    public static final Color PRIMARY = new Color(0x63, 0x66, 0xF1);
    public static final Color SUCCESS = new Color(0x10, 0xB9, 0x81);
    public static final Color WARNING = new Color(0xF5, 0x9E, 0x0B);
    public static final Color DANGER = new Color(0xEF, 0x44, 0x44);
    public static final Color ACCENT_PURPLE = new Color(0x8B, 0x5C, 0xF6);

    public static Color borderSubtle() { return borderColor(); }
    public static Color primarySoft() { return dark ? new Color(99, 102, 241, 38) : new Color(79, 70, 229, 22); }
    public static Color primaryBorder() { return dark ? new Color(99, 102, 241, 110) : new Color(79, 70, 229, 85); }

    public static void styleCard(JComponent comp, int arc, Insets insets) {
        styleCard(comp, arc, insets.top, insets.left, insets.bottom, insets.right);
    }

    public static void styleElevatedCard(JComponent comp, int arc, Insets insets) {
        styleElevatedCard(comp, arc, insets.top, insets.left, insets.bottom, insets.right);
    }

    public static void styleTintedBox(JComponent comp, Color bg, Color border, int arc, Insets insets) {
        styleTintedBox(comp, arc, PRIMARY, insets.top, insets.left, insets.bottom, insets.right);
    }

    public static void styleTintedButton(AbstractButton btn, Color bg, Color border, Color fg, int arc, Insets insets) {
        String margin = String.format("%d,%d,%d,%d", insets.top, insets.left, insets.bottom, insets.right);
        styleTintedButton(btn, arc, fg != null ? fg : primary(), margin);
    }

    public static void applyLookAndFeel(boolean isDarkMode) {
        setupTheme(isDarkMode);
        try {
            for (Window w : Window.getWindows()) {
                if (w instanceof Stage stage && stage.getScene() != null) {
                    applyFxTheme(stage.getScene());
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public static void refreshAllWindows() {
        try {
            for (Window w : Window.getWindows()) {
                if (w instanceof Stage stage && stage.getScene() != null) {
                    applyFxTheme(stage.getScene());
                }
            }
        } catch (Throwable ignored) {
        }
        for (java.awt.Window w : java.awt.Window.getWindows()) {
            SwingUtilities.updateComponentTreeUI(w);
            w.repaint();
        }
    }

    public static Font font(int style, int size) {
        return font(style, (float) size);
    }

    public static Font font(int style, float size) {
        Font base = UIManager.getFont("Label.font");
        if (base == null) base = new Font(Font.DIALOG, Font.PLAIN, 13);
        return base.deriveFont(style, size);
    }

    public static String toHex(Color c) {
        return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
    }
}
