package tr.edu.marmara.blm2005.subguard.model;

/**
 * Desteklenen para birimlerini ve sembollerini tutan Enum sınıfı.
 */
public enum Currency {
    TRY("₺", "Türk Lirası"),
    USD("$", "ABD Doları"),
    EUR("€", "Euro"),
    GBP("£", "İngiliz Sterlini");

    private final String symbol;
    private final String description;

    Currency(String symbol, String description) {
        this.symbol = symbol;
        this.description = description;
    }

    public String getSymbol() {
        return symbol;
    }

    public String getDescription() {
        return description;
    }
}
