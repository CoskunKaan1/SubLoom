# 🛡️ SubLoom v2.8 (Windows Edition) — Kişisel ve Kurumsal Abonelik Yönetim Platformu

![Java](https://img.shields.io/badge/Java-17%2B-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![JavaFX](https://img.shields.io/badge/JavaFX-17-6366F1?style=for-the-badge)
![Maven](https://img.shields.io/badge/Maven-3.8%2B-C71A36?style=for-the-badge&logo=apache-maven&logoColor=white)
![SQLite](https://img.shields.io/badge/SQLite-WAL-003B57?style=for-the-badge&logo=sqlite&logoColor=white)
![OAuth 2.0](https://img.shields.io/badge/Google-OAuth%202.0%20%26%20Gmail%20API-4285F4?style=for-the-badge&logo=google&logoColor=white)
![PDFBox](https://img.shields.io/badge/Apache%20PDFBox-PDF%20Scanner-D22128?style=for-the-badge)
![Tests](https://img.shields.io/badge/JUnit%205-82%20Test-25A162?style=for-the-badge&logo=junit5&logoColor=white)

**SubLoom v2.8**, hem bireysel kullanıcıların dijital aboneliklerini (Netflix, Spotify, iCloud vb.) sade, hızlı ve modern bir JavaFX arayüzüyle takip etmesini sağlayan **Kişisel Kullanım** modunu hem de şirketlerin yazılım aboneliklerini, lisans/koltuk (`seat`) sayılarını, departman maliyetlerini ve sözleşme yenileme süreçlerini tek merkezden yönetmesini sağlayan **Şirket Yönetimi** modunu bir arada sunan **çift modlu, yerel öncelikli (local-first) masaüstü abonelik yönetim platformudur**.

---

## 🆕 v2.8 Yenilikleri

### 🏗️ Mimari ve Altyapı
* **God-Class ayrıştırması:** `BudgetAnalysisService` ~1.800 satırdan ince bir Facade yapısına indirildi. Abonelik yaşam döngüsü `SubscriptionManagementUseCase`, bütçe/kur/departman analitiği `FinancialAnalyticsUseCase` sınıfına taşındı.
* **Clean Architecture katmanları:** `core.port` (5 port arayüzü) ve `core.usecase` (`SubscriptionManagement`, `FinancialAnalytics`, `InvoiceIngestion`, `TaxCalculation`) JavaFX bağımlılığı olmadan çalışır; kurallar `CleanArchitectureRuleTest` ile korunur.
* **MVVM:** `DashboardKpiViewModel`, `SubscriptionListViewModel`, `WorkspaceViewModel` arayüzden bağımsız (headless) olarak test edilir. `MainFrame`; `MainSidebarView`, `SubscriptionsWorkspaceView` ve `MainFrameActionController` bileşenlerine bölündü. Ayarlar penceresi `ui.settings` paketindeki ayrı sekme sınıflarına ayrıldı.
* **SQLite sertleştirmesi:** `DatabaseMigrationManager` ile `WAL` modu, `busy_timeout=5000`, `foreign_keys=ON` ve V1–V8 şema migrasyonları (V8: `contract_notice_days`). Port bazlı SQLite depoları (`repository.sqlite`) ve hatırlatıcılar için paylaşımlı depo.
* **Eşzamanlılık:** `AppExecutors` (`io` ve `network` havuzları) sayesinde fatura tarama ve ağ işlemleri arayüzü dondurmadan arka planda çalışır.

### 🔐 Güvenlik
* **`LocalKeyVault`:** Windows DPAPI (JNA `Crypt32Util`) ile korunan 256-bit yerel anahtar kasası ve `AES-256-GCM` şifreleme.
* Parolalar `PBKDF2WithHmacSHA256` ile türetilir, sabit zamanlı karşılaştırma (`MessageDigest.isEqual`) kullanılır.

### 🏢 Kurumsal Özellikler
* **Sözleşme ihbar süresi (`contractNoticeDays`):** Yıllık SaaS sözleşmelerinde otomatik yenileme tuzağına karşı son ihbar tarihi hesaplanır ve `SmartAdvisorAndCalendarPanel` içinde uyarı kartı olarak gösterilir.
* **Kişi bazlı koltuk atama çipleri (`+ Koltuk Ata / ✕`):** Lisans koltuklarını çalışanlara tek tıkla atama ve ayrılan çalışanlar için hızlı offboarding.
* **Vergi alanları:** KDV, yurt dışı SaaS için KDV-2 (reverse charge), stopaj ve VKN bilgileri.

### 🎨 Kullanıcı Deneyimi
* Kart ve tablolardaki onay kutuları kaldırıldı; **`Ctrl + Sol Tık`** ile çoklu seçim (tekrar tıklayınca seçimi kaldırma) ve **`BulkEditDialog`** ile toplu düzenleme.
* Daraltılmış sol panel sayesinde seçim sonrası buton satırı kaymaz.
* Rastgele "sürpriz palet" kaldırıldı; 6 yüksek kontrastlı CSS teması kararlı hale getirildi.
* **73 servis logosu**, RFC 5545 uyumlu `.ics` takvim dışa aktarımı (`CalendarExportService`) ve PDFBox ile kurumsal PDF raporu (`ReportExportService`).

---

## ✨ Temel Özellikler

### 🧭 1. Çift Modlu Ürün Mimarisi (Bireysel Kullanım & Şirket Yönetimi)
Uygulama her çalışma alanının verilerini SQLite üzerinde `workspace_id` bazında tamamen izole eder:
* **👤 Kişisel Kullanım (`AccountType.PERSONAL`):**
  * Bütçe limiti karmaşasından ve kurumsal terimlerden arındırılmış, yalnızca yapılan harcamaları takip eden sade fintech arayüzü.
  * Uygulama açıldığında doğrudan **Aboneliklerim** ekranı gelir: üstte 3 özet kartı (`Aylık Toplam Harcama`, `Yıllık Tahmini Harcama`, `Sıradaki Ödeme`), ortada abonelik kartları, altta kategori harcama dağılımı.
  * **Navigasyon:** `1. Aboneliklerim`, `2. Ödemeler ve Hatırlatıcılar`, `3. Ayarlar`.
* **🏢 Şirket Yönetimi (`AccountType.COMPANY`):**
  * Kurumsal yazılım envanteri, lisans koltuk kapasitesi (`kullanılan / toplam`), departman maliyet kırılımı, kurumsal bütçe kontrolü ve döviz kur riski analizi.
  * **Navigasyon:** `1. Genel Bakış & Abonelikler`, `2. Lisanslar ve Kullanımlar` (`CompanyLicenseAndDeptPanel`), `3. Maliyetler ve Raporlar` (`AnalyticsChartPanel`), `4. Yenilemeler ve Hatırlatıcılar` (`SmartAdvisorAndCalendarPanel`), `5. Ayarlar`.

### 🔐 2. Ubuntu (GDM) Tarzı Hesap Seçici ve 3 Adımlı Hesap Oluşturma Sihirbazı
* **`WelcomeAuthFrame`:** Kayıtlı hesaplar eşit boyutlu kartlar halinde listelenir; karta tıklandığında animasyonla parola alanı açılır.
* **`+ Yeni Hesap Oluştur`** kartı 3 adımlı hesap oluşturma sihirbazını başlatır.
* **Denetlenebilir sözleşme onayı:** Sözleşmeler `ContractViewerDialog` ile tam metin okunur; onaylar `agreement_acceptances` tablosunda saklanır.

### 🎓 3. İnteraktif Başlangıç Rehberi (`TutorialDialog`)
* Kişisel ve Şirket hesapları için ayrı hazırlanmış **5 adımlı** rehber; `Ayarlar > Rehber ve Hesap` sekmesinden veriler sıfırlanmadan yeniden başlatılabilir.

### 📥 4. Fatura ve Ekstre Tarama
* Sürükle-bırak ile PDF fatura (`PdfInvoiceScanner`), `.eml` e-posta (`LocalEmlFileScanner`), CSV banka ekstresi (`CsvBankStatementScanner`) ve Google OAuth ile Gmail (`GoogleOAuthGmailScanner`) taraması.
* Kurulum gerektirmeyen demo faturalar `src/main/resources/demo_invoices` altında bulunur.

### 📅 5. Abonelik İptal Planlama (`CancellationPlanDialog`)
* Hedef iptal tarihi, yenilemeden kaç gün önce hatırlatılacağı (`1, 3, 7, 14 gün`), iptal nedeni/notu ve sağlayıcının resmi iptal sayfasına doğrudan bağlantı.

### ⚙️ 6. Ayarlar Penceresi (`SettingsDialog`)
1. **Görünüm ve Tema** — 3 karanlık (`Midnight Slate`, `Obsidyen Karbon (OLED)`, `Zümrüt Gece`) ve 3 aydınlık (`Crisp Daylight Slate`, `Sıcak Fildişi`, `Kuzey Buzulu`) tema, `Sistem Temasını İzle`
2. **Dil Tercihleri** — `messages_*.properties` demetleri (TR, EN, DE, FR, ES, RU)
3. **Döviz Kurları (TCMB)** — Canlı `USD`, `EUR`, `GBP` kurları; şirket hesapları için kurumsal bütçe limiti
4. **Veri ve Yedekleme** — CSV/JSON dışa aktarma, yedekten geri yükleme, `.ics` takvim dışa aktarımı
5. **Sözleşmeler ve Gizlilik** — Onaylanan sözleşme sürümleri ve açık kaynak lisansları
6. **Rehber ve Hesap** — Hesap bilgileri, rehber turu, oturum kapatma, hesabı silme

### ⌨️ 7. Klavye Kısayolları
| Kısayol | İşlev |
| :--- | :--- |
| `Ctrl + K` | Komut paleti (`CommandPaletteDialog`) |
| `Ctrl + N` | Yeni abonelik ekle |
| `Ctrl + F` | Aramaya odaklan |
| `Ctrl + Sol Tık` | Çoklu seçim / seçimi kaldırma |
| `Delete` | Seçili kaydı sil |
| `Esc` | Seçimi temizle |

---

## 📁 Proje Yapısı

```text
src/main/java/com/subguard/
├── core/
│   ├── port/          # Depo arayüzleri (Subscription, PaymentLedger, DepartmentBudget, Audit...)
│   └── usecase/       # İş kuralları (SubscriptionManagement, FinancialAnalytics, InvoiceIngestion, TaxCalculation)
├── model/             # Alan modelleri (FinancialRecord, Subscription, UserAccount...)
├── repository/        # SQLite + migrasyonlar, sqlite/ altında port bazlı depolar
├── service/           # Facade, güvenlik (LocalKeyVault), raporlama, takvim, hatırlatıcı servisleri
├── scanner/           # PDF / EML / CSV / Gmail fatura tarayıcıları
├── pattern/           # Factory, Observer, Singleton, Strategy (TCMB kur sağlayıcısı)
├── runtime/           # Sistem tepsisi bildirimleri
├── ui/                # JavaFX ekranları, settings/ sekmeleri, viewmodel/ katmanı
└── util/              # I18n, AppExecutors
```

---

## 🚀 Çalıştırma ve Test

**Gereksinimler:** JDK 17+, Maven 3.8+

```bash
# Tüm JUnit 5 testlerini çalıştırma (15 test sınıfı, 82 test)
mvn test

# Uygulamayı doğrudan başlatma
mvn clean compile exec:java

# Tüm bağımlılıkları içeren çalıştırılabilir Fat-JAR üretme
mvn clean package
```

### 🪟 Windows Uygulama Paketi
```bat
build-windows-installer.bat
```
Fat-JAR'ı derler ve `jpackage` ile JRE gömülü bağımsız uygulamayı `target\dist\SubLoom\SubLoom.exe` olarak üretir.

### 📧 Gmail Entegrasyonu (İsteğe Bağlı)
Gerçek Gmail taraması için Google Cloud Console'dan bir OAuth istemcisi oluşturun ve `client_secret.json.example` dosyasını örnek alarak proje köküne `client_secret.json` ekleyin.

> ⚠️ `client_secret*.json`, `credentials*.json` ve `google_tokens/` `.gitignore` ile hariç tutulur; kimlik bilgilerini asla commit etmeyin.

---

## 🧩 Backend Veri Bütünlüğü ve Hatırlatıcı Davranışı

- Açılışta katalog fiyatları kayıtların üzerine yazılmaz. Yeni ve boş çalışma alanlarına otomatik demo aboneliği eklenmez. Önceden kaydedilmiş örnekler veya yanlış tutarlar otomatik silinmez/düzeltilmez; gerçek kullanıcı kaydından güvenle ayırt edilemezler.
- Yıllık tahmin, aktif aboneliklerin yıllıklandırılmış maliyeti ve mevcut ayın tek seferlik giderlerinin bir kez eklenmesidir. Yıllık abonelik tutarı aylık yuvarlama üzerinden tekrar çarpılmaz. Bu değer gelecekteki gerçek tahsilatların garantisi değildir.
- CSV/JSON yedek sürümü 2; oluşturulma tarihi, çalışma alanı, departman, iptal planı, hatırlatıcı gün sayısı ve lisans koltuklarını korur. Eski sürüm yedekleri de okunur; eski dosyada bulunmayan alanlar varsayılan değer alır. Bozuk kayıtlar sessizce atlanmaz. Arayüzden içe aktarma seçili çalışma alanına yapılır; başka çalışma alanında kullanılan kayıt ID'si üzerine yazılmaz.
- Gmail yetkileri çalışma alanına özel dizinlerde saklanır. Önceki ortak `google_tokens/StoredCredential` dosyası hiçbir çalışma alanına taşınmaz veya yeniden kullanılmaz. Her çalışma alanında yeniden Google onayı gerekir. Çıkış yalnızca o çalışma alanının Google oturumunu siler; hesap silme aynı alana ait yerel Gmail yetkisini ve hatırlatıcı geçmişini de temizler.
- Uygulama açıkken aktif çalışma alanının hatırlatıcıları 60 saniyede bir, hesabın saat dilimiyle kontrol edilir. Yenileme ve iptal bildirimleri seçilen gün sayısına göre ayrı değerlendirilir; geçmiş iptal planları sonraki açılışta yakalanır. Aynı kayıt/olay/tarih/hatırlatma ayarı için tekrar gönderim uygulama yeniden başlatıldığında da önlenir. Tarih veya gün ayarı değişirse yeni bildirim oluşabilir. Pasif kayıtlar ve diğer çalışma alanları bildirim üretmez.
- Düzenli bildirimler SQLite ve işletim sisteminin sistem tepsisi desteğini gerektirir. Oturum kapatıldığında kontrol durur; uygulama tamamen kapalıyken bildirim çalışmaz. İşletim sistemi bildirimi bastırabilir; kayıtlı teslim durumu kullanıcının bildirimi okuduğunu göstermez.

Regresyon testleri fiyat koruma, eski/yeni yedekler, özel karakterler, çalışma alanı izolasyonu, ay sonu/artık yıl yenilemeleri, Gmail oturum ayrımı, hatırlatıcı teslim geçmişi, mimari katman kuralları ve güvenlik sertleştirmesini kapsar. Gerçek Google OAuth ve işletim sistemi bildirim görünümü otomatik testlerin kapsamı dışındadır.

---

## 📊 Denetim Raporu

v2.8 sürümünün mühendislik, kullanıcı deneyimi ve ürün gerçekçiliği açısından ayrıntılı değerlendirmesi için: [subloom_v2_8_denetim_ve_puanlama_raporu.md](subloom_v2_8_denetim_ve_puanlama_raporu.md) (ağırlıklı ortalama **90.2 / 100**).

---

## 📄 Lisans

Bu proje açık kaynaklıdır ve [MIT Lisansı](LICENSE.md) kapsamında geliştirilmiştir.
