package tr.edu.marmara.blm2005.subguard.exception;

/**
 * Veritabanı veya dosya kaydetme/okuma işlemlerinde oluşan hataları sarmalayan özel hata sınıfı.
 */
public class DataPersistenceException extends RuntimeException {
    public DataPersistenceException(String message, Throwable cause) {
        super(message, cause);
    }
}
