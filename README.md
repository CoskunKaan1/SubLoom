# SubGuard — Abonelik ve Kişisel Bütçe Analizcisi (Adım 1 - Adım 4 Tam Sürüm)

Bu proje, **Marmara Üniversitesi BLM2005 Nesne Yönelimli Programlama** dersi kapsamında geliştirilen **SubGuard** masaüstü uygulamasının **Adım 1, Adım 2, Adım 3 ve Adım 4** özelliklerinin tamamını içeren sürümüdür.

## ÖNEMLİ: IntelliJ IDEA'da Eski Terminal Çıktısı Yerine Masaüstü Penceresini Açma

Önceki adımda sadece terminal çıktısı görmenizin nedeni, IntelliJ IDEA'nın üst çubuktaki **Run** butonunun eski `subguard_adim1_cekirdek_oop` klasöründeki `MainApp` yapılandırmasını çalıştırmasıdır.

1. Bu `.zip` dosyasını çıkartın ve IntelliJ IDEA'da **File -> Open** diyerek içindeki **`subguard_adim4`** klasörünü yeni pencerede açın.
2. Sağ altta Maven bağımlılıklarının (**FlatLaf** ve **SQLite JDBC**) yüklenmesini birkaç saniye bekleyin.
3. Sol proje ağacından `src/main/java/tr/edu/marmara/blm2005/subguard/MainApp.java` dosyasını açın, kodun içine **sağ tıklayıp `Run 'MainApp.main()'`** seçeneğine tıklayın.

## Bu Sürümde (Adım 1 - 4) Yer Alan Tüm Özellikler

* **Adım 1 (Çekirdek OOP Mimari):** `FinancialRecord` -> `Subscription` -> `MonthlySubscription`, `AnnualSubscription`, `OneTimeExpense` kalıtım hiyerarşisi, `Billable` ve `Exportable` arayüzleri, `InvalidAmountException` ve `BudgetExceededException` özel hata sınıfları.
* **Adım 2 (Modern Masaüstü Arayüzü & Observer Kartları):** Java Swing + FlatLaf Windows 11 Karanlık/Aydınlık tema, 4 özet bütçe kartı (`DashboardSummaryPanel`), bütçe doluluk çubuğu ve canlı arama/kategori filtreleme.
* **Adım 3 (SQLite Kalıcı Veritabanı, 20+ Hazır Servis Kataloğu ve Raporlama):**
  * Veriler `C:\Users\<Kullanıcı>\AppData\Local\SubGuard\subguard.db` SQLite veritabanına otomatik kaydedilir; uygulama kapatılıp açıldığında silinmez.
  * **`+ Yeni Ekle (Katalog)`** penceresinde Netflix, Spotify, YouTube Premium, ChatGPT Plus, GitHub Copilot, JetBrains, iCloud+, Xbox Game Pass gibi 20+ hazır şablon seçildiğinde fiyat, para birimi ve kategori otomatik doldurulur (`Prototype` & `Factory` deseni).
  * **`CSV İndir`** ve **`JSON İndir`** butonlarıyla tüm kayıtlar rapora dönüştürülür.
* **Adım 4 (Canlı TCMB Döviz Kuru, `Graphics2D` Grafikler ve `Singleton` Ayar Yöneticisi):**
  * Sağ üstteki **`TCMB Canlı Kur Çek`** butonuyla Merkez Bankası (`today.xml`) üzerinden güncel USD, EUR ve GBP kurları çekilir (`Strategy` deseni; internet yoksa çevrimdışı kura düşer).
  * **`Görsel Analitik ve Kategori Grafikleri`** sekmesinde `Graphics2D` ile özel çizilen **Kategori Donut/Pasta Grafiği** ve **En Yüksek 6 Harcama Sütun Grafiği** yer alır.
  * `AppConfigManager` (`Singleton`) ile belirlediğiniz bütçe limiti ve karanlık/aydınlık tema tercihi yerel diskte saklanır.
