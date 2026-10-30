package com.subguard.scanner;

import com.google.api.client.auth.oauth2.Credential;
import com.google.api.client.extensions.java6.auth.oauth2.AuthorizationCodeInstalledApp;
import com.google.api.client.extensions.jetty.auth.oauth2.LocalServerReceiver;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeFlow;
import com.google.api.client.googleapis.auth.oauth2.GoogleClientSecrets;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.JsonFactory;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.client.util.store.FileDataStoreFactory;
import com.google.api.services.gmail.Gmail;
import com.google.api.services.gmail.GmailScopes;
import com.google.api.services.gmail.model.ListMessagesResponse;
import com.google.api.services.gmail.model.Message;
import com.google.api.services.gmail.model.MessagePart;
import com.google.api.services.gmail.model.MessagePartHeader;

import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.service.WorkspaceCredentialStore;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

/**
 * Adım 5 Strategy (Çevrimiçi Mod): Google OAuth 2.0 ile kullanıcıdan tarayıcı üzerinden
 * salt-okunur (gmail.readonly) izin alır ve Gmail REST API ile fatura e-postalarını tarar.
 * Kullanıcı şifresi uygulamaya hiçbir zaman girilmez; token yerel diskte çalışma alanına özel saklanır.
 *
 * Gereksinim: Google Cloud Console'dan indirilen "Desktop app" türündeki OAuth istemci
 * dosyası {@code AppData/Local/SubGuard/client_secret.json} konumunda olmalıdır.
 */
public class GoogleOAuthGmailScanner implements InvoiceScanner {

    private static final String APPLICATION_NAME = "SubGuard-Desktop";
    private static final JsonFactory JSON_FACTORY = GsonFactory.getDefaultInstance();
    private static final List<String> SCOPES = List.of(GmailScopes.GMAIL_READONLY);
    private static final String DEFAULT_QUERY =
            "newer_than:365d -category:promotions -category:social -category:forums ("
                    + "fatura OR faturanız OR makbuz OR makbuzunuz OR \"ödeme onayı\" OR \"ödeme makbuzu\" "
                    + "OR receipt OR invoice "
                    + "OR \"Google Play siparişiniz\" OR \"Google One\" OR \"Google AI\" OR \"Gemini\" "
                    + "OR from:googleplay-noreply@google.com OR from:payments-noreply@google.com "
                    + "OR from:googleone-noreply@google.com OR from:no_reply@email.apple.com"
                    + ")";

    private static final Map<String, Message> MESSAGE_CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    private final Path clientSecretFile;
    private final Path tokenStoreDir;
    private final int maxMessages;
    private final String workspaceId;

    public GoogleOAuthGmailScanner(Path appDataDir, int maxMessages) {
        this(appDataDir, maxMessages, AppConfigManager.getInstance().getActiveAccountId()
                .orElseThrow(() -> new IllegalStateException("Gmail için önce çalışma alanına giriş yapın.")));
    }

    public GoogleOAuthGmailScanner(Path appDataDir, int maxMessages, String workspaceId) {
        this.clientSecretFile = appDataDir.resolve("client_secret.json");
        this.tokenStoreDir = WorkspaceCredentialStore.gmailDirectory(appDataDir, workspaceId);
        this.workspaceId = workspaceId.trim();
        this.maxMessages = maxMessages;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public Path getTokenStoreDir() {
        return tokenStoreDir;
    }

    public boolean isClientSecretPresent() {
        return Files.exists(clientSecretFile);
    }

    public Path getClientSecretFile() {
        return clientSecretFile;
    }

    /**
     * Kullanıcının seçtiği Google OAuth JSON dosyasını doğrular ve uygulama veri dizinine
     * {@code client_secret.json} olarak kopyalar.
     */
    public static Path installClientSecretFile(Path appDataDir, Path sourceFile) throws IOException {
        if (appDataDir == null || sourceFile == null || !Files.isRegularFile(sourceFile)) {
            throw new IllegalArgumentException("Geçerli bir client_secret.json dosyası seçilmelidir.");
        }
        String content = Files.readString(sourceFile, StandardCharsets.UTF_8);
        return installClientSecretJsonContent(appDataDir, content);
    }

    /**
     * Ham Google OAuth JSON metnini doğrular ve uygulama veri dizinine {@code client_secret.json} olarak kaydeder.
     */
    public static Path installClientSecretJsonContent(Path appDataDir, String jsonContent) throws IOException {
        if (appDataDir == null || jsonContent == null || jsonContent.isBlank()) {
            throw new IllegalArgumentException("Geçerli bir client_secret.json içeriği girilmelidir.");
        }
        String trimmed = jsonContent.trim();
        if (!trimmed.contains("client_id") || (!trimmed.contains("installed") && !trimmed.contains("web"))) {
            throw new IllegalArgumentException("Girilen JSON geçerli bir Google OAuth 2.0 istemci (client_secret.json) yapısı içermiyor.");
        }
        Files.createDirectories(appDataDir);
        Path target = appDataDir.resolve("client_secret.json");
        Files.writeString(target, trimmed, StandardCharsets.UTF_8);
        return target;
    }

    public Path installClientSecretFile(Path sourceFile) throws IOException {
        return installClientSecretFile(clientSecretFile.getParent(), sourceFile);
    }

    public static void clearWorkspaceCache(String workspaceId) {
        if (workspaceId == null || workspaceId.isBlank()) return;
        String prefix = workspaceId.trim() + ":";
        MESSAGE_CACHE.keySet().removeIf(k -> k.startsWith(prefix));
    }

    /** Kayıtlı Google token'ını yalnızca bu çalışma alanı için siler. */
    public void signOut() throws IOException {
        clearWorkspaceCache(workspaceId);
        Path stored = tokenStoreDir.resolve("StoredCredential");
        Files.deleteIfExists(stored);
    }

    private Credential authorize(NetHttpTransport transport) throws IOException, InvoiceScanException {
        if (!isClientSecretPresent()) {
            throw new InvoiceScanException(
                    "Google OAuth istemci dosyası bulunamadı (" + clientSecretFile.getFileName() + "). "
                            + "Lütfen client_secret.json dosyasını ekleyin veya 'Demo EML' seçeneğini kullanın.");
        }
        GoogleClientSecrets secrets;
        try (Reader reader = Files.newBufferedReader(clientSecretFile, StandardCharsets.UTF_8)) {
            secrets = GoogleClientSecrets.load(JSON_FACTORY, reader);
        }
        WorkspaceCredentialStore.decryptStoredCredentialForSession(tokenStoreDir);
        try {
            GoogleAuthorizationCodeFlow flow = new GoogleAuthorizationCodeFlow.Builder(
                    transport, JSON_FACTORY, secrets, SCOPES)
                    .setDataStoreFactory(new FileDataStoreFactory(tokenStoreDir.toFile()))
                    .setAccessType("offline")
                    .build();
            LocalServerReceiver receiver = new LocalServerReceiver.Builder().setPort(-1).build(); // rastgele boş port
            // Varsayılan tarayıcıda Google onay ekranını açar
            return new AuthorizationCodeInstalledApp(flow, receiver).authorize(workspaceId);
        } finally {
            try {
                WorkspaceCredentialStore.encryptStoredCredentialAtRest(tokenStoreDir);
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public List<DetectedSubscription> scanInvoices() throws InvoiceScanException {
        try {
            NetHttpTransport transport = GoogleNetHttpTransport.newTrustedTransport();
            Gmail gmail = new Gmail.Builder(transport, JSON_FACTORY, authorize(transport))
                    .setApplicationName(APPLICATION_NAME)
                    .build();

            String accountEmail = gmail.users().getProfile("me").execute().getEmailAddress();

            ListMessagesResponse list = gmail.users().messages().list("me")
                    .setQ(DEFAULT_QUERY)
                    .setMaxResults((long) maxMessages)
                    .execute();

            List<DetectedSubscription> results = new ArrayList<>();
            if (list.getMessages() == null) {
                return results;
            }
            for (Message ref : list.getMessages()) {
                Message msg;
                try {
                    msg = fetchMessageWithRetry(gmail, ref.getId());
                } catch (Exception msgEx) {
                    if (isRateLimitError(msgEx)) {
                        if (!results.isEmpty()) {
                            break;
                        }
                        throw new InvoiceScanException(
                                "Gmail API dakika sorgu kotası doldu (403 Rate Limit). Lütfen 30-60 saniye bekleyip tekrar deneyin.",
                                msgEx);
                    }
                    continue;
                }
                if (msg == null) continue;

                Map<String, String> headers = extractHeaders(msg.getPayload());
                String body = extractText(msg.getPayload());
                if (msg.getSnippet() != null && !msg.getSnippet().isBlank()) {
                    body = body + "\n" + msg.getSnippet();
                }
                LocalDate date = msg.getInternalDate() == null ? LocalDate.now()
                        : Instant.ofEpochMilli(msg.getInternalDate()).atZone(ZoneId.systemDefault()).toLocalDate();

                InvoiceTextParser.parse(headers.get("from"), headers.get("subject"), body,
                                date, accountEmail, "Gmail: " + ref.getId())
                        .ifPresent(results::add);
            }
            return deduplicate(results);
        } catch (InvoiceScanException e) {
            throw e;
        } catch (Exception e) {
            if (isRateLimitError(e)) {
                throw new InvoiceScanException(
                        "Gmail API dakika sorgu kotası doldu (403 Rate Limit). Lütfen 30-60 saniye bekleyip tekrar deneyin.",
                        e);
            }
            throw new InvoiceScanException("Gmail taraması başarısız: " + summarizeErrorMessage(e.getMessage()), e);
        }
    }

    private Message fetchMessageWithRetry(Gmail gmail, String messageId) throws Exception {
        String cacheKey = workspaceId + ":" + messageId;
        Message cached = MESSAGE_CACHE.get(cacheKey);
        if (cached != null) {
            return cached;
        }
        long[] backoffsMs = {600L, 1500L, 3000L};
        Exception lastEx = null;
        for (int attempt = 0; attempt <= backoffsMs.length; attempt++) {
            try {
                Thread.sleep(30L);
                Message fetched = gmail.users().messages().get("me", messageId).setFormat("full").execute();
                if (fetched != null) {
                    MESSAGE_CACHE.put(cacheKey, fetched);
                }
                return fetched;
            } catch (Exception ex) {
                lastEx = ex;
                if (isRateLimitError(ex) && attempt < backoffsMs.length) {
                    try {
                        Thread.sleep(backoffsMs[attempt]);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw ex;
                    }
                } else {
                    throw ex;
                }
            }
        }
        throw lastEx;
    }

    private static boolean isRateLimitError(Throwable t) {
        if (t == null || t.getMessage() == null) return false;
        String m = t.getMessage();
        return m.contains("RATE_LIMIT_EXCEEDED")
                || m.contains("rateLimitExceeded")
                || m.contains("userRateLimitExceeded")
                || m.contains("quotaExceeded")
                || m.contains("429");
    }

    private static String summarizeErrorMessage(String raw) {
        if (raw == null || raw.isBlank()) return "Bilinmeyen hata";
        String firstLine = raw.lines().findFirst().orElse(raw).trim();
        return firstLine.length() > 140 ? firstLine.substring(0, 140) + "..." : firstLine;
    }

    /** Aynı servisin her ayki faturası tek öneri olarak (en güncel) gösterilir. */
    private List<DetectedSubscription> deduplicate(List<DetectedSubscription> list) {
        Map<String, DetectedSubscription> latest = new LinkedHashMap<>();
        for (DetectedSubscription d : list) {
            String key = InvoiceTextParser.normalizeForSearch(d.serviceName());
            latest.merge(key, d,
                    (a, b) -> a.invoiceDate().isAfter(b.invoiceDate()) ? a : b);
        }
        return new ArrayList<>(latest.values());
    }

    private static Map<String, String> extractHeaders(MessagePart payload) {
        Map<String, String> map = new HashMap<>();
        if (payload != null && payload.getHeaders() != null) {
            for (MessagePartHeader h : payload.getHeaders()) {
                map.putIfAbsent(h.getName().toLowerCase(Locale.ROOT), h.getValue());
            }
        }
        return map;
    }

    /**
     * MIME ağacındaki tüm text/plain ve text/html bölümlerini birleştirerek döndürür.
     * Google Play / Google One gibi servislerde özet tablo yalnızca text/html içinde yer alabildiğinden
     * her iki bölüm de birleştirilir ve HTML etiketleri/varlıkları temizlenir.
     */
    private static String extractText(MessagePart part) {
        if (part == null) return "";
        StringBuilder combined = new StringBuilder();
        List<String> plains = new ArrayList<>();
        List<String> htmls = new ArrayList<>();
        collectParts(part, "text/plain", plains);
        collectParts(part, "text/html", htmls);

        for (String p : plains) {
            combined.append(p).append('\n');
        }
        for (String h : htmls) {
            combined.append(InvoiceTextParser.cleanHtmlToText(h)).append('\n');
        }
        return combined.toString();
    }

    private static void collectParts(MessagePart part, String mime, List<String> acc) {
        if (part == null) return;
        String partMime = part.getMimeType();
        if (partMime != null && partMime.toLowerCase(Locale.ROOT).startsWith(mime)
                && part.getBody() != null && part.getBody().getData() != null) {
            try {
                String decoded = new String(Base64.getUrlDecoder().decode(part.getBody().getData()), StandardCharsets.UTF_8);
                if (!decoded.isBlank()) {
                    acc.add(decoded);
                }
            } catch (IllegalArgumentException ignored) {
            }
        }
        if (part.getParts() != null) {
            for (MessagePart child : part.getParts()) {
                collectParts(child, mime, acc);
            }
        }
    }

    @Override
    public String getProviderName() {
        return "Google Gmail (OAuth 2.0)";
    }
}
