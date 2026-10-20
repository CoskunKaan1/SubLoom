package com.subguard.service;

import com.subguard.model.AccountType;
import com.subguard.util.I18n;

import java.util.ArrayList;
import java.util.List;

/**
 * Uygulamanın gerçek veri işleme davranışına (yerel SQLite veritabanı, isteğe bağlı TCMB kur çekimi,
 * isteğe bağlı salt-okunur Gmail OAuth/yerel dosya taraması) dayalı sözleşme metinlerini yönetir.
 * Teknik onay kaydı ile hukuki inceleme gereksinimlerini açıkça ayırır.
 */
public final class LegalContractService {

    public static final String CODE_TERMS = "TERMS_OF_USE";
    public static final String CODE_PRIVACY = "PRIVACY_POLICY";
    public static final String CODE_COMPANY_WORKSPACE = "COMPANY_WORKSPACE_TERMS";
    public static final String CODE_OPTIONAL_UPDATES = "OPTIONAL_PRODUCT_UPDATES";

    public static final String TERMS_OF_USE = CODE_TERMS;
    public static final String PRIVACY_POLICY = CODE_PRIVACY;
    public static final String COMPANY_WORKSPACE_TERMS = CODE_COMPANY_WORKSPACE;
    public static final String OPTIONAL_PRODUCT_UPDATES = CODE_OPTIONAL_UPDATES;

    public static final String VERSION_TERMS = "v2.0 (2026-10)";
    public static final String VERSION_PRIVACY = "v2.0 (2026-10)";
    public static final String VERSION_COMPANY = "v2.0 (2026-10)";
    public static final String VERSION_OPTIONAL = "v1.0 (2026-10)";
    public static final String CURRENT_VERSION = VERSION_TERMS;

    public record ContractDocument(
            String code,
            String version,
            boolean mandatory,
            String title,
            String shortSummary,
            String fullText
    ) {
        public String getSummary() {
            return shortSummary;
        }

        public String getVersion() {
            return version;
        }
    }

    private LegalContractService() {
    }

    public static ContractDocument getContract(String code) {
        if (CODE_PRIVACY.equals(code)) return buildPrivacyPolicy();
        if (CODE_COMPANY_WORKSPACE.equals(code)) return buildCompanyWorkspaceTerms();
        if (CODE_OPTIONAL_UPDATES.equals(code)) return buildOptionalNoticeConsent();
        return buildTermsOfUse();
    }

    /**
     * Seçilen hesap türüne göre kullanıcıya sunulacak sözleşmeleri döndürür.
     */
    public static List<ContractDocument> getContractsForAccountType(AccountType accountType) {
        List<ContractDocument> list = new ArrayList<>();
        list.add(buildTermsOfUse());
        list.add(buildPrivacyPolicy());
        if (accountType == AccountType.COMPANY) {
            list.add(buildCompanyWorkspaceTerms());
        }
        list.add(buildOptionalNoticeConsent());
        return list;
    }

    public static ContractDocument getTermsOfUse() {
        return buildTermsOfUse();
    }

    public static ContractDocument getPrivacyPolicy() {
        return buildPrivacyPolicy();
    }

    public static ContractDocument getCompanyWorkspaceTerms() {
        return buildCompanyWorkspaceTerms();
    }

    public static ContractDocument getOptionalNoticeConsent() {
        return buildOptionalNoticeConsent();
    }

    private static ContractDocument buildTermsOfUse() {
        String title = I18n.trEn(
                "Kullanım Koşulları ve Lisans Sözleşmesi",
                "Terms of Use and Software License Agreement"
        );
        String summary = I18n.trEn(
                "Zorunlu • SubLoom kullanım kuralları, iptal planlama sınırları ve sorumluluk beyanı",
                "Mandatory • SubLoom usage rules, cancellation planning limitations, and liability notice"
        );
        String text = I18n.trEn("""
                SUBLOOM KULLANIM KOŞULLARI VE LİSANS SÖZLEŞMESİ
                Sürüm: v2.0 (2026-10) | Yürürlük Tarihi: 16 Ekim 2026

                1. HİZMETİN TANIMI VE KAPSAMI
                SubLoom; kişisel aboneliklerinizi veya şirketinizin yazılım lisanslarını, ödeme tarihlerini,
                maliyet projeksiyonlarını ve iptal hatırlatıcılarını tek bir masaüstü arayüzünden takip etmenizi
                sağlayan yerel öncelikli (local-first) bir abonelik yönetim yazılımıdır.

                2. KİŞİSEL KULLANIM VE ŞİRKET YÖNETİMİ AYRIMI
                • Kişisel Kullanım hesabı, bireysel kullanıcıların kendi dijital aboneliklerini sade bir arayüzle
                  izlemesi için tasarlanmıştır.
                • Şirket Yönetimi hesabı, kurumsal çalışma alanlarındaki yazılım lisanslarının, koltuk (seat)
                  kullanımlarının ve departman bazlı maliyetlerin takip edilmesi içindir.
                • Her çalışma alanının verileri veritabanı katmanında birbirinden izole edilir.

                3. İPTAL PLANLAMA VE GERÇEK İPTAL AYRIMI (ÖNEMLİ UYARI)
                • SubLoom içerisinden bir abonelik için "İptal Planı" veya "Hatırlatıcı" oluşturmanız, ilgili
                  hizmet sağlayıcısı (Netflix, Spotify, Adobe, JetBrains vb.) nezdindeki aboneliğinizi OTOMATİK
                  OLARAK İPTAL ETMEZ.
                • SubLoom, ödeme tarihinden önce sizi bilgilendirir ve varsa sağlayıcının resmi hesap yönetimi
                  sayfasına yönlendirme bağlantısı sunar. Gerçek iptal işlemi kullanıcı tarafından ilgili
                  sağlayıcının kendi platformunda tamamlanmalıdır.

                4. DÖVİZ KURLARI VE FİNANSAL HESAPLAMALAR
                • Uygulama, yabancı para birimli aboneliklerin TL karşılığını hesaplamak için TCMB (Türkiye
                  Cumhuriyet Merkez Bankası) günlük gösterge kurlarını veya çevrimdışı önbellek kurlarını kullanır.
                • Gösterilen aylık ve yıllık tutarlar bilgilendirme ve bütçe tahmini amaçlıdır; banka ekstrenizdeki
                  kesin tahsilat tutarları bankanızın komisyon ve kur politikasına göre farklılık gösterebilir.

                5. AÇIK KAYNAK LİSANSI VE SORUMLULUK SINIRI
                • Bu yazılım MIT Lisansı kapsamında "OLDUĞU GİBİ" (AS-IS) sunulmaktadır.
                • Hukuki İnceleme Notu: Bu metin uygulamanın teknik işleyişini doğru yansıtmak üzere
                  hazırlanmıştır. Kurumsal ticari dağıtım öncesinde yerel mevzuata (TBK / TKHK) uygunluk
                  açısından uzman hukukçu incelemesi önerilir. Teknik onay kaydı, kullanıcının bu sürümü
                  okuyup işaretlediğini yerel veritabanında zaman damgasıyla kanıtlar.
                """,
                """
                SUBLOOM TERMS OF USE AND SOFTWARE LICENSE AGREEMENT
                Version: v2.0 (2026-10) | Effective Date: October 16, 2026

                1. PURPOSE AND SCOPE OF THE APPLICATION
                SubLoom is a local-first desktop subscription management platform designed to help you track
                personal subscriptions or company software licenses, renewal dates, cost projections, and
                cancellation reminders in one place.

                2. PERSONAL USE VS. COMPANY MANAGEMENT
                • Personal Use accounts provide a simplified interface for tracking individual subscriptions.
                • Company Management accounts provide workspace-level license seat tracking, department cost
                  attribution, and business reporting.
                • Data belonging to each account/workspace is strictly isolated at the repository layer.

                3. CANCELLATION PLANNING VS. ACTUAL PROVIDER CANCELLATION (IMPORTANT)
                • Scheduling a "Cancellation Plan" or "Reminder" inside SubLoom DOES NOT automatically cancel
                  your subscription with the external service provider (e.g., Netflix, Spotify, JetBrains, Adobe).
                • SubLoom tracks your target cancellation date, notifies you before renewal, and provides direct
                  links to the provider's official cancellation page where you must complete the actual cancellation.

                4. EXCHANGE RATES AND COST PROJECTIONS
                • Foreign currency subscriptions are converted using TCMB daily reference rates or cached fallback
                  rates when offline. All figures are estimates for budgeting purposes.

                5. LICENSE AND LEGAL REVIEW DISCLOSURE
                • Provided "AS IS" under the MIT License.
                • Legal Review Note: This agreement reflects the actual technical behavior of the software.
                  Technical acceptance logging records the exact version and timestamp in the local database.
                """);
        return new ContractDocument(CODE_TERMS, VERSION_TERMS, true, title, summary, text);
    }

    private static ContractDocument buildPrivacyPolicy() {
        String title = I18n.trEn(
                "Gizlilik Politikası ve Yerel Veri İşleme Aydınlatması",
                "Privacy Policy and Local Data Processing Disclosure"
        );
        String summary = I18n.trEn(
                "Zorunlu • Verilerin yerel SQLite veritabanında saklanması, şifreleme ve dış bağlantılar",
                "Mandatory • How data is stored locally in SQLite, password hashing, and external connections"
        );
        String text = I18n.trEn("""
                SUBLOOM GİZLİLİK POLİTİKASI VE VERİ İŞLEME AYDINLATMASI
                Sürüm: v2.0 (2026-10) | Yürürlük Tarihi: 16 Ekim 2026

                1. VERİLERİN SAKLANDIĞI YER (YEREL ÖNCELİKLİ MİMARİ)
                SubLoom, girdiğiniz hesap bilgilerini, abonelik kayıtlarını, bütçe limitlerini ve sözleşme
                onay kayıtlarını uzak bir bulut sunucusuna göndermez. Tüm verileriniz kendi bilgisayarınızda
                kullanıcı profilinize özel dizinde (%LOCALAPPDATA%/SubLoom/subguard.db veya ~/.subguard)
                yerel olarak saklanır.

                2. İŞLENEN VERİ KATEGORİLERİ VE GÜVENLİK
                • Hesap Bilgileri: Ad/Görüntüleme adı, e-posta adresi, çalışma alanı adı ve hesap türü.
                • Kimlik Doğrulama: Parolanız düz metin (plain-text) olarak ASLA saklanmaz; kriptografik
                  PBKDF2WithHmacSHA256 algoritması ve rastgele tuz (salt) ile özetlenerek (hash) kaydedilir.
                • Abonelik Kayıtları: Servis adı, tutar, döviz cinsi, ödeme tarihi, iptal planı ve şirket
                  hesaplarında departman/lisans koltuk sayıları.

                3. DIŞ SERVİSLER VE İNTERNET BAĞLANTILARI
                Uygulama yalnızca aşağıdaki durumlarda dış ağ bağlantısı kurar:
                a) TCMB Döviz Kuru Güncellemesi: Yalnızca resmi tcmb.gov.tr XML servisinden güncel döviz
                   kurlarını çekmek için salt-okunur HTTPS isteği yapılır (kullanıcı verisi paylaşılmaz).
                b) İsteğe Bağlı Fatura & Ekstre Tara:
                   - Yerel EML / CSV / PDF taraması tamamen çevrimdışı olarak cihazınızda gerçekleşir.
                   - Gmail OAuth taramasını açıkça başlatırsanız, yalnızca Google'ın resmi OAuth 2.0 ekranında
                     onay verdiğiniz salt-okunur (`gmail.readonly`) izin kapsamında abonelik fatura özetleri
                     cihaz belleğinde analiz edilir; e-posta içerikleriniz üçüncü taraf sunuculara aktarılmaz.

                4. VERİ SİLME VE DIŞA AKTARMA HAKKINIZ
                Ayarlar > Hesap ve Çalışma Alanı veya Sözleşmeler ve Gizlilik bölümünden verilerinizi dilediğiniz
                zaman CSV/JSON formatında dışa aktarabilir veya hesabınızı ve ilişkili tüm abonelik verilerini
                yerel veritabanından kalıcı olarak silebilirsiniz.

                5. HUKUKİ UYARI (KVKK / GDPR KAPSAMI)
                Uygulama verileri yalnızca kullanıcının kendi cihazında işlediği için merkezi bir veri sorumlusu
                sunucusu bulunmamaktadır. Kurumsal ağda ortak veritabanı kullanımı planlanıyorsa KVKK / GDPR
                kapsamında kurum içi aydınlatma metni ayrıca düzenlenmelidir.
                """,
                """
                SUBLOOM PRIVACY POLICY AND LOCAL DATA PROCESSING DISCLOSURE
                Version: v2.0 (2026-10) | Effective Date: October 16, 2026

                1. LOCAL-FIRST DATA STORAGE
                SubLoom does not transmit your subscription records, account credentials, or financial data to
                any proprietary cloud server. All records are stored locally on your device inside your user
                profile directory (%LOCALAPPDATA%/SubLoom/subguard.db or ~/.subguard).

                2. DATA CATEGORIES AND CRYPTOGRAPHIC SECURITY
                • Account Data: Display name, email address, workspace name, and account type.
                • Authentication: Passwords are NEVER stored in plain text; they are hashed using cryptographic
                  PBKDF2WithHmacSHA256 with a unique per-account cryptographic salt.
                • Subscription Data: Service titles, billing cycles, amounts, cancellation plans, and (for
                  Company accounts) department and license seat counts.

                3. EXTERNAL NETWORK INTERACTIONS
                SubLoom only accesses the network in two explicit scenarios:
                a) TCMB Exchange Rate Sync: A read-only request to tcmb.gov.tr to fetch daily FX rates.
                b) Optional Gmail OAuth Scanner: Only if you explicitly click "Gmail (OAuth)", read-only access
                   (`gmail.readonly`) is used locally on your machine to detect subscription receipts. Local EML,
                   CSV, and PDF scanning runs 100% offline.

                4. DATA EXPORT AND DELETION
                You can export your data to CSV/JSON or permanently delete your account and all associated
                workspace records at any time from Settings.
                """);
        return new ContractDocument(CODE_PRIVACY, VERSION_PRIVACY, true, title, summary, text);
    }

    private static ContractDocument buildCompanyWorkspaceTerms() {
        String title = I18n.trEn(
                "Şirket Çalışma Alanı ve Kurumsal Veri İzolasyonu Koşulları",
                "Company Workspace and Corporate Data Isolation Terms"
        );
        String summary = I18n.trEn(
                "Zorunlu (Şirket Hesabı) • Lisans koltuk takibi, departman kayıtları ve çalışma alanı izolasyonu",
                "Mandatory (Company Account) • License seat tracking, department records, and workspace isolation"
        );
        String text = I18n.trEn("""
                ŞİRKET ÇALIŞMA ALANI VE KURUMSAL KULLANIM KOŞULLARI
                Sürüm: v2.0 (2026-10) | Yürürlük Tarihi: 16 Ekim 2026

                1. ÇALIŞMA ALANI (WORKSPACE) İZOLASYONU
                Şirket Yönetimi hesabı altında oluşturulan tüm yazılım abonelikleri, lisans koltuk sayıları,
                departman kırılımları ve tek seferlik kurumsal giderler yalnızca ilgili Şirket Çalışma Alanı
                kimliği (workspace_id) altında saklanır ve kişisel hesap verileriyle karıştırılmaz.

                2. LİSANS VE YENİLEME SORUMLULUĞU
                Uygulamada girilen toplam lisans (seat) ve kullanılan lisans sayıları, şirket içi maliyet ve
                kapasite takibi içindir. Yazılım sağlayıcılarıyla yapılan kurumsal lisans sözleşmelerinin
                hukuki uygunluğu ve gerçek lisans adetlerinin doğruluğu şirket yöneticisinin sorumluluğundadır.
                """,
                """
                COMPANY WORKSPACE AND CORPORATE USAGE TERMS
                Version: v2.0 (2026-10) | Effective Date: October 16, 2026

                1. WORKSPACE DATA ISOLATION
                All software subscriptions, license seat counts, department classifications, and corporate
                expenses created under a Company Management account are strictly isolated by workspace_id and
                separated from personal accounts.

                2. LICENSE AND RENEWAL COMPLIANCE
                Total and used license seat numbers tracked in SubLoom are for internal cost and capacity
                visibility. Actual vendor license compliance remains the responsibility of the organization.
                """);
        return new ContractDocument(CODE_COMPANY_WORKSPACE, VERSION_COMPANY, true, title, summary, text);
    }

    private static ContractDocument buildOptionalNoticeConsent() {
        String title = I18n.trEn(
                "İsteğe Bağlı: Uygulama İçi Tasarruf ve Yeni Özellik İpuçları",
                "Optional: In-App Savings Tips and Feature Highlights"
        );
        String summary = I18n.trEn(
                "İsteğe Bağlı • Zorunlu değildir; yıllık plan indirim ipuçlarını ve yerel önerileri etkinleştirir",
                "Optional • Not required for account creation; enables local savings tips and suggestions"
        );
        String text = I18n.trEn("""
                İSTEĞE BAĞLI UYGULAMA İÇİ ÖNERİ VE İPUCU İZNİ
                Sürüm: v1.0 (2026-10)

                Bu onay tamamen isteğe bağlıdır ve hesap oluşturmak için zorunlu değildir.
                Onaylamanız halinde SubLoom, yerel abonelik verilerinizi analiz ederek aynı kategorideki
                mükerrer abonelik uyarılarını ve yıllık plana geçişte elde edebileceğiniz tahmini indirim
                ipuçlarını uygulama içerisinde gösterir. Hiçbir veri dış sunuculara gönderilmez ve pazarlama
                e-postası gönderimi yapılmaz.
                """,
                """
                OPTIONAL IN-APP SAVINGS TIPS CONSENT
                Version: v1.0 (2026-10)

                This consent is completely optional and is NOT required to create an account.
                When enabled, SubLoom analyzes your local subscription list to highlight duplicate category
                overlaps and potential annual billing discounts inside the application. No marketing emails
                are sent and no data leaves your device.
                """);
        return new ContractDocument(CODE_OPTIONAL_UPDATES, VERSION_OPTIONAL, false, title, summary, text);
    }
}
