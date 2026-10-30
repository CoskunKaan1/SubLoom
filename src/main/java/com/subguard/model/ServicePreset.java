package com.subguard.model;

import com.subguard.pattern.factory.FinancialRecordFactory;
import com.subguard.util.I18n;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Prototype / Factory Deseni: Türkiye ve dünyada popüler dijital aboneliklerin hazır şablon sınıfı.
 */
public class ServicePreset implements Cloneable {
    private final String serviceName;
    private final String planName;
    private final BigDecimal defaultAmount;
    private final Currency currency;
    private final Category category;
    private final BillingCycle cycle;

    public ServicePreset(String serviceName, String planName, BigDecimal defaultAmount,
                         Currency currency, Category category, BillingCycle cycle) {
        this.serviceName = serviceName;
        this.planName = planName;
        this.defaultAmount = defaultAmount;
        this.currency = currency;
        this.category = category;
        this.cycle = cycle;
    }

    public String getFullTitle() {
        return serviceName + " (" + planName + ")";
    }

    public String getServiceName() {
        return serviceName;
    }

    public String getPlanName() {
        return planName;
    }

    public String getLocalizedPlanName() {
        return I18n.trEn(planName, switch (planName) {
            case "Temel Plan" -> "Basic Plan";
            case "Standart Plan" -> "Standard Plan";
            case "Özel 4K Plan" -> "Premium 4K Plan";
            case "Bireysel" -> "Personal";
            case "Öğrenci" -> "Student";
            case "Türkiye Üyeliği" -> "Prime Membership";
            case "Yıllık Üyelik" -> "Annual Membership";
            case "Yıllık Plan" -> "Annual Plan";
            case "Fotoğrafçılık Planı" -> "Photography Plan";
            case "100 GB (Aylık)" -> "100 GB (Monthly)";
            case "2 TB (Aylık)" -> "2 TB (Monthly)";
            case "100 GB (Yıllık)" -> "100 GB (Annual)";
            case "Deluxe (Yıllık)" -> "Deluxe (Annual)";
            case "Aylık" -> "Monthly";
            case "Kurumsal Ekip" -> "Enterprise Team";
            case "All Products Pack (Kurumsal)" -> "All Products Pack (Enterprise)";
            case "Pro Ekip Planı" -> "Pro Team Plan";
            case "OpenAI Kurumsal" -> "OpenAI Enterprise";
            case "Anthropic Kurumsal" -> "Anthropic Enterprise";
            case "Aylık Sunucu & Altyapı" -> "Monthly Server & Cloud";
            case "Pro Yıllık Lisans" -> "Pro Annual License";
            default -> planName;
        });
    }

    public BigDecimal getDefaultAmount() {
        return defaultAmount;
    }

    public Currency getCurrency() {
        return currency;
    }

    public Category getCategory() {
        return category;
    }

    public BillingCycle getCycle() {
        return cycle;
    }

    /**
     * Şablondan yeni bir Subscription nesnesi klonlayıp üretir.
     */
    public Subscription createSubscriptionInstance(LocalDate startDate, String associatedEmail) {
        return FinancialRecordFactory.createSubscription(
                cycle, getFullTitle(), defaultAmount, currency, category, startDate, associatedEmail
        );
    }

    @Override
    public ServicePreset clone() {
        try {
            return (ServicePreset) super.clone();
        } catch (CloneNotSupportedException e) {
            return new ServicePreset(serviceName, planName, defaultAmount, currency, category, cycle);
        }
    }

    @Override
    public String toString() {
        return String.format("%s - %s (%.2f %s / %s)",
                serviceName, getLocalizedPlanName(), defaultAmount, currency.getSymbol(), cycle.getLabel());
    }
}
