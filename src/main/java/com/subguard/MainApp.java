package com.subguard;

import com.subguard.model.*;
import com.subguard.pattern.factory.FinancialRecordFactory;
import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.pattern.strategy.TcmbLiveExchangeRateProvider;
import com.subguard.repository.AccountRepository;
import com.subguard.repository.SqliteFinancialRepository;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.ui.MainFrame;
import com.subguard.ui.WelcomeAuthFrame;
import javafx.application.Platform;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

/**
 * SubLoom Abonelik Yönetim Platformu Başlatıcısı (JavaFX).
 * Bireysel Kullanım (PERSONAL) ve Şirket Yönetimi (COMPANY) çift modlu mimariyi,
 * Ubuntu GDM tarzı hesap seçici giriş ekranını ve SQLite çalışma alanı izolasyonunu başlatır.
 */
public class MainApp {

    public static void main(String[] args) {
        AppConfigManager config = AppConfigManager.getInstance();
        MainFrame.applyTheme(config.isDarkThemePreferred());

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
                openWorkspaceWindow(existing.get(), financialRepository, accountRepository, rateProvider);
                return;
            }
        }

        openWelcomeWindow(financialRepository, accountRepository, rateProvider);
    }

    private static void openWelcomeWindow(SqliteFinancialRepository financialRepository,
                                          AccountRepository accountRepository,
                                          TcmbLiveExchangeRateProvider rateProvider) {
        WelcomeAuthFrame welcomeFrame = new WelcomeAuthFrame(accountRepository, authenticatedAccount ->
                openWorkspaceWindow(authenticatedAccount, financialRepository, accountRepository, rateProvider)
        );
        welcomeFrame.setVisible(true);
    }

    private static void openWorkspaceWindow(UserAccount account,
                                            SqliteFinancialRepository financialRepository,
                                            AccountRepository accountRepository,
                                            TcmbLiveExchangeRateProvider rateProvider) {
        WelcomeAuthFrame.closeAllWelcomeStages();
        financialRepository.setCurrentWorkspaceId(account.getId());

        BigDecimal workspaceBudget;
        if (account.isPersonalAccount()) {
            // Bireysel planda bütçe limiti kavramı kaldırılmıştır; yalnızca harcamalar takip edilir.
            workspaceBudget = new BigDecimal("999999999.00");
        } else {
            workspaceBudget = AppConfigManager.getInstance()
                    .getSavedMonthlyBudgetLimitForWorkspace(account.getId());
            if (workspaceBudget.compareTo(new BigDecimal("2500.00")) == 0) {
                workspaceBudget = new BigDecimal("25000.00");
            }
        }

        BudgetAnalysisService budgetService = new BudgetAnalysisService(
                financialRepository, rateProvider, workspaceBudget
        );

        if (account.isCompanyAccount()) {
            budgetService.sanitizeCompanyStudentRecords(account.getEmail());
        }

        if (financialRepository.count() == 0) {
            seedWorkspaceStarterData(account, budgetService);
        }

        budgetService.syncSubscriptionCatalogPrices();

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
    }

    private static void seedWorkspaceStarterData(UserAccount account, BudgetAnalysisService budgetService) {
        LocalDate today = LocalDate.now();

        if (account.isPersonalAccount()) {
            Subscription netflix = FinancialRecordFactory.createSubscription(
                BillingCycle.MONTHLY, "Netflix (Standart Plan)", new BigDecimal("229.99"),
                Currency.TRY, Category.STREAMING, today.minusMonths(2).plusDays(4), account.getEmail()
            );
            netflix.setWorkspaceId(account.getId());
            budgetService.addRecord(netflix);

            Subscription spotify = FinancialRecordFactory.createSubscription(
                BillingCycle.MONTHLY, "Spotify (Bireysel)", new BigDecimal("59.99"),
                Currency.TRY, Category.STREAMING, today.minusMonths(5).plusDays(11), account.getEmail()
            );
            spotify.setWorkspaceId(account.getId());
            budgetService.addRecord(spotify);

            Subscription icloud = FinancialRecordFactory.createSubscription(
                BillingCycle.MONTHLY, "Apple iCloud+ (200 GB)", new BigDecimal("39.99"),
                Currency.TRY, Category.CLOUD, today.minusMonths(3).plusDays(8), account.getEmail()
            );
            icloud.setWorkspaceId(account.getId());
            budgetService.addRecord(icloud);
        } else {
            Subscription github = FinancialRecordFactory.createSubscription(
                BillingCycle.MONTHLY, "GitHub Team & Copilot", new BigDecimal("190.00"),
                Currency.USD, Category.SOFTWARE, today.minusMonths(3).plusDays(5), account.getEmail()
            );
            github.setWorkspaceId(account.getId());
            github.setDepartment("Mühendislik");
            github.setLicenseTotalSeats(15);
            github.setLicenseUsedSeats(13);
            budgetService.addRecord(github);

            Subscription figma = FinancialRecordFactory.createSubscription(
                BillingCycle.MONTHLY, "Figma Organization", new BigDecimal("135.00"),
                Currency.EUR, Category.SOFTWARE, today.minusMonths(2).plusDays(9), account.getEmail()
            );
            figma.setWorkspaceId(account.getId());
            figma.setDepartment("Tasarım");
            figma.setLicenseTotalSeats(10);
            figma.setLicenseUsedSeats(8);
            budgetService.addRecord(figma);

            AnnualSubscription jetbrains = FinancialRecordFactory.createDiscountedAnnualSubscription(
                "JetBrains (All Products Pack)", new BigDecimal("1200.00"),
                Currency.EUR, Category.SOFTWARE, today.minusMonths(11).plusDays(6),
                account.getEmail(), new BigDecimal("15")
            );
            jetbrains.setWorkspaceId(account.getId());
            jetbrains.setDepartment("Mühendislik");
            jetbrains.setLicenseTotalSeats(8);
            jetbrains.setLicenseUsedSeats(8);
            budgetService.addRecord(jetbrains);
        }
    }
}
