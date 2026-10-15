# 🛡️ SubGuard — Akıllı Abonelik ve Kişisel Bütçe Analizcisi

![Java](https://img.shields.io/badge/Java-17%2B-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-3.8%2B-C71A36?style=for-the-badge&logo=apache-maven&logoColor=white)
![FlatLaf](https://img.shields.io/badge/FlatLaf-Windows%2011%20Theme-0078D4?style=for-the-badge)
![SQLite](https://img.shields.io/badge/SQLite-JDBC-003B57?style=for-the-badge&logo=sqlite&logoColor=white)
![OAuth 2.0](https://img.shields.io/badge/Google-OAuth%202.0%20%26%20Gmail%20API-4285F4?style=for-the-badge&logo=google&logoColor=white)

**SubGuard**, modern masaüstü arayüzü üzerinden dijital aboneliklerinizi (Netflix, Spotify, ChatGPT, GitHub Copilot vb.), dövizli giderlerinizi ve tek seferlik dijital harcamalarınızı anlık olarak takip eden, bütçe limitinizi denetleyen ve fatura e-postalarınızı otomatik tarayan gelişmiş bir **kişisel finans analiz platformudur**.

---

## ✨ Öne Çıkan Özellikler

### 📊 Modern Yönetim Paneli & Canlı Kartlar
* **FlatLaf Windows 11 Teması:** Tek tıkla Karanlık (Dark) ve Aydınlık (Light) tema geçişi.
* **Canlı Özet Kartları:** Toplam Aylık Gider, Kalan Bütçe, Aktif Abonelik Sayısı ve Yıllık Maliyet Tahmini.
* **Bütçe Aşım Koruması:** Belirlediğiniz aylık bütçe sınırı aşıldığında renk değiştiren dinamik doluluk çubuğu ve anlık görsel uyarılar.
* **Akıllı Filtreleme:** Servis adına veya bağlı e-posta hesabına göre canlı arama; kategoriye göre filtreleme.

### 📧 Fatura Avcısı (Google OAuth 2.0 & Çevrimdışı EML Tarayıcı)
* **Google Gmail API:** Tarayıcı üzerinden salt-okunur (`gmail.readonly`) OAuth onayı ile son 180 günün e-postalarını tarar; fatura ve makbuzları otomatik tespit eder. Şifreniz asla uygulamaya girilmez.
* **Regex Metin Ayrıştırıcı:** E-posta konusu ve gövdesinden tutar (`229,99 TL`, `$20.00`, `1.649,00 ₺`), para birimi ve periyot bilgilerini çıkarır.
* **Mükerrer Kayıt Koruması:** Zaten kayıtlı olan abonelikler `⚠ Zaten kayıtlı` etiketiyle işaretlenerek çift ekleme önlenir.
* **Gömülü Demo / EML Modu:** İnternet veya Google hesabı olmadan test yapabilmek için uygulamaya gömülü örnek `.eml` makbuzlarını tarar veya seçilen klasördeki fatura dosyalarını ayrıştırır.

### 💱 TCMB Canlı Döviz Kuru Entegrasyonu
* Türkiye Cumhuriyet Merkez Bankası (TCMB) resmi XML API'sine bağlanarak güncel **USD ($), EUR (€) ve GBP (£)** satış kurlarını çeker.
* Yabancı para birimli aboneliklerin aylık TL karşılıklarını dinamik hesaplar.
* İnternet bağlantısı kesildiğinde otomatik olarak dahili çevrimdışı sabit kura geçer.

### 📈 Graphics2D Görsel Analitik Grafikleri
* Harici ağır grafik kütüphaneleri olmadan, saf Java `Graphics2D` ile sıfırdan çizilen:
  * **Kategori Bazlı Harcama Dağılımı (Donut / Pasta Grafiği)** ve renkli lejantı.
  * **Aylık TL Maliyeti En Yüksek İlk 6 Kayıt (Yatay Sütun Grafiği)**.

### ⚡ 20+ Hazır Servis Kataloğu (Hızlı Ekleme)
* Netflix, Spotify, YouTube Premium, ChatGPT Plus, GitHub Copilot, JetBrains, Apple iCloud+, Google One, Xbox Game Pass, PlayStation Plus vb. popüler servisler için güncel fiyat, para birimi ve kategori şablonları.

### 🗃️ Yerel SQLite Kalıcılık & Veri Dışa Aktarma
* Veriler `%LocalAppData%\SubGuard\subguard.db` SQLite veritabanında saklanır.
* Tek tıkla tüm harcama listesini **CSV** veya **JSON** formatında rapor olarak dışa aktarabilme.

---

## 🏛️ Tasarım Desenleri ve Mimari Yapı

Proje, Nesne Yönelimli Programlama (OOP) prensipleri ve endüstri standardı tasarım desenleri üzerine inşa edilmiştir:

| Tasarım Deseni | İlgili Sınıflar | Görevi ve Rolü |
| :--- | :--- | :--- |
| **Strategy** | `InvoiceScanner`<br>`GoogleOAuthGmailScanner`<br>`LocalEmlFileScanner` | Fatura tarama kaynağını (Canlı Gmail API veya yerel `.eml` dosyaları) çalışma anında değiştirilebilir kılar. |
| **Strategy** | `ExchangeRateProvider`<br>`TcmbLiveExchangeRateProvider`<br>`FixedExchangeRateProvider` | Döviz kurunun nereden temin edileceğini (TCMB canlı XML mi, sabit yedek kur mu) soyutlar. |
| **Observer** | `BudgetObserver`<br>`DashboardSummaryPanel`<br>`AnalyticsChartPanel`<br>`MainFrame` | Kayıt eklendiğinde, silindiğinde veya kur değiştiğinde özet kartların ve grafiklerin eşzamanlı güncellenmesini sağlar. |
| **Factory Method** | `FinancialRecordFactory` | Abonelik periyoduna ve parametrelerine göre uygun somut nesneyi (`MonthlySubscription`, `AnnualSubscription`, `OneTimeExpense`) dinamik üretir. |
| **Prototype** | `ServicePreset` (`clone()`) | Hazır şablon kataloğundaki servisleri kopyalayarak yeni abonelik kayıt formuna otomatik aktarır. |
| **Singleton** | `AppConfigManager` | Bütçe limiti, tema tercihi ve veritabanı yollarını tek bir örnek üzerinden yerel diskte saklar. |

---

## 📂 Paket ve Dizin Yapısı

```text
com.subguard/
├── exception/               # Özel hata sınıfları (InvalidAmountException, BudgetExceededException)
├── interfaces/              # Temel arayüzler (Billable, Exportable)
├── model/                   # OOP veri modelleri ve kalıtım hiyerarşisi
│   ├── FinancialRecord.java     # Soyut üst sınıf (Abstract Base)
│   ├── Subscription.java        # Soyut abonelik sınıfı
│   ├── MonthlySubscription.java # Aylık abonelik somut sınıfı
│   ├── AnnualSubscription.java  # Yıllık abonelik (indirim yüzdesi destekli)
│   ├── OneTimeExpense.java      # Tek seferlik giderler
│   ├── ServicePreset.java       # Şablon katalog modeli (Prototype)
│   ├── Category.java            # Kategori Enum ve renk eşlemeleri
│   └── Currency.java            # Para birimleri Enum
├── pattern/                 # Tasarım desenleri uygulamaları
│   ├── factory/             # FinancialRecordFactory
│   ├── observer/            # BudgetObserver
│   ├── singleton/           # AppConfigManager
│   └── strategy/            # ExchangeRateProvider, TcmbLiveExchangeRateProvider
├── repository/              # Veri erişim katmanı (Repository<T, ID>, SqliteFinancialRepository)
├── scanner/                 # Fatura Avcısı motoru
│   ├── InvoiceScanner.java          # Tarayıcı Strategy arayüzü
│   ├── GoogleOAuthGmailScanner.java # Google OAuth 2.0 + Gmail API
│   ├── LocalEmlFileScanner.java     # Çevrimdışı EML tarayıcı
│   ├── InvoiceTextParser.java       # Regex tutar ve servis ayrıştırıcı
│   └── DetectedSubscription.java    # Tespit edilen öneri modeli
├── service/                 # İş mantığı, bütçe hesaplamaları, katalog ve raporlama
└── ui/                      # FlatLaf Swing arayüz bileşenleri, tablolar ve grafikler
```

---

## 🚀 Başlangıç ve Çalıştırma

### Gereksinimler
* **Java:** JDK 17 veya üzeri
* **Maven:** 3.8+ (veya IntelliJ IDEA / Eclipse gömülü Maven)

### Projeyi İndirme ve Çalıştırma

1. **Projeyi klonlayın:**
   ```bash
   git clone https://github.com/CoskunKaan1/SubGuard.git
   cd SubGuard
   ```

2. **IntelliJ IDEA ile Çalıştırma:**
   * IntelliJ IDEA'da **File -> Open** diyerek proje klasörünü açın.
   * Maven bağımlılıklarının indirilmesini bekleyin.
   * `src/main/java/com/subguard/MainApp.java` dosyasına sağ tıklayıp **`Run 'MainApp.main()'`** seçeneğini seçin.

3. **Terminal / Komut Satırından Çalıştırma:**
   ```bash
   mvn clean compile exec:java -Dexec.mainClass="com.subguard.MainApp"
   ```

4. **Testleri Çalıştırma:**
   ```bash
   mvn test
   ```

---

## 🔑 Google OAuth 2.0 Kurulumu (Gmail Modu İçin)

> **Not:** Google OAuth kurulumu yapmadan da **"Fatura Avcısı" ➔ "Demo Faturaları Tara (Çevrimdışı)"** butonu ile sistemi tüm özellikleriyle hemen test edebilirsiniz.

Kendi Gmail hesabınızı bağlamak isterseniz:

1. [Google Cloud Console](https://console.cloud.google.com/) üzerinde ücretsiz bir proje oluşturun.
2. **APIs & Services ➔ Library** sekmesinden **Gmail API**'yi etkinleştirin.
3. **OAuth consent screen** sekmesinde User Type olarak **External** seçin ve kendi Gmail adresinizi **Test users** listesine ekleyin.
4. **Credentials ➔ Create Credentials ➔ OAuth client ID** menüsünden **Desktop app** türünü seçin ve JSON dosyasını indirin.
5. İndirdiğiniz dosyayı aşağıdaki konuma kopyalayın:
   ```text
   C:\Users\<Kullanıcı>\AppData\Local\SubGuard\client_secret.json
   ```
6. Uygulama arayüzünden **"Google ile Bağlan (Gmail)"** butonuna basarak tarayıcıda tek tıkla onay verin.

---

## 📄 Lisans

Bu proje açık kaynaklıdır ve [MIT Lisansı](LICENSE) kapsamında geliştirilmiştir.
