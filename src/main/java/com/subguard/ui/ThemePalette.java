package com.subguard.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.ui.FlatLineBorder;
import com.subguard.model.Category;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.ColorUIResource;
import java.awt.*;

/**
 * Modern Fintech Renk Paleti ve Tema Yöneticisi (Tailwind Slate + Indigo + Emerald Tasarım Sistemi).
 * Hem Karanlık Mod (Midnight Slate) hem Aydınlık Mod (Crisp Daylight) için WCAG yüksek kontrastlı
 * yüzey, kenarlık, vurgu ve metin renklerini merkezi olarak yönetir.
 */
public final class ThemePalette {

    private static boolean dark = true;

    private ThemePalette() {
    }

    public static boolean isDark() {
        return dark;
    }

    /**
     * FlatLaf temasını ve özel Fintech renk jetonlarını (UIManager) uygular.
     */
    public static void setupTheme(boolean isDarkMode) {
        dark = isDarkMode;
        try {
            if (dark) {
                FlatDarkLaf.setup();
            } else {
                FlatLightLaf.setup();
            }

            // Ortak Köşe Yuvarlatma ve Kaydırma Çubuğu Ayarları
            UIManager.put("Button.arc", 10);
            UIManager.put("Component.arc", 10);
            UIManager.put("TextComponent.arc", 10);
            UIManager.put("ScrollBar.thumbArc", 999);
            UIManager.put("ScrollBar.width", 10);
            UIManager.put("Table.showHorizontalLines", true);
            UIManager.put("Table.showVerticalLines", false);

            // Tema Bazlı UIManager Renk Atamaları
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

    /** Başarı / Bütçe Dengeli / Aktif — Emerald (Dark: #34D399 Emerald 400 | Light: #059669 Emerald 600) */
    public static Color success() {
        return dark ? new Color(0x34, 0xD3, 0x99) : new Color(0x05, 0x96, 0x69);
    }

    /** Uyarı / Yaklaşan Ödeme — Amber (Dark: #FBBF24 Amber 400 | Light: #D97706 Amber 600) */
    public static Color warning() {
        return dark ? new Color(0xFB, 0xBF, 0x24) : new Color(0xD9, 0x77, 0x06);
    }

    /** Tehlike / Bütçe Aşımı / Kritik Ödeme — Rose (Dark: #FB7185 Rose 400 | Light: #E11D48 Rose 600) */
    public static Color danger() {
        return dark ? new Color(0xFB, 0x71, 0x85) : new Color(0xE1, 0x1D, 0x48);
    }

    /** Bilgi / Döviz / Aylık Yük — Sky Blue (Dark: #38BDF8 Sky 400 | Light: #0284C7 Sky 600) */
    public static Color info() {
        return dark ? new Color(0x38, 0xBD, 0xF8) : new Color(0x02, 0x84, 0xC7);
    }

    /** Mor / Abonelik Sayısı Vurgusu — Violet (Dark: #C084FC Purple 400 | Light: #7C3AED Violet 600) */
    public static Color purple() {
        return dark ? new Color(0xC0, 0x84, 0xFC) : new Color(0x7C, 0x3A, 0xED);
    }

    /**
     * Kategori renklerini aktif temaya (Karanlık / Aydınlık) göre yüksek okunabilirlikte döndürür.
     */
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

    // ==================== BİLEŞEN STİL YARDIMCILARI (PADDING KORUMALI) ====================

    /**
     * Verilen panele iç boşlukları (insets) koruyarak yuvarlatılmış kart arka planı ve 1px kenarlık uygular.
     */
    public static void styleCard(JComponent comp, int arc, int top, int left, int bottom, int right) {
        comp.putClientProperty(FlatClientProperties.STYLE,
                String.format("arc: %d; background: %s", arc, toHex(bgCard())));
        comp.setBorder(new FlatLineBorder(new Insets(top, left, bottom, right), borderColor(), 1f, arc));
    }

    /**
     * Verilen panele iç boşlukları koruyarak yükseltilmiş alt kart arka planı ve 1px kenarlık uygular.
     */
    public static void styleElevatedCard(JComponent comp, int arc, int top, int left, int bottom, int right) {
        comp.putClientProperty(FlatClientProperties.STYLE,
                String.format("arc: %d; background: %s", arc, toHex(bgElevated())));
        comp.setBorder(new FlatLineBorder(new Insets(top, left, bottom, right), borderColor(), 1f, arc));
    }

    /**
     * Verilen panele veya etikete iç boşlukları koruyarak hafif saydam renkli arka plan ve kenarlık uygular.
     */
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

    /**
     * JButton bileşenine kendi iç margin ve hover davranışını bozmadan renkli vurgu stili uygular.
     */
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

    public static Color borderSubtle() {
        return borderColor();
    }

    public static Color primarySoft() {
        return dark ? new Color(99, 102, 241, 38) : new Color(79, 70, 229, 22);
    }

    public static Color primaryBorder() {
        return dark ? new Color(99, 102, 241, 110) : new Color(79, 70, 229, 85);
    }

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
    }

    public static void refreshAllWindows() {
        for (Window w : Window.getWindows()) {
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
