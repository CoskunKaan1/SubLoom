package com.subguard.service;

import com.subguard.scanner.GoogleOAuthGmailScanner;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

/** Paths are derived from the authenticated workspace, never from a shared default identity. */
public final class WorkspaceCredentialStore {
    private static final String STORED_CREDENTIAL_FILE = "StoredCredential";
    private static final String ENCRYPTED_PREFIX = "SUBLOOM_CRED_ENC_V1:";

    private WorkspaceCredentialStore() { }

    public static Path gmailDirectory(Path appDataDir, String workspaceId) {
        if (workspaceId == null || workspaceId.isBlank()) {
            throw new IllegalStateException("Gmail bağlantısı için çalışma alanına giriş yapılmalıdır.");
        }
        String safeId = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(workspaceId.trim().getBytes(StandardCharsets.UTF_8));
        return appDataDir.resolve("google_tokens").resolve("workspaces").resolve(safeId);
    }

    public static void deleteGmailCredential(Path appDataDir, String workspaceId) throws IOException {
        // Legacy shared credentials are intentionally neither used nor assigned to any workspace.
        Path directory = gmailDirectory(appDataDir, workspaceId);
        GoogleOAuthGmailScanner.clearWorkspaceCache(workspaceId);
        Files.deleteIfExists(directory.resolve(STORED_CREDENTIAL_FILE));
    }

    /**
     * Encrypts the raw {@code StoredCredential} file on disk using {@link AccountSecurityService#encryptInBackground(String)}
     * (backed by {@link LocalKeyVault} DPAPI/AES-256-GCM) so OAuth refresh/access tokens never sit in plaintext at rest.
     */
    public static void encryptStoredCredentialAtRest(Path tokenDir) throws IOException {
        if (tokenDir == null) return;
        Path credFile = tokenDir.resolve(STORED_CREDENTIAL_FILE);
        if (!Files.isRegularFile(credFile)) return;
        byte[] bytes = Files.readAllBytes(credFile);
        if (bytes.length == 0) return;
        String asText = new String(bytes, StandardCharsets.UTF_8);
        if (asText.startsWith(ENCRYPTED_PREFIX)) {
            return; // Already encrypted at rest
        }
        String base64Raw = Base64.getEncoder().encodeToString(bytes);
        String encrypted = ENCRYPTED_PREFIX + AccountSecurityService.encryptInBackground(base64Raw);
        Files.writeString(credFile, encrypted, StandardCharsets.UTF_8);
    }

    /**
     * Decrypts the {@code StoredCredential} file in-place temporarily before {@code FileDataStoreFactory} reads it.
     */
    public static void decryptStoredCredentialForSession(Path tokenDir) throws IOException {
        if (tokenDir == null) return;
        Path credFile = tokenDir.resolve(STORED_CREDENTIAL_FILE);
        if (!Files.isRegularFile(credFile)) return;
        byte[] bytes = Files.readAllBytes(credFile);
        if (bytes.length == 0) return;
        String asText = new String(bytes, StandardCharsets.UTF_8).trim();
        if (!asText.startsWith(ENCRYPTED_PREFIX)) {
            return; // Plain/legacy format, no decryption needed before reading
        }
        String payload = asText.substring(ENCRYPTED_PREFIX.length());
        String decryptedBase64 = AccountSecurityService.decryptInBackground(payload);
        byte[] rawBytes = Base64.getDecoder().decode(decryptedBase64);
        Files.write(credFile, rawBytes);
    }
}
