package com.subguard;

import com.subguard.model.*;
import com.subguard.model.Currency;
import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.pattern.strategy.TcmbLiveExchangeRateProvider;
import com.subguard.repository.AccountRepository;
import com.subguard.repository.SqliteFinancialRepository;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.ReminderService;
import com.subguard.service.FileReminderDeliveryStore;
import com.subguard.runtime.SystemTrayReminderNotifier;
import com.subguard.ui.MainFrame;
import com.subguard.ui.WelcomeAuthFrame;
import javafx.application.Platform;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * SubLoom Abonelik Yönetim Platformu Başlatıcısı (JavaFX).
 * Bireysel Kullanım (PERSONAL) ve Şirket Yönetimi (COMPANY) çift modlu mimariyi,
 * Ubuntu GDM tarzı hesap seçici giriş ekranını ve SQLite çalışma alanı izolasyonunu başlatır.
 */
public class MainApp {
    private static ReminderService reminders;
    private static SystemTrayReminderNotifier reminderNotifier;

    private static void stopReminders() {
        if (reminders != null) reminders.close();
        if (reminderNotifier != null) reminderNotifier.close();
        reminders = null;
        reminderNotifier = null;
    }

    private static void startReminders(UserAccount account, SqliteFinancialRepository sharedRepository) {
        stopReminders();
        try {
            if (sharedRepository == null || !sharedRepository.isSqliteActive()) return;
            AppConfigManager config = AppConfigManager.getInstance();
            final String wsId = account.getId();
            reminderNotifier = new SystemTrayReminderNotifier();
            reminders = new ReminderService(
                    wsId,
                    () -> sharedRepository.findByWorkspace(wsId),
                    java.time.Clock.system(ReminderService.resolveZoneId(account.getTimeZone())),
                    new FileReminderDeliveryStore(config.getAppDataDir(), wsId),
                    reminderNotifier
            );
            reminders.start();
            reminders.checkNow();
        } catch (RuntimeException e) {
            stopReminders();
            java.util.logging.Logger.getLogger(MainApp.class.getName()).log(
                    java.util.logging.Level.WARNING, "Hatırlatıcı servisi başlatılamadı.", e);
        }
    }

    public static void main(String[] args) {
        AppConfigManager config = AppConfigManager.getInstance();
        MainFrame.applyTheme(config.getThemeMode());

        SqliteFinancialRepository financialRepository = new SqliteFinancialRepository();
        AccountRepository accountRepository = new AccountRepository();
        TcmbLiveExchangeRateProvider rateProvider = new TcmbLiveExchangeRateProvider();

        try {
            rateProvider.refreshRatesFromTcmb();
        } catch (Exception ignored) {
        }

        try {
            Platform.startup(() -> {
                Platform.setImplicitExit(false);
                startApplicationFlow(financialRepository, accountRepository, rateProvider);
            });
        } catch (IllegalStateException alreadyInitialized) {
            Platform.runLater(() -> {
                Platform.setImplicitExit(false);
                startApplicationFlow(financialRepository, accountRepository, rateProvider);
            });
        }
    }

    private static void startApplicationFlow(SqliteFinancialRepository financialRepository,
                                             AccountRepository accountRepository,
                                             TcmbLiveExchangeRateProvider rateProvider) {
        AppConfigManager config = AppConfigManager.getInstance();
        Optional<String> savedAccountId = config.getActiveAccountId();

        if (config.isRememberSession() && savedAccountId.isPresent()) {
            Optional<UserAccount> existing = accountRepository.findById(savedAccountId.get());
            if (existing.isPresent()) {
                UserAccount rememberedAcc = existing.get();
                if (!rememberedAcc.isTutorialCompleted()) {
                    rememberedAcc.setTutorialCompleted(true);
                    accountRepository.updateAccount(rememberedAcc);
                }
                openWorkspaceWindow(rememberedAcc, financialRepository, accountRepository, rateProvider);
                return;
            }
        }

        openWelcomeWindow(financialRepository, accountRepository, rateProvider);
    }

    private static void openWelcomeWindow(SqliteFinancialRepository financialRepository,
                                          AccountRepository accountRepository,
                                          TcmbLiveExchangeRateProvider rateProvider) {
        stopReminders();
        WelcomeAuthFrame welcomeFrame = new WelcomeAuthFrame(accountRepository, authenticatedAccount ->
                openWorkspaceWindow(authenticatedAccount, financialRepository, accountRepository, rateProvider)
        );
        welcomeFrame.setVisible(true);
    }

    private static void openWorkspaceWindow(UserAccount account,
                                            SqliteFinancialRepository financialRepository,
                                            AccountRepository accountRepository,
                                            TcmbLiveExchangeRateProvider rateProvider) {
        stopReminders();
        financialRepository.setCurrentWorkspaceId(account.getId());

        BigDecimal workspaceBudget;
        if (account.isPersonalAccount()) {
            workspaceBudget = new BigDecimal("999999999.00");
        } else {
            workspaceBudget = AppConfigManager.getInstance()
                    .getSavedMonthlyBudgetLimitForWorkspace(account.getId(), new BigDecimal("25000.00"));
        }

        BudgetAnalysisService budgetService = new BudgetAnalysisService(
                financialRepository, rateProvider, workspaceBudget, account.getDefaultCurrency()
        );

        MainFrame mainFrame = new MainFrame(
                budgetService,
                rateProvider,
                financialRepository.isSqliteActive(),
                account,
                accountRepository,
                () -> openWelcomeWindow(financialRepository, accountRepository, rateProvider)
        );
        mainFrame.setVisible(true);
        mainFrame.toFront();
        mainFrame.requestFocus();
        startReminders(account, financialRepository);
    }
}
