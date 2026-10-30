package com.subguard.service;

import com.subguard.util.I18n;
import java.util.logging.Logger;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Uygulama sürüm kontrolü ve Microsoft Store / GitHub Releases güncelleme denetimi yapan servis.
 */
public final class UpdateCheckerService {

    private static final Logger LOGGER = Logger.getLogger(UpdateCheckerService.class.getName());
    public static final String CURRENT_VERSION = "2.5.0";
    public static final String DISTRIBUTION_CHANNEL = "Windows Desktop / Microsoft Store Edition";
    private static final String GITHUB_LATEST_RELEASE_API = "https://api.github.com/repos/subloom/subloom/releases/latest";
    private static final Pattern TAG_PATTERN = Pattern.compile("\"tag_name\"\\s*:\\s*\"v?([^\"]+)\"");

    public record UpdateCheckResult(
            String currentVersion,
            String latestVersion,
            boolean updateAvailable,
            String releaseDate,
            List<String> releaseHighlights,
            String downloadUrl
    ) {}

    private UpdateCheckerService() {
    }

    public static UpdateCheckResult checkForUpdates() {
        List<String> defaultHighlights = List.of(
                I18n.trEn("30+ popüler servis için vektörel marka avatarları ve Ctrl+K Hızlı Komut Paleti",
                        "Vector brand avatars for 30+ popular services and Ctrl+K Command Palette"),
                I18n.trEn("7x6 interaktif aylık ödeme takvimi ızgarası ve gerçekleşen ödeme defteri (Payment Ledger)",
                        "7x6 interactive monthly billing calendar grid and realized Payment Ledger"),
                I18n.trEn("AES-256-GCM şifreli yedekleme (.enc), kurumsal denetim izi (Audit Log) ve çalışan offboarding",
                        "AES-256-GCM encrypted backup (.enc), corporate Audit Log, and employee offboarding"),
                I18n.trEn("Fatura tarayıcıda akıllı fiyat artışı tespiti ve 16-sayfa Kurumsal Yönetici Özeti PDF raporu",
                        "Smart price increase detection in invoice scanner and Executive Summary PDF report")
        );
        try {
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(3))
                    .build();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(GITHUB_LATEST_RELEASE_API))
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "SubLoom-Desktop/" + CURRENT_VERSION)
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200 && response.body() != null) {
                Matcher matcher = TAG_PATTERN.matcher(response.body());
                if (matcher.find()) {
                    String latest = matcher.group(1).trim();
                    boolean newer = compareVersions(latest, CURRENT_VERSION) > 0;
                    return new UpdateCheckResult(
                            CURRENT_VERSION,
                            latest,
                            newer,
                            "2026-10",
                            defaultHighlights,
                            "https://github.com/subloom/subloom/releases"
                    );
                }
            }
        } catch (Exception e) {
            LOGGER.fine("Çevrimiçi sürüm kontrolü tamamlanamadı, yerel sürüm bilgisi döndürülüyor: " + e.getMessage());
        }

        return new UpdateCheckResult(
                CURRENT_VERSION,
                CURRENT_VERSION,
                false,
                "2026-10",
                defaultHighlights,
                "https://apps.microsoft.com"
        );
    }

    public static int compareVersions(String v1, String v2) {
        if (v1 == null || v2 == null) return 0;
        String[] parts1 = v1.replaceAll("[^0-9.]", "").split("\\.");
        String[] parts2 = v2.replaceAll("[^0-9.]", "").split("\\.");
        int len = Math.max(parts1.length, parts2.length);
        for (int i = 0; i < len; i++) {
            int p1 = i < parts1.length && !parts1[i].isEmpty() ? Integer.parseInt(parts1[i]) : 0;
            int p2 = i < parts2.length && !parts2[i].isEmpty() ? Integer.parseInt(parts2[i]) : 0;
            if (p1 != p2) {
                return Integer.compare(p1, p2);
            }
        }
        return 0;
    }
}
