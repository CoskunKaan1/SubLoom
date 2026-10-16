# 🛡️ SubGuard — Akıllı Abonelik ve Kişisel Bütçe Analizcisi

![Java](https://img.shields.io/badge/Java-17%2B-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-3.8%2B-C71A36?style=for-the-badge&logo=apache-maven&logoColor=white)
![FlatLaf](https://img.shields.io/badge/FlatLaf-Windows%2011%20Theme-0078D4?style=for-the-badge)
![SQLite](https://img.shields.io/badge/SQLite-JDBC-003B57?style=for-the-badge&logo=sqlite&logoColor=white)
![OAuth 2.0](https://img.shields.io/badge/Google-OAuth%202.0%20%26%20Gmail%20API-4285F4?style=for-the-badge&logo=google&logoColor=white)
![PDFBox](https://img.shields.io/badge/Apache%20PDFBox-PDF%20Scanner-D22128?style=for-the-badge)

**SubGuard**, modern Fintech masaüstü arayüzü (Sol Navigasyon Menülü Sidebar Mimarisi) üzerinden dijital aboneliklerinizi (Netflix, Spotify, ChatGPT, GitHub Copilot, Adobe vb.), dövizli giderlerinizi ve tek seferlik harcamalarınızı anlık olarak takip eden, bütçe limitinizi denetleyen, akıllı tasarruf önerileri sunan ve fatura e-postalarınız ile kredi kartı ekstrelerinizi (`.eml`, `.csv`, `.pdf`, `Gmail API`) otomatik tarayan gelişmiş bir **kişisel finans analiz platformudur**.

---

## ✨ Öne Çıkan Özellikler

### 🖥️ Yeniden Tasarlanmış Modern Fintech Sidebar Arayüzü
* **Sol Navigasyon Menüsü (Sidebar Layout):** `Genel Bakış & Kayıtlar`, `Görsel Analitik & Kur Riski` ve `Tasarruf & Ödeme Takvimi` sayfaları arasında hızlı geçiş; sol alt bölümde canlı TCMB döviz kurları kartı ve yedekleme araçları.
* **Kompakt KPI Özet Şeridi:** Aylık Toplam Yük, Entegre İlerleme Çubuklu Bütçe Durumu, Aktif Abonelik & Döviz Maruziyeti (%) ve Yaklaşan Ödemeler kartları.
* **Gelişmiş Tablo & Aciliyet Rozetleri:** Durum filtresi (`Tümü / Aktif / Pasif / Tek Seferlik`), kategori filtresi, canlı arama, satıra çift tıklayarak düzenleme ve 3 günden az kalan ödemeleri kırmızı, 7 günden az kalanları kehribar rengiyle vurgulayan `NextPaymentBadgeRenderer`.

### 🔔 Yaklaşan Ödemeler Takvimi & Masaüstü Bildirimleri (`SystemTray`)
* **30 Günlük Tahsilat Zaman Çizelgesi:** Önümüzdeki 30 gün içinde tahsil edilecek tüm abonelikleri kalan gün rozeti (`BUGÜN`, `2 Gün Kaldı` vb.), bağlı hesap ve TL karşılığı ile listeler.
* **Windows Bildirim Tepsisi (`SystemTray`) Entegrasyonu:** Uygulama açılışında 7 gün içinde yaklaşan ödemeler için masaüstü bildirimi gönderir.

### 💡 Akıllı Tasarruf & Yıllık Plana Geçiş Danışmanı
* **Tek Tıkla Yıllık Plana Dönüştürme:** Aktif aylık abonelikleri analiz ederek yıllık plana (%17 / 2 ay ücretsiz standart indirimle) geçildiğinde yılda kaç TL tasarruf edileceğini hesaplar ve tek tıkla kaydı yıllık plana dönüştürür.
* **Kategori Çakışma Uyarıları:** Aynı kategoride (ör. `Dijital Yayın` veya `Yazılım & SaaS`) birden fazla aktif abonelik bulunduğunda toplam kategori maliyetini ve çakışan servisleri raporlar.

### 📧 Çok Kaynaklı Fatura ve Ekstre Avcısı (Gmail OAuth, EML, CSV & PDF)
* **Google Gmail API:** Tarayıcı üzerinden salt-okunur (`gmail.readonly`) OAuth onayı ile son 180 günün e-postalarını tarar.
* **PDF Banka Ekstresi / E-Fatura Tarayıcısı (`PdfInvoiceScanner`):** `Apache PDFBox` ile `.pdf` formatındaki banka ekstrelerini ve e-faturaları tarar; gömülü demo PDF üreticisi ile tek tıkla test edilebilir.
* **CSV Kredi Kartı Ekstresi Tarayıcısı (`CsvBankStatementScanner`):** Bankalardan indirilen `.csv` ekstrelerde market/akaryakıt harcamalarını eleyip dijital abonelikleri yakalar.
* **Yerel EML Tarayıcısı (`LocalEmlFileScanner`):** Bilgisayardaki veya gömülü `.eml` e-posta makbuzlarını çevrimdışı tarar.
* **Tablo İçi Canlı Düzenleme & Mükerrer Koruması:** Yakalanan önerilerin Servis Adı, Tutar, Birim, Periyot ve Kategori hücreleri tabloda doğrudan düzenlenebilir.

### 📈 2x2 Görsel Analitik & Kur Riski Paneli (`Graphics2D`)
1. **Kategori Bazlı Harcama Dağılımı (Donut Grafiği)**
2. **Aylık Maliyeti En Yüksek İlk 6 Kayıt (Yatay Sütun Grafiği)**
3. **Döviz & Kur Riski Maruziyeti:** Harcamaların `TRY`, `USD`, `EUR`, `GBP` dağılımı ve **"+%10 Kur Artışı Simülasyonu"** (döviz kurları %10 artarsa aylık bütçeye gelecek ek TL yükü).
4. **Hesap / E-Posta Bazlı Maliyet Dağılımı:** Hangi e-posta hesabı veya kart üzerinde ne kadar abonelik yükü bulunduğunu gösteren yatay sütun grafiği.

### 🔄 Tam Yedekleme & Yedekten Geri Yükleme (CSV / JSON Export & Import)
* Tüm kayıtları **CSV** veya **JSON** formatında dışa aktarabilme ve daha önce alınmış yedek dosyalarını tek tıkla geri yükleyebilme (`ReportExportService`).

---

## 🏛️ Tasarım Desenleri ve Mimari Yapı

| Tasarım Deseni | İlgili Sınıflar | Görevi ve Rolü |
| :--- | :--- | :--- |
| **Strategy** | `InvoiceScanner`, `GoogleOAuthGmailScanner`, `LocalEmlFileScanner`, `CsvBankStatementScanner`, `PdfInvoiceScanner` | Fatura ve abonelik tarama kaynağını (Gmail API, `.eml`, `.csv` veya `.pdf`) çalışma anında değiştirilebilir kılar. |
| **Strategy** | `ExchangeRateProvider`, `TcmbLiveExchangeRateProvider`, `FixedExchangeRateProvider` | Döviz kurunun nereden temin edileceğini (TCMB canlı XML, yerel disk önbelleği veya sabit yedek kur) soyutlar. |
| **Observer** | `BudgetObserver`, `DashboardSummaryPanel`, `AnalyticsChartPanel`, `SmartAdvisorAndCalendarPanel`, `MainFrame` | Kayıt eklendiğinde, silindiğinde veya kur değiştiğinde tüm kartların, takvimin ve grafiklerin eşzamanlı güncellenmesini sağlar. |
| **Factory Method** | `FinancialRecordFactory` | Abonelik periyoduna göre uygun somut nesneyi (`MonthlySubscription`, `AnnualSubscription`, `OneTimeExpense`) üretir. |
| **Prototype** | `ServicePreset` (`clone()`) | Hazır şablon kataloğundaki servisleri kopyalayarak yeni abonelik kayıt formuna aktarır. |
| **Singleton** | `AppConfigManager` | Bütçe limiti, tema tercihi, önbelleklenen TCMB kurları ve veritabanı yollarını tek bir örnek üzerinden yönetir. |

---

## 🚀 Çalıştırma ve Paketleme

```bash
# Birim testleri çalıştırma
mvn test

# Uygulamayı doğrudan başlatma
mvn clean compile exec:java

# Tüm bağımlılıkları içeren çalıştırılabilir Fat-JAR üretme
mvn clean package
```

Bağımsız Windows `.exe` uygulama paketi üretmek için kök dizindeki **`build-windows-installer.bat`** dosyasına çift tıklayabilirsiniz.

---

## 📄 Lisans

Bu proje açık kaynaklıdır ve [MIT Lisansı](LICENSE.md) kapsamında geliştirilmiştir.
