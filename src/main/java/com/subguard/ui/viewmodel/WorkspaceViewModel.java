package com.subguard.ui.viewmodel;

import com.subguard.model.AccountType;
import com.subguard.model.Currency;
import com.subguard.model.Subscription;
import com.subguard.model.UserAccount;
import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.pattern.strategy.ExchangeRateProvider;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.util.I18n;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * MVVM Katmanı: Aktif kullanıcı hesabını ({@link UserAccount}), çalışma alanı (workspace)
 * bilgilerini, baz para birimi tercihini, canlı TCMB döviz kurlarını ve üst/alt durum
 * rozetlerini reaktif JavaFX {@code Property} nesneleriyle yöneten ViewModel sınıfı.
 */
public class WorkspaceViewModel {

    private final ReadOnlyObjectWrapper<UserAccount> currentAccount = new ReadOnlyObjectWrapper<>();
    private final ReadOnlyObjectWrapper<Currency> baseCurrency = new ReadOnlyObjectWrapper<>(Currency.TRY);
    private final BooleanProperty companyMode = new SimpleBooleanProperty(false);

    private final StringProperty windowTitle = new SimpleStringProperty("");
    private final StringProperty statusBarText = new SimpleStringProperty("");
    private final StringProperty usdRateFormatted = new SimpleStringProperty("0.00 ₺");
    private final StringProperty eurRateFormatted = new SimpleStringProperty("0.00 ₺");
    private final StringProperty gbpRateFormatted = new SimpleStringProperty("0.00 ₺");
    private final StringProperty budgetBadgeText = new SimpleStringProperty("");
    private final StringProperty upcomingAlertBadgeText = new SimpleStringProperty("");

    private final BudgetAnalysisService budgetService;
    private final ExchangeRateProvider rateProvider;
    private final boolean sqliteActive;

    public WorkspaceViewModel(UserAccount account,
                              BudgetAnalysisService budgetService,
                              ExchangeRateProvider rateProvider,
                              boolean sqliteActive) {
        this.budgetService = Objects.requireNonNull(budgetService, "budgetService boş olamaz");
        this.rateProvider = Objects.requireNonNull(rateProvider, "rateProvider boş olamaz");
        this.sqliteActive = sqliteActive;
        setCurrentAccount(account);
    }

    public ReadOnlyObjectProperty<UserAccount> currentAccountProperty() {
        return currentAccount.getReadOnlyProperty();
    }

    public UserAccount getCurrentAccount() {
        return currentAccount.get();
    }

    public final void setCurrentAccount(UserAccount account) {
        Objects.requireNonNull(account, "Aktif kullanıcı hesabı boş olamaz");
        currentAccount.set(account);
        companyMode.set(account.getAccountType() == AccountType.COMPANY);
        setBaseCurrency(account.getDefaultCurrency());
        String wsLabel = I18n.translateWorkspaceName(account.getWorkspaceName());
        windowTitle.set("SubLoom — " + wsLabel
                + " (" + account.getAccountType().getDisplayName() + ")");
        statusBarText.set("SubLoom • " + I18n.trEn("Çalışma Alanı: ", "Workspace: ")
                + wsLabel
                + " (" + account.getAccountType().getDisplayName() + ") • "
                + (sqliteActive ? "SQLite" : "Memory"));
        refreshLiveBadges();
    }

    public ReadOnlyObjectProperty<Currency> baseCurrencyProperty() {
        return baseCurrency.getReadOnlyProperty();
    }

    public Currency getBaseCurrency() {
        return baseCurrency.get();
    }

    public void setBaseCurrency(Currency currency) {
        Currency target = currency == null ? Currency.TRY : currency;
        baseCurrency.set(target);
        budgetService.setBaseCurrency(target);
        refreshLiveBadges();
    }

    public BooleanProperty companyModeProperty() {
        return companyMode;
    }

    public boolean isCompanyMode() {
        return companyMode.get();
    }

    public StringProperty windowTitleProperty() {
        return windowTitle;
    }

    public StringProperty statusBarTextProperty() {
        return statusBarText;
    }

    public void setStatusBarMessage(String message) {
        statusBarText.set(message == null ? "" : message);
    }

    public StringProperty usdRateFormattedProperty() {
        return usdRateFormatted;
    }

    public StringProperty eurRateFormattedProperty() {
        return eurRateFormatted;
    }

    public StringProperty gbpRateFormattedProperty() {
        return gbpRateFormatted;
    }

    public StringProperty budgetBadgeTextProperty() {
        return budgetBadgeText;
    }

    public StringProperty upcomingAlertBadgeTextProperty() {
        return upcomingAlertBadgeText;
    }

    public void updateCorporateBudgetLimit(BigDecimal newLimit) {
        budgetService.setMonthlyBudgetLimitTRY(newLimit);
        UserAccount acc = getCurrentAccount();
        if (acc != null) {
            AppConfigManager.getInstance().setSavedMonthlyBudgetLimitForWorkspace(acc.getId(), newLimit);
        }
        refreshLiveBadges();
    }

    public void refreshLiveBadges() {
        usdRateFormatted.set(String.format("%.2f ₺", rateProvider.getRateToTRY(Currency.USD)));
        eurRateFormatted.set(String.format("%.2f ₺", rateProvider.getRateToTRY(Currency.EUR)));
        gbpRateFormatted.set(String.format("%.2f ₺", rateProvider.getRateToTRY(Currency.GBP)));

        if (isCompanyMode()) {
            budgetBadgeText.set(String.format("%s: %s",
                    I18n.trEn("Kurumsal Bütçe Limiti", "Corporate Budget Limit"),
                    I18n.formatAmount(budgetService.getMonthlyBudgetLimit(), getBaseCurrency().getSymbol())));
        }

        List<Subscription> upcoming7 = budgetService.getUpcomingSubscriptions(LocalDate.now(), 7);
        int plannedCount = budgetService.getPlannedCancellations().size();
        int count = upcoming7.size();
        String alertText = count > 0
                ? count + I18n.trEn(" Yaklaşan Ödeme", " Upcoming")
                : I18n.trEn("Yaklaşan Ödeme Yok", "No Upcoming Bills");
        if (plannedCount > 0) {
            alertText += " • " + plannedCount + I18n.trEn(" İptal Planı", " Cancel Plan");
        }
        upcomingAlertBadgeText.set(alertText);
    }
}
