package com.subguard.exception;

import com.subguard.model.Currency;

/**
 * Döviz kuru dönüşümü sırasında kur bulunamadığında veya geçersiz olduğunda
 * sessizce 1:1 dönüşüm yapmak yerine fırlatılan çalışma zamanı istisnası.
 */
public class CurrencyConversionException extends RuntimeException {

    private final Currency fromCurrency;
    private final Currency toCurrency;

    public CurrencyConversionException(Currency fromCurrency, Currency toCurrency, String message) {
        super(message);
        this.fromCurrency = fromCurrency;
        this.toCurrency = toCurrency;
    }

    public CurrencyConversionException(Currency fromCurrency, Currency toCurrency, String message, Throwable cause) {
        super(message, cause);
        this.fromCurrency = fromCurrency;
        this.toCurrency = toCurrency;
    }

    public Currency getFromCurrency() {
        return fromCurrency;
    }

    public Currency getToCurrency() {
        return toCurrency;
    }
}
