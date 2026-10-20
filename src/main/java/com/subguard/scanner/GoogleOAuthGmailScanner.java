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
 * Kullanıcı şifresi uygulamaya hiçbir zaman girilmez; token yerel diskte saklanır.
 *
 * Gereksinim: Google Cloud Console'dan indirilen "Desktop app" türündeki OAuth istemci
 * dosyası {@code AppData/Local/SubGuard/client_secret.json} konumunda olmalıdır.
 */
public class GoogleOAuthGmailScanner implements InvoiceScanner {

    private static final String APPLICATION_NAME = "SubGuard-Desktop";
    private static final JsonFactory JSON_FACTORY = GsonFactory.getDefaultInstance();
    private static final List<String> SCOPES = List.of(GmailScopes.GMAIL_READONLY);
    private static final String DEFAULT_QUERY =
            "newer_than:180d (subject:fatura OR subject:makbuz OR subject:ödeme OR subject:abonelik "
                    + "OR subject:receipt OR subject:invoice OR subject:payment OR subject:subscription)";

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
        this.workspaceId = workspaceId;
        this.maxMessages = maxMessages;
    }

    public boolean isClientSecretPresent() {
        return Files.exists(clientSecretFile);
    }

    public Path getClientSecretFile() {
        return clientSecretFile;
    }

    /** Kayıtlı Google token'ını siler (Hesaptan Çıkış / farklı hesapla bağlanma). */
    public void signOut() throws IOException {
        Path stored = tokenStoreDir.resolve("StoredCredential");
        Files.deleteIfExists(stored);
    }

    private Credential authorize(NetHttpTransport transport) throws IOException, InvoiceScanException {
        if (!isClientSecretPresent()) {
            throw new InvoiceScanException(
                    "Google OAuth istemci dosyası bulunamadı:\n" + clientSecretFile
                            + "\n\nGoogle Cloud Console → APIs & Services → Credentials → "
                            + "OAuth client ID (Desktop app) oluşturup JSON dosyasını bu konuma kopyalayın.\n"
                            + "İnternet/yetki yoksa 'Demo Faturaları Tara' seçeneğini kullanabilirsiniz.");
        }
        GoogleClientSecrets secrets;
        try (Reader reader = Files.newBufferedReader(clientSecretFile, StandardCharsets.UTF_8)) {
            secrets = GoogleClientSecrets.load(JSON_FACTORY, reader);
        }
        GoogleAuthorizationCodeFlow flow = new GoogleAuthorizationCodeFlow.Builder(
                transport, JSON_FACTORY, secrets, SCOPES)
                .setDataStoreFactory(new FileDataStoreFactory(tokenStoreDir.toFile()))
                .setAccessType("offline")
                .build();
        LocalServerReceiver receiver = new LocalServerReceiver.Builder().setPort(-1).build(); // rastgele boş port
        // Varsayılan tarayıcıda Google onay ekranını açar
        return new AuthorizationCodeInstalledApp(flow, receiver).authorize(workspaceId);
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
                Message msg = gmail.users().messages().get("me", ref.getId()).setFormat("full").execute();
                Map<String, String> headers = extractHeaders(msg.getPayload());
                String body = extractText(msg.getPayload());
                if (body.isBlank() && msg.getSnippet() != null) {
                    body = msg.getSnippet();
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
            throw new InvoiceScanException("Gmail taraması başarısız: " + e.getMessage(), e);
        }
    }

    /** Aynı servisin her ayki faturası tek öneri olarak (en güncel) gösterilir. */
    private List<DetectedSubscription> deduplicate(List<DetectedSubscription> list) {
        Map<String, DetectedSubscription> latest = new LinkedHashMap<>();
        for (DetectedSubscription d : list) {
            latest.merge(d.serviceName(), d,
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

    /** MIME ağacında özyinelemeli (recursive) olarak text/plain, yoksa text/html bulur. */
    private static String extractText(MessagePart part) {
        if (part == null) return "";
        String plain = findPart(part, "text/plain");
        if (plain != null) return plain;
        String html = findPart(part, "text/html");
        return html == null ? "" : html.replaceAll("<[^>]+>", " ");
    }

    private static String findPart(MessagePart part, String mime) {
        if (mime.equalsIgnoreCase(part.getMimeType()) && part.getBody() != null && part.getBody().getData() != null) {
            return new String(Base64.getUrlDecoder().decode(part.getBody().getData()), StandardCharsets.UTF_8);
        }
        if (part.getParts() != null) {
            for (MessagePart child : part.getParts()) {
                String found = findPart(child, mime);
                if (found != null) return found;
            }
        }
        return null;
    }

    @Override
    public String getProviderName() {
        return "Google Gmail (OAuth 2.0)";
    }
}
