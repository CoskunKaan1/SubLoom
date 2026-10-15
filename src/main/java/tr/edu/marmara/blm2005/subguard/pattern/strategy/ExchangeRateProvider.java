package tr.edu.marmara.blm2005.subguard.pattern.strategy;

import tr.edu.marmara.blm2005.subguard.model.Currency;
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
