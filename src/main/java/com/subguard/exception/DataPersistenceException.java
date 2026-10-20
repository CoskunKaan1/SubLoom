package com.subguard.exception;

/**
 * Veritabanı veya dosya kaydetme/okuma işlemlerinde oluşan hataları sarmalayan özel hata sınıfı.
 */
public class DataPersistenceException extends RuntimeException {
    public DataPersistenceException(String message) {
        super(message);
    }

    public DataPersistenceException(String message, Throwable cause) {
        super(message, cause);
    }
}
