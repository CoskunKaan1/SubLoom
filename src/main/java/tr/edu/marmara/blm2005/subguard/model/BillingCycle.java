package tr.edu.marmara.blm2005.subguard.model;

/**
 * Ödeme periyotlarını belirten Enum sınıfı.
 */
public enum BillingCycle {
    MONTHLY("Aylık Abonelik", 1),
    ANNUAL("Yıllık Abonelik", 12),
    ONE_TIME("Tek Seferlik Gider", 0);

    private final String label;
    private final int periodInMonths;

    BillingCycle(String label, int periodInMonths) {
        this.label = label;
        this.periodInMonths = periodInMonths;
    }

    public String getLabel() {
        return label;
    }

    public int getPeriodInMonths() {
        return periodInMonths;
    }

    @Override
    public String toString() {
        return label;
    }
}
