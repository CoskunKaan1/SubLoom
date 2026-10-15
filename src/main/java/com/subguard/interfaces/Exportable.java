package com.subguard.interfaces;

/**
 * Nesnelerin CSV ve JSON formatlarında dışa aktarılabilmesini sağlayan arayüz.
 */
public interface Exportable {
    String toCsvRow();
    String toJsonString();
}
