package com.subguard.pattern.strategy;

import com.subguard.model.Currency;
import com.subguard.service.CurrencyConversionService;

import java.math.BigDecimal;

/**
 * Strategy Tasarım Deseni: Farklı para birimlerini birbirine ve baz para birimine çeviren arayüz.
 */
public interface ExchangeRateProvider {
    BigDecimal getRateToTRY(Currency currency);

    BigDecimal convertToTRY(BigDecimal amount, Currency fromCurrency);

    default boolean hasRate(Currency currency) {
        if (currency == null) {
            return false;
        }
        if (currency == Currency.TRY) {
            return true;
        }
        try {
            BigDecimal rate = getRateToTRY(currency);
            return rate != null && rate.compareTo(BigDecimal.ZERO) > 0;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    default BigDecimal convert(BigDecimal amount, Currency fromCurrency, Currency toCurrency) {
        return new CurrencyConversionService(this).convert(amount, fromCurrency, toCurrency);
    }

    default String getProviderName() {
        return "Sabit Kur Sağlayıcı";
    }
}
