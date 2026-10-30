package com.subguard.service;

import com.subguard.exception.CurrencyConversionException;
import com.subguard.model.Currency;
import com.subguard.pattern.strategy.ExchangeRateProvider;
import com.subguard.pattern.strategy.FixedExchangeRateProvider;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Döviz kuru dönüşümlerini merkezi ve güvenli şekilde yürüten servis.
 * Kuru bulunamayan para birimlerinde sessizce 1:1 dönüşüm yapmak yerine
 * {@link CurrencyConversionException} fırlatır veya güvenli yedek dönüşüm sağlar.
 */
public class CurrencyConversionService {

    private static final FixedExchangeRateProvider SAFE_FALLBACK_RATES = new FixedExchangeRateProvider();

    private ExchangeRateProvider rateProvider;
    private final boolean strictMode;
    private final List<String> conversionWarnings = new CopyOnWriteArrayList<>();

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
     * Farklı para birimleri arasında asla 1:1 nominal tutar döndürmez; birincil sağlayıcıda
     * kur eksikse {@link FixedExchangeRateProvider} yedek kur tablosuna başvurur ve uyarı kaydeder.
     */
    public BigDecimal convertSafe(BigDecimal amount, Currency from, Currency to) {
        if (amount == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (from == null || to == null) {
            conversionWarnings.add("Eksik para birimi bilgisi nedeniyle dönüşüm yapılamadı.");
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (from == to) {
            return amount.setScale(2, RoundingMode.HALF_UP);
        }
        try {
            return convert(amount, from, to);
        } catch (CurrencyConversionException ex) {
            String warn = String.format("Canlı kur bulunamadı (%s -> %s), yedek referans kuru kullanıldı.", from.name(), to.name());
            if (!conversionWarnings.contains(warn)) {
                conversionWarnings.add(warn);
            }
            return SAFE_FALLBACK_RATES.convert(amount, from, to).setScale(2, RoundingMode.HALF_UP);
        }
    }

    public List<String> getConversionWarnings() {
        return Collections.unmodifiableList(conversionWarnings);
    }

    public void clearConversionWarnings() {
        conversionWarnings.clear();
    }
}
