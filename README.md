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
* **Adım 5 (Fatura Avcısı — Google OAuth 2.0 + Gmail API ve Çevrimdışı EML Tarayıcı):**
  * Tablo üstündeki **`Fatura Avcısı (E-posta)`** butonu, `InvoiceScanner` arayüzünü uygulayan üç stratejiden (`Strategy` deseni) birini seçtirir:
    * **Google ile Bağlan (Gmail):** `GoogleOAuthGmailScanner` tarayıcıda Google onay ekranını açar, salt-okunur (`gmail.readonly`) izinle son 180 günün fatura e-postalarını tarar. Şifre uygulamaya girilmez; token `AppData/Local/SubGuard/google_tokens` içinde saklanır.
    * **Demo Faturaları Tara (Çevrimdışı):** `LocalEmlFileScanner`, jar içine gömülü 6 örnek `.eml` dosyasını (1'i reklam, atlanır) internet olmadan tarar — sunum/jüri için güvenli moddur.
    * **EML Klasörü Seç:** Herhangi bir e-posta istemcisinden (Outlook, Thunderbird, okul maili) dışa aktarılan `.eml` dosyalarını tarar.
  * `InvoiceTextParser`, Regex ile servis adını, `229,99 TL` / `$20.00` / `1.649,00 ₺` gibi tutarları ve yıllık/aylık periyodu çıkarır. Zaten kayıtlı servisler `⚠ Zaten kayıtlı` olarak işaretlenir.

### Google OAuth Kurulumu (Gmail modu için)
1. [Google Cloud Console](https://console.cloud.google.com/) → yeni proje → **APIs & Services → Library → Gmail API → Enable**.
2. **OAuth consent screen**: User type *External*, kendi Gmail adresinizi (ve hocanınkini) **Test users** listesine ekleyin.
3. **Credentials → Create Credentials → OAuth client ID → Desktop app** → JSON'u indirin.
4. Dosyayı `C:\Users\<Kullanıcı>\AppData\Local\SubGuard\client_secret.json` olarak kaydedin. (Bu dosya `.gitignore` ile repoya girmez.)

> Test kullanıcısı listesinde olmayan hesaplar Google'dan `403 access_denied` alır; bu durumda **Demo Faturaları Tara** butonunu kullanın.
