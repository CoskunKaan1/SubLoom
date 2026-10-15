package tr.edu.marmara.blm2005.subguard.model;

import tr.edu.marmara.blm2005.subguard.interfaces.Billable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Düzenli tekrarlanan abonelikleri temsil eden soyut alt sınıf (Abstract Subclass).
 */
public abstract class Subscription extends FinancialRecord implements Billable {
    private LocalDate billingStartDate;
    private boolean active;
    private String associatedEmail;
    private final BillingCycle billingCycle;

    protected Subscription(String title, BigDecimal baseAmount, Currency currency,
                           Category category, LocalDate billingStartDate,
                           String associatedEmail, BillingCycle billingCycle) {
        super(title, baseAmount, currency, category);
        this.billingStartDate = Objects.requireNonNull(billingStartDate, "Başlangıç tarihi boş olamaz");
        this.active = true;
        this.associatedEmail = (associatedEmail == null || associatedEmail.isBlank())
                ? "Belirtilmedi"
                : associatedEmail.trim();
        this.billingCycle = Objects.requireNonNull(billingCycle, "Ödeme periyodu boş olamaz");
    }

    protected Subscription(String id, String title, BigDecimal baseAmount, Currency currency,
                           Category category, LocalDate createdAt, LocalDate billingStartDate,
                           boolean active, String associatedEmail, BillingCycle billingCycle) {
        super(id, title, baseAmount, currency, category, createdAt);
        this.billingStartDate = Objects.requireNonNull(billingStartDate, "Başlangıç tarihi boş olamaz");
        this.active = active;
        this.associatedEmail = (associatedEmail == null || associatedEmail.isBlank())
                ? "Belirtilmedi"
                : associatedEmail.trim();
        this.billingCycle = Objects.requireNonNull(billingCycle, "Ödeme periyodu boş olamaz");
    }

    @Override
    public long getDaysUntilNextBilling(LocalDate referenceDate) {
        if (!active) {
            return -1;
        }
        LocalDate nextDate = getNextBillingDate(referenceDate);
        return ChronoUnit.DAYS.between(referenceDate, nextDate);
    }

    public LocalDate getBillingStartDate() {
        return billingStartDate;
    }

    public void setBillingStartDate(LocalDate billingStartDate) {
        this.billingStartDate = Objects.requireNonNull(billingStartDate);
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String getAssociatedEmail() {
        return associatedEmail;
    }

    public void setAssociatedEmail(String associatedEmail) {
        this.associatedEmail = (associatedEmail == null || associatedEmail.isBlank())
                ? "Belirtilmedi"
                : associatedEmail.trim();
    }

    public BillingCycle getBillingCycle() {
        return billingCycle;
    }
}
