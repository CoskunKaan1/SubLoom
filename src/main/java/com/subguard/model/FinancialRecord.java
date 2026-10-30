package com.subguard.model;

import com.subguard.exception.InvalidAmountException;
import com.subguard.interfaces.Exportable;
import com.subguard.pattern.strategy.ExchangeRateProvider;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Tüm finansal kayıtların (abonelikler ve tek seferlik harcamalar) soyut üst sınıfı (Abstract Class).
 * Kapsülleme (Encapsulation), Soyutlama (Abstraction) ve Exportable arayüzünü uygular.
 * Çalışma alanı izolasyonu (workspaceId), şirket departmanı (department) ve ödeme yöntemi/kart (paymentMethod)
 * alanlarını destekler.
 */
public abstract class FinancialRecord implements Exportable {
    private final String id;
    private String title;
    private BigDecimal baseAmount;
    private Currency currency;
    private Category category;
    private final LocalDate createdAt;
    private String workspaceId = "default";
    private String department = "Genel";
    private String paymentMethod = "Kredi Kartı";

    // Kurumsal Vergi ve Fiyatlandırma Gerçekçiliği (KDV, KDV-2, Stopaj, Koltuk Başına Fiyatlandırma, VKN)
    private BigDecimal vatRate = BigDecimal.ZERO;
    private boolean reverseChargeVat = false;
    private BigDecimal withholdingRate = BigDecimal.ZERO;
    private boolean pricePerSeat = false;
    private String vendorTaxId = "";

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
     * Çok Biçimlilik (Polymorphism): Her alt sınıf kendi aylık maliyet karşılığını hedef para biriminde hesaplar.
     */
    public BigDecimal calculateMonthlyCost(ExchangeRateProvider rateProvider, Currency targetCurrency) {
        Currency target = targetCurrency == null ? Currency.TRY : targetCurrency;
        if (target == Currency.TRY) {
            return calculateMonthlyCostInTRY(rateProvider);
        }
        return rateProvider.convert(calculateMonthlyCostInTRY(rateProvider), Currency.TRY, target);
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

    public String getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(String workspaceId) {
        this.workspaceId = (workspaceId == null || workspaceId.isBlank()) ? "default" : workspaceId.trim();
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = (department == null || department.isBlank()) ? "Genel" : department.trim();
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = (paymentMethod == null || paymentMethod.isBlank()) ? "Kredi Kartı" : paymentMethod.trim();
    }

    public BigDecimal getVatRate() {
        return vatRate;
    }

    public void setVatRate(BigDecimal vatRate) {
        if (vatRate == null || vatRate.compareTo(BigDecimal.ZERO) < 0) {
            this.vatRate = BigDecimal.ZERO;
        } else {
            this.vatRate = vatRate;
        }
    }

    public boolean isReverseChargeVat() {
        return reverseChargeVat;
    }

    public void setReverseChargeVat(boolean reverseChargeVat) {
        this.reverseChargeVat = reverseChargeVat;
    }

    public BigDecimal getWithholdingRate() {
        return withholdingRate;
    }

    public void setWithholdingRate(BigDecimal withholdingRate) {
        if (withholdingRate == null || withholdingRate.compareTo(BigDecimal.ZERO) < 0) {
            this.withholdingRate = BigDecimal.ZERO;
        } else {
            this.withholdingRate = withholdingRate;
        }
    }

    public boolean isPricePerSeat() {
        return pricePerSeat;
    }

    public void setPricePerSeat(boolean pricePerSeat) {
        this.pricePerSeat = pricePerSeat;
    }

    public String getVendorTaxId() {
        return vendorTaxId;
    }

    public void setVendorTaxId(String vendorTaxId) {
        this.vendorTaxId = vendorTaxId == null ? "" : vendorTaxId.trim();
    }

    /**
     * Koltuk başına fiyatlandırma (per-seat pricing) etkinse ve kayıt bir {@link Subscription} ise,
     * taban birim fiyatı toplam lisans koltuk sayısı ile çarparak efektif toplam taban tutarı döndürür.
     */
    public BigDecimal getEffectiveBaseAmount() {
        if (pricePerSeat && this instanceof Subscription sub) {
            return baseAmount.multiply(BigDecimal.valueOf(Math.max(1, sub.getLicenseTotalSeats())))
                    .setScale(2, RoundingMode.HALF_UP);
        }
        return baseAmount;
    }

    public void copyTaxAndSeatMetadataFrom(FinancialRecord other) {
        if (other == null) return;
        this.setWorkspaceId(other.getWorkspaceId());
        this.setDepartment(other.getDepartment());
        this.setPaymentMethod(other.getPaymentMethod());
        this.setVatRate(other.getVatRate());
        this.setReverseChargeVat(other.isReverseChargeVat());
        this.setWithholdingRate(other.getWithholdingRate());
        this.setPricePerSeat(other.isPricePerSeat());
        this.setVendorTaxId(other.getVendorTaxId());
    }

    private static String escapeCsv(String val) {
        return "\"" + (val == null ? "" : val.replace("\"", "\"\"")) + "\"";
    }

    private static String escapeJson(String val) {
        if (val == null) return "";
        return val.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    @Override
    public String toCsvRow() {
        return String.join(",",
                escapeCsv(id),
                escapeCsv(title),
                escapeCsv(getRecordTypeLabel()),
                escapeCsv(category.name()),
                escapeCsv(baseAmount.toPlainString()),
                escapeCsv(currency.name())
        );
    }

    @Override
    public String toJsonString() {
        return String.format(
                "{\"id\":\"%s\",\"title\":\"%s\",\"type\":\"%s\",\"category\":\"%s\",\"amount\":%s,\"currency\":\"%s\"}",
                escapeJson(id), escapeJson(title), escapeJson(getRecordTypeLabel()),
                category.name(), baseAmount.toPlainString(), currency.name()
        );
    }

    @Override
    public String toString() {
        return String.format("[%s] %-22s | %-16s | %8.2f %s | %s",
                id, title, getRecordTypeLabel(), baseAmount, currency.getSymbol(), category.getDisplayName());
    }
}
