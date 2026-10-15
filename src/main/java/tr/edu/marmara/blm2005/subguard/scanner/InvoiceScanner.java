package tr.edu.marmara.blm2005.subguard.scanner;

import java.util.List;

/**
 * Adım 5 Strategy Deseni: Fatura/makbuz e-postalarını tarayıp abonelik önerileri üreten
 * tüm kaynakların (Google Gmail API, yerel .eml klasörü vb.) ortak sözleşmesi.
 */
public interface InvoiceScanner {

    /**
     * Kaynağı tarar ve tespit edilen abonelik önerilerini döndürür.
     *
     * @throws InvoiceScanException bağlantı, yetkilendirme veya okuma hatasında
     */
    List<DetectedSubscription> scanInvoices() throws InvoiceScanException;

    /** Arayüzde gösterilecek kaynak adı. */
    String getProviderName();
}
