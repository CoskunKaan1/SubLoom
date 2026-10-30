package com.subguard;

import com.subguard.model.*;
import com.subguard.model.Currency;
import com.subguard.repository.AccountRepository;
import com.subguard.repository.SqliteFinancialRepository;
import com.subguard.scanner.GoogleOAuthGmailScanner;
import com.subguard.service.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WorkspaceCredentialTest {
    @TempDir Path dir;

    private Path credential(String workspace) throws Exception {
        Path folder = WorkspaceCredentialStore.gmailDirectory(dir, workspace);
        Files.createDirectories(folder);
        Path file = folder.resolve("StoredCredential");
        Files.writeString(file, "test-only-marker");
        return file;
    }

    @Test
    void signingOutOnlyDeletesTheSelectedWorkspaceAndNeverUsesSharedLegacyTokens() throws Exception {
        Path first = credential("personal"), second = credential("company");
        Path legacy = dir.resolve("google_tokens/StoredCredential");
        Files.createDirectories(legacy.getParent());
        Files.writeString(legacy, "legacy-test-marker");
        GoogleOAuthGmailScanner personalScanner = new GoogleOAuthGmailScanner(dir, 50, "personal");
        GoogleOAuthGmailScanner companyScanner = new GoogleOAuthGmailScanner(dir, 50, "company");
        assertNotEquals(personalScanner.getTokenStoreDir(), companyScanner.getTokenStoreDir());
        personalScanner.signOut();
        assertFalse(Files.exists(first));
        assertTrue(Files.exists(second));
        assertTrue(Files.exists(legacy));
        assertNotEquals(first, second);
    }

    @Test
    void credentialPathsRequireAnIdentityAndCannotEscapeTheTokenDirectory() {
        assertThrows(IllegalStateException.class, () -> new GoogleOAuthGmailScanner(dir, 50, ""));
        assertThrows(IllegalStateException.class, () -> WorkspaceCredentialStore.gmailDirectory(dir, null));
        assertTrue(WorkspaceCredentialStore.gmailDirectory(dir, "../../escape").normalize()
                .startsWith(dir.resolve("google_tokens/workspaces")));
    }

    @Test
    void deletingAnAccountRemovesItsGoogleCredentialAndReminderHistoryOnly() throws Exception {
        Path db = dir.resolve("subguard.db");
        new SqliteFinancialRepository(db);
        var repo = new AccountRepository(db);
        var account = repo.registerAccount(AccountType.PERSONAL, "Tester", "test@example.com", "LongPassword123!",
                "Test", "TRY", "Europe/Istanbul", List.of(
                        new AgreementAcceptance(null, LegalContractService.TERMS_OF_USE, LegalContractService.CURRENT_VERSION, true),
                        new AgreementAcceptance(null, LegalContractService.PRIVACY_POLICY, LegalContractService.CURRENT_VERSION, true)));
        Path mine = credential(account.getId()), other = credential("other");
        new FileReminderDeliveryStore(dir, account.getId()).markDelivered(new ReminderService.Reminder(
                account.getId(), "record", "Test", "renewal", LocalDate.now(), 3));
        repo.deleteAccountAndData(account.getId());
        assertTrue(repo.findById(account.getId()).isEmpty());
        assertFalse(Files.exists(mine)); assertTrue(Files.exists(other));
        assertFalse(Files.exists(FileReminderDeliveryStore.fileFor(dir, account.getId())));
    }
}
