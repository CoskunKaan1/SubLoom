package tr.edu.marmara.blm2005.subguard.exception;

/**
 * Aranan abonelik veya finansal kayıt bulunamadığında fırlatılan özel hata sınıfı.
 */
public class EntityNotFoundException extends RuntimeException {
    private final String entityId;

    public EntityNotFoundException(String entityId) {
        super("Belirtilen ID ile kayıt bulunamadı: " + entityId);
        this.entityId = entityId;
    }

    public String getEntityId() {
        return entityId;
    }
}
