# 🛡️ SubLoom v2.3 — Akıllı Kişisel ve Kurumsal Abonelik & Harcama Yönetim Platformu

<p align="center">
  <img src="https://img.shields.io/badge/Versiyon-2.3.0-blue.svg?style=for-the-badge" alt="Version 2.3.0" />
  <img src="https://img.shields.io/badge/Java-17%2B-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 17+" />
  <img src="https://img.shields.io/badge/JavaFX-17-6366F1?style=for-the-badge&logo=java&logoColor=white" alt="JavaFX 17" />
  <img src="https://img.shields.io/badge/SQLite-JDBC%203.46-003B57?style=for-the-badge&logo=sqlite&logoColor=white" alt="SQLite" />
  <img src="https://img.shields.io/badge/Google%20OAuth-2.0%20%26%20Gmail-4285F4?style=for-the-badge&logo=google&logoColor=white" alt="Google OAuth" />
  <img src="https://img.shields.io/badge/Apache-PDFBox%202.0-D22128?style=for-the-badge" alt="Apache PDFBox" />
  <img src="https://img.shields.io/badge/Maven-3.8%2B-C71A36?style=for-the-badge&logo=apache-maven&logoColor=white" alt="Maven" />
  <img src="https://img.shields.io/badge/Lisans-MIT-green.svg?style=for-the-badge" alt="MIT License" />
</p>

---

## 📖 Genel Bakış

**SubLoom**, hem bireysel kullanıcıların dijital harcamalarını (Netflix, Spotify, iCloud, ChatGPT vb.) zahmetsizce izlemesini sağlayan **Bireysel Mod**'u (`AccountType.PERSONAL`), hem de işletmelerin SaaS harcamalarını, lisans koltuk kapasitelerini (`seat`), departman bütçelerini ve sözleşme yenileme takvimlerini yönetmesini sağlayan **Şirket Modu**'nu (`AccountType.COMPANY`) bünyesinde birleştiren **çift modlu, yerel öncelikli (local-first)** masaüstü finans ve abonelik platformudur.

Kullanıcı verileri harici sunucularda değil, doğrudan yerel **SQLite** veritabanında çalışma alanları (`workspace_id`) bazında tam yalıtımlı olarak tutulur; sıfır telemetri ve yüksek gizlilik garantisi sunar.

---

## 🌟 Temel Özellikler

### 🧭 1. Çift Modlu Ürün Mimarisi

Uygulama, oturum açılan hesabın türüne göre arayüzünü ve iş mantığını dinamik olarak uyarlar:

| Yetenek | 👤 Bireysel Kullanım (`PERSONAL`) | 🏢 Şirket Yönetimi (`COMPANY`) |
| :--- | :--- | :--- |
| **Odak Noktası** | Sade abonelik ve harcama takibi | SaaS envanteri, koltuk/lisans yönetimi, departman bütçesi |
| **Açılış Ekranı** | Doğrudan **Aboneliklerim** kart vitrini | **Genel Bakış & Abonelikler** detaylı veri tablosu |
| **Özet Metrikler** | Aylık Harcama, Yıllık Harcama, Sıradaki Ödeme | Toplam SaaS Gideri, Lisans Doluluk Oranı, Bütçe Kullanımı, Kur Riski |
| **Kapasite Takibi** | — | Koltuk Sayısı (`Kullanılan / Toplam`), Boş Lisans Maliyet Kaybı |
| **Departman Analizi**| — | Yazılım/Mühendislik, Tasarım, Pazarlama, Finans, Operasyon |
| **Navigasyon** | Aboneliklerim, Hatırlatıcılar & Takvim, Ayarlar | Genel Bakış, Lisanslar & Kullanımlar, Maliyet & Raporlar, Akıllı Danışman, Ayarlar |

---

### 🔐 2. Ubuntu (GDM) Tarzı Modern Hesap Seçici

- **GDM Tarzı Kart Listesi (`WelcomeAuthFrame`):** Açılışta yerel hesaplar eşit boyutlu widget kartları olarak listelenir. Kart seçildiğinde parola giriş alanı yumuşak animasyonla açılır.
- **Yeni Hesap Oluşturma Sihirbazı:** 3 adımlı sihirbaz ile hesap türü (`Bireysel` veya `Şirket`), işletme adı, e-posta, parola ve para birimi belirlenir.
- **Denetlenebilir Hukuki Sözleşmeler:** Zorunlu Kullanım Şartları ve Gizlilik Politikası `ContractViewerDialog` ile tam metin olarak okunur; onay zaman damgaları SQLite `agreement_acceptances` tablosuna işlenir.

---

### ⚡ 3. Hızlı Kısayol & Komut Paleti (`Ctrl + K`)

- `Ctrl + K` tuş kombinasyonu ile doğrudan açılan **Command Palette**:
  - Hızlı abonelik ve harcama kaydı ekleme
  - Sayfalar arası anında geçiş
  - TCMB canlı kur senkronizasyonunu tetikleme
  - Fatura/Ekstre tarayıcısını başlatma
  - JSON/CSV yedekleme ve geri yükleme akışları
  - Arama ve filtreleme odaklanması

---

### 💱 4. TCMB Canlı Döviz Kuru & Kur Riski Analizi

- **Canlı Senkronizasyon:** Türkiye Cumhuriyet Merkez Bankası (TCMB) XML servislerinden anlık `USD/TRY`, `EUR/TRY` ve `GBP/TRY` efektif alış kurlarını çeker.
- **Çoklu Para Birimi Desteği:** `CurrencyConversionService` sayesinde yabancı para birimindeki abonelikler otomatik olarak ana para birimine dönüştürülür ve raporlanır.
- **Döviz Kuru Riski Göstergesi:** Dövizdeki artışların kurumsal aylık SaaS maliyetine potansiyel etkisini simüle eder ve bütçe aşım riskine karşı uyarır.

---

### 🤖 5. Çok Kanallı Akıllı Fatura ve Ekstre Tarayıcı

- **Google OAuth 2.0 & Gmail API (`GoogleOAuthGmailScanner`):** Gmail gelen kutusundaki Netflix, Spotify, AWS, JetBrains, Apple, Google Workspace vb. fatura/makbuz e-postalarını doğrudan tarar.
- **PDF Fatura Okuyucu (`PdfInvoiceScanner`):** Apache PDFBox motoru ile PDF formatındaki e-fatura ve makbuzlardan servis adı, tutar, para birimi ve yenileme tarihlerini çeker.
- **EML E-posta Tarayıcı (`LocalEmlFileScanner`):** Masaüstündeki `.eml` dosyalarını yerel olarak ayrıştırır.
- **CSV Banka Ekstresi Tarayıcı (`CsvBankStatementScanner`):** Banka veya kredi kartı ekstresi CSV dosyalarındaki harcamaları analiz ederek abonelikleri otomatik modeller.

---

### 🔔 6. Akıllı Hatırlatıcı, İptal Planlama ve Sistem Tepsisi (Tray)

- **Sistem Tepsisi Entegrasyonu (`SystemTrayReminderNotifier`):** Arka planda 60 saniyede bir çalışan zamanlayıcı, yaklaşan yenileme tarihlerini ve planlanan iptalleri tespit ederek Windows Sistem Bildirimi olarak gösterir.
- **Abonelik İptal Planlama (`CancellationPlanDialog`):** Gereksiz yenilemeleri engellemek için hedef iptal tarihi (`plannedCancellationDate`), hatırlatma periyodu (`1, 3, 7, 14 gün`) ve iptal notu belirlenebilir. Sağlayıcının resmi abonelik iptal sayfasına doğrudan tek tıkla yönlendirir.

---

### 📊 7. Kurumsal Yönetim, Departman Bütçeleri ve Raporlama

- **Departman Bazlı Harcama:** Her harcama bir departmana atanabilir; `DepartmentBudget` modeliyle departman bütçe limitleri ve kullanım oranları takip edilir.
- **Yönetici Raporları (`ExecutiveReportData` & `ReportExportService`):** Üst yönetim için tek tıkla PDF formatında profesyonel yönetici özeti, lisans doluluk tablosu ve kategori analiz raporu oluşturur.
- **Fiyat ve Ödeme Geçmişi:** Aboneliklerin geçmiş fiyat artışları (`PriceHistoryEntry`) ve yapılan geçmiş ödeme kayıtları (`PaymentHistoryEntry`) loglanır.

---

### 🌍 8. Çoklu Dil Desteği (i18n) & Modern Temalar

- **6 Farklı Dil:**
  - 🇹🇷 Türkçe (`messages_tr.properties`)
  - 🇬🇧 English (`messages_en.properties`)
  - 🇩🇪 Deutsch (`messages_de.properties`)
  - 🇫🇷 Français (`messages_fr.properties`)
  - 🇪🇸 Español (`messages_es.properties`)
  - 🇷🇺 Русский (`messages_ru.properties`)
- **İki Modern Tema:**
  - `Midnight Slate` (Modern, göz yormayan karanlık tema)
  - `Crisp Daylight Slate` (Temiz, yüksek kontrastlı aydınlık tema)

---

## 🏛️ Mimari Tasarım ve Tasarım Desenleri (Design Patterns)

SubLoom, endüstri standardı nesne yönelimli tasarım kalıpları üzerine inşa edilmiştir:

```mermaid
flowchart TD
    UI[JavaFX UI Katmanı\nMainFrame / WelcomeAuthFrame / Dialogs]
    SVC[Servis Katmanı\nBudgetAnalysis / CurrencyConversion / ReminderService]
    SCAN[Tarayıcı Motoru\nGmail API / PDFBox / EML / CSV Scanner]
    PAT[Tasarım Desenleri\nFactory / Strategy / Observer / Singleton]
    REPO[Veri Katmanı\nSqliteFinancialRepository / AccountRepository]
    DB[(SQLite Veritabanı\nworkspace_id İzolasyonlu)]

    UI --> SVC
    UI --> PAT
    SVC --> PAT
    SVC --> SCAN
    SVC --> REPO
    REPO --> DB
```

| Tasarım Deseni | İlgili Sınıflar | Rol ve Açıklama |
| :--- | :--- | :--- |
| **Factory Pattern** | [`FinancialRecordFactory`](file:///src/main/java/com/subguard/pattern/factory/FinancialRecordFactory.java) | `MonthlySubscription`, `AnnualSubscription` ve `OneTimeExpense` nesnelerini parametrelere göre dinamik ve tutarlı üretir. |
| **Strategy Pattern** | [`ExchangeRateProvider`](file:///src/main/java/com/subguard/pattern/strategy/ExchangeRateProvider.java), [`TcmbLiveExchangeRateProvider`](file:///src/main/java/com/subguard/pattern/strategy/TcmbLiveExchangeRateProvider.java), [`FixedExchangeRateProvider`](file:///src/main/java/com/subguard/pattern/strategy/FixedExchangeRateProvider.java) | Canlı TCMB kur çekimi veya çevrimdışı/sabit test kurları arasında kesintisiz çalışma zamanı strateji değişimi sağlar. |
| **Singleton Pattern** | [`AppConfigManager`](file:///src/main/java/com/subguard/pattern/singleton/AppConfigManager.java) | Uygulama genelinde aktif hesap, tema, dil ve SQLite dosya yolu gibi konfigürasyonları tekil örnek üzerinden yönetir. |
| **Observer Pattern** | [`BudgetObserver`](file:///src/main/java/com/subguard/pattern/observer/BudgetObserver.java) | Harcama ekleme veya güncelleme anında kurumsal veya kişisel bütçe limitlerini denetler; aşım durumunda dinleyicileri tetikler. |
| **Repository Pattern** | [`SqliteFinancialRepository`](file:///src/main/java/com/subguard/repository/SqliteFinancialRepository.java), [`AccountRepository`](file:///src/main/java/com/subguard/repository/AccountRepository.java) | Veri tabanı CRUD işlemlerini iş mantığı servislerinden soyutlar; çalışma alanı (`workspace_id`) güvenliğini sağlar. |

---

## 🗄️ Veritabanı Şeması ve Veri İzolasyonu

Veritabanı şeması SQLite üzerinde çalışır ve [`DatabaseMigrationManager`](file:///src/main/java/com/subguard/repository/DatabaseMigrationManager.java) ile otomatik göç (migration) mekanizmasına sahiptir:

- **`accounts`**: Kullanıcı hesapları, parola hash'leri, şirket unvanları, varsayılan para birimi, saat dilimi.
- **`financial_records`**: Abonelikler, yinelenen giderler, lisans koltuk sayıları, departman kodları, iptal planları.
- **`price_history`**: Aboneliklerde zaman içinde meydana gelen fiyat değişikliklerinin tarihsel kaydı.
- **`payment_history`**: Gerçekleşen ödeme makbuzları ve işlem geçmişi.
- **`department_budgets`**: Departman bazlı aylık bütçe kotaları ve limitleri.
- **`audit_logs`**: Kurumsal hesaplarda gerçekleştirilen kritik finansal işlemlerin denetim günlüğü.
- **`agreement_acceptances`**: Kullanıcıların onayladığı hukuki sözleşmelerin sürüm ve IP/zaman kayıtları.

---

## ⌨️ Klavye Kısayolları

| Kısayol | Fonksiyon |
| :--- | :--- |
| `Ctrl + K` | **Hızlı Komut & Arama Paletini Aç (Command Palette)** |
| `Ctrl + N` | **Yeni Abonelik / Gider Ekleme Penceresini Aç** |
| `Ctrl + F` | **Arama Kutusuna Odaklan** |
| `Ctrl + R` | **TCMB Canlı Döviz Kurlarını Güncelle** |
| `Ctrl + B` | **Verileri JSON / CSV Olarak Yedekle** |
| `F5` | **Tüm Tablo ve İstatistikleri Yenile** |
| `Esc` | **Açık İletişim Pencerelerini veya Arama Filtresini Kapat** |

---

## 🚀 Kurulum ve Çalıştırma

### Gereksinimler
- **Java SE Development Kit (JDK):** 17 veya üzeri
- **Apache Maven:** 3.8 veya üzeri
- **İşletim Sistemi:** Windows 10/11, macOS, Linux (JavaFX destekli)

### 1. Repoyu Klonlayın
```bash
git clone https://github.com/CoskunKaan1/SubLoom.git
cd SubLoom
```

### 2. Bağımlılıkları İndirin ve Testleri Çalıştırın
```bash
# Birim, regresyon ve kurumsal refactoring testlerini çalıştırma
mvn test
```

### 3. Uygulamayı Başlatın
```bash
mvn clean compile exec:java
```

### 4. Çalıştırılabilir Fat-JAR Üretme
Tüm bağımlılıkları ve JavaFX kütüphanelerini içeren bağımsız bir `.jar` dosyası üretmek için:
```bash
mvn clean package
# Üretilen JAR: target/subguard-1.0.0.jar
java -jar target/subguard-1.0.0.jar
```

### 5. Windows Kurulum Dosyası (.exe) Oluşturma
Windows ortamında native installer üretmek için hazır betik:
```cmd
build-windows-installer.bat
```

---

## 🔑 Google Gmail API Kurulumu (Opsiyonel)

Gmail üzerinden e-fatura tarama özelliğini kullanmak için:
1. [Google Cloud Console](https://console.cloud.google.com/) üzerinden yeni bir proje oluşturun.
2. **Gmail API** servisini etkinleştirin.
3. **OAuth 2.0 İstemci Kimlik Bilgileri** (Desktop Application) oluşturun ve JSON dosyasını indirin.
4. Dosyayı `client_secret.json` adıyla proje ana dizinine yerleştirin (örnek şablon için `client_secret.json.example` dosyasına bakabilirsiniz).
5. Uygulama içerisinden `Faturaları Tara > Gmail ile Tara` butonuna tıklayarak izin verin.

---

## 🛡️ Güvenlik, Gizlilik ve Veri Bütünlüğü

- **Sıfır Bulut Bağımlılığı (Local-First):** Finansal kayıtlarınız, banka ekstresi dökümleriniz ve fatura analizleriniz hiçbir üçüncü parti sunucuya gönderilmez.
- **İzole Kimlik Doğrulama:** Google OAuth token'ları ve veritabanı dosyaları her kullanıcı için ayrı dizinlerde saklanır; bir hesaptan çıkış yapıldığında oturum verileri yerel olarak temizlenir.
- **Kayıpsız Yedekleme (v2 formatı):** JSON ve CSV dışa aktarımları UTF-8 formatında; departman, lisans koltuğu ve iptal hatırlatıcı ayarlarını eksiksiz koruyarak yedekler.

---

## 📄 Lisans

Bu proje [MIT Lisansı](LICENSE.md) kapsamında açık kaynaklı olarak sunulmaktadır. Dilediğiniz gibi kullanabilir, katkıda bulunabilir ve geliştirebilirsiniz.

---

<p align="center">
  Geliştirici: <b>Kaan Coşkun</b> • <a href="https://github.com/CoskunKaan1">GitHub Profili</a>
</p>
