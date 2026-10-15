package tr.edu.marmara.blm2005.subguard.pattern.strategy;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import tr.edu.marmara.blm2005.subguard.model.Currency;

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
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Adım 4 Strategy Deseni: Türkiye Cumhuriyet Merkez Bankası (TCMB) resmi XML servisinden
 * (https://www.tcmb.gov.tr/kurlar/today.xml) canlı USD, EUR ve GBP kurlarını çeken sınıf.
 * İnternet bağlantısı yoksa FixedExchangeRateProvider yedek stratejisine (Fallback) düşer.
 */
public class TcmbLiveExchangeRateProvider implements ExchangeRateProvider {

    private static final String TCMB_TODAY_XML_URL = "https://www.tcmb.gov.tr/kurlar/today.xml";
    private final FixedExchangeRateProvider fallbackProvider = new FixedExchangeRateProvider();
    private boolean liveFetched = false;
    private String lastUpdatedTime = "Henüz güncellenmedi (Varsayılan Kur)";

    public TcmbLiveExchangeRateProvider() {
    }

    /**
     * TCMB sunucusuna bağlanarak güncel kurları çeker ve önbelleği günceller.
     *
     * @return Canlı kur başarıyla çekildiyse true, çevrimdışı yedeğe düşüldüyse false
     */
    public boolean refreshRatesFromTcmb() {
        try {
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(5))
                    .build();

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(TCMB_TODAY_XML_URL))
                    .timeout(Duration.ofSeconds(6))
                    .header("User-Agent", "SubGuard-Desktop/1.0")
                    .GET()
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() == 200 && response.body() != null) {
                parseTcmbXml(response.body());
                liveFetched = true;
                lastUpdatedTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
                return true;
            }
        } catch (Exception ignored) {
            // Çevrimdışı durumda uygulama çökmez, fallbackProvider kurları kullanılır
        }
        liveFetched = false;
        return false;
    }

    private void parseTcmbXml(String xmlContent) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        DocumentBuilder builder = factory.newDocumentBuilder();
        Document doc = builder.parse(new ByteArrayInputStream(xmlContent.getBytes(StandardCharsets.UTF_8)));
        doc.getDocumentElement().normalize();

        NodeList currencyNodes = doc.getElementsByTagName("Currency");
        for (int i = 0; i < currencyNodes.getLength(); i++) {
            Element element = (Element) currencyNodes.item(i);
            String code = element.getAttribute("CurrencyCode");
            String forexSelling = getTagText(element, "ForexSelling");
            if (forexSelling == null || forexSelling.isBlank()) {
                forexSelling = getTagText(element, "BanknoteSelling");
            }
            if (forexSelling != null && !forexSelling.isBlank()) {
                BigDecimal rate = new BigDecimal(forexSelling.trim().replace(",", ".")).setScale(2, RoundingMode.HALF_UP);
                switch (code) {
                    case "USD" -> fallbackProvider.updateRate(Currency.USD, rate);
                    case "EUR" -> fallbackProvider.updateRate(Currency.EUR, rate);
                    case "GBP" -> fallbackProvider.updateRate(Currency.GBP, rate);
                    default -> {
                    }
                }
            }
        }
    }

    private String getTagText(Element parent, String tagName) {
        NodeList list = parent.getElementsByTagName(tagName);
        if (list.getLength() > 0 && list.item(0) != null) {
            return list.item(0).getTextContent();
        }
        return null;
    }

    public void setManualRate(Currency currency, BigDecimal rate) {
        fallbackProvider.updateRate(currency, rate);
    }

    public boolean isLiveFetched() {
        return liveFetched;
    }

    public String getLastUpdatedTime() {
        return lastUpdatedTime;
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
    public String getProviderName() {
        return liveFetched ? "TCMB Canlı Kur (" + lastUpdatedTime + ")" : "Çevrimdışı / Sabit Kur";
    }
}
