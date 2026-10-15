package tr.edu.marmara.blm2005.subguard.exception;

import java.math.BigDecimal;

/**
 * Sıfır veya negatif bir harcama/abonelik tutarı girildiğinde fırlatılan özel hata sınıfı.
 */
public class InvalidAmountException extends RuntimeException {
    private final BigDecimal invalidValue;

    public InvalidAmountException(String message, BigDecimal invalidValue) {
        super(message + " (Girilen değer: " + invalidValue + ")");
        this.invalidValue = invalidValue;
    }

    public BigDecimal getInvalidValue() {
        return invalidValue;
    }
}
