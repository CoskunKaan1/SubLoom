package com.subguard.pattern.strategy;

import com.subguard.model.Currency;
import java.math.BigDecimal;

/**
 * Strategy Tasarım Deseni: Farklı para birimlerini Türk Lirasına (TRY) çeviren arayüz.
 */
public interface ExchangeRateProvider {
    BigDecimal getRateToTRY(Currency currency);

    BigDecimal convertToTRY(BigDecimal amount, Currency fromCurrency);

    default String getProviderName() {
        return "Sabit Kur Sağlayıcı";
    }
}
