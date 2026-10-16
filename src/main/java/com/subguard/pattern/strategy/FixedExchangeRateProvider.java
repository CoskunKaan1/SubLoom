package com.subguard.pattern.strategy;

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
 */
public class FixedExchangeRateProvider implements ExchangeRateProvider {
    private final Map<Currency, BigDecimal> ratesToTRY = new EnumMap<>(Currency.class);

    public FixedExchangeRateProvider() {
        ratesToTRY.put(Currency.TRY, BigDecimal.ONE);
        AppConfigManager config = AppConfigManager.getInstance();
        ratesToTRY.put(Currency.USD, config.getSavedExchangeRate("USD", new BigDecimal("34.50")));
        ratesToTRY.put(Currency.EUR, config.getSavedExchangeRate("EUR", new BigDecimal("37.40")));
        ratesToTRY.put(Currency.GBP, config.getSavedExchangeRate("GBP", new BigDecimal("44.80")));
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

    @Override
    public BigDecimal getRateToTRY(Currency currency) {
        return ratesToTRY.getOrDefault(currency, BigDecimal.ONE);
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
