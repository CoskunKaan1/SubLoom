package tr.edu.marmara.blm2005.subguard.interfaces;

/**
 * Nesnelerin CSV ve JSON formatlarında dışa aktarılabilmesini sağlayan arayüz.
 */
public interface Exportable {
    String toCsvRow();
    String toJsonString();
}
