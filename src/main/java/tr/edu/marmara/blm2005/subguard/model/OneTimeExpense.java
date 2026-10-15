package tr.edu.marmara.blm2005.subguard.model;

import tr.edu.marmara.blm2005.subguard.pattern.strategy.ExchangeRateProvider;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Objects;

/**
 * Tek seferlik dijital harcamaları (ömür boyu lisans, oyun satın alımı vb.) temsil eden somut sınıf.
 */
public class OneTimeExpense extends FinancialRecord {
    private LocalDate purchaseDate;
    private String vendor;

    public OneTimeExpense(String title, BigDecimal baseAmount, Currency currency,
                          Category category, LocalDate purchaseDate, String vendor) {
        super(title, baseAmount, currency, category);
        this.purchaseDate = Objects.requireNonNull(purchaseDate, "Satın alma tarihi boş olamaz");
        this.vendor = (vendor == null || vendor.isBlank()) ? "Genel Satıcı" : vendor.trim();
    }

    public OneTimeExpense(String id, String title, BigDecimal baseAmount, Currency currency,
                          Category category, LocalDate createdAt, LocalDate purchaseDate, String vendor) {
        super(id, title, baseAmount, currency, category, createdAt);
        this.purchaseDate = Objects.requireNonNull(purchaseDate, "Satın alma tarihi boş olamaz");
        this.vendor = (vendor == null || vendor.isBlank()) ? "Genel Satıcı" : vendor.trim();
    }

    @Override
    public BigDecimal calculateMonthlyCostInTRY(ExchangeRateProvider rateProvider) {
        if (YearMonth.from(purchaseDate).equals(YearMonth.now())) {
            return rateProvider.convertToTRY(getBaseAmount(), getCurrency());
        }
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public LocalDate getPurchaseDate() {
        return purchaseDate;
    }

    public void setPurchaseDate(LocalDate purchaseDate) {
        this.purchaseDate = Objects.requireNonNull(purchaseDate);
    }

    public String getVendor() {
        return vendor;
    }

    public void setVendor(String vendor) {
        this.vendor = (vendor == null || vendor.isBlank()) ? "Genel Satıcı" : vendor.trim();
    }

    @Override
    public String getRecordTypeLabel() {
        return "Tek Seferlik Gider";
    }
}
