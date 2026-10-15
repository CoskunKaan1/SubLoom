package tr.edu.marmara.blm2005.subguard.model;

import tr.edu.marmara.blm2005.subguard.pattern.factory.FinancialRecordFactory;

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
                serviceName, planName, defaultAmount, currency.getSymbol(), cycle.getLabel());
    }
}
