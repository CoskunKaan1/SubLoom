package tr.edu.marmara.blm2005.subguard.model;

import tr.edu.marmara.blm2005.subguard.exception.InvalidAmountException;
import tr.edu.marmara.blm2005.subguard.interfaces.Exportable;
import tr.edu.marmara.blm2005.subguard.pattern.strategy.ExchangeRateProvider;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Tüm finansal kayıtların (abonelikler ve tek seferlik harcamalar) soyut üst sınıfı (Abstract Class).
 * Kapsülleme (Encapsulation), Soyutlama (Abstraction) ve Exportable arayüzünü uygular.
 */
public abstract class FinancialRecord implements Exportable {
    private final String id;
    private String title;
    private BigDecimal baseAmount;
    private Currency currency;
    private Category category;
    private final LocalDate createdAt;

    protected FinancialRecord(String title, BigDecimal baseAmount, Currency currency, Category category) {
        this(UUID.randomUUID().toString().substring(0, 8), title, baseAmount, currency, category, LocalDate.now());
    }

    protected FinancialRecord(String id, String title, BigDecimal baseAmount, Currency currency,
                              Category category, LocalDate createdAt) {
        this.id = Objects.requireNonNull(id, "ID boş olamaz");
        setTitle(title);
        setBaseAmount(baseAmount);
        this.currency = Objects.requireNonNull(currency, "Para birimi boş olamaz");
        this.category = Objects.requireNonNull(category, "Kategori boş olamaz");
        this.createdAt = Objects.requireNonNull(createdAt, "Oluşturulma tarihi boş olamaz");
    }

    /**
     * Çok Biçimlilik (Polymorphism): Her alt sınıf kendi aylık TL maliyet karşılığını hesaplar.
     */
    public abstract BigDecimal calculateMonthlyCostInTRY(ExchangeRateProvider rateProvider);

    /**
     * Alt sınıfın kayıt tipini (Aylık Abonelik, Yıllık Abonelik, Tek Seferlik Gider) döndürür.
     */
    public abstract String getRecordTypeLabel();

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Kayıt başlığı boş bırakılamaz.");
        }
        this.title = title.trim();
    }

    public BigDecimal getBaseAmount() {
        return baseAmount;
    }

    public void setBaseAmount(BigDecimal baseAmount) {
        if (baseAmount == null || baseAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidAmountException("Tutar sıfırdan büyük olmalıdır", baseAmount);
        }
        this.baseAmount = baseAmount;
    }

    public Currency getCurrency() {
        return currency;
    }

    public void setCurrency(Currency currency) {
        this.currency = Objects.requireNonNull(currency, "Para birimi boş olamaz");
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = Objects.requireNonNull(category, "Kategori boş olamaz");
    }

    public LocalDate getCreatedAt() {
        return createdAt;
    }

    @Override
    public String toCsvRow() {
        String escapedTitle = "\"" + title.replace("\"", "\"\"") + "\"";
        return String.join(",",
                id,
                escapedTitle,
                getRecordTypeLabel(),
                category.name(),
                baseAmount.toPlainString(),
                currency.name()
        );
    }

    @Override
    public String toJsonString() {
        return String.format(
                "{\"id\":\"%s\",\"title\":\"%s\",\"type\":\"%s\",\"category\":\"%s\",\"amount\":%s,\"currency\":\"%s\"}",
                id, title.replace("\"", "\\\""), getRecordTypeLabel(), category.name(), baseAmount.toPlainString(), currency.name()
        );
    }

    @Override
    public String toString() {
        return String.format("[%s] %-22s | %-16s | %8.2f %s | %s",
                id, title, getRecordTypeLabel(), baseAmount, currency.getSymbol(), category.getDisplayName());
    }
}
