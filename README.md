# 🛡️ SubLoom v2.0 — Kişisel ve Kurumsal Abonelik Yönetim Platformu

![Java](https://img.shields.io/badge/Java-17%2B-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![JavaFX](https://img.shields.io/badge/JavaFX-17-6366F1?style=for-the-badge)
![Maven](https://img.shields.io/badge/Maven-3.8%2B-C71A36?style=for-the-badge&logo=apache-maven&logoColor=white)
![SQLite](https://img.shields.io/badge/SQLite-JDBC-003B57?style=for-the-badge&logo=sqlite&logoColor=white)
![OAuth 2.0](https://img.shields.io/badge/Google-OAuth%202.0%20%26%20Gmail%20API-4285F4?style=for-the-badge&logo=google&logoColor=white)
![PDFBox](https://img.shields.io/badge/Apache%20PDFBox-PDF%20Scanner-D22128?style=for-the-badge)

**SubLoom v2.0**, hem bireysel kullanıcıların dijital aboneliklerini (Netflix, Spotify, iCloud vb.) sade, hızlı ve modern bir JavaFX arayüzüyle takip etmesini sağlayan **Kişisel Kullanım** modunu hem de şirketlerin yazılım aboneliklerini, lisans/koltuk (`seat`) sayılarını, departman maliyetlerini ve sözleşme yenileme süreçlerini tek merkezden yönetmesini sağlayan **Şirket Yönetimi** modunu bir arada sunan **çift modlu, yerel öncelikli (local-first) masaüstü abonelik yönetim platformudur**.

---

## ✨ v2.0 Öne Çıkan Özellikler

### 🧭 1. Çift Modlu Ürün Mimarisi (Bireysel Kullanım & Şirket Yönetimi)
Uygulama her çalışma alanının verilerini SQLite üzerinde `workspace_id` bazında tamamen izole eder:
* **👤 Kişisel Kullanım (`AccountType.PERSONAL`):**
  * Bütçe limiti karmaşasından ve kurumsal terimlerden tamamen arındırılmış, yalnızca yapılan harcamaları takip eden sade ve modern fintech arayüzü.
  * **Doğrudan Abonelikler Ekranı:** Uygulama açıldığında doğrudan **Aboneliklerim** ekranı açılır; üstte 3 sade harcama özeti kartı (`Aylık Toplam Harcama`, `Yıllık Tahmini Harcama`, `Sıradaki Ödeme`), ortada modern abonelik kartları ve altta kategori harcama dağılımı yer alır.
  * **Navigasyon:** `1. Aboneliklerim`, `2. Ödemeler ve Hatırlatıcılar`, `3. Ayarlar` (TCMB döviz kurları ve veri yedekleme araçları Ayarlar penceresindedir).
* **🏢 Şirket Yönetimi (`AccountType.COMPANY`):**
  * Kurumsal yazılım envanteri, lisans koltuk kapasitesi (`kullanılan / toplam`), departman maliyet kırılımı (`Mühendislik`, `Tasarım`, `Pazarlama`, `Finans`, `Operasyon`), kurumsal bütçe kontrolü ve döviz kur riski analizi.
  * **Navigasyon:** `1. Genel Bakış & Abonelikler`, `2. Lisanslar ve Kullanımlar` (`CompanyLicenseAndDeptPanel`), `3. Maliyetler ve Raporlar` (`AnalyticsChartPanel`), `4. Yenilemeler ve Hatırlatıcılar` (`SmartAdvisorAndCalendarPanel`), `5. Ayarlar`.

### 🔐 2. Ubuntu (GDM) Tarzı Modern Hesap Seçici ve 3 Adımlı Hesap Oluşturma Sihirbazı
* **Ubuntu Tarzı Oturum Açma Paneli (`WelcomeAuthFrame`):** Açılışta kayıtlı hesapları eşit boyutlu modern widget kartları halinde listeler; bir hesaba tıklandığında kartın içinde yumuşak animasyonla parola alanı açılır.
* **`+ Yeni Hesap Oluştur` Widget'ı:** Kayıtlı hesapların hemen altında aynı boyutta yer alır ve tıklandığında 3 adımlı hesap oluşturma sihirbazına yönlendirir.
* **Denetlenebilir Sözleşme Onay Akışı:** Zorunlu ve isteğe bağlı sözleşmeler `ContractViewerDialog` ile tam metin olarak okunur ve onay kayıtları SQLite `agreement_acceptances` tablosunda saklanır.

### 🎓 3. İlk Girişte Adım Adım İnteraktif Başlangıç Rehberi (`TutorialDialog`)
* Kişisel ve Şirket hesapları için ayrı ayrı hazırlanmış **5 adımlı** interaktif JavaFX rehberi.
* `Ayarlar > Rehber ve Hesap` sekmesinden mevcut verileri sıfırlamadan istenildiği zaman yeniden başlatılabilir.

### 📅 4. Abonelik İptal Planlama ve Yenileme Öncesi Hatırlatıcı (`CancellationPlanDialog`)
* Her abonelik için hedef iptal tarihi (`plannedCancellationDate`), yenilemeden kaç gün önce hatırlatılacağı (`1, 3, 7, 14 gün`) ve iptal nedeni/notu kaydedilebilir; sağlayıcının resmi iptal sayfasına doğrudan yönlendirme bağlantısı sunulur.

### ⚙️ 5. Bağımsız Kategorili Ayarlar Penceresi (`SettingsDialog`)
* Ayarlar penceresi sol menüden açılır ve 6 bağımsız sekmeden oluşur:
  1. **Görünüm ve Tema** (`Karanlık Tema - Midnight Slate`, `Açık Tema - Crisp Daylight Slate`, `Sistem Temasını İzle`)
  2. **Dil Tercihleri** (`Türkçe` / `English`)
  3. **Döviz Kurları (TCMB)** (Canlı `USD`, `EUR`, `GBP` kurları ve anlık TCMB senkronizasyonu; şirket hesapları için kurumsal bütçe limiti)
  4. **Veri ve Yedekleme** (CSV ve JSON formatlarında dışa aktarma ve yedekten geri yükleme)
  5. **Sözleşmeler ve Gizlilik** (Onaylanan sözleşme sürümleri, tam metin okuma, açık kaynak lisansları)
  6. **Rehber ve Hesap** (Hesap bilgileri, rehber turu, hesap değiştirme / oturum kapatma, hesabı silme)

---

## 🚀 Çalıştırma ve Test

```bash
# Tüm JUnit 5 birim ve entegrasyon testlerini çalıştırma (39 Test)
mvn test

# Uygulamayı doğrudan başlatma
mvn clean compile exec:java

# Tüm bağımlılıkları içeren çalıştırılabilir Fat-JAR üretme
mvn clean package
```

---

## 📄 Lisans

Bu proje açık kaynaklıdır ve [MIT Lisansı](LICENSE.md) kapsamında geliştirilmiştir.

## Backend veri bütünlüğü ve hatırlatıcı davranışı

- Açılışta katalog fiyatları kayıtların üzerine yazılmaz. Yeni ve boş çalışma alanlarına otomatik demo aboneliği eklenmez. Önceden kaydedilmiş örnekler veya yanlış tutarlar otomatik silinmez/düzeltilmez; gerçek kullanıcı kaydından güvenle ayırt edilemezler.
- Yıllık tahmin, aktif aboneliklerin yıllıklandırılmış maliyeti ve mevcut ayın tek seferlik giderlerinin bir kez eklenmesidir. Yıllık abonelik tutarı aylık yuvarlama üzerinden tekrar çarpılmaz. Bu değer gelecekteki gerçek tahsilatların garantisi değildir.
- CSV/JSON yedek sürümü 2; oluşturulma tarihi, çalışma alanı, departman, iptal planı, hatırlatıcı gün sayısı ve lisans koltuklarını korur. Eski sürüm yedekleri de okunur; eski dosyada bulunmayan alanlar varsayılan değer alır. Bozuk kayıtlar sessizce atlanmaz. Arayüzden içe aktarma mevcut davranışına uygun olarak seçili çalışma alanına yapılır; başka çalışma alanında kullanılan kayıt ID'si üzerine yazılmaz.
- Gmail yetkileri çalışma alanına özel dizinlerde saklanır. Önceki ortak `google_tokens/StoredCredential` dosyası hiçbir çalışma alanına taşınmaz veya yeniden kullanılmaz. Her çalışma alanında yeniden Google onayı gerekir. Çıkış yalnızca o çalışma alanının Google oturumunu siler; hesap silme aynı alana ait yerel Gmail yetkisini ve hatırlatıcı geçmişini de temizler.
- Uygulama açıkken aktif çalışma alanının hatırlatıcıları 60 saniyede bir, hesabın saat dilimiyle kontrol edilir. Yenileme ve iptal bildirimleri seçilen gün sayısına göre ayrı değerlendirilir; geçmiş iptal planları sonraki açılışta yakalanır. Aynı kayıt/olay/tarih/hatırlatma ayarı için tekrar gönderim uygulama yeniden başlatıldığında da önlenir. Tarih veya gün ayarı değişirse yeni bildirim oluşabilir. Pasif kayıtlar ve diğer çalışma alanları bildirim üretmez.
- Düzenli bildirimler SQLite ve işletim sisteminin sistem tepsisi desteğini gerektirir. Oturum kapatıldığında kontrol durur; uygulama tamamen kapalıyken bildirim çalışmaz. İşletim sistemi bildirimi bastırabilir; kayıtlı teslim durumu kullanıcının bildirimi okuduğunu göstermez.
- `ui` paketindeki ekranlar ve olay işleyicileri değiştirilmedi. Bu nedenle mevcut 7 günlük açılış özeti ve arayüzdeki sabit %17 yıllığa geçiş aksiyonu aynen durur; açılış özeti yeni zamanlanmış hatırlatıcılardan bağımsızdır. Bu arayüz davranışlarının değiştirilmesi ayrı bir çalışmadır.

Regresyon testleri fiyat koruma, eski/yeni yedekler, özel karakterler, çalışma alanı izolasyonu, ay sonu/artık yıl yenilemeleri, Gmail oturum ayrımı ve hatırlatıcı teslim geçmişini kapsar. Gerçek Google OAuth ve işletim sistemi bildirim görünümü bu otomatik testlerin kapsamı dışındadır.
