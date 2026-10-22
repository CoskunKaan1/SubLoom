package com.subguard.pattern.strategy;

import com.subguard.exception.CurrencyConversionException;
import com.subguard.exception.InvalidAmountException;
import com.subguard.model.Currency;
import com.subguard.pattern.singleton.AppConfigManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Sabit veya çevrimdışı döviz kurlarıyla dönüşüm yapan Strategy sınıfı.
 * Kur bulunamadığında sessizce 1:1 dönüşüm yapmaz; CurrencyConversionException fırlatır.
 */
public class FixedExchangeRateProvider implements ExchangeRateProvider {
    private final Map<Currency, BigDecimal> ratesToTRY = new EnumMap<>(Currency.class);

    public FixedExchangeRateProvider() {
        ratesToTRY.put(Currency.TRY, BigDecimal.ONE);
        AppConfigManager config = AppConfigManager.getInstance();
        ratesToTRY.put(Currency.USD, config.getSavedExchangeRate("USD", new BigDecimal("34.50")));
        ratesToTRY.put(Currency.EUR, config.getSavedExchangeRate("EUR", new BigDecimal("37.40")));
        ratesToTRY.put(Currency.GBP, config.getSavedExchangeRate("GBP", new BigDecimal("44.80")));
        ratesToTRY.put(Currency.CHF, config.getSavedExchangeRate("CHF", new BigDecimal("39.80")));
        ratesToTRY.put(Currency.CAD, config.getSavedExchangeRate("CAD", new BigDecimal("25.10")));
        ratesToTRY.put(Currency.AUD, config.getSavedExchangeRate("AUD", new BigDecimal("22.90")));
        ratesToTRY.put(Currency.JPY, config.getSavedExchangeRate("JPY", new BigDecimal("0.23")));
        ratesToTRY.put(Currency.CNY, config.getSavedExchangeRate("CNY", new BigDecimal("4.82")));
        ratesToTRY.put(Currency.SAR, config.getSavedExchangeRate("SAR", new BigDecimal("9.18")));
        ratesToTRY.put(Currency.SEK, config.getSavedExchangeRate("SEK", new BigDecimal("3.28")));
        ratesToTRY.put(Currency.RUB, config.getSavedExchangeRate("RUB", new BigDecimal("0.36")));
    }

    public void updateRate(Currency currency, BigDecimal newRate) {
        Objects.requireNonNull(currency, "Para birimi boş olamaz.");
        if (newRate == null || newRate.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidAmountException("Döviz kuru sıfır veya negatif olamaz", newRate);
        }
        ratesToTRY.put(currency, newRate);
        if (currency != Currency.TRY) {
            AppConfigManager.getInstance().setSavedExchangeRate(currency.name(), newRate);
        }
    }

    /**
     * Test veya kur verisi bulunamama senaryoları için ilgili döviz kurunu kaldırır.
     */
    public void removeRate(Currency currency) {
        if (currency != null && currency != Currency.TRY) {
            ratesToTRY.remove(currency);
        }
    }

    @Override
    public boolean hasRate(Currency currency) {
        if (currency == null) {
            return false;
        }
        if (currency == Currency.TRY) {
            return true;
        }
        BigDecimal rate = ratesToTRY.get(currency);
        return rate != null && rate.compareTo(BigDecimal.ZERO) > 0;
    }

    @Override
    public BigDecimal getRateToTRY(Currency currency) {
        Objects.requireNonNull(currency, "Para birimi boş olamaz.");
        if (currency == Currency.TRY) {
            return BigDecimal.ONE;
        }
        BigDecimal rate = ratesToTRY.get(currency);
        if (rate == null || rate.compareTo(BigDecimal.ZERO) <= 0) {
            throw new CurrencyConversionException(currency, Currency.TRY,
                    "Döviz kuru bulunamadı: " + currency.name());
        }
        return rate;
    }

    @Override
    public BigDecimal convertToTRY(BigDecimal amount, Currency fromCurrency) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidAmountException("Dönüştürülecek tutar negatif olamaz", amount);
        }
        BigDecimal rate = getRateToTRY(fromCurrency);
        return amount.multiply(rate).setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public String getProviderName() {
        return "Yerel / Sabit Kur";
    }
}
