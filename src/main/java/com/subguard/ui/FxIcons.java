package com.subguard.ui;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.stage.Stage;

import java.io.InputStream;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * SubLoom Gerçek Marka Logosu ve Vektörel SVG İkon Kütüphanesi.
 * Popüler 72+ dijital ve kurumsal abonelik servisi için yüksek çözünürlüklü gerçek marka logolarını
 * (/logos/*.png) ve SubLoom özel uygulama logosunu (/logos/subloom.png) önbellekli olarak yükler.
 */
public final class FxIcons {

    public static final String APP_LOGO_KEY = "subloom";
    private static final Map<String, Image> BRAND_LOGO_CACHE = new ConcurrentHashMap<>();

    public static final String Sparkles = "M12 3l1.9 5.8a2 2 0 0 0 1.3 1.3L21 12l-5.8 1.9a2 2 0 0 0-1.3 1.3L12 21l-1.9-5.8a2 2 0 0 0-1.3-1.3L3 12l5.8-1.9a2 2 0 0 0 1.3-1.3L12 3z";
    public static final String Globe = "M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20z M2 12h20 M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z";
    public static final String Currency = "M12 1v22 M17 5H9.5a3.5 3.5 0 0 0 0 7h5a3.5 3.5 0 0 1 0 7H6";
    public static final String Download = "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4 M7 10l5 5 5-5 M12 15V3";
    public static final String Folder = "M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z";
    public static final String Shield = "M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z";
    public static final String User = "M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2 M12 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8z";
    public static final String Users = "M17 21v-2a4 4 0 0 0-4-4H5a2 2 0 0 0-4 4v2 M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8z M23 21v-2a4 4 0 0 0-3-3.87 M16 3.13a4 4 0 0 1 0 7.75";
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
    public static final String Settings = "M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 0-4h-.09a1.65 1.65 0 0 0-1.51 1z";
    public static final String Plus = "M12 5v14 M5 12h14";

    private FxIcons() {
    }

    public static Node svg(String pathData, double size, Color color) {
        return svgStroke(pathData, size, color, 2.0);
    }

    public static Image getAppLogoImage() {
        return loadBrandLogoImage(APP_LOGO_KEY);
    }

    public static void applyWindowIcon(Stage stage) {
        if (stage == null) return;
        try {
            Image appLogo = getAppLogoImage();
            if (appLogo != null && !appLogo.isError() && appLogo.getWidth() > 0) {
                if (!stage.getIcons().contains(appLogo)) {
                    stage.getIcons().setAll(appLogo);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public static StackPane createBrandBadge(double size) {
        Image appLogo = getAppLogoImage();
        if (appLogo != null && !appLogo.isError() && appLogo.getWidth() > 0) {
            ImageView iv = new ImageView(appLogo);
            iv.setFitWidth(size);
            iv.setFitHeight(size);
            iv.setPreserveRatio(true);
            iv.setSmooth(true);

            Rectangle clip = new Rectangle(size, size);
            clip.setArcWidth(size * 0.28);
            clip.setArcHeight(size * 0.28);
            iv.setClip(clip);

            StackPane badge = new StackPane(iv);
            badge.setPrefSize(size, size);
            badge.setMinSize(size, size);
            badge.setMaxSize(size, size);
            badge.setAlignment(Pos.CENTER);
            return badge;
        }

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

    /**
     * Servis başlığını normalize ederek /logos/<brandKey>.png dosya anahtarına eşler.
     * Özelden genele doğru sıralanmıştır (ör. "GitHub Copilot" -> "copilot", "Google One" -> "google_one").
     */
    public static String resolveBrandLogoKey(String serviceTitle) {
        if (serviceTitle == null || serviceTitle.isBlank()) {
            return null;
        }
        String norm = serviceTitle.trim()
                .replace('İ', 'i')
                .replace('I', 'i')
                .replace('ı', 'i')
                .replace('Ş', 's')
                .replace('ş', 's')
                .replace('Ğ', 'g')
                .replace('ğ', 'g')
                .replace('Ü', 'u')
                .replace('ü', 'u')
                .replace('Ö', 'o')
                .replace('ö', 'o')
                .replace('Ç', 'c')
                .replace('ç', 'c')
                .toLowerCase(Locale.ROOT);

        if (norm.contains("subloom")) return APP_LOGO_KEY;

        // Dijital Yayın & Medya
        if (norm.contains("netflix")) return "netflix";
        if (norm.contains("spotify")) return "spotify";
        if (norm.contains("youtube")) return "youtube";
        if (norm.contains("disney")) return "disney";
        if (norm.contains("apple music")) return "apple_music";
        if (norm.contains("apple tv")) return "apple_tv";
        if (norm.contains("blutv")) return "blutv";
        if (norm.contains("exxen")) return "exxen";
        if (norm.contains("tod") || norm.contains("bein")) return "tod";
        if (norm.contains("gain")) return "gain";
        if (norm.contains("tv+") || norm.contains("tv plus") || norm.contains("tvplus") || norm.contains("turkcell tv")) return "tvplus";
        if (norm.contains("s sport") || norm.contains("ssport")) return "ssport";
        if (norm.contains("mubi")) return "mubi";
        if (norm.contains("crunchyroll")) return "crunchyroll";

        // Bulut & Altyapı (Amazon / Google / Apple / Microsoft alt servisleri önce kontrol edilir)
        if (norm.contains("aws") || norm.contains("amazon web")) return "aws";
        if (norm.contains("amazon") || norm.contains("prime video") || norm.contains("prime")) return "amazon";
        if (norm.contains("copilot")) return "copilot";
        if (norm.contains("gitlab")) return "gitlab";
        if (norm.contains("github")) return "github";
        if (norm.contains("chatgpt") || norm.contains("openai")) return "chatgpt";
        if (norm.contains("claude") || norm.contains("anthropic")) return "claude";
        if (norm.contains("gemini") || norm.contains("google ai") || norm.contains("google pro")) return "gemini";
        if (norm.contains("google one") || norm.contains("googleone") || norm.contains("google depolama") || norm.contains("google storage")) return "google_one";
        if (norm.contains("google") || norm.contains("workspace")) return "google";
        if (norm.contains("icloud")) return "icloud";
        if (norm.contains("apple") || norm.contains("itunes") || norm.contains("app store")) return "apple";
        if (norm.contains("azure")) return "azure";
        if (norm.contains("onedrive")) return "onedrive";
        if (norm.contains("microsoft") || norm.contains("office") || norm.contains("365")) return "microsoft";
        if (norm.contains("cloudflare")) return "cloudflare";
        if (norm.contains("digitalocean")) return "digitalocean";
        if (norm.contains("dropbox")) return "dropbox";

        // Yazılım, Tasarım, Mühendislik & Kurumsal SaaS
        if (norm.contains("jetbrains") || norm.contains("intellij") || norm.contains("pycharm") || norm.contains("webstorm")) return "jetbrains";
        if (norm.contains("adobe") || norm.contains("photoshop") || norm.contains("illustrator") || norm.contains("creative cloud")) return "adobe";
        if (norm.contains("figma")) return "figma";
        if (norm.contains("canva")) return "canva";
        if (norm.contains("miro")) return "miro";
        if (norm.contains("framer")) return "framer";
        if (norm.contains("sketch")) return "sketch";
        if (norm.contains("slack")) return "slack";
        if (norm.contains("notion")) return "notion";
        if (norm.contains("zoom")) return "zoom";
        if (norm.contains("cursor")) return "cursor";
        if (norm.contains("midjourney")) return "midjourney";
        if (norm.contains("perplexity")) return "perplexity";
        if (norm.contains("docker")) return "docker";
        if (norm.contains("postman")) return "postman";
        if (norm.contains("vercel")) return "vercel";
        if (norm.contains("sentry")) return "sentry";
        if (norm.contains("linear")) return "linear";
        if (norm.contains("jira") || norm.contains("atlassian") || norm.contains("confluence")) return "jira";
        if (norm.contains("trello")) return "trello";
        if (norm.contains("asana")) return "asana";
        if (norm.contains("monday")) return "monday";
        if (norm.contains("hubspot")) return "hubspot";
        if (norm.contains("mailchimp")) return "mailchimp";
        if (norm.contains("semrush")) return "semrush";
        if (norm.contains("ahrefs")) return "ahrefs";
        if (norm.contains("salesforce")) return "salesforce";
        if (norm.contains("linkedin")) return "linkedin";

        // Oyun
        if (norm.contains("xbox") || norm.contains("game pass")) return "xbox";
        if (norm.contains("playstation") || norm.contains("ps plus") || norm.contains("psn")) return "playstation";
        if (norm.contains("discord")) return "discord";
        if (norm.contains("steam")) return "steam";
        if (norm.contains("ea play") || norm.contains("ea sports") || norm.contains("electronic arts")) return "ea_play";

        // Eğitim & Alışveriş Üyelikleri
        if (norm.contains("duolingo")) return "duolingo";
        if (norm.contains("udemy")) return "udemy";
        if (norm.contains("coursera")) return "coursera";
        if (norm.contains("pluralsight")) return "pluralsight";
        if (norm.contains("hepsiburada")) return "hepsiburada";
        if (norm.contains("yemeksepeti")) return "yemeksepeti";
        if (norm.contains("trendyol")) return "trendyol";
        return null;
    }

    private static Image loadBrandLogoImage(String brandKey) {
        if (brandKey == null) return null;
        return BRAND_LOGO_CACHE.computeIfAbsent(brandKey, key -> {
            String resourcePath = "/logos/" + key + ".png";
            try (InputStream is = FxIcons.class.getResourceAsStream(resourcePath)) {
                if (is != null) {
                    return new Image(is);
                }
            } catch (Throwable ignored) {
                // Headless / stub ortamında güvenli geri dönüş
            }
            return null;
        });
    }

    /**
     * Popüler 37+ dijital ve kurumsal servis için yüksek çözünürlüklü gerçek marka logosunu (/logos/*.png)
     * yuvarlatılmış rozet içinde döndürür; özel servis adlarında vektörel rozet üretir.
     */
    public static StackPane createServiceBrandAvatar(String serviceTitle, double size) {
        return createServiceBrandAvatar(serviceTitle, size, ThemePalette.fxPrimary());
    }

    public static StackPane createServiceBrandAvatar(String serviceTitle, double size, Color fallbackColor) {
        if (serviceTitle == null || serviceTitle.isBlank()) {
            return createAvatarBadge("S", size, fallbackColor);
        }

        String brandKey = resolveBrandLogoKey(serviceTitle);
        Image logoImg = loadBrandLogoImage(brandKey);
        if (logoImg != null && !logoImg.isError() && logoImg.getWidth() > 0) {
            ImageView iv = new ImageView(logoImg);
            iv.setFitWidth(size);
            iv.setFitHeight(size);
            iv.setPreserveRatio(true);
            iv.setSmooth(true);

            Rectangle clip = new Rectangle(size, size);
            clip.setArcWidth(size * 0.28);
            clip.setArcHeight(size * 0.28);
            iv.setClip(clip);

            StackPane badge = new StackPane(iv);
            badge.setPrefSize(size, size);
            badge.setMinSize(size, size);
            badge.setMaxSize(size, size);
            badge.setAlignment(Pos.CENTER);
            return badge;
        }

        // Özel / bilinmeyen servis adları için renkli vektörel yedek rozet
        String lower = serviceTitle.trim().toLowerCase(Locale.ROOT);
        Color brandColor = fallbackColor;
        String symbol = serviceTitle.trim().substring(0, 1).toUpperCase(Locale.ROOT);
        String svgGlyph = null;

        if (lower.contains("netflix")) {
            brandColor = Color.rgb(229, 9, 20);
            symbol = "N";
        } else if (lower.contains("spotify")) {
            brandColor = Color.rgb(29, 185, 84);
            svgGlyph = "M4 9c5-2 11-2 16 1 M5 13c4-1.5 9-1.5 13 1 M6 17c3-1 7-1 10 0.8";
        } else if (lower.contains("youtube")) {
            brandColor = Color.rgb(255, 0, 51);
            svgGlyph = "M5 3l14 9-14 9V3z";
        } else if (lower.contains("github") || lower.contains("copilot")) {
            brandColor = Color.rgb(139, 92, 246);
            svgGlyph = "M16 18l6-6-6-6 M8 6l-6 6 6 6";
        } else if (lower.contains("chatgpt") || lower.contains("openai")) {
            brandColor = Color.rgb(16, 163, 127);
            svgGlyph = Sparkles;
        } else if (lower.contains("icloud") || lower.contains("apple")) {
            brandColor = Color.rgb(56, 189, 248);
            svgGlyph = "M18 10h-1.26A8 8 0 1 0 9 20h9a5 5 0 0 0 0-10z";
        } else if (lower.contains("microsoft") || lower.contains("office") || lower.contains("365")) {
            brandColor = Color.rgb(0, 120, 212);
            svgGlyph = Dashboard;
        }

        Rectangle bg = new Rectangle(size, size);
        bg.setArcWidth(size * 0.35);
        bg.setArcHeight(size * 0.35);
        bg.setFill(Color.color(brandColor.getRed(), brandColor.getGreen(), brandColor.getBlue(), 0.20));
        bg.setStroke(Color.color(brandColor.getRed(), brandColor.getGreen(), brandColor.getBlue(), 0.55));
        bg.setStrokeWidth(1.3);

        Node centerNode;
        if (svgGlyph != null) {
            centerNode = svgStroke(svgGlyph, size * 0.48, brandColor, 2.2);
        } else {
            double fontSize = symbol.length() >= 3 ? size * 0.30 : (symbol.length() == 2 ? size * 0.36 : size * 0.44);
            Label lbl = new Label(symbol);
            lbl.setStyle(String.format("-fx-font-weight: 800; -fx-font-size: %.1fpx; -fx-text-fill: #%02X%02X%02X;",
                    fontSize,
                    (int) Math.round(brandColor.getRed() * 255),
                    (int) Math.round(brandColor.getGreen() * 255),
                    (int) Math.round(brandColor.getBlue() * 255)));
            centerNode = lbl;
        }

        StackPane badge = new StackPane(bg, centerNode);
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

    public static Node close(double size, Color color) {
        return svg("M18 6L6 18 M6 6l12 12", size, color);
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
