# 🛡️ SubGuard v2.0 — Kişisel ve Kurumsal Abonelik Yönetim Platformu

![Java](https://img.shields.io/badge/Java-17%2B-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-3.8%2B-C71A36?style=for-the-badge&logo=apache-maven&logoColor=white)
![FlatLaf](https://img.shields.io/badge/FlatLaf-Windows%2011%20Theme-0078D4?style=for-the-badge)
![SQLite](https://img.shields.io/badge/SQLite-JDBC-003B57?style=for-the-badge&logo=sqlite&logoColor=white)
![OAuth 2.0](https://img.shields.io/badge/Google-OAuth%202.0%20%26%20Gmail%20API-4285F4?style=for-the-badge&logo=google&logoColor=white)
![PDFBox](https://img.shields.io/badge/Apache%20PDFBox-PDF%20Scanner-D22128?style=for-the-badge)

**SubGuard v2.0**, hem bireysel kullanıcıların dijital aboneliklerini (Netflix, Spotify, iCloud vb.) sade ve anlaşılır bir arayüzle takip etmesini sağlayan **Kişisel Kullanım** modunu hem de şirketlerin yazılım aboneliklerini, lisans/koltuk (`seat`) sayılarını, departman maliyetlerini ve sözleşme yenileme süreçlerini tek merkezden yönetmesini sağlayan **Şirket Yönetimi** modunu bir arada sunan **çift modlu, yerel öncelikli (local-first) masaüstü abonelik yönetim platformudur**.

---

## ✨ v2.0 Öne Çıkan Özellikler

### 🧭 1. Çift Modlu Ürün Mimarisi (Kişisel Kullanım & Şirket Yönetimi)
Uygulama ilk açılışta (`WelcomeAuthFrame`) kullanıcıya kullanım amacına göre iki ayrı deneyim sunar ve her çalışma alanının verilerini SQLite üzerinde `workspace_id` bazında tamamen izole eder:
* **👤 Kişisel Kullanım (`AccountType.PERSONAL`):**
  * Karmaşık kurumsal terimlerden ve teknik ID sütunlarından arındırılmış, günlük kullanıma uygun sade arayüz.
  * **Navigasyon:** `1. Genel Bakış` (`PersonalOverviewPanel`), `2. Aboneliklerim`, `3. Ödemeler ve Hatırlatıcılar`, `4. Ayarlar`.
* **🏢 Şirket Yönetimi (`AccountType.COMPANY`):**
  * Kurumsal yazılım envanteri, lisans koltuk kapasitesi (`kullanılan / toplam`), departman maliyet kırılımı (`Mühendislik`, `Tasarım`, `Pazarlama`, `Finans`, `Operasyon`) ve döviz kur riski analizi.
  * **Navigasyon:** `1. Genel Bakış & Abonelikler`, `2. Lisanslar ve Kullanımlar` (`CompanyLicenseAndDeptPanel`), `3. Maliyetler ve Raporlar` (`AnalyticsChartPanel`), `4. Yenilemeler ve Hatırlatıcılar` (`SmartAdvisorAndCalendarPanel`), `5. Ayarlar`.

### 📜 2. 3 Adımlı Hesap Oluşturma ve Denetlenebilir Sözleşme Onay Akışı
* **Adım 1:** Kullanım Amacı Seçimi (`Kişisel Kullanım` veya `Şirket Yönetimi`) veya mevcut çalışma alanına giriş.
* **Adım 2:** Hesap türüne göre dinamik form alanları ve `PBKDF2WithHmacSHA256` + kriptografik tuz (`salt`) ile güvenli parola özetleme (`AccountSecurityService`).
* **Adım 3:** Zorunlu (`Kullanım Koşulları`, `Gizlilik Politikası`, şirket hesapları için `Şirket Çalışma Alanı Koşulları`) ve isteğe bağlı (`Uygulama İçi Öneri İpuçları`) sözleşmelerin ayrı onay kutularıyla sunulması.
  * Onay kutuları varsayılan olarak **işaretsiz** gelir; zorunlu sözleşmeler onaylanmadan hesap oluşturulamaz.
  * Sözleşmeler küçük kutulara sıkıştırılmaz; `ContractViewerDialog` ile tam boy, rahat okunabilir belge penceresinde açılır ve kabul edilen sözleşme sürümü ile zaman damgası SQLite `agreement_acceptances` tablosunda saklanır.

### 🎓 3. İlk Girişte Adım Adım İnteraktif Başlangıç Rehberi (`TutorialDialog`)
* Kişisel ve Şirket hesapları için ayrı ayrı hazırlanmış **5 adımlı** interaktif rehber.
* İlerleme çubuğu (`Adım X / 5`), `Önceki`, `Sonraki`, `Atla / Daha Sonra` butonları ve doğrudan örnek abonelik ekleme / hatırlatıcı ekranını açan aksiyon butonları içerir.
* Tamamlanma durumu kullanıcı hesabında kalıcı olarak saklanır; `Ayarlar > Tutorial ve Yardım` sekmesinden mevcut verileri sıfırlamadan istenildiği zaman yeniden başlatılabilir.

### 📅 4. Abonelik İptal Planlama ve Yenileme Öncesi Hatırlatıcı (`CancellationPlanDialog`)
* Her abonelik için hedef iptal tarihi (`plannedCancellationDate`), yenilemeden kaç gün önce hatırlatılacağı (`1, 3, 7, 14 gün`) ve iptal nedeni/notu kaydedilebilir.
* **Açık Bilgilendirme:** Uygulama içi iptal planlamasının gerçek sağlayıcı aboneliğini otomatik iptal etmediği açıkça belirtilir ve sağlayıcının resmi hesap/iptal sayfasına (`ServiceTemplateCatalog.getOfficialCancellationUrl`) doğrudan yönlendirme bağlantısı sunulur.

### ⚙️ 5. Bağımsız Kategorili Ayarlar Penceresi (`SettingsDialog`)
* Ayarlar penceresi sol menüden açılır ve 6 bağımsız sekmeden oluşur:
  1. **Görünüm ve Tema** (`Açık`, `Karanlık`, `Sistem Temasını İzle`)
  2. **Dil Tercihleri** (`Türkçe` / `English` — para biriminden bağımsız yerelleştirme `I18n`)
  3. **Sözleşmeler ve Gizlilik** (Onaylanan sözleşme sürümleri, zaman damgaları, tam metin okuma, açık kaynak lisansları, CSV veri dışa aktarma)
  4. **Tutorial ve Yardım** (Verileri sıfırlamadan turu yeniden başlatma ve hızlı rehber)
  5. **Hesap ve Çalışma Alanı** (Hesap bilgileri, çalışma alanı değiştirme / oturum kapatma, hesabı ve verilerini kalıcı silme)
  6. **Uygulama Bilgileri** (Sürüm, mimari ve MIT lisans bilgileri)

### 📧 6. Çok Kaynaklı Fatura & Ekstre Tara ve Canlı TCMB Döviz Kurları
* **Gmail OAuth, EML, CSV ve PDF Tarayıcıları:** E-posta makbuzlarını ve kredi kartı ekstrelerini tarayarak abonelikleri otomatik tespit eder.
* **Canlı TCMB Döviz Kuru Senkronizasyonu:** `USD`, `EUR`, `GBP` kurlarını TCMB üzerinden çeker, çevrimdışı kullanım için yerel olarak önbellekler.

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
