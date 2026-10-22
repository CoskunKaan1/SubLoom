package com.subguard.service;

import com.subguard.scanner.GoogleOAuthGmailScanner;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

/** Paths are derived from the authenticated workspace, never from a shared default identity. */
public final class WorkspaceCredentialStore {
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
        Files.deleteIfExists(directory.resolve("StoredCredential"));
    }
}
