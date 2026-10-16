package com.subguard.model;

import com.subguard.util.I18n;

/**
 * Uygulamanın desteklediği iki farklı kullanım deneyimi:
 * 1. PERSONAL: Kişisel Kullanım (Sade, anlaşılır bireysel abonelik takibi)
 * 2. COMPANY: Şirket Yönetimi (Lisans, departman, kur riski ve kurumsal maliyet yönetimi)
 */
public enum AccountType {
    PERSONAL,
    COMPANY;

    public String getDisplayName() {
        return this == PERSONAL
                ? I18n.t("account.type.personal", "Kişisel Kullanım")
                : I18n.t("account.type.company", "Şirket Yönetimi");
    }

    public boolean isCompany() {
        return this == COMPANY;
    }

    public boolean isPersonal() {
        return this == PERSONAL;
    }
}
