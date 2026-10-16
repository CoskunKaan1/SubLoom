package com.subguard;

import com.subguard.model.*;
import com.subguard.pattern.factory.FinancialRecordFactory;
import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.pattern.strategy.TcmbLiveExchangeRateProvider;
import com.subguard.repository.SqliteFinancialRepository;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.ui.MainFrame;

import javax.swing.*;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * SubGuard Kişisel Bütçe ve Abonelik Analizcisi
 * SubGuard — Adım 1-4 Tam Sürüm Masaüstü Başlatıcısı (SQLite + Katalog + TCMB Kur + Grafikler)
 */
public class MainApp {

    public static void main(String[] args) {
        // 1. Singleton Ayar Yöneticisinden Tema ve Bütçe Limitini Yükle
        AppConfigManager config = AppConfigManager.getInstance();
        MainFrame.applyTheme(config.isDarkThemePreferred());

        // 2. Kalıcı Veritabanı (SQLite) ve TCMB Döviz Kuru Stratejisini Başlat
        SqliteFinancialRepository repository = new SqliteFinancialRepository();
        TcmbLiveExchangeRateProvider rateProvider = new TcmbLiveExchangeRateProvider();
        BigDecimal savedLimit = config.getSavedMonthlyBudgetLimit();

        BudgetAnalysisService budgetService = new BudgetAnalysisService(repository, rateProvider, savedLimit);

        // 3. Eğer veritabanı ilk kez oluşturuluyorsa örnek başlangıç verilerini ekle
        if (repository.count() == 0) {
            seedInitialData(budgetService);
        }

        // 4. Açılmadan Önce Güncelleme (Canlı Döviz Kurları ve Abonelik Katalog Fiyatları)
        try {
            rateProvider.refreshRatesFromTcmb();
        } catch (Exception ignored) {
        }
        budgetService.syncSubscriptionCatalogPrices();

        // 5. Masaüstü Penceresini Event Dispatch Thread Üzerinde Aç ve Öne Getir
        SwingUtilities.invokeLater(() -> {
            MainFrame mainFrame = new MainFrame(budgetService, rateProvider, repository.isSqliteActive());
            mainFrame.setVisible(true);
            mainFrame.setAlwaysOnTop(true);
            mainFrame.toFront();
            mainFrame.requestFocus();
            mainFrame.setAlwaysOnTop(false);
        });
    }

    private static void seedInitialData(BudgetAnalysisService budgetService) {
        LocalDate today = LocalDate.now();

        budgetService.addRecord(FinancialRecordFactory.createSubscription(
                BillingCycle.MONTHLY, "Netflix (Standart Plan)", new BigDecimal("229.99"),
                Currency.TRY, Category.STREAMING, today.minusMonths(2).plusDays(4), "kullanici.kisisel@gmail.com"
        ));

        budgetService.addRecord(FinancialRecordFactory.createSubscription(
                BillingCycle.MONTHLY, "Spotify (Öğrenci)", new BigDecimal("32.99"),
                Currency.TRY, Category.STREAMING, today.minusMonths(5).plusDays(12), "kullanici@example.com"
        ));

        budgetService.addRecord(FinancialRecordFactory.createSubscription(
                BillingCycle.MONTHLY, "ChatGPT Plus (OpenAI Pro)", new BigDecimal("20.00"),
                Currency.USD, Category.SOFTWARE, today.minusMonths(1).plusDays(2), "kullanici.kisisel@gmail.com"
        ));

        budgetService.addRecord(FinancialRecordFactory.createDiscountedAnnualSubscription(
                "JetBrains (All Products Pack)", new BigDecimal("120.00"),
                Currency.EUR, Category.SOFTWARE, today.minusMonths(11).plusDays(6),
                "kullanici@example.com", new BigDecimal("15")
        ));

        budgetService.addRecord(FinancialRecordFactory.createSubscription(
                BillingCycle.MONTHLY, "Apple iCloud+ (200 GB)", new BigDecimal("39.99"),
                Currency.TRY, Category.CLOUD, today.minusMonths(3).plusDays(9), "kullanici.kisisel@gmail.com"
        ));

        budgetService.addRecord(FinancialRecordFactory.createOneTimeExpense(
                "Java & Mikroservis Kursu", new BigDecimal("299.90"),
                Currency.TRY, Category.EDUCATION, today, "Udemy"
        ));
    }
}
