package com.subguard.ui;

import com.subguard.model.Category;
import com.subguard.pattern.singleton.AppConfigManager;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * SubLoom Modern Fintech Renk Paleti ve Tema Yöneticisi.
 * Çoklu Karanlık Mod (Midnight Slate, Obsidian Carbon OLED, Emerald Night) ve
 * Çoklu Aydınlık Mod (Crisp Daylight, Warm Ivory, Nordic Breeze) temaları için WCAG yüksek kontrastlı
 * yüzey, kenarlık, vurgu ve metin renklerini saf JavaFX (CSS + Paint + Scene Stylesheet) katmanında merkezi olarak yönetir.
 */
public final class ThemePalette {

    /**
     * SubLoom yerleşik renk teması önayarları.
     */
    public enum ThemePreset {
        DARK(
                "DARK", "dark-theme.css", true,
                "#0B0F19", "#0F172A", "#141E33", "#1E293B", "#28364F", "#334155",
                "#FFFFFF", "#E2E8F0", "#CBD5E1",
                "#818CF8", "#6366F1", "rgba(129, 140, 248, 0.18)", "rgba(129, 140, 248, 0.50)",
                "#34D399", "rgba(52, 211, 153, 0.18)",
                "#FBBF24", "rgba(251, 191, 36, 0.18)",
                "#FB7185", "rgba(251, 113, 133, 0.18)",
                "#38BDF8", "rgba(56, 189, 248, 0.18)",
                "#C084FC", "rgba(192, 132, 252, 0.18)",
                "#312E81", "#FFFFFF", "rgba(0, 0, 0, 0.35)"
        ),
        DARK_OBSIDIAN(
                "DARK_OBSIDIAN", "dark-obsidian-theme.css", true,
                "#060609", "#0C0C12", "#14141D", "#1E1E2B", "#28283A", "#383850",
                "#FFFFFF", "#F4F4F5", "#D4D4D8",
                "#A78BFA", "#8B5CF6", "rgba(167, 139, 250, 0.20)", "rgba(167, 139, 250, 0.52)",
                "#34D399", "rgba(52, 211, 153, 0.18)",
                "#FBBF24", "rgba(251, 191, 36, 0.18)",
                "#FB7185", "rgba(251, 113, 133, 0.18)",
                "#38BDF8", "rgba(56, 189, 248, 0.18)",
                "#E879F9", "rgba(232, 121, 249, 0.20)",
                "#4C1D95", "#FFFFFF", "rgba(0, 0, 0, 0.45)"
        ),
        DARK_EMERALD(
                "DARK_EMERALD", "dark-emerald-theme.css", true,
                "#071311", "#0B1E1B", "#112A25", "#193B35", "#224B44", "#2D6359",
                "#FFFFFF", "#ECFDF5", "#A7F3D0",
                "#34D399", "#10B981", "rgba(52, 211, 153, 0.20)", "rgba(52, 211, 153, 0.52)",
                "#6EE7B7", "rgba(110, 231, 183, 0.18)",
                "#FCD34D", "rgba(252, 211, 77, 0.18)",
                "#FDA4AF", "rgba(253, 164, 175, 0.18)",
                "#67E8F9", "rgba(103, 232, 249, 0.18)",
                "#C4B5FD", "rgba(196, 181, 253, 0.18)",
                "#065F46", "#FFFFFF", "rgba(0, 0, 0, 0.38)"
        ),
        LIGHT(
                "LIGHT", "light-theme.css", false,
                "#F1F5F9", "#FFFFFF", "#FFFFFF", "#F8FAFC", "#E2E8F0", "#CBD5E1",
                "#090D16", "#1E293B", "#334155",
                "#4338CA", "#3730A3", "rgba(67, 56, 202, 0.12)", "rgba(67, 56, 202, 0.40)",
                "#047857", "rgba(4, 120, 87, 0.12)",
                "#B45309", "rgba(180, 83, 9, 0.12)",
                "#BE123C", "rgba(190, 18, 60, 0.12)",
                "#0369A1", "rgba(3, 105, 161, 0.12)",
                "#6D28D9", "rgba(109, 40, 217, 0.12)",
                "#E0E7FF", "#1E1B4B", "rgba(15, 23, 42, 0.07)"
        ),
        LIGHT_WARM(
                "LIGHT_WARM", "light-warm-theme.css", false,
                "#F5F1E8", "#FAF8F3", "#FFFFFF", "#EFECE4", "#E5DFD2", "#D0C8B8",
                "#141210", "#292524", "#44403C",
                "#9A3412", "#7C2D12", "rgba(154, 52, 18, 0.12)", "rgba(154, 52, 18, 0.40)",
                "#047857", "rgba(4, 120, 87, 0.12)",
                "#B45309", "rgba(180, 83, 9, 0.13)",
                "#B91C1C", "rgba(185, 28, 28, 0.12)",
                "#0369A1", "rgba(3, 105, 161, 0.12)",
                "#6D28D9", "rgba(109, 40, 217, 0.12)",
                "#FFEDD5", "#431407", "rgba(28, 25, 23, 0.07)"
        ),
        LIGHT_NORDIC(
                "LIGHT_NORDIC", "light-nordic-theme.css", false,
                "#EBF3FA", "#F7FBFF", "#FFFFFF", "#EDF6FF", "#DCEBFA", "#B8D4EE",
                "#07162C", "#163252", "#2C4F78",
                "#0369A1", "#075985", "rgba(3, 105, 161, 0.13)", "rgba(3, 105, 161, 0.40)",
                "#047857", "rgba(4, 120, 87, 0.12)",
                "#B45309", "rgba(180, 83, 9, 0.12)",
                "#BE123C", "rgba(190, 18, 60, 0.12)",
                "#075985", "rgba(7, 89, 133, 0.13)",
                "#5B21B6", "rgba(91, 33, 182, 0.12)",
                "#E0F2FE", "#082F49", "rgba(12, 35, 64, 0.07)"
        );

        private final String id;
        private final String resourceFileName;
        private final boolean dark;
        private final String bgBaseHex;
        private final String bgSidebarHex;
        private final String bgCardHex;
        private final String bgElevatedHex;
        private final String bgHoverHex;
        private final String borderHex;
        private final String textPriHex;
        private final String textSecHex;
        private final String textMutedHex;
        private final String primaryHex;
        private final String primaryHoverHex;
        private final String primarySoftCss;
        private final String primaryBorderCss;
        private final String successHex;
        private final String successSoftCss;
        private final String warningHex;
        private final String warningSoftCss;
        private final String dangerHex;
        private final String dangerSoftCss;
        private final String infoHex;
        private final String infoSoftCss;
        private final String purpleHex;
        private final String purpleSoftCss;
        private final String selBgHex;
        private final String selFgHex;
        private final String shadowCss;

        private final Color bgBaseColor;
        private final Color bgSidebarColor;
        private final Color bgCardColor;
        private final Color bgElevatedColor;
        private final Color borderColorObj;
        private final Color textPriColor;
        private final Color textSecColor;
        private final Color textMutedColor;
        private final Color primaryColor;
        private final Color primaryHoverColor;
        private final Color successColor;
        private final Color warningColor;
        private final Color dangerColor;
        private final Color infoColor;
        private final Color purpleColor;
        private final Color selBgColor;
        private final Color selFgColor;

        ThemePreset(String id, String resourceFileName, boolean dark,
                    String bgBaseHex, String bgSidebarHex, String bgCardHex, String bgElevatedHex, String bgHoverHex, String borderHex,
                    String textPriHex, String textSecHex, String textMutedHex,
                    String primaryHex, String primaryHoverHex, String primarySoftCss, String primaryBorderCss,
                    String successHex, String successSoftCss,
                    String warningHex, String warningSoftCss,
                    String dangerHex, String dangerSoftCss,
                    String infoHex, String infoSoftCss,
                    String purpleHex, String purpleSoftCss,
                    String selBgHex, String selFgHex, String shadowCss) {
            this.id = id;
            this.resourceFileName = resourceFileName;
            this.dark = dark;
            this.bgBaseHex = bgBaseHex;
            this.bgSidebarHex = bgSidebarHex;
            this.bgCardHex = bgCardHex;
            this.bgElevatedHex = bgElevatedHex;
            this.bgHoverHex = bgHoverHex;
            this.borderHex = borderHex;
            this.textPriHex = textPriHex;
            this.textSecHex = textSecHex;
            this.textMutedHex = textMutedHex;
            this.primaryHex = primaryHex;
            this.primaryHoverHex = primaryHoverHex;
            this.primarySoftCss = primarySoftCss;
            this.primaryBorderCss = primaryBorderCss;
            this.successHex = successHex;
            this.successSoftCss = successSoftCss;
            this.warningHex = warningHex;
            this.warningSoftCss = warningSoftCss;
            this.dangerHex = dangerHex;
            this.dangerSoftCss = dangerSoftCss;
            this.infoHex = infoHex;
            this.infoSoftCss = infoSoftCss;
            this.purpleHex = purpleHex;
            this.purpleSoftCss = purpleSoftCss;
            this.selBgHex = selBgHex;
            this.selFgHex = selFgHex;
            this.shadowCss = shadowCss;

            this.bgBaseColor = Color.web(bgBaseHex);
            this.bgSidebarColor = Color.web(bgSidebarHex);
            this.bgCardColor = Color.web(bgCardHex);
            this.bgElevatedColor = Color.web(bgElevatedHex);
            this.borderColorObj = Color.web(borderHex);
            this.textPriColor = Color.web(textPriHex);
            this.textSecColor = Color.web(textSecHex);
            this.textMutedColor = Color.web(textMutedHex);
            this.primaryColor = Color.web(primaryHex);
            this.primaryHoverColor = Color.web(primaryHoverHex);
            this.successColor = Color.web(successHex);
            this.warningColor = Color.web(warningHex);
            this.dangerColor = Color.web(dangerHex);
            this.infoColor = Color.web(infoHex);
            this.purpleColor = Color.web(purpleHex);
            this.selBgColor = Color.web(selBgHex);
            this.selFgColor = Color.web(selFgHex);
        }

        public String getId() { return id; }
        public String getResourceFileName() { return resourceFileName; }
        public boolean isDark() { return dark; }
        public Color getBgBaseColor() { return bgBaseColor; }
        public Color getBgCardColor() { return bgCardColor; }
        public Color getPrimaryColor() { return primaryColor; }
    }

    private static boolean dark = true;
    private static ThemePreset activePreset = ThemePreset.DARK;
    private static final Map<ThemePreset, String> cachedCssUris = new EnumMap<>(ThemePreset.class);

    public static final Color PRIMARY = Color.rgb(0x63, 0x66, 0xF1);
    public static final Color SUCCESS = Color.rgb(0x10, 0xB9, 0x81);
    public static final Color WARNING = Color.rgb(0xF5, 0x9E, 0x0B);
    public static final Color DANGER = Color.rgb(0xEF, 0x44, 0x44);
    public static final Color ACCENT_PURPLE = Color.rgb(0x8B, 0x5C, 0xF6);

    private ThemePalette() {
    }

    public static boolean isDark() {
        return dark;
    }

    public static ThemePreset getActivePreset() {
        return activePreset;
    }

    public static ThemePreset resolvePreset(String mode) {
        if (mode == null || mode.isBlank()) {
            return ThemePreset.DARK;
        }
        String normalized = mode.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "DARK_OBSIDIAN", "OBSIDIAN", "OLED" -> ThemePreset.DARK_OBSIDIAN;
            case "DARK_EMERALD", "EMERALD" -> ThemePreset.DARK_EMERALD;
            case "LIGHT" -> ThemePreset.LIGHT;
            case "LIGHT_WARM", "WARM", "IVORY" -> ThemePreset.LIGHT_WARM;
            case "LIGHT_NORDIC", "NORDIC", "OCEAN" -> ThemePreset.LIGHT_NORDIC;
            case "SYSTEM" -> AppConfigManager.getInstance().isDarkThemePreferred()
                    ? ThemePreset.DARK
                    : ThemePreset.LIGHT;
            default -> ThemePreset.DARK;
        };
    }

    /**
     * Aktif temayı mod koduna göre ("DARK", "DARK_OBSIDIAN", "DARK_EMERALD", "LIGHT", "LIGHT_WARM", "LIGHT_NORDIC", "SYSTEM")
     * ayarlar ve açık JavaFX sahnelerinin stil sayfalarını günceller.
     */
    public static void setupTheme(String themeMode) {
        activePreset = resolvePreset(themeMode);
        dark = activePreset.isDark();
        refreshAllWindows();
    }

    /**
     * Aktif temayı ayarlar ve açık JavaFX sahnelerinin stil sayfalarını günceller.
     * Eğer AppConfigManager'da seçili olan tema aynı karanlık/aydınlık kutbuna sahipse o özel temayı korur.
     */
    public static void setupTheme(boolean isDarkMode) {
        try {
            String configuredMode = AppConfigManager.getInstance().getThemeMode();
            ThemePreset configuredPreset = resolvePreset(configuredMode);
            if (configuredPreset.isDark() == isDarkMode) {
                activePreset = configuredPreset;
            } else {
                activePreset = isDarkMode ? ThemePreset.DARK : ThemePreset.LIGHT;
            }
        } catch (Throwable ignored) {
            activePreset = isDarkMode ? ThemePreset.DARK : ThemePreset.LIGHT;
        }
        dark = activePreset.isDark();
        refreshAllWindows();
    }

    // ==================== YÜZEY (BACKGROUND / SURFACE) RENKLERİ ====================

    public static Color bgBase() {
        return activePreset.bgBaseColor;
    }

    public static Color bgSidebar() {
        return activePreset.bgSidebarColor;
    }

    public static Color bgCard() {
        return activePreset.bgCardColor;
    }

    public static Color bgElevated() {
        return activePreset.bgElevatedColor;
    }

    public static Color borderColor() {
        return activePreset.borderColorObj;
    }

    public static Color selectionBg() {
        return activePreset.selBgColor;
    }

    public static Color selectionFg() {
        return activePreset.selFgColor;
    }

    // ==================== YAZI / TİPOGRAFİ RENKLERİ (YÜKSEK KONTRAST) ====================

    public static Color textPrimary() {
        return activePreset.textPriColor;
    }

    public static Color textSecondary() {
        return activePreset.textSecColor;
    }

    public static Color textMuted() {
        return activePreset.textMutedColor;
    }

    // ==================== ANLAMSAL (SEMANTIC) VURGU RENKLERİ ====================

    public static Color primary() {
        return activePreset.primaryColor;
    }

    public static Color primaryHover() {
        return activePreset.primaryHoverColor;
    }

    public static Color success() {
        return activePreset.successColor;
    }

    public static Color warning() {
        return activePreset.warningColor;
    }

    public static Color danger() {
        return activePreset.dangerColor;
    }

    public static Color info() {
        return activePreset.infoColor;
    }

    public static Color purple() {
        return activePreset.purpleColor;
    }

    public static Color borderSubtle() {
        return borderColor();
    }

    public static Color primarySoft() {
        Color p = primary();
        return new Color(p.getRed(), p.getGreen(), p.getBlue(), dark ? 38 / 255.0 : 24 / 255.0);
    }

    public static Color primaryBorder() {
        Color p = primary();
        return new Color(p.getRed(), p.getGreen(), p.getBlue(), dark ? 115 / 255.0 : 90 / 255.0);
    }

    public static Color categoryColor(Category category) {
        if (category == null) {
            return textMuted();
        }
        return switch (category) {
            case STREAMING -> dark ? Color.rgb(0xFB, 0x71, 0x85) : Color.rgb(0xE1, 0x1D, 0x48);
            case SOFTWARE  -> dark ? Color.rgb(0x60, 0xA5, 0xFA) : Color.rgb(0x25, 0x63, 0xEB);
            case CLOUD     -> dark ? Color.rgb(0x34, 0xD3, 0x99) : Color.rgb(0x05, 0x96, 0x69);
            case GAMING    -> dark ? Color.rgb(0xC0, 0x84, 0xFC) : Color.rgb(0x7C, 0x3A, 0xED);
            case EDUCATION -> dark ? Color.rgb(0xFB, 0xBF, 0x24) : Color.rgb(0xD9, 0x77, 0x06);
            case UTILITY   -> dark ? Color.rgb(0x22, 0xD3, 0xEE) : Color.rgb(0x08, 0x91, 0xB2);
            case OTHER     -> dark ? Color.rgb(0x94, 0xA3, 0xB8) : Color.rgb(0x47, 0x55, 0x69);
        };
    }

    // ==================== JAVAFX RENK VE CSS STİL MOTORU ====================

    public static Color toFxColor(Color color) {
        return color;
    }

    public static Color fxBgBase() { return bgBase(); }
    public static Color fxBgSidebar() { return bgSidebar(); }
    public static Color fxBgCard() { return bgCard(); }
    public static Color fxBgElevated() { return bgElevated(); }
    public static Color fxBorder() { return borderColor(); }
    public static Color fxTextPrimary() { return textPrimary(); }
    public static Color fxTextSecondary() { return textSecondary(); }
    public static Color fxTextMuted() { return textMuted(); }
    public static Color fxPrimary() { return primary(); }
    public static Color fxSuccess() { return success(); }
    public static Color fxWarning() { return warning(); }
    public static Color fxDanger() { return danger(); }
    public static Color fxInfo() { return info(); }
    public static Color fxPurple() { return purple(); }
    public static Color fxCategoryColor(Category cat) { return categoryColor(cat); }

    public static String rgbaCss(Color c, double alpha) {
        int r = (int) Math.round(c.getRed() * 255.0);
        int g = (int) Math.round(c.getGreen() * 255.0);
        int b = (int) Math.round(c.getBlue() * 255.0);
        return String.format(Locale.US, "rgba(%d, %d, %d, %.2f)", r, g, b, alpha);
    }

    /**
     * JavaFX sahnesine aktif temanın CSS kurallarını uygular.
     * Hem JavaFX 17 (file:/ ve classpath URL) hem JavaFX 18+ ile %100 uyumludur.
     */
    public static void applyFxTheme(Scene scene) {
        if (scene == null) return;
        String uri = getCssDataUri();
        scene.getStylesheets().clear();
        if (uri != null && !uri.isBlank()) {
            scene.getStylesheets().add(uri);
        }
        scene.setFill(fxBgBase());
        if (scene.getWindow() instanceof Stage st) {
            FxIcons.applyWindowIcon(st);
        } else {
            scene.windowProperty().addListener((obs, oldWin, newWin) -> {
                if (newWin instanceof Stage st) {
                    FxIcons.applyWindowIcon(st);
                }
            });
        }
        Parent root = scene.getRoot();
        if (root != null) {
            if (!root.getStyleClass().contains("root-pane")) {
                root.getStyleClass().add("root-pane");
            }
            root.setStyle(buildRootInlineModenaVars(activePreset));
            root.applyCss();
            root.requestLayout();
        }
    }

    /**
     * JavaFX Dialog / Alert / TextInputDialog nesnelerine aktif temanın CSS kurallarını uygular.
     */
    public static void styleDialog(Dialog<?> dialog) {
        if (dialog == null) return;
        DialogPane pane = dialog.getDialogPane();
        if (pane == null) return;
        String uri = getCssDataUri();
        pane.getStylesheets().clear();
        if (uri != null && !uri.isBlank()) {
            pane.getStylesheets().add(uri);
        }
        if (!pane.getStyleClass().contains("root-pane")) {
            pane.getStyleClass().add("root-pane");
        }
        pane.setStyle(buildRootInlineModenaVars(activePreset));
        if (pane.getScene() != null) {
            applyFxTheme(pane.getScene());
        } else {
            pane.sceneProperty().addListener((obs, oldScene, newScene) -> {
                if (newScene != null) {
                    applyFxTheme(newScene);
                }
            });
        }
    }

    private static String buildRootInlineModenaVars(ThemePreset p) {
        return String.format(
                "-fx-base: %s; -fx-background: %s; -fx-control-inner-background: %s; -fx-control-inner-background-alt: %s; "
                        + "-fx-background-color: %s; -fx-text-fill: %s; -fx-text-background-color: %s; -fx-text-inner-color: %s; -fx-text-base-color: %s; "
                        + "-fx-accent: %s; -fx-focus-color: %s; -fx-faint-focus-color: %s;",
                p.bgSidebarHex, p.bgBaseHex, p.bgCardHex, p.bgElevatedHex,
                p.bgBaseHex, p.textPriHex, p.textPriHex, p.textPriHex, p.textPriHex,
                p.primaryHex, p.primaryHex, p.primarySoftCss
        );
    }

    public static String getCssDataUri() {
        return cachedCssUris.computeIfAbsent(activePreset, ThemePalette::resolveStylesheetUri);
    }

    private static String resolveStylesheetUri(ThemePreset preset) {
        String css = buildCssContent(preset);
        // 1. Önce yerel uygulama dizinine gerçek .css dosyası olarak yaz ve file:/ URL döndür (JavaFX 17.0.12 dahil tüm sürümlerde çalışır)
        try {
            Path themeDir = AppConfigManager.getInstance().getAppDataDir().resolve("themes");
            Files.createDirectories(themeDir);
            Path cssFile = themeDir.resolve("subloom-" + preset.getId().toLowerCase(Locale.ROOT) + "-v5.css");
            Files.writeString(cssFile, css, StandardCharsets.UTF_8);
            return cssFile.toUri().toURL().toExternalForm();
        } catch (Throwable ignored) {
        }
        // 2. Temp dizini fallback'i
        try {
            Path tempCss = Files.createTempFile("subloom-" + preset.getId().toLowerCase(Locale.ROOT) + "-", ".css");
            tempCss.toFile().deleteOnExit();
            Files.writeString(tempCss, css, StandardCharsets.UTF_8);
            return tempCss.toUri().toURL().toExternalForm();
        } catch (Throwable ignored) {
        }
        // 3. Classpath kaynağı fallback'i (/styles/*.css)
        try {
            URL res = ThemePalette.class.getResource("/styles/" + preset.getResourceFileName());
            if (res != null) {
                return res.toExternalForm();
            }
        } catch (Throwable ignored) {
        }
        // 4. Son çare: data URI
        String base64 = Base64.getEncoder().encodeToString(css.getBytes(StandardCharsets.UTF_8));
        return "data:text/css;base64," + base64;
    }

    public static String buildCssContent(ThemePreset preset) {
        String bgBase = preset.bgBaseHex;
        String bgSidebar = preset.bgSidebarHex;
        String bgCard = preset.bgCardHex;
        String bgElevated = preset.bgElevatedHex;
        String bgHover = preset.bgHoverHex;
        String border = preset.borderHex;
        String textPri = preset.textPriHex;
        String textSec = preset.textSecHex;
        String textMuted = preset.textMutedHex;
        String primary = preset.primaryHex;
        String primaryHover = preset.primaryHoverHex;
        String primarySoft = preset.primarySoftCss;
        String primaryBorder = preset.primaryBorderCss;
        String success = preset.successHex;
        String successSoft = preset.successSoftCss;
        String warning = preset.warningHex;
        String warningSoft = preset.warningSoftCss;
        String danger = preset.dangerHex;
        String dangerSoft = preset.dangerSoftCss;
        String info = preset.infoHex;
        String infoSoft = preset.infoSoftCss;
        String purple = preset.purpleHex;
        String purpleSoft = preset.purpleSoftCss;
        String selBg = preset.selBgHex;
        String selFg = preset.selFgHex;
        String shadowColor = preset.shadowCss;

        String modenaRootAndControls = String.format("""
                .root {
                    -fx-base: %s;
                    -fx-background: %s;
                    -fx-control-inner-background: %s;
                    -fx-control-inner-background-alt: %s;
                    -fx-color: %s;
                    -fx-accent: %s;
                    -fx-focus-color: %s;
                    -fx-faint-focus-color: %s;
                    -fx-selection-bar: %s;
                    -fx-selection-bar-non-focused: %s;
                    -fx-text-background-color: %s;
                    -fx-text-inner-color: %s;
                    -fx-text-base-color: %s;
                    -fx-box-border: %s;
                    -fx-text-box-border: %s;
                    -fx-inner-border: transparent;
                    -fx-body-color: %s;
                    -fx-font-family: "Segoe UI", "Inter", "SF Pro Display", system-ui, sans-serif;
                    -fx-font-size: 13px;
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                }
                """,
                bgSidebar, bgBase, bgCard, bgElevated,
                bgElevated, primary, primary, primarySoft,
                selBg, selBg,
                textPri, textPri, textPri,
                border, border, bgElevated,
                bgBase, textPri
        );

        String css = String.format("""
                .label {
                    -fx-text-fill: %s;
                }
                .text {
                    -fx-fill: %s;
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
                .btn-primary > .label {
                    -fx-text-fill: #FFFFFF;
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
                .btn-secondary > .label {
                    -fx-text-fill: %s;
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
                .check-box > .label, .radio-button > .label, .check-box .text, .radio-button .text {
                    -fx-text-fill: %s;
                    -fx-fill: %s;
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
                    -fx-background-color: %s;
                    -fx-background: %s;
                    -fx-border-color: transparent;
                }
                .scroll-pane > .viewport {
                    -fx-background-color: %s;
                }
                .scroll-pane > .corner {
                    -fx-background-color: %s;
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
                    -fx-control-inner-background: %s;
                    -fx-control-inner-background-alt: %s;
                    -fx-border-color: %s;
                    -fx-background-radius: 12px;
                    -fx-border-radius: 12px;
                }
                .table-view .virtual-flow,
                .table-view .virtual-flow .clipped-container,
                .table-view .virtual-flow .sheet,
                .table-view .filler,
                .table-view .column-header-background .filler,
                .table-view .corner {
                    -fx-background-color: %s;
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
                .table-row-cell, .table-row-cell:empty {
                    -fx-background-color: %s;
                    -fx-border-color: transparent transparent %s transparent;
                    -fx-cell-size: 42px;
                }
                .table-row-cell:odd {
                    -fx-background-color: %s;
                }
                .table-row-cell:selected,
                .table-row-cell:filled:selected,
                .table-view:focused > .virtual-flow > .clipped-container > .sheet > .table-row-cell:filled:selected {
                    -fx-background-color: %s;
                }
                .table-row-cell:selected .text,
                .table-row-cell:selected .label,
                .table-row-cell:selected .table-cell {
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
                textPri, textPri,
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
                bgElevated, textPri, border, textPri, bgHover, primaryBorder,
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
                textPri, textPri, textPri, bgElevated, border, primary, primary,
                bgBase, bgBase, bgBase, bgBase,
                border,
                bgCard, bgCard, bgElevated, border, bgCard, bgElevated, border, textSec, bgCard, border, bgCard, selBg, selFg, selFg, textPri,
                bgElevated, primary,
                border,
                primarySoft, primary, primaryBorder,
                purpleSoft, purple,
                successSoft, success,
                warningSoft, warning,
                dangerSoft, danger
        );

        String extraControls = String.format("""
                .surface-card .scroll-pane,
                .surface-card .scroll-pane > .viewport,
                .sg-card .scroll-pane,
                .sg-card .scroll-pane > .viewport {
                    -fx-background-color: %s;
                    -fx-background: %s;
                }
                .elevated-card .scroll-pane,
                .elevated-card .scroll-pane > .viewport,
                .sg-card-elevated .scroll-pane,
                .sg-card-elevated .scroll-pane > .viewport {
                    -fx-background-color: %s;
                    -fx-background: %s;
                }
                .context-menu {
                    -fx-background-color: %s;
                    -fx-border-color: %s;
                    -fx-border-width: 1px;
                    -fx-background-radius: 10px;
                    -fx-border-radius: 10px;
                    -fx-padding: 6 4 6 4;
                }
                .menu-item {
                    -fx-background-color: transparent;
                    -fx-padding: 7 12 7 12;
                    -fx-background-radius: 7px;
                }
                .menu-item > .label {
                    -fx-text-fill: %s;
                    -fx-font-weight: bold;
                }
                .menu-item:focused, .menu-item:hover {
                    -fx-background-color: %s;
                }
                .menu-item:focused > .label, .menu-item:hover > .label {
                    -fx-text-fill: %s;
                }
                .list-view {
                    -fx-background-color: %s;
                    -fx-control-inner-background: %s;
                    -fx-border-color: %s;
                    -fx-background-radius: 10px;
                    -fx-border-radius: 10px;
                }
                .list-cell {
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                    -fx-padding: 7 12 7 12;
                }
                .list-cell:odd {
                    -fx-background-color: %s;
                }
                .list-cell:filled:hover, .list-cell:filled:selected {
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                }
                .dialog-pane {
                    -fx-background-color: %s;
                }
                .dialog-pane > .content.label,
                .dialog-pane > .content,
                .dialog-pane:header .header-panel,
                .dialog-pane > .button-bar > .container {
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                }
                .dialog-pane:header .header-panel .label {
                    -fx-text-fill: %s;
                    -fx-font-weight: bold;
                }
                .date-picker {
                    -fx-background-color: %s;
                    -fx-border-color: %s;
                    -fx-border-radius: 10px;
                    -fx-background-radius: 10px;
                }
                .date-picker > .text-field {
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                }
                .date-picker > .arrow-button {
                    -fx-background-color: %s;
                    -fx-border-color: transparent;
                    -fx-background-radius: 0 10 10 0;
                }
                .date-picker > .arrow-button > .arrow {
                    -fx-background-color: %s;
                }
                .date-picker-popup {
                    -fx-background-color: %s;
                    -fx-border-color: %s;
                    -fx-background-radius: 10px;
                    -fx-border-radius: 10px;
                }
                .date-picker-popup > .month-year-pane {
                    -fx-background-color: %s;
                }
                .date-picker-popup > * > .spinner > .label {
                    -fx-text-fill: %s;
                }
                .date-picker-popup > .calendar-grid {
                    -fx-background-color: %s;
                }
                .date-picker-popup > * > .day-cell {
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                    -fx-border-color: %s;
                }
                .date-picker-popup > * > .day-cell:hover,
                .date-picker-popup > * > .selected {
                    -fx-background-color: %s;
                    -fx-text-fill: #FFFFFF;
                }
                .tooltip {
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                    -fx-border-color: %s;
                    -fx-border-width: 1px;
                    -fx-background-radius: 8px;
                    -fx-border-radius: 8px;
                    -fx-font-size: 12px;
                }
                """,
                bgCard, bgCard,
                bgElevated, bgElevated,
                bgCard, border, textPri, selBg, selFg,
                bgCard, bgCard, border, bgCard, textPri, bgElevated, selBg, selFg,
                bgCard, bgCard, textPri, textPri,
                bgElevated, border, bgElevated, textPri, bgElevated, textSec,
                bgCard, border, bgElevated, textPri, bgCard, bgCard, textPri, border, primary,
                bgElevated, textPri, border
        );

        String extraAliases = String.format("""
                
                .split-pane {
                    -fx-background-color: %s;
                    -fx-padding: 0;
                }
                .split-pane > .split-pane-divider {
                    -fx-background-color: transparent;
                    -fx-padding: 0 4 0 4;
                    -fx-cursor: h-resize;
                }
                .split-pane:vertical > .split-pane-divider {
                    -fx-padding: 4 0 4 0;
                    -fx-cursor: v-resize;
                }
                .split-pane > .split-pane-divider:hover {
                    -fx-background-color: %s;
                    -fx-background-radius: 4px;
                }

                .root-pane { -fx-background-color: %s; }
                .sidebar-pane { -fx-background-color: %s; -fx-border-color: transparent %s transparent transparent; -fx-border-width: 0 1 0 0; -fx-padding: 18 16 16 16; }
                .sidebar-section-label { -fx-font-size: 10.5px; -fx-font-weight: bold; -fx-text-fill: %s; -fx-padding: 6 4 2 4; }
                .surface-card { -fx-background-color: %s; -fx-background-radius: 14px; -fx-border-color: %s; -fx-border-radius: 14px; -fx-border-width: 1px; -fx-padding: 16 18 16 18; -fx-effect: dropshadow(one-pass-box, %s, 4, 0.0, 0, 1); }
                .elevated-card { -fx-background-color: %s; -fx-background-radius: 12px; -fx-border-color: %s; -fx-border-radius: 12px; -fx-border-width: 1px; -fx-padding: 12 14 12 14; }
                .radio-button.elevated-card:hover { -fx-border-color: %s; -fx-background-color: %s; }
                .radio-button.elevated-card:selected { -fx-border-color: %s; -fx-border-width: 2px; -fx-background-color: %s; }
                .menu-button { -fx-background-color: %s; -fx-text-fill: %s; -fx-background-radius: 10px; -fx-border-color: %s; -fx-border-radius: 10px; -fx-border-width: 1px; -fx-cursor: hand; }
                .menu-button > .label { -fx-text-fill: %s; -fx-font-weight: bold; }
                .menu-button > .arrow-button > .arrow { -fx-background-color: %s; }
                .spinner { -fx-background-color: %s; -fx-border-color: %s; -fx-border-radius: 10px; -fx-background-radius: 10px; }
                .spinner > .text-field { -fx-background-color: %s; -fx-text-fill: %s; }
                .spinner > .increment-arrow-button, .spinner > .decrement-arrow-button { -fx-background-color: %s; -fx-border-color: %s; }
                .spinner > .increment-arrow-button > .increment-arrow, .spinner > .decrement-arrow-button > .decrement-arrow { -fx-background-color: %s; }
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
                .nav-button-active > .label, .nav-button.nav-button-active > .label { -fx-text-fill: #FFFFFF; }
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
                primarySoft,
                bgBase,
                bgSidebar, border,
                textMuted,
                bgCard, border, shadowColor,
                bgElevated, border,
                primaryBorder, bgHover,
                primary, primarySoft,
                bgElevated, textPri, border, textPri, textSec,
                bgElevated, border, bgElevated, textPri, bgElevated, border, textSec,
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

        String btnPrimaryBg = preset.isDark() ? preset.primaryHoverHex : preset.primaryHex;
        String btnPrimaryHover = preset.isDark() ? preset.primaryHex : preset.primaryHoverHex;

        String extraTypographicOverrides = String.format("""
                .root-pane, .sidebar-pane, .surface-card, .elevated-card,
                .sg-card, .sg-card-elevated, .sg-card-interactive, .sg-card-selected,
                .account-card, .account-card-selected, .sg-sub-row {
                    -fx-text-background-color: %s;
                    -fx-text-inner-color: %s;
                    -fx-text-base-color: %s;
                }
                .label > .text {
                    -fx-fill: %s;
                }
                .page-subtitle, .page-subtitle > .text, .sg-subtitle, .sg-subtitle > .text {
                    -fx-text-fill: %s;
                    -fx-fill: %s;
                    -fx-font-weight: 500;
                }
                .card-metric-sub, .card-metric-sub > .text, .sg-muted, .sg-muted > .text {
                    -fx-text-fill: %s;
                    -fx-fill: %s;
                    -fx-font-weight: 600;
                }
                .card-metric-title, .card-metric-title > .text, .sidebar-section-label, .sidebar-section-label > .text {
                    -fx-text-fill: %s;
                    -fx-fill: %s;
                }
                .btn-primary, .nav-button-active, .nav-btn-active {
                    -fx-background-color: %s;
                    -fx-text-fill: #FFFFFF;
                    -fx-text-background-color: #FFFFFF;
                    -fx-text-base-color: #FFFFFF;
                }
                .btn-primary:hover, .nav-button-active:hover, .nav-btn-active:hover {
                    -fx-background-color: %s;
                }
                .btn-primary .text, .nav-button-active .text, .nav-btn-active .text {
                    -fx-fill: #FFFFFF;
                }
                .btn-secondary .text, .menu-button > .label .text {
                    -fx-fill: %s;
                }
                .nav-button .text, .nav-btn .text {
                    -fx-fill: %s;
                }
                .nav-button:hover .text, .nav-btn:hover .text {
                    -fx-fill: %s;
                }
                .pill-badge-primary .text, .badge-primary .text, .btn-tinted-primary .text {
                    -fx-fill: %s;
                }
                .btn-tinted-primary:hover .text {
                    -fx-fill: #FFFFFF;
                }
                .pill-badge-purple .text, .badge-purple .text {
                    -fx-fill: %s;
                }
                .pill-badge-success .text, .badge-success .text, .btn-tinted-success .text {
                    -fx-fill: %s;
                }
                .pill-badge-warning .text, .badge-warning .text, .btn-warning .text, .btn-tinted-warning .text {
                    -fx-fill: %s;
                }
                .pill-badge-danger .text, .badge-danger .text, .btn-danger .text, .btn-tinted-danger .text {
                    -fx-fill: %s;
                }
                .badge-info .text, .btn-tinted-info .text {
                    -fx-fill: %s;
                }
                .table-view .column-header .label, .table-view .column-header .label .text {
                    -fx-text-fill: %s;
                    -fx-fill: %s;
                }
                .table-cell .text {
                    -fx-fill: %s;
                }
                """,
                textPri, textPri, textPri,
                textPri,
                textSec, textSec,
                textSec, textSec,
                textMuted, textMuted,
                btnPrimaryBg, btnPrimaryHover,
                textPri,
                textSec,
                textPri,
                primary,
                purple,
                success,
                warning,
                danger,
                info,
                textPri, textPri,
                textPri
        );

        return modenaRootAndControls + "\n" + css + "\n" + extraControls + "\n" + extraAliases + "\n" + extraTypographicOverrides;
    }

    public static void applyLookAndFeel(boolean isDarkMode) {
        setupTheme(isDarkMode);
    }

    public static void applyLookAndFeel(String themeMode) {
        setupTheme(themeMode);
    }

    public static void refreshAllWindows() {
        try {
            for (Window w : Window.getWindows()) {
                if (w != null && w.getScene() != null) {
                    applyFxTheme(w.getScene());
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public static String toHex(Color c) {
        int r = (int) Math.round(c.getRed() * 255.0);
        int g = (int) Math.round(c.getGreen() * 255.0);
        int b = (int) Math.round(c.getBlue() * 255.0);
        return String.format("#%02x%02x%02x", r, g, b);
    }
}
