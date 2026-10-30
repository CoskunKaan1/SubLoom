package com.subguard.pattern.strategy;

import com.subguard.model.Currency;
import com.subguard.pattern.singleton.AppConfigManager;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Strategy Deseni: Türkiye Cumhuriyet Merkez Bankası (TCMB) resmi XML servisinden
 * (https://www.tcmb.gov.tr/kurlar/today.xml) canlı döviz satış (ForexSelling) kurlarını çeken,
 * bellek içi TTL + yerel disk önbelleği (AppConfigManager) ile gereksiz ağ çağrılarını önleyen sınıf.
 */
public class TcmbLiveExchangeRateProvider implements ExchangeRateProvider {

    private static final Logger LOGGER = Logger.getLogger(TcmbLiveExchangeRateProvider.class.getName());
    private static final String TCMB_TODAY_XML_URL = "https://www.tcmb.gov.tr/kurlar/today.xml";
    private static final Duration CACHE_TTL = Duration.ofMinutes(15);

    private final FixedExchangeRateProvider fallbackProvider = new FixedExchangeRateProvider();
    private boolean liveFetched = false;
    private boolean loadedFromDiskCache = false;
    private String lastUpdatedTime = "Varsayılan Kur";
    private String bulletinDate = "";
    private Instant lastFetchInstant = Instant.EPOCH;

    public TcmbLiveExchangeRateProvider() {
        loadCachedRatesFromDisk();
    }

    private void loadCachedRatesFromDisk() {
        AppConfigManager config = AppConfigManager.getInstance();
        for (Currency currency : Currency.values()) {
            if (currency == Currency.TRY) continue;
            config.getCachedExchangeRate(currency).ifPresent(rate -> {
                fallbackProvider.updateRate(currency, rate);
                loadedFromDiskCache = true;
            });
        }
        config.getLastRateUpdateTimestamp().ifPresent(ts -> this.lastUpdatedTime = ts);
    }

    public boolean refreshRatesFromTcmb() {
        return refreshRatesFromTcmb(false);
    }

    /**
     * TCMB sunucusuna bağlanarak güncel kurları çeker ve yerel disk önbelleğini günceller.
     *
     * @param forceRefresh true ise TTL süresi dolmamış olsa bile ağ çağrısı yapar
     * @return Canlı kur başarıyla çekildiyse veya önbellek taze ise true
     */
    public boolean refreshRatesFromTcmb(boolean forceRefresh) {
        if (!forceRefresh && liveFetched && Duration.between(lastFetchInstant, Instant.now()).compareTo(CACHE_TTL) < 0) {
            return true;
        }
        try {
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(5))
                    .build();

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(TCMB_TODAY_XML_URL))
                    .timeout(Duration.ofSeconds(6))
                    .header("User-Agent", "SubLoom-Desktop/2.0")
                    .GET()
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() == 200 && response.body() != null) {
                parseTcmbXml(response.body());
                liveFetched = true;
                lastFetchInstant = Instant.now();
                String fetchTimestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"));
                if (bulletinDate != null && !bulletinDate.isBlank()) {
                    lastUpdatedTime = "Bülten: " + bulletinDate + " • Çekim: " + fetchTimestamp;
                } else {
                    lastUpdatedTime = fetchTimestamp;
                }
                persistRatesToDisk();
                return true;
            }
        } catch (Exception ex) {
            LOGGER.log(Level.FINE, "TCMB canlı kur servisine ulaşılamadı, önbellekteki kurlar kullanılıyor: {0}", ex.getMessage());
        }
        liveFetched = false;
        return false;
    }

    private void persistRatesToDisk() {
        AppConfigManager config = AppConfigManager.getInstance();
        for (Currency currency : Currency.values()) {
            if (currency == Currency.TRY) continue;
            if (fallbackProvider.hasRate(currency)) {
                config.saveCachedExchangeRate(currency, fallbackProvider.getRateToTRY(currency));
            }
        }
        config.saveLastRateUpdateTimestamp(lastUpdatedTime);
    }

    public void parseTcmbXml(String xmlContent) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", false);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setExpandEntityReferences(false);

        DocumentBuilder builder = factory.newDocumentBuilder();
        Document doc = builder.parse(new ByteArrayInputStream(xmlContent.getBytes(StandardCharsets.UTF_8)));
        Element root = doc.getDocumentElement();
        root.normalize();

        String tarihAttr = root.getAttribute("Tarih");
        if (tarihAttr == null || tarihAttr.isBlank()) {
            tarihAttr = root.getAttribute("Date");
        }
        if (tarihAttr != null && !tarihAttr.isBlank()) {
            this.bulletinDate = tarihAttr.trim();
            this.lastUpdatedTime = "Bülten: " + this.bulletinDate;
        }

        NodeList currencyNodes = doc.getElementsByTagName("Currency");
        for (int i = 0; i < currencyNodes.getLength(); i++) {
            Element element = (Element) currencyNodes.item(i);
            String code = element.getAttribute("CurrencyCode");
            if (code == null || code.isBlank() || "TRY".equalsIgnoreCase(code)) {
                continue;
            }

            Currency matchedCurrency;
            try {
                matchedCurrency = Currency.valueOf(code.trim().toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException notSupported) {
                continue;
            }

            // Merkezi kur politikası: Öncelikle ForexSelling (Döviz Satış), yoksa BanknoteSelling / ForexBuying
            String sellingStr = getElementValue(element, "ForexSelling");
            if (sellingStr == null || sellingStr.isBlank()) {
                sellingStr = getElementValue(element, "BanknoteSelling");
            }
            if (sellingStr == null || sellingStr.isBlank()) {
                sellingStr = getElementValue(element, "ForexBuying");
            }

            if (sellingStr != null && !sellingStr.isBlank()) {
                BigDecimal rawRate = new BigDecimal(sellingStr.trim().replace(",", "."));
                BigDecimal unit = BigDecimal.ONE;
                String unitStr = getElementValue(element, "Unit");
                if (unitStr != null && !unitStr.isBlank()) {
                    try {
                        BigDecimal parsedUnit = new BigDecimal(unitStr.trim());
                        if (parsedUnit.compareTo(BigDecimal.ZERO) > 0) {
                            unit = parsedUnit;
                        }
                    } catch (Exception ignored) {
                    }
                }
                int scale = unit.compareTo(BigDecimal.ONE) > 0 ? 4 : 2;
                BigDecimal ratePerUnit = rawRate.divide(unit, scale, RoundingMode.HALF_UP);
                if (ratePerUnit.compareTo(BigDecimal.ZERO) > 0) {
                    fallbackProvider.updateRate(matchedCurrency, ratePerUnit);
                }
            }
        }
    }

    private String getElementValue(Element parent, String tagName) {
        NodeList list = parent.getElementsByTagName(tagName);
        if (list.getLength() > 0 && list.item(0).getFirstChild() != null) {
            return list.item(0).getFirstChild().getNodeValue();
        }
        return null;
    }

    public void setManualRate(Currency currency, BigDecimal rate) {
        fallbackProvider.updateRate(currency, rate);
        persistRatesToDisk();
    }

    public boolean isLiveFetched() {
        return liveFetched;
    }

    public String getLastUpdatedTime() {
        return lastUpdatedTime;
    }

    public String getBulletinDate() {
        return bulletinDate;
    }

    @Override
    public boolean hasRate(Currency currency) {
        return fallbackProvider.hasRate(currency);
    }

    @Override
    public BigDecimal getRateToTRY(Currency currency) {
        return fallbackProvider.getRateToTRY(currency);
    }

    @Override
    public BigDecimal convertToTRY(BigDecimal amount, Currency fromCurrency) {
        return fallbackProvider.convertToTRY(amount, fromCurrency);
    }

    @Override
    public BigDecimal convert(BigDecimal amount, Currency fromCurrency, Currency toCurrency) {
        return fallbackProvider.convert(amount, fromCurrency, toCurrency);
    }

    @Override
    public String getProviderName() {
        if (liveFetched) {
            return com.subguard.util.I18n.trEn("TCMB Canlı Kur", "TCMB Live Rates") + " (" + lastUpdatedTime + ")";
        }
        if (loadedFromDiskCache) {
            return com.subguard.util.I18n.trEn("TCMB Önbellek", "TCMB Cached Rates") + " (" + lastUpdatedTime + ")";
        }
        return com.subguard.util.I18n.trEn("Çevrimdışı / Sabit Kur", "Offline / Fixed Rates");
    }
}
