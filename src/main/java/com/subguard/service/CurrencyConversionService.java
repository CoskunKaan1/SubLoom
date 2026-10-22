package com.subguard.service;

import com.subguard.exception.CurrencyConversionException;
import com.subguard.model.Currency;
import com.subguard.pattern.strategy.ExchangeRateProvider;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Döviz kuru dönüşümlerini merkezi ve güvenli şekilde yürüten servis.
 * Kuru bulunamayan para birimlerinde sessizce 1:1 dönüşüm yapmak yerine
 * {@link CurrencyConversionException} fırlatır veya güvenli yedek dönüşüm sağlar.
 */
public class CurrencyConversionService {

    private ExchangeRateProvider rateProvider;
    private final boolean strictMode;

    public CurrencyConversionService(ExchangeRateProvider rateProvider) {
        this(rateProvider, true);
    }

    public CurrencyConversionService(ExchangeRateProvider rateProvider, boolean strictMode) {
        this.rateProvider = Objects.requireNonNull(rateProvider, "ExchangeRateProvider cannot be null");
        this.strictMode = strictMode;
    }

    public ExchangeRateProvider getRateProvider() {
        return rateProvider;
    }

    public void setRateProvider(ExchangeRateProvider rateProvider) {
        this.rateProvider = Objects.requireNonNull(rateProvider, "ExchangeRateProvider cannot be null");
    }

    public boolean isStrictMode() {
        return strictMode;
    }

    public boolean isRateAvailable(Currency currency) {
        if (currency == null) {
            return false;
        }
        if (currency == Currency.TRY) {
            return true;
        }
        return rateProvider != null && rateProvider.hasRate(currency);
    }

    /**
     * Tutarı kaynak para biriminden hedef para birimine dönüştürür.
     */
    public BigDecimal convert(BigDecimal amount, Currency from, Currency to) {
        if (amount == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (from == null || to == null) {
            throw new CurrencyConversionException(from, to, "Kaynak veya hedef para birimi null olamaz.");
        }
        if (from == to) {
            return amount.setScale(2, RoundingMode.HALF_UP);
        }

        if (strictMode) {
            if (!isRateAvailable(from)) {
                throw new CurrencyConversionException(from, to,
                        "Kaynak para birimi için döviz kuru bulunamadı: " + from.name());
            }
            if (!isRateAvailable(to)) {
                throw new CurrencyConversionException(from, to,
                        "Hedef para birimi için döviz kuru bulunamadı: " + to.name());
            }
        }

        BigDecimal rateFromToTry = rateProvider.getRateToTRY(from);
        BigDecimal rateToToTry = rateProvider.getRateToTRY(to);

        if (rateFromToTry == null || rateFromToTry.compareTo(BigDecimal.ZERO) <= 0) {
            throw new CurrencyConversionException(from, to,
                    "Geçersiz kaynak döviz kuru (" + from.name() + "): " + rateFromToTry);
        }
        if (rateToToTry == null || rateToToTry.compareTo(BigDecimal.ZERO) <= 0) {
            throw new CurrencyConversionException(from, to,
                    "Geçersiz hedef döviz kuru (" + to.name() + "): " + rateToToTry);
        }

        BigDecimal amountInTry = amount.multiply(rateFromToTry);
        if (to == Currency.TRY) {
            return amountInTry.setScale(2, RoundingMode.HALF_UP);
        }
        return amountInTry.divide(rateToToTry, 2, RoundingMode.HALF_UP);
    }

    /**
     * UI bileşenlerinde hata durumunda güvenli geri dönüş (fallback) ile dönüşüm yapar.
     */
    public BigDecimal convertSafe(BigDecimal amount, Currency from, Currency to) {
        try {
            return convert(amount, from, to);
        } catch (CurrencyConversionException ex) {
            if (amount == null) {
                return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            }
            return amount.setScale(2, RoundingMode.HALF_UP);
        }
    }
}
