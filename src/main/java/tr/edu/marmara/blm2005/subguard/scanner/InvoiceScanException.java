package tr.edu.marmara.blm2005.subguard.scanner;

/**
 * Adım 5: Fatura tarama sırasında oluşan (ağ, OAuth, dosya) hataları sarmalayan kontrollü istisna.
 */
public class InvoiceScanException extends Exception {
    public InvoiceScanException(String message) {
        super(message);
    }

    public InvoiceScanException(String message, Throwable cause) {
        super(message, cause);
    }
}
