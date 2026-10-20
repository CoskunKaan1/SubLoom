package com.subguard.util;

import com.subguard.pattern.singleton.AppConfigManager;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Uygulama genelinde çok dilli (Türkçe, English, Deutsch, Français, Español, Русский)
 * yerelleştirme, tarih ve sayı/para biçimlendirme altyapısını sağlayan merkezi yardımcı sınıf.
 * Dil seçimi para birimini değiştirmez; yalnızca arayüz metinlerini ve yerel biçimlendirmeyi yönetir.
 */
public final class I18n {

    public record LanguageOption(String code, String nativeName, String subtitle) {}

    public static final java.util.List<LanguageOption> SUPPORTED_LANGUAGES = java.util.List.of(
            new LanguageOption("tr", "Türkçe (TR)", "Tüm menüler, sözleşmeler ve finansal özetler Türkçe görüntülenir."),
            new LanguageOption("en", "English (EN)", "All menus, agreements, and financial summaries are displayed in English."),
            new LanguageOption("de", "Deutsch (DE)", "Alle Menüs, Verträge und Finanzübersichten werden auf Deutsch angezeigt."),
            new LanguageOption("fr", "Français (FR)", "Tous les menus, contrats et résumés financiers sont affichés en français."),
            new LanguageOption("es", "Español (ES)", "Todos los menús, contratos y resúmenes financieros se muestran en español."),
            new LanguageOption("ru", "Русский (RU)", "Все меню, договоры и финансовые сводки отображаются на русском языке.")
    );

    private static final Map<String, String> TR = new HashMap<>();
    private static final Map<String, String> EN = new HashMap<>();
    private static final Map<String, String> DE = new HashMap<>();
    private static final Map<String, String> FR = new HashMap<>();
    private static final Map<String, String> ES = new HashMap<>();
    private static final Map<String, String> RU = new HashMap<>();

    // Exact phrase dictionaries keyed by English or Turkish text
    private static final Map<String, String> PHRASE_DE = new HashMap<>();
    private static final Map<String, String> PHRASE_FR = new HashMap<>();
    private static final Map<String, String> PHRASE_ES = new HashMap<>();
    private static final Map<String, String> PHRASE_RU = new HashMap<>();

    // Ordered token replacements for dynamic/formatted strings
    private static final Map<String, String> TOKEN_DE = new LinkedHashMap<>();
    private static final Map<String, String> TOKEN_FR = new LinkedHashMap<>();
    private static final Map<String, String> TOKEN_ES = new LinkedHashMap<>();
    private static final Map<String, String> TOKEN_RU = new LinkedHashMap<>();

    static {
        // 1. Keyed translations
        put6("account.type.personal",
                "Kişisel Kullanım", "Personal Use",
                "Persönliche Nutzung", "Usage Personnel", "Uso Personal", "Личное использование");
        put6("account.type.company",
                "Şirket Yönetimi", "Company Management",
                "Unternehmensverwaltung", "Gestion d'Entreprise", "Gestión Empresarial", "Управление компанией");

        put6("welcome.title",
                "Aboneliklerini yönetmenin daha kolay yolu.",
                "An easier way to manage your subscriptions.",
                "Der einfachere Weg, Ihre Abonnements zu verwalten.",
                "Un moyen plus simple de gérer vos abonnements.",
                "Una forma más fácil de gestionar tus suscripciones.",
                "Более простой способ управления подписками.");
        put6("welcome.subtitle",
                "Kişisel aboneliklerini takip et veya şirketinin aboneliklerini profesyonelce yönet.",
                "Track your personal subscriptions or professionally manage your company's subscriptions.",
                "Verfolgen Sie persönliche Abos oder verwalten Sie Unternehmenslizenzen professionell.",
                "Suivez vos abonnements personnels ou gérez professionnellement ceux de votre entreprise.",
                "Sigue tus suscripciones personales o gestiona profesionalmente las de tu empresa.",
                "Отслеживайте личные подписки или профессионально управляйте корпоративными лицензиями.");

        put6("welcome.personal.title",
                "Kişisel Kullanım", "Personal Use",
                "Persönliche Nutzung", "Usage Personnel", "Uso Personal", "Личное использование");
        put6("welcome.personal.desc",
                "Kendi aboneliklerini, ödeme tarihlerini ve aylık harcamalarını kolayca takip et.",
                "Easily track your own subscriptions, payment dates, and monthly expenses.",
                "Verfolgen Sie ganz einfach Ihre eigenen Abonnements, Zahlungstermine und monatlichen Ausgaben.",
                "Suivez facilement vos propres abonnements, dates de paiement et dépenses mensuelles.",
                "Sigue fácilmente tus propias suscripciones, fechas de pago y gastos mensuales.",
                "Легко отслеживайте свои подписки, даты платежей и ежемесячные расходы.");
        put6("welcome.personal.cta",
                "Kişisel Hesap Oluştur", "Create Personal Account",
                "Persönliches Konto erstellen", "Créer un Compte Personnel", "Crear Cuenta Personal", "Создать личный аккаунт");

        put6("welcome.company.title",
                "Şirket Yönetimi", "Company Management",
                "Unternehmensverwaltung", "Gestion d'Entreprise", "Gestión Empresarial", "Управление компанией");
        put6("welcome.company.desc",
                "Şirketinin aboneliklerini, lisanslarını, maliyetlerini ve yenileme süreçlerini tek yerden yönet.",
                "Manage your company's subscriptions, licenses, costs, and renewal workflows from one place.",
                "Verwalten Sie Abonnements, Lizenzen, Kosten und Verlängerungen Ihres Unternehmens zentral.",
                "Gérez les abonnements, licences, coûts et renouvellements de votre entreprise au même endroit.",
                "Gestiona las suscripciones, licencias, costos y renovaciones de tu empresa desde un solo lugar.",
                "Управляйте подписками, лицензиями, расходами и продлениями компании в одном месте.");
        put6("welcome.company.cta",
                "Şirket Hesabı Oluştur", "Create Company Account",
                "Unternehmenskonto erstellen", "Créer un Compte Entreprise", "Crear Cuenta de Empresa", "Создать аккаунт компании");

        put6("welcome.existing.title",
                "Mevcut Hesaba Giriş Yap veya Çalışma Alanı Seç",
                "Sign In to Existing Account or Select Workspace",
                "Bei bestehendem Konto anmelden oder Arbeitsbereich wählen",
                "Se connecter à un compte existant ou choisir un espace",
                "Iniciar sesión en cuenta existente o elegir espacio",
                "Войти в существующий аккаунт или выбрать рабочую область");
        put6("welcome.login.btn",
                "Giriş Yap", "Sign In",
                "Anmelden", "Connexion", "Iniciar Sesión", "Войти");
        put6("welcome.password.label",
                "Parola:", "Password:",
                "Passwort:", "Mot de passe :", "Contraseña:", "Пароль:");
        put6("welcome.account.select",
                "Kayıtlı Hesap / Çalışma Alanı:", "Saved Account / Workspace:",
                "Gespeichertes Konto / Arbeitsbereich:", "Compte / Espace enregistré :", "Cuenta / Espacio guardado:", "Сохранённый аккаунт:");
        put6("welcome.remember",
                "Bu cihazda oturumu açık tut", "Keep me signed in on this device",
                "Auf diesem Gerät angemeldet bleiben", "Rester connecté sur cet appareil", "Mantener sesión iniciada", "Оставаться в системе");

        // Navigasyon — Kişisel
        put6("nav.personal.overview",
                "Genel Bakış", "Overview",
                "Übersicht", "Aperçu", "Resumen", "Обзор");
        put6("nav.personal.subs",
                "Aboneliklerim", "My Subscriptions",
                "Meine Abonnements", "Mes Abonnements", "Mis Suscripciones", "Мои подписки");
        put6("nav.personal.payments",
                "Ödemeler ve Hatırlatıcılar", "Payments & Reminders",
                "Zahlungen & Erinnerungen", "Paiements & Rappels", "Pagos y Recordatorios", "Платежи и напоминания");
        put6("nav.personal.settings",
                "Ayarlar", "Settings",
                "Einstellungen", "Paramètres", "Ajustes", "Настройки");

        // Navigasyon — Şirket
        put6("nav.company.overview",
                "Genel Bakış & Abonelikler", "Overview & Subscriptions",
                "Übersicht & Abonnements", "Aperçu & Abonnements", "Resumen y Suscripciones", "Обзор и подписки");
        put6("nav.company.subs",
                "Abonelikler", "Subscriptions",
                "Abonnements", "Abonnements", "Suscripciones", "Подписки");
        put6("nav.company.licenses",
                "Lisanslar ve Kullanımlar", "Licenses & Usage",
                "Lizenzen & Nutzung", "Licences & Utilisation", "Licencias y Uso", "Лицензии и использование");
        put6("nav.company.reports",
                "Maliyetler ve Raporlar", "Costs & Reports",
                "Kosten & Berichte", "Coûts & Rapports", "Costos e Informes", "Расходы и отчёты");
        put6("nav.company.renewals",
                "Yenilemeler ve Hatırlatıcılar", "Renewals & Reminders",
                "Verlängerungen & Erinnerungen", "Renouvellements & Rappels", "Renovaciones y Recordatorios", "Продления и напоминания");
        put6("nav.company.settings",
                "Ayarlar", "Settings",
                "Einstellungen", "Paramètres", "Ajustes", "Настройки");

        // Ortak Butonlar
        put6("btn.add.personal",
                "Abonelik Ekle", "Add Subscription",
                "Abo hinzufügen", "Ajouter un abonnement", "Añadir suscripción", "Добавить подписку");
        put6("btn.add.company",
                "Şirket Aboneliği / Gider Ekle", "Add Company Subscription / Expense",
                "Unternehmens-Abo hinzufügen", "Ajouter un abonnement d'entreprise", "Añadir suscripción de empresa", "Добавить корпоративную подписку");
        put6("btn.scan.invoices",
                "Fatura & Ekstre Tara", "Scan Invoices & Statements",
                "Rechnungen & Auszüge scannen", "Scanner Factures & Relevés", "Escanear Facturas y Extractos", "Сканировать счета и выписки");
        put6("btn.hunter",
                "Fatura & Ekstre Tara", "Scan Invoices & Statements",
                "Rechnungen & Auszüge scannen", "Scanner Factures & Relevés", "Escanear Facturas y Extractos", "Сканировать счета и выписки");
        put6("btn.edit",
                "Düzenle", "Edit",
                "Bearbeiten", "Modifier", "Editar", "Изменить");
        put6("btn.toggle",
                "Duraklat / Aktif", "Pause / Resume",
                "Pausieren / Aktivieren", "Pause / Reprendre", "Pausar / Activar", "Пауза / Активно");
        put6("btn.cancel.plan",
                "İptal Planla / Hatırlatıcı", "Plan Cancellation / Reminder",
                "Kündigung planen / Erinnerung", "Planifier résiliation / Rappel", "Planificar cancelación / Recordatorio", "План отмены / Напоминание");
        put6("btn.annual",
                "Yıllığa Geçir (%17)", "Switch to Annual (17%)",
                "Auf Jährlich wechseln (17%)", "Passer à l'annuel (17%)", "Cambiar a anual (17%)", "На годовой план (17%)");
        put6("btn.delete",
                "Sil", "Delete",
                "Löschen", "Supprimer", "Eliminar", "Удалить");
        put6("btn.actions.menu",
                "Diğer İşlemler", "More Actions",
                "Weitere Aktionen", "Autres Actions", "Más Acciones", "Другие действия");
        put6("btn.settings",
                "Ayarlar", "Settings",
                "Einstellungen", "Paramètres", "Ajustes", "Настройки");
        put6("btn.switch.workspace",
                "Hesap Değiştir", "Switch Account",
                "Konto wechseln", "Changer de compte", "Cambiar cuenta", "Сменить аккаунт");

        // Tablo Sütunları
        put6("col.id", "ID", "ID", "ID", "ID", "ID", "ID");
        put6("col.title", "Abonelik Adı", "Subscription Name", "Abonnement", "Nom de l'abonnement", "Suscripción", "Подписка");
        put6("col.type", "Periyot", "Billing Cycle", "Zyklus", "Périodicité", "Ciclo", "Период");
        put6("col.category", "Kategori", "Category", "Kategorie", "Catégorie", "Categoría", "Категория");
        put6("col.department", "Departman", "Department", "Abteilung", "Département", "Departamento", "Отдел");
        put6("col.licenses", "Lisans (Dolu/Top.)", "Licenses (Used/Total)", "Lizenzen", "Licences", "Licencias", "Лицензии");
        put6("col.amount", "Tutar", "Amount", "Betrag", "Montant", "Importe", "Сумма");
        put6("col.monthly.try", "Aylık Maliyet (₺)", "Monthly Cost (₺)", "Monatl. Kosten (₺)", "Coût Mensuel (₺)", "Costo Mensual (₺)", "В месяц (₺)");
        put6("col.next.payment", "Sonraki Ödeme / İptal", "Next Payment / Cancel", "Nächste Zahlung", "Prochain Paiement", "Próximo Pago", "След. платёж");
        put6("col.account", "Hesap / Sağlayıcı", "Account / Vendor", "Konto / Anbieter", "Compte / Fournisseur", "Cuenta / Proveedor", "Аккаунт");
        put6("col.status", "Durum", "Status", "Status", "Statut", "Estado", "Статус");

        // Durumlar ve Filtreler
        put6("status.active", "Aktif", "Active", "Aktiv", "Actif", "Activo", "Активно");
        put6("status.paused", "Pasif", "Paused", "Pausiert", "En pause", "Pausado", "Пауза");
        put6("status.cancel.planned", "İptal Planlandı", "Cancel Planned", "Kündigung geplant", "Résiliation prévue", "Cancelación prevista", "Отмена запланирована");
        put6("status.onetime", "Tek Seferlik", "One-Time", "Einmalig", "Unique", "Único", "Разовый");
        put6("filter.all.categories", "Tüm Kategoriler", "All Categories", "Alle Kategorien", "Toutes les catégories", "Todas las categorías", "Все категории");
        put6("filter.all.statuses", "Tümü", "All", "Alle", "Tous", "Todos", "Все");
        put6("search.placeholder",
                "Abonelik adı, e-posta veya sağlayıcı ara...",
                "Search subscription, email, or vendor...",
                "Abonnement, E-Mail oder Anbieter suchen...",
                "Rechercher un abonnement, e-mail ou fournisseur...",
                "Buscar suscripción, correo o proveedor...",
                "Поиск подписки, почты или провайдера...");

        // 2. Exact Phrase Dictionary (for I18n.trEn calls across all UI classes)
        registerPhrases();
        registerTokens();
    }

    private I18n() {
    }

    private static void put6(String key, String tr, String en, String de, String fr, String es, String ru) {
        TR.put(key, tr);
        EN.put(key, en);
        DE.put(key, de);
        FR.put(key, fr);
        ES.put(key, es);
        RU.put(key, ru);
        phrase(tr, en, de, fr, es, ru);
    }

    private static void phrase(String tr, String en, String de, String fr, String es, String ru) {
        PHRASE_DE.put(en, de);
        PHRASE_DE.put(tr, de);
        PHRASE_FR.put(en, fr);
        PHRASE_FR.put(tr, fr);
        PHRASE_ES.put(en, es);
        PHRASE_ES.put(tr, es);
        PHRASE_RU.put(en, ru);
        PHRASE_RU.put(tr, ru);
    }

    private static void token(String enToken, String deToken, String frToken, String esToken, String ruToken) {
        TOKEN_DE.put(enToken, deToken);
        TOKEN_FR.put(enToken, frToken);
        TOKEN_ES.put(enToken, esToken);
        TOKEN_RU.put(enToken, ruToken);
    }

    private static void registerPhrases() {
        // WelcomeAuthFrame
        phrase("Oturum Açın", "Sign In", "Anmelden", "Connexion", "Iniciar Sesión", "Вход в систему");
        phrase("Açık Mod", "Light", "Hell", "Clair", "Claro", "Светлая");
        phrase("Koyu Mod", "Dark", "Dunkel", "Sombre", "Oscuro", "Тёмная");
        phrase("Hoş Geldiniz", "Welcome Back", "Willkommen zurück", "Bon retour", "Bienvenido de nuevo", "С возвращением");
        phrase("Oturum açmak için hesabınıza tıklayın veya yeni bir hesap oluşturun.",
                "Click your account to sign in, or create a new profile below.",
                "Klicken Sie auf Ihr Konto, um sich anzumelden, oder erstellen Sie unten ein neues Profil.",
                "Cliquez sur votre compte pour vous connecter ou créez un nouveau profil ci-dessous.",
                "Haz clic en tu cuenta para iniciar sesión o crea un nuevo perfil abajo.",
                "Нажмите на свой аккаунт для входа или создайте новый профиль ниже.");
        phrase("Şirket", "Company", "Unternehmen", "Entreprise", "Empresa", "Компания");
        phrase("Bireysel", "Personal", "Persönlich", "Personnel", "Personal", "Личный");
        phrase("Parolanızı girin...", "Enter password...", "Passwort eingeben...", "Entrez le mot de passe...", "Introduce la contraseña...", "Введите пароль...");
        phrase("Giriş Yap", "Sign In", "Anmelden", "Se connecter", "Iniciar Sesión", "Войти");
        phrase("Bu cihazda oturumu açık tut", "Keep me signed in", "Angemeldet bleiben", "Rester connecté", "Mantener sesión iniciada", "Оставаться в системе");
        phrase("Hesabı Kaldır", "Remove Account", "Konto entfernen", "Supprimer le compte", "Eliminar cuenta", "Удалить аккаунт");
        phrase("Hesabı Sil", "Delete Account", "Konto löschen", "Supprimer le compte", "Eliminar cuenta", "Удалить аккаунт");
        phrase("Lütfen parolanızı girin.", "Please enter your password.", "Bitte geben Sie Ihr Passwort ein.", "Veuillez entrer votre mot de passe.", "Por favor, introduce tu contraseña.", "Пожалуйста, введите пароль.");
        phrase("Hatalı parola, tekrar deneyin.", "Incorrect password.", "Falsches Passwort.", "Mot de passe incorrect.", "Contraseña incorrecta.", "Неверный пароль.");
        phrase("Yeni Hesap Oluştur", "Create New Account", "Neues Konto erstellen", "Créer un nouveau compte", "Crear nueva cuenta", "Создать новый аккаунт");
        phrase("Bireysel kullanım veya şirket yönetimi için yeni profil açın",
                "Set up a new profile for personal use or company management",
                "Neues Profil für persönliche Nutzung oder Unternehmensverwaltung einrichten",
                "Configurer un nouveau profil pour usage personnel ou gestion d'entreprise",
                "Configura un nuevo perfil para uso personal o gestión empresarial",
                "Создайте новый профиль для личного использования или управления компанией");
        phrase("Hesap Listesine Dön", "Back to Account List", "Zurück zur Kontoliste", "Retour à la liste des comptes", "Volver a la lista de cuentas", "Назад к списку аккаунтов");
        phrase("Adım 1 / 3 • Kullanım Planı Seçimi", "Step 1 / 3 • Select Plan Type", "Schritt 1 / 3 • Tarifauswahl", "Étape 1 / 3 • Choix du forfait", "Paso 1 / 3 • Selección de plan", "Шаг 1 / 3 • Выбор плана");
        phrase("SubLoom'u Nasıl Kullanacaksınız?", "How Will You Use SubLoom?", "Wie möchten Sie SubLoom nutzen?", "Comment utiliserez-vous SubLoom ?", "¿Cómo usarás SubLoom?", "Как вы будете использовать SubLoom?");
        phrase("İhtiyacınıza uygun çalışma planını seçin. İstediğiniz zaman hesaplar arası geçiş yapabilirsiniz.",
                "Choose the plan that fits your needs. You can switch between accounts anytime.",
                "Wählen Sie den passenden Tarif. Sie können jederzeit zwischen Konten wechseln.",
                "Choisissez le forfait adapté à vos besoins. Vous pouvez changer de compte à tout moment.",
                "Elige el plan que mejor se adapte a ti. Puedes cambiar de cuenta en cualquier momento.",
                "Выберите подходящий план. Вы можете переключаться между аккаунтами в любое время.");
        phrase("Bireysel Hesap Oluştur", "Continue with Personal", "Mit Persönlich fortfahren", "Continuer en Personnel", "Continuar con Personal", "Продолжить (Личный)");
        phrase("Şirket Hesabı Oluştur", "Continue with Company", "Mit Unternehmen fortfahren", "Continuer en Entreprise", "Continuar con Empresa", "Продолжить (Компания)");
        phrase("Plan Seçimine Dön", "Back to Plan Selection", "Zurück zur Auswahl", "Retour au choix du forfait", "Volver a la selección", "Назад к выбору плана");
        phrase("Adım 2 / 3 • Şirket Hesap Bilgileri", "Step 2 / 3 • Company Details", "Schritt 2 / 3 • Unternehmensdaten", "Étape 2 / 3 • Infos Entreprise", "Paso 2 / 3 • Datos de Empresa", "Шаг 2 / 3 • Данные компании");
        phrase("Adım 2 / 3 • Bireysel Hesap Bilgileri", "Step 2 / 3 • Personal Details", "Schritt 2 / 3 • Persönliche Daten", "Étape 2 / 3 • Infos Personnelles", "Paso 2 / 3 • Datos Personales", "Шаг 2 / 3 • Личные данные");
        phrase("Şirket Çalışma Alanı Oluştur", "Create Company Workspace", "Unternehmens-Arbeitsbereich erstellen", "Créer un espace entreprise", "Crear espacio de empresa", "Создать рабочую область компании");
        phrase("Bireysel Hesabınızı Oluşturun", "Create Your Personal Account", "Persönliches Konto erstellen", "Créez votre compte personnel", "Crea tu cuenta personal", "Создайте личный аккаунт");
        phrase("Şirket / Çalışma Alanı Adı *", "Company / Workspace Name *", "Unternehmens- / Arbeitsbereichsname *", "Nom de l'entreprise / espace *", "Nombre de empresa / espacio *", "Название компании / рабочей области *");
        phrase("Yönetici Adı Soyadı *", "Admin Full Name *", "Name des Administrators *", "Nom complet de l'administrateur *", "Nombre del administrador *", "ФИО администратора *");
        phrase("Ad Soyad / Profil Adı *", "Full Name *", "Vollständiger Name *", "Nom complet *", "Nombre completo *", "Имя и фамилия *");
        phrase("Kurumsal E-posta Adresi *", "Work Email Address *", "Geschäftliche E-Mail-Adresse *", "Adresse e-mail professionnelle *", "Correo electrónico corporativo *", "Корпоративный Email *");
        phrase("E-posta Adresi *", "Email Address *", "E-Mail-Adresse *", "Adresse e-mail *", "Correo electrónico *", "Электронная почта *");
        phrase("Parola *", "Password *", "Passwort *", "Mot de passe *", "Contraseña *", "Пароль *");
        phrase("Parola Tekrar *", "Confirm Password *", "Passwort bestätigen *", "Confirmer le mot de passe *", "Confirmar contraseña *", "Повторите пароль *");
        phrase("Varsayılan Para Birimi", "Default Currency", "Standardwährung", "Devise par défaut", "Moneda predeterminada", "Валюта по умолчанию");
        phrase("Devam Et: Sözleşme Onayı", "Next: Legal Agreements", "Weiter: Vereinbarungen", "Suivant : Contrats", "Siguiente: Acuerdos legales", "Далее: Соглашения");
        phrase("Bilgilere Dön", "Back to Details", "Zurück zu den Daten", "Retour aux détails", "Volver a los datos", "Назад к данным");
        phrase("Adım 3 / 3 • Sözleşmeler ve Onay", "Step 3 / 3 • Agreements & Consent", "Schritt 3 / 3 • Verträge & Zustimmung", "Étape 3 / 3 • Contrats & Accord", "Paso 3 / 3 • Acuerdos y Consentimiento", "Шаг 3 / 3 • Соглашения");
        phrase("Kullanım Koşulları ve Gizlilik Onayı", "Terms of Use & Privacy Consent", "Nutzungsbedingungen & Datenschutz", "Conditions d'utilisation & Confidentialité", "Términos de Uso y Privacidad", "Условия использования и конфиденциальность");
        phrase("Hesabı Oluştur ve Başla", "Create Account & Start", "Konto erstellen & starten", "Créer le compte & démarrer", "Crear cuenta y comenzar", "Создать аккаунт и начать");
        phrase("Metni Oku", "Read Full Text", "Volltext lesen", "Lire le texte", "Leer texto completo", "Читать текст");
        phrase("Metni Oku", "Read Text", "Text lesen", "Lire le texte", "Leer texto", "Читать");

        // MainFrame & Sidebar & Toolbar
        phrase("BİREYSEL MENÜ", "PERSONAL MENU", "PERSÖNLICHES MENÜ", "MENU PERSONNEL", "MENÚ PERSONAL", "ЛИЧНОЕ МЕНЮ");
        phrase("ŞİRKET YÖNETİM MENÜSÜ", "COMPANY WORKSPACE MENU", "UNTERNEHMENSMENÜ", "MENU ENTREPRISE", "MENÚ DE EMPRESA", "МЕНЮ КОМПАНИИ");
        phrase("TCMB Döviz Kurları", "TCMB FX Rates", "TCMB Wechselkurse", "Taux de Change TCMB", "Tipos de Cambio TCMB", "Курсы валют TCMB");
        phrase("Yenile", "Sync", "Aktualisieren", "Actualiser", "Actualizar", "Обновить");
        phrase("Tüm Global Kurları Gör (11 Döviz) →", "All Global Currencies (11 FX) →", "Alle globalen Kurse (11 Währungen) →", "Toutes les devises (11 FX) →", "Ver todas las divisas (11 FX) →", "Все мировые курсы (11 валют) →");
        phrase("Abonelik Ekle", "Add Subscription", "Abo hinzufügen", "Ajouter un abonnement", "Añadir suscripción", "Добавить подписку");
        phrase("+ Abonelik Ekle", "+ Add Subscription", "+ Abo hinzufügen", "+ Ajouter un abonnement", "+ Añadir suscripción", "+ Добавить подписку");
        phrase("Diğer İşlemler", "More Actions", "Weitere Aktionen", "Autres Actions", "Más Acciones", "Другие действия");
        phrase("Lisanslar ve Departman Kullanımları", "Licenses & Department Usage", "Lizenzen & Abteilungsnutzung", "Licences & Utilisation par Département", "Licencias y Uso por Departamento", "Лицензии и отделы");
        phrase("Şirket aboneliklerindeki toplam/kullanılan koltuk kapasitesi ve departman bazlı maliyet dağılımı.",
                "Total vs. used license seat capacity and department-level cost breakdown.",
                "Gesamte vs. genutzte Lizenzplätze und Kostenaufschlüsselung nach Abteilungen.",
                "Capacité totale/utilisée des licences et répartition des coûts par département.",
                "Capacidad total vs. usada de licencias y desglose de costos por departamento.",
                "Общее и используемое число лицензий и распределение затрат по отделам.");
        phrase("Maliyetler, Kur Riski ve Kurumsal Raporlar", "Costs, FX Risk & Corporate Reports", "Kosten, Währungsrisiko & Berichte", "Coûts, Risque de Change & Rapports", "Costos, Riesgo Cambiario e Informes", "Расходы, валютный риск и отчёты");
        phrase("Kategori dağılımı, en yüksek giderler, döviz maruziyeti ve hesap bazlı maliyet kırılımı.",
                "Category breakdown, top expenses, foreign currency exposure, and account cost distribution.",
                "Kategorienverteilung, Top-Ausgaben, Fremdwährungsrisiko und Kontoverteilung.",
                "Répartition par catégorie, principales dépenses, exposition aux devises et coûts par compte.",
                "Desglose por categoría, mayores gastos, exposición a divisas y costos por cuenta.",
                "Распределение по категориям, крупнейшие расходы, валютный риск и счета.");
        phrase("Ödemeler ve Hatırlatıcılar", "Payments & Reminders", "Zahlungen & Erinnerungen", "Paiements & Rappels", "Pagos y Recordatorios", "Платежи и напоминания");
        phrase("Yenilemeler, İptal Planları ve Tasarruf Danışmanı", "Renewals, Cancellation Plans & Savings Advisor", "Verlängerungen, Kündigungspläne & Sparberater", "Renouvellements, Résiliations & Conseiller d'Économies", "Renovaciones, Planes de Cancelación y Ahorro", "Продления, планы отмены и советник экономии");
        phrase("Planlanmış iptalleriniz, önümüzdeki 30 günün ödeme takvimi ve yıllık plana geçiş fırsatları.",
                "Your scheduled cancellations, 30-day billing calendar, and annual billing savings opportunities.",
                "Geplante Kündigungen, 30-Tage-Zahlungskalender und Sparmöglichkeiten durch Jahresabos.",
                "Vos résiliations prévues, calendrier de facturation sur 30 jours et économies annuelles.",
                "Tus cancelaciones programadas, calendario de 30 días y oportunidades de ahorro anual.",
                "Запланированные отмены, календарь платежей на 30 дней и выгода годовых планов.");
        phrase("Aboneliklerim", "My Subscriptions", "Meine Abonnements", "Mes Abonnements", "Mis Suscripciones", "Мои подписки");
        phrase("Aylık ve yıllık abonelik harcamalarınızı, yaklaşan tahsilatlarınızı ve iptal hatırlatıcılarınızı tek ekranda takip edin.",
                "Track your monthly and annual subscription spending, upcoming bills, and cancellation reminders in one place.",
                "Verfolgen Sie monatliche und jährliche Abo-Ausgaben, anstehende Zahlungen und Erinnerungen an einem Ort.",
                "Suivez vos dépenses mensuelles et annuelles, factures à venir et rappels de résiliation sur un seul écran.",
                "Sigue tus gastos mensuales y anuales, próximos cobros y recordatorios de cancelación en una sola pantalla.",
                "Отслеживайте ежемесячные и годовые расходы на подписки, предстоящие платежи и напоминания на одном экране.");
        phrase("Şirket Genel Bakış & Abonelikler", "Company Overview & Subscriptions", "Unternehmensübersicht & Abonnements", "Aperçu Entreprise & Abonnements", "Resumen de Empresa y Suscripciones", "Обзор компании и подписки");
        phrase("Kurumsal yazılım aboneliklerinizi, lisans koltuklarını, departmanları ve sözleşme yenilemelerini yönetin.",
                "Manage corporate software subscriptions, license seats, departments, and contract renewals.",
                "Verwalten Sie Unternehmens-Abos, Lizenzplätze, Abteilungen und Vertragsverlängerungen.",
                "Gérez les abonnements logiciels, sièges de licence, départements et renouvellements.",
                "Gestiona suscripciones corporativas, asientos de licencia, departamentos y renovaciones.",
                "Управляйте корпоративными подписками, местами лицензий, отделами и продлениями договоров.");

        // Table columns in MainFrame
        phrase("Servis / Yazılım", "Service / Software", "Dienst / Software", "Service / Logiciel", "Servicio / Software", "Сервис / ПО");
        phrase("Departman / E-Posta", "Department / Email", "Abteilung / E-Mail", "Département / E-mail", "Departamento / Correo", "Отдел / Email");
        phrase("Kategori", "Category", "Kategorie", "Catégorie", "Categoría", "Категория");
        phrase("Sözleşme Tutarı", "Contract Amount", "Vertragsbetrag", "Montant du Contrat", "Importe del Contrato", "Сумма договора");
        phrase("Aylık Maliyet (TL)", "Monthly Cost (TRY)", "Monatl. Kosten (TRY)", "Coût Mensuel (TRY)", "Costo Mensual (TRY)", "Стоимость в месяц (TRY)");
        phrase("Sonraki Tahsilat", "Next Billing", "Nächste Abrechnung", "Prochaine Facturation", "Próximo Cobro", "Следующее списание");
        phrase("Lisans Koltuğu", "License Seats", "Lizenzplätze", "Sièges de Licence", "Asientos de Licencia", "Места лицензий");
        phrase("Durum", "Status", "Status", "Statut", "Estado", "Статус");
        phrase("Tümü", "All", "Alle", "Tous", "Todos", "Все");
        phrase("Aktif", "Active", "Aktiv", "Actif", "Activo", "Активно");
        phrase("Pasif", "Paused", "Pausiert", "En pause", "Pausado", "Пауза");
        phrase("İptal Planlandı", "Cancel Planned", "Kündigung geplant", "Résiliation prévue", "Cancelación prevista", "Отмена запланирована");
        phrase("Tek Seferlik", "One-Time", "Einmalig", "Unique", "Único", "Разовый");
        phrase("● Aktif", "● Active", "● Aktiv", "● Actif", "● Activo", "● Активно");
        phrase("○ Duraklatıldı", "○ Paused", "○ Pausiert", "○ En pause", "○ Pausado", "○ Пауза");

        // DashboardSummaryPanel
        phrase("AYLIK TOPLAM HARCAMA", "MONTHLY TOTAL SPEND", "MONATLICHE GESAMTAUSGABEN", "DÉPENSES MENSUELLES TOTALES", "GASTO MENSUAL TOTAL", "ОБЩИЕ РАСХОДЫ В МЕСЯЦ");
        phrase("YILLIK TAHMİNİ HARCAMA", "ESTIMATED ANNUAL SPEND", "GESCHÄTZTE JAHRESAUSGABEN", "DÉPENSES ANNUELLES ESTIMÉES", "GASTO ANUAL ESTIMADO", "ПРОГНОЗ РАСХОДОВ ЗА ГОД");
        phrase("SIRADAKİ ÖDEME", "NEXT UPCOMING PAYMENT", "NÄCHSTE ZAHLUNG", "PROCHAIN PAIEMENT", "PRÓXIMO PAGO", "СЛЕДУЮЩИЙ ПЛАТЁЖ");
        phrase("AYLIK TOPLAM YÜK", "MONTHLY FIXED BURN", "MONATLICHE FIXKOSTEN", "CHARGE MENSUELLE FIXE", "CARGA MENSUAL FIJA", "ЕЖЕМЕСЯЧНАЯ НАГРУЗКА");
        phrase("KURUMSAL BÜTÇE DURUMU", "CORPORATE BUDGET HEALTH", "UNTERNEHMENSBUDGET", "ÉTAT DU BUDGET ENTREPRISE", "ESTADO DEL PRESUPUESTO", "КОРПОРАТИВНЫЙ БЮДЖЕТ");
        phrase("ABONELİK & KUR RİSKİ", "SUBSCRIPTIONS & FX RISK", "ABOS & WÄHRUNGSRISIKO", "ABONNEMENTS & RISQUE FX", "SUSCRIPCIONES Y RIESGO FX", "ПОДПИСКИ И ВАЛЮТНЫЙ РИСК");
        phrase("YAKLAŞAN ÖDEMELER", "UPCOMING PAYMENTS", "ANSTEHENDE ZAHLUNGEN", "PAIEMENTS À VENIR", "PRÓXIMOS PAGOS", "ПРЕДСТОЯЩИЕ ПЛАТЕЖИ");
        phrase("12 aylık tahmini harcama toplamı", "12-month projected spending total", "Prognostizierte Gesamtausgaben für 12 Monate", "Total des dépenses projetées sur 12 mois", "Gasto total proyectado a 12 meses", "Прогноз общих расходов на 12 месяцев");
        phrase("Ödeme Yok", "No Bills", "Keine Zahlungen", "Aucun paiement", "Sin cobros", "Нет платежей");
        phrase("30 gün içinde tahsilat bulunmuyor", "No billing due within 30 days", "Keine Abrechnung in den nächsten 30 Tagen", "Aucune facturation prévue sous 30 jours", "Sin cobros en los próximos 30 días", "Нет списаний в ближайшие 30 дней");
        phrase("Bugün", "Today", "Heute", "Aujourd'hui", "Hoy", "Сегодня");

        // PersonalOverviewPanel
        phrase("KATEGORİ BAZLI AYLIK HARCAMA DAĞILIMI", "MONTHLY SPENDING BY CATEGORY", "MONATLICHE AUSGABEN NACH KATEGORIE", "DÉPENSES MENSUELLES PAR CATÉGORIE", "GASTO MENSUAL POR CATEGORÍA", "ЕЖЕМЕСЯЧНЫЕ РАСХОДЫ ПО КАТЕГОРИЯМ");
        phrase("Henüz aktif harcama kaydı bulunmuyor.", "No active spending records yet.", "Noch keine aktiven Ausgaben vorhanden.", "Aucune dépense active pour le moment.", "Aún no hay registros de gastos activos.", "Активных записей о расходах пока нет.");

        // CompanyLicenseAndDeptPanel
        phrase("LİSANS KOLTUKLARI VE KULLANIM DOLULUĞU", "LICENSE SEATS & UTILIZATION", "LIZENZPLÄTZE & AUSLASTUNG", "SIÈGES DE LICENCE & UTILISATION", "ASIENTOS DE LICENCIA Y OCUPACIÓN", "МЕСТА ЛИЦЕНЗИЙ И ЗАГРУЗКА");
        phrase("Şirket aboneliklerindeki toplam koltuk (seat) kapasitesi ve aktif kullanım durumu",
                "Total license seat capacity and active utilization across company subscriptions",
                "Gesamte Lizenzplatzkapazität und aktive Nutzung über alle Unternehmens-Abos",
                "Capacité totale de sièges et utilisation active des abonnements de l'entreprise",
                "Capacidad total de asientos y uso activo en las suscripciones de la empresa",
                "Общая ёмкость лицензий и активное использование корпоративных подписок");
        phrase("DEPARTMAN VE EKİP MALİYET DAĞILIMI", "DEPARTMENT & TEAM COST BREAKDOWN", "KOSTENVERTEILUNG NACH ABTEILUNG & TEAM", "RÉPARTITION DES COÛTS PAR DÉPARTEMENT", "DESGLOSE DE COSTOS POR DEPARTAMENTO", "РАСХОДЫ ПО ОТДЕЛАМ И КОМАНДАМ");
        phrase("Hangi departman veya ekip için aylık ve yıllık ne kadar yazılım bütçesi ayrılıyor?",
                "Monthly and annual software spend breakdown by department or team",
                "Monatliche und jährliche Softwareausgaben nach Abteilung oder Team",
                "Dépenses logicielles mensuelles et annuelles par département ou équipe",
                "Gasto mensual y anual en software por departamento o equipo",
                "Ежемесячные и годовые расходы на ПО по отделам и командам");
        phrase("Koltuk Düzenle", "Edit Seats", "Plätze bearbeiten", "Modifier les sièges", "Editar asientos", "Изменить места");
        phrase("Aktif şirket aboneliği bulunmuyor.", "No active company subscriptions.", "Keine aktiven Unternehmens-Abonnements.", "Aucun abonnement d'entreprise actif.", "No hay suscripciones corporativas activas.", "Нет активных подписок компании.");
        phrase("Departman maliyet verisi bulunmuyor.", "No department cost data available.", "Keine Abteilungskostendaten verfügbar.", "Aucune donnée de coût par département.", "Sin datos de costos por departamento.", "Нет данных о расходах по отделам.");

        // AnalyticsChartPanel
        phrase("KATEGORİ BAZLI DAĞILIM", "SPENDING BY CATEGORY", "AUSGABEN NACH KATEGORIE", "DÉPENSES PAR CATÉGORIE", "GASTO POR CATEGORÍA", "РАСХОДЫ ПО КАТЕГОРИЯМ");
        phrase("Aylık TL cinsinden kategori payları", "Monthly category share in TRY", "Monatliche Kategorieanteile in TRY", "Part mensuelle par catégorie en TRY", "Cuota mensual por categoría en TRY", "Доля категорий в месяц (TRY)");
        phrase("EN YÜKSEK 6 HARCAMA", "TOP 6 EXPENSES", "TOP 6 AUSGABEN", "TOP 6 DES DÉPENSES", "TOP 6 GASTOS", "ТОП-6 РАСХОДОВ");
        phrase("Maliyet yükü en yüksek abonelik ve giderler", "Largest subscriptions and recurring expenses", "Größte Abonnements und laufende Ausgaben", "Principaux abonnements et dépenses récurrentes", "Suscripciones y gastos recurrentes más altos", "Крупнейшие подписки и регулярные расходы");
        phrase("DÖVİZ & KUR RİSKİ MARUZİYETİ", "FX & CURRENCY RISK EXPOSURE", "FREMDWÄHRUNGS- & KURSRISIKO", "EXPOSITION AU RISQUE DE CHANGE (FX)", "EXPOSICIÓN A DIVISAS Y RIESGO FX", "ВАЛЮТНЫЙ РИСК И ДОЛЯ ВАЛЮТ");
        phrase("Para birimi dağılımı ve +%10 kur artışı duyarlılığı", "Currency breakdown and +10% FX shock sensitivity", "Währungsverteilung und +10% Wechselkurs-Sensitivität", "Répartition par devise et sensibilité à un choc FX de +10%", "Desglose por divisa y sensibilidad a subida del +10%", "Распределение по валютам и чувствительность к росту курса +10%");
        phrase("HESAP / E-POSTA BAZLI DAĞILIM", "BREAKDOWN BY ACCOUNT / EMAIL", "VERTEILUNG NACH KONTO / E-MAIL", "RÉPARTITION PAR COMPTE / E-MAIL", "DESGLOSE POR CUENTA / CORREO", "РАСПРЕДЕЛЕНИЕ ПО АККАУНТАМ / EMAIL");
        phrase("Hangi e-posta hesabı veya kartta ne kadar harcanıyor?", "Monthly spend distribution by email or card", "Monatliche Ausgabenverteilung nach E-Mail oder Karte", "Répartition mensuelle des dépenses par e-mail ou carte", "Distribución mensual del gasto por correo o tarjeta", "Ежемесячные расходы по почтовым аккаунтам");
        phrase("AYLIK", "MONTHLY", "MONATLICH", "MENSUEL", "MENSUAL", "В МЕСЯЦ");

        // SmartAdvisorAndCalendarPanel
        phrase("YAKLAŞAN ÖDEMELER TAKVİMİ (30 GÜN)", "UPCOMING BILLING CALENDAR (30 DAYS)", "ZAHLUNGSKALENDER (NÄCHSTE 30 TAGE)", "CALENDRIER DES PAIEMENTS (30 JOURS)", "CALENDARIO DE PAGOS (30 DÍAS)", "КАЛЕНДАРЬ ПЛАТЕЖЕЙ (30 ДНЕЙ)");
        phrase("Önümüzdeki 30 gün içindeki tahsilat tarihleri ve iptal hatırlatıcıları",
                "Billing dates and cancellation reminders within the next 30 days",
                "Abrechnungstermine und Kündigungserinnerungen in den nächsten 30 Tagen",
                "Dates de facturation et rappels de résiliation dans les 30 prochains jours",
                "Fechas de cobro y recordatorios de cancelación en los próximos 30 días",
                "Даты списаний и напоминания об отмене на ближайшие 30 дней");
        phrase("AKILLI TASARRUF & OPTİMİZASYON DANIŞMANI", "SMART SAVINGS & OPTIMIZATION ADVISOR", "INTELLIGENTER SPAR- & OPTIMIERUNGSBERATER", "CONSEILLER D'ÉCONOMIES & OPTIMISATION", "ASESOR INTELIGENTE DE AHORRO Y OPTIMIZACIÓN", "УМНЫЙ СОВЕТНИК ПО ЭКОНОМИИ И ОПТИМИЗАЦИИ");
        phrase("Yıllık plana geçiş fırsatları ve aynı kategorideki çakışan abonelik uyarıları",
                "Annual plan savings opportunities and overlapping category warnings",
                "Sparmöglichkeiten durch Jahresabos und Warnungen bei doppelten Kategorien",
                "Opportunités d'économies annuelles et alertes de doublons par catégorie",
                "Oportunidades de ahorro anual y alertas de categorías duplicadas",
                "Выгода перехода на годовой план и предупреждения о дублирующихся подписках");
        phrase("Planı Yönet", "Manage Plan", "Plan verwalten", "Gérer le plan", "Gestionar plan", "Управлять планом");
        phrase("BUGÜN", "TODAY", "HEUTE", "AUJOURD'HUI", "HOY", "СЕГОДНЯ");
        phrase("Yıllığa Geçir (%17)", "Switch to Annual (17%)", "Auf Jährlich wechseln (17%)", "Passer à l'annuel (17%)", "Cambiar a anual (17%)", "На годовой (17%)");

        // SettingsDialog
        phrase("Ayarlar", "Settings", "Einstellungen", "Paramètres", "Ajustes", "Настройки");
        phrase("AYAR KATEGORİLERİ", "SETTINGS CATEGORIES", "EINSTELLUNGSKATEGORIEN", "CATÉGORIES DE PARAMÈTRES", "CATEGORÍAS DE AJUSTES", "КАТЕГОРИИ НАСТРОЕК");
        phrase("Görünüm ve Tema", "Appearance & Theme", "Darstellung & Design", "Apparence & Thème", "Apariencia y Tema", "Внешний вид и тема");
        phrase("Dil Tercihleri", "Language", "Sprache", "Langue", "Idioma", "Язык интерфейса");
        phrase("Dil Tercihleri", "Language Preferences", "Spracheinstellungen", "Préférences de Langue", "Preferencias de Idioma", "Языковые настройки");
        phrase("Döviz Kuru ve Bütçe", "FX Rates & Budget", "Wechselkurse & Budget", "Taux FX & Budget", "Tipos de Cambio y Presupuesto", "Курсы валют и бюджет");
        phrase("Döviz Kurları (TCMB)", "Exchange Rates (TCMB)", "Wechselkurse (TCMB)", "Taux de Change (TCMB)", "Tipos de Cambio (TCMB)", "Курсы валют (TCMB)");
        phrase("Veri ve Yedekleme", "Data & Backup", "Daten & Sicherung", "Données & Sauvegarde", "Datos y Copia de Seguridad", "Данные и резервные копии");
        phrase("Sözleşmeler ve Gizlilik", "Contracts & Privacy", "Verträge & Datenschutz", "Contrats & Confidentialité", "Contratos y Privacidad", "Договоры и конфиденциальность");
        phrase("Rehber ve Hesap", "Guide & Account", "Anleitung & Konto", "Guide & Compte", "Guía y Cuenta", "Гид и аккаунт");
        phrase("Kapat", "Close", "Schließen", "Fermer", "Cerrar", "Закрыть");
        phrase("SubLoom renk paletini seçin. Değişiklik tüm ekranlara anında uygulanır.",
                "Select the SubLoom color theme. Changes apply immediately across all screens.",
                "Wählen Sie das SubLoom-Farbschema. Änderungen werden sofort übernommen.",
                "Sélectionnez le thème de couleur SubLoom. Les modifications s'appliquent immédiatement.",
                "Selecciona el tema de color de SubLoom. Los cambios se aplican al instante.",
                "Выберите цветовую тему SubLoom. Изменения применяются мгновенно.");
        phrase("Karanlık Tema (Midnight Slate)", "Dark Theme (Midnight Slate)", "Dunkles Design (Midnight Slate)", "Thème Sombre (Midnight Slate)", "Tema Oscuro (Midnight Slate)", "Тёмная тема (Midnight Slate)");
        phrase("Derin gece mavisi yüzeyler ve yüksek kontrastlı metinler", "Deep midnight slate surfaces and high-contrast typography", "Tiefdunkle Schieferoberflächen und kontrastreicher Text", "Surfaces ardoise foncées et typographie à fort contraste", "Superficies oscuras de alto contraste", "Глубокие тёмные поверхности и высокая контрастность");
        phrase("Açık Tema (Crisp Daylight Slate)", "Light Theme (Crisp Daylight Slate)", "Helles Design (Crisp Daylight Slate)", "Thème Clair (Crisp Daylight Slate)", "Tema Claro (Crisp Daylight Slate)", "Светлая тема (Crisp Daylight Slate)");
        phrase("Ferah gün ışığı görünümü ve net kart sınırları", "Crisp daylight surfaces and clean borders", "Klare Tageslicht-Oberflächen und saubere Rahmen", "Surfaces lumineuses et bordures nettes", "Superficies claras y bordes definidos", "Светлые поверхности и чёткие границы карточек");
        phrase("Sistem Temasını İzle (Windows Ayarı)", "Follow System Theme (OS Setting)", "Systemdesign folgen (Windows-Einstellung)", "Suivre le thème du système (OS)", "Seguir tema del sistema (SO)", "Системная тема (настройка ОС)");
        phrase("İşletim sistemi görünüm tercihine göre otomatik geçiş yapar", "Automatically matches your operating system theme", "Passt sich automatisch dem Design Ihres Betriebssystems an", "S'adapte automatiquement au thème de votre système", "Se adapta automáticamente al tema del sistema operativo", "Автоматически переключается в соответствии с ОС");
        phrase("Uygulama arayüz dilini değiştirin. Para biriminiz dil seçiminden bağımsız olarak korunur.",
                "Change the interface language. Your currency remains independent of language.",
                "Ändern Sie die Sprache der Benutzeroberfläche. Ihre Währung bleibt davon unberührt.",
                "Changez la langue de l'interface. Votre devise reste indépendante de la langue.",
                "Cambia el idioma de la interfaz. Tu moneda se mantiene independiente del idioma.",
                "Измените язык интерфейса. Валюта не зависит от выбранного языка.");
        phrase("TCMB Global Döviz Kurları ve Kurumsal Bütçe", "TCMB Global FX Rates & Corporate Budget", "Globale TCMB-Wechselkurse & Unternehmensbudget", "Taux de Change Globaux TCMB & Budget Entreprise", "Tipos de Cambio Globales TCMB y Presupuesto", "Мировые курсы валют TCMB и бюджет компании");
        phrase("TCMB Canlı Global Döviz Kurları", "TCMB Live Global Exchange Rates", "TCMB Live Globale Wechselkurse", "Taux de Change Globaux en Direct (TCMB)", "Tipos de Cambio Globales en Vivo (TCMB)", "Живые мировые курсы валют TCMB");
        phrase("Yabancı para birimindeki (USD, EUR, GBP, CHF, CAD, AUD, JPY, CNY, SAR, SEK, RUB) aboneliklerinizin TL karşılığı TCMB günlük kurları üzerinden hesaplanır.",
                "Subscriptions in global currencies (USD, EUR, GBP, CHF, CAD, AUD, JPY, CNY, SAR, SEK, RUB) are converted to TRY using TCMB live rates.",
                "Abonnements in Fremdwährungen (USD, EUR, GBP, CHF, CAD, AUD, JPY, CNY, SAR, SEK, RUB) werden mit aktuellen TCMB-Kursen in TRY umgerechnet.",
                "Les abonnements en devises (USD, EUR, GBP, CHF, CAD, AUD, JPY, CNY, SAR, SEK, RUB) sont convertis en TRY selon les taux TCMB.",
                "Las suscripciones en divisas (USD, EUR, GBP, CHF, CAD, AUD, JPY, CNY, SAR, SEK, RUB) se convierten a TRY con tasas en vivo de TCMB.",
                "Подписки в мировых валютах (USD, EUR, GBP, CHF, CAD, AUD, JPY, CNY, SAR, SEK, RUB) пересчитываются в TRY по курсам TCMB.");
        phrase("TCMB'den Şimdi Güncelle", "Sync Live from TCMB", "Jetzt von TCMB aktualisieren", "Actualiser depuis la TCMB", "Actualizar ahora desde TCMB", "Обновить курсы TCMB");
        phrase("Kurumsal Aylık Bütçe Limiti (TL)", "Corporate Monthly Budget Limit (TRY)", "Monatliches Unternehmensbudget (TRY)", "Limite Budgétaire Mensuelle (TRY)", "Límite de Presupuesto Mensual (TRY)", "Месячный лимит корпоративного бюджета (TRY)");
        phrase("Şirket yazılım giderleriniz bu limiti aştığında bütçe uyarısı verilir.",
                "A budget warning is triggered when corporate software expenses exceed this limit.",
                "Eine Budgetwarnung wird ausgelöst, wenn die Softwareausgaben dieses Limit überschreiten.",
                "Une alerte budgétaire est déclenchée lorsque les dépenses dépassent cette limite.",
                "Se activa una alerta cuando los gastos corporativos superan este límite.",
                "Предупреждение срабатывает, когда расходы компании превышают этот лимит.");
        phrase("Limiti Kaydet", "Save Limit", "Limit speichern", "Enregistrer la limite", "Guardar límite", "Сохранить лимит");
        phrase("Kaydedildi", "Saved", "Gespeichert", "Enregistré", "Guardado", "Сохранено");
        phrase("Veri Dışa Aktarma ve Yedekleme", "Data Export & Backup", "Datenexport & Sicherung", "Exportation & Sauvegarde", "Exportación y Copia de Seguridad", "Экспорт данных и резервное копирование");
        phrase("Abonelik kayıtlarınızı CSV veya JSON formatında dışa aktarın ya da önceki bir yedekten geri yükleyin.",
                "Export your subscription records as CSV or JSON, or restore from a previous backup.",
                "Exportieren Sie Ihre Abonnements als CSV oder JSON oder stellen Sie ein Backup wieder her.",
                "Exportez vos abonnements en CSV ou JSON, ou restaurez une sauvegarde précédente.",
                "Exporta tus registros de suscripción en CSV o JSON, o restaura una copia anterior.",
                "Экспортируйте подписки в CSV или JSON либо восстановите данные из резервной копии.");
        phrase("Dışa Aktar (Yedek Oluştur)", "Export Data (Create Backup)", "Daten exportieren (Backup erstellen)", "Exporter les données (Créer une sauvegarde)", "Exportar datos (Crear copia)", "Экспорт данных (создать копию)");
        phrase("Mevcut çalışma alanındaki tüm aboneliklerinizi bilgisayarınıza kaydedin.",
                "Save all subscriptions in the current workspace to your computer.",
                "Speichern Sie alle Abonnements des aktuellen Arbeitsbereichs auf Ihrem Computer.",
                "Enregistrez tous les abonnements de l'espace actuel sur votre ordinateur.",
                "Guarda todas las suscripciones del espacio actual en tu ordenador.",
                "Сохраните все подписки текущей рабочей области на компьютер.");
        phrase("CSV Olarak Dışa Aktar (.csv)", "Export as CSV (.csv)", "Als CSV exportieren (.csv)", "Exporter en CSV (.csv)", "Exportar como CSV (.csv)", "Экспорт в CSV (.csv)");
        phrase("JSON Olarak Dışa Aktar (.json)", "Export as JSON (.json)", "Als JSON exportieren (.json)", "Exporter en JSON (.json)", "Exportar como JSON (.json)", "Экспорт в JSON (.json)");
        phrase("Yedekten Geri Yükle (İçe Aktar)", "Restore from Backup (Import)", "Aus Backup wiederherstellen (Import)", "Restaurer une sauvegarde (Importer)", "Restaurar desde copia (Importar)", "Восстановить из копии (импорт)");
        phrase("Daha önce aldığınız CSV veya JSON yedeğindeki abonelikleri içe aktarın.",
                "Import subscriptions from a previously saved CSV or JSON backup file.",
                "Importieren Sie Abonnements aus einer zuvor gespeicherten CSV- oder JSON-Datei.",
                "Importez des abonnements depuis un fichier de sauvegarde CSV ou JSON.",
                "Importa suscripciones desde un archivo de respaldo CSV o JSON.",
                "Импортируйте подписки из ранее сохранённого файла CSV или JSON.");
        phrase("CSV Yedeğinden Yükle (.csv)", "Import from CSV (.csv)", "Aus CSV importieren (.csv)", "Importer depuis CSV (.csv)", "Importar desde CSV (.csv)", "Импорт из CSV (.csv)");
        phrase("JSON Yedeğinden Yükle (.json)", "Import from JSON (.json)", "Aus JSON importieren (.json)", "Importer depuis JSON (.json)", "Importar desde JSON (.json)", "Импорт из JSON (.json)");
        phrase("Kabul ettiğiniz sözleşme sürümlerini inceleyin ve tam yasal metinleri görüntüleyin.",
                "Review your accepted agreement versions and read the full legal texts.",
                "Überprüfen Sie Ihre akzeptierten Vertragsversionen und lesen Sie die vollständigen Texte.",
                "Consultez les versions des contrats acceptés et lisez les textes complets.",
                "Revisa las versiones aceptadas de los contratos y lee los textos completos.",
                "Просмотрите принятые версии соглашений и полные юридические тексты.");
        phrase("Açık Kaynak Lisansları", "Open Source Licenses", "Open-Source-Lizenzen", "Licences Open Source", "Licencias de Código Abierto", "Лицензии открытого ПО");
        phrase("Rehber, Hesap ve Uygulama Bilgileri", "Guide, Account & About SubLoom", "Anleitung, Konto & Über SubLoom", "Guide, Compte & À propos de SubLoom", "Guía, Cuenta y Acerca de SubLoom", "Гид, аккаунт и о программе SubLoom");
        phrase("Aktif hesap bilgilerinizi görüntüleyin, başlangıç rehberini başlatın veya oturumu kapatın.",
                "View your active account details, restart the interactive tutorial, or switch accounts.",
                "Sehen Sie Ihre Kontodaten ein, starten Sie die Einführung neu oder wechseln Sie das Konto.",
                "Consultez les détails du compte actif, relancez le guide ou changez de compte.",
                "Consulta los datos de tu cuenta activa, reinicia la guía o cambia de cuenta.",
                "Просмотрите данные аккаунта, перезапустите интерактивный гид или смените аккаунт.");
        phrase("Uygulama:", "Application:", "Anwendung:", "Application :", "Aplicación:", "Приложение:");
        phrase("Hesap Türü:", "Account Type:", "Kontotyp:", "Type de compte :", "Tipo de cuenta:", "Тип аккаунта:");
        phrase("Hesap Sahibi:", "Owner:", "Inhaber:", "Propriétaire :", "Titular:", "Владелец:");
        phrase("Çalışma Alanı:", "Workspace:", "Arbeitsbereich:", "Espace de travail :", "Espacio de trabajo:", "Рабочая область:");
        phrase("Uygulama Rehberini Başlat", "Restart Interactive Guide", "Interaktive Anleitung starten", "Relancer le guide interactif", "Reiniciar guía interactiva", "Запустить интерактивный гид");
        phrase("Hesap Değiştir / Oturumu Kapat", "Switch Account / Sign Out", "Konto wechseln / Abmelden", "Changer de compte / Déconnexion", "Cambiar cuenta / Cerrar sesión", "Сменить аккаунт / Выйти");

        // InvoiceScanDialog
        phrase("Fatura & Ekstre Tara — Otomatik Abonelik Tespiti",
                "Scan Invoices & Statements — Auto Subscription Detection",
                "Rechnungen & Auszüge scannen — Automatische Abo-Erkennung",
                "Scanner Factures & Relevés — Détection Automatique d'Abonnements",
                "Escanear Facturas y Extractos — Detección Automática",
                "Сканирование счетов и выписок — Автоопределение подписок");
        phrase("Tarama Kaynağı Seçin:", "Select Scan Source:", "Scan-Quelle wählen:", "Choisir la source de scan :", "Seleccionar fuente de escaneo:", "Выберите источник сканирования:");
        phrase("Bir tarama kaynağı seçin. Tespit edilen aboneliklerin adını, tutarını veya kategorisini satır içinde düzenleyebilirsiniz.",
                "Select a scan source above. You can edit detected subscription names, amounts, or categories inline.",
                "Wählen Sie oben eine Quelle. Erkannte Abonnements können direkt in der Zeile bearbeitet werden.",
                "Sélectionnez une source ci-dessus. Vous pouvez modifier les abonnements détectés directement.",
                "Selecciona una fuente arriba. Puedes editar el nombre, importe o categoría directamente.",
                "Выберите источник выше. Вы можете редактировать найденные подписки прямо в списке.");
        phrase("Henüz taranmış kayıt yok. Üstteki butonlardan Gmail, EML, CSV veya PDF kaynağı seçin.",
                "No scanned items yet. Pick Gmail, EML, CSV, or PDF source from the buttons above.",
                "Noch keine Einträge gescannt. Wählen Sie oben Gmail, EML, CSV oder PDF aus.",
                "Aucun élément scanné. Choisissez Gmail, EML, CSV ou PDF parmi les boutons ci-dessus.",
                "Aún no hay elementos escaneados. Elige Gmail, EML, CSV o PDF en los botones de arriba.",
                "Пока ничего не отсканировано. Выберите Gmail, EML, CSV или PDF выше.");
        phrase("Mevcut Kayıt", "Already Exists", "Bereits vorhanden", "Existe déjà", "Ya existe", "Уже есть");
        phrase("Yeni Abonelik", "New Subscription", "Neues Abonnement", "Nouvel abonnement", "Nueva suscripción", "Новая подписка");
        phrase("EML Klasörü...", "EML Folder...", "EML-Ordner...", "Dossier EML...", "Carpeta EML...", "Папка EML...");
        phrase("Demo CSV Ekstre", "Demo CSV Statement", "Demo-CSV-Auszug", "Relevé CSV Démo", "Extracto CSV Demo", "Демо CSV выписка");
        phrase("CSV Ekstre Seç...", "Choose CSV...", "CSV wählen...", "Choisir CSV...", "Elegir CSV...", "Выбрать CSV...");
        phrase("Demo PDF Ekstre", "Demo PDF Statement", "Demo-PDF-Auszug", "Relevé PDF Démo", "Extracto PDF Demo", "Демо PDF выписка");
        phrase("PDF Fatura Seç...", "Choose PDF...", "PDF wählen...", "Choisir PDF...", "Elegir PDF...", "Выбрать PDF...");
        phrase("Google Çıkış", "Google Sign Out", "Google Abmelden", "Déconnexion Google", "Salir de Google", "Выйти из Google");
        phrase("Tümünü Seç", "Select All", "Alle auswählen", "Tout sélectionner", "Seleccionar todo", "Выбрать все");
        phrase("Seçimi Temizle", "Clear Selection", "Auswahl aufheben", "Effacer la sélection", "Limpiar selección", "Снять выбор");
        phrase("Seçilenleri Aboneliklere Ekle", "Import Selected Subscriptions", "Ausgewählte Abos importieren", "Importer la sélection", "Importar seleccionados", "Добавить выбранные подписки");

        // RecordFormDialog
        phrase("Yeni Abonelik Ekle", "Add Subscription", "Neues Abo hinzufügen", "Ajouter un abonnement", "Añadir suscripción", "Добавить подписку");
        phrase("Aboneliği Düzenle", "Edit Subscription", "Abo bearbeiten", "Modifier l'abonnement", "Editar suscripción", "Редактировать подписку");
        phrase("Hazır şablon seçin (isteğe bağlı)...", "Pick a preset template (optional)...", "Vorlage wählen (optional)...", "Choisir un modèle (optionnel)...", "Elegir plantilla (opcional)...", "Выберите шаблон (необязательно)...");
        phrase("Popüler Servisler (Tek Tıkla Doldur):", "Popular Services (One-Click Fill):", "Beliebte Dienste (1-Klick-Ausfüllen):", "Services populaires (Remplissage 1-clic) :", "Servicios populares (Autocompletar):", "Популярные сервисы (в 1 клик):");
        phrase("Kurumsal Servis Şablonları (Tek Tıkla Doldur):", "Corporate Service Templates (One-Click Fill):", "Unternehmensvorlagen (1-Klick-Ausfüllen):", "Modèles d'entreprise (Remplissage 1-clic) :", "Plantillas corporativas (Autocompletar):", "Корпоративные шаблоны (в 1 клик):");
        phrase("Tüm Hazır Şablonlar", "All Service Templates", "Alle Dienstvorlagen", "Tous les modèles", "Todas las plantillas", "Все шаблоны сервисов");
        phrase("Abonelik / Servis Adı *", "Subscription / Service Name *", "Abonnement- / Dienstname *", "Nom de l'abonnement / service *", "Nombre del servicio *", "Название подписки / сервиса *");
        phrase("Kategori *", "Category *", "Kategorie *", "Catégorie *", "Categoría *", "Категория *");
        phrase("Tutar *", "Amount *", "Betrag *", "Montant *", "Importe *", "Сумма *");
        phrase("Para Birimi *", "Currency *", "Währung *", "Devise *", "Moneda *", "Валюта *");
        phrase("Ödeme Periyodu *", "Billing Cycle *", "Abrechnungszeitraum *", "Cycle de facturation *", "Ciclo de cobro *", "Период оплаты *");
        phrase("Yıllık Plan İndirim Oranı (%)", "Annual Plan Discount (%)", "Jahresabo-Rabatt (%)", "Remise annuelle (%)", "Descuento anual (%)", "Скидка за год (%)");
        phrase("Başlangıç / Son Ödeme Tarihi *", "Start / Billing Date *", "Start- / Abrechnungsdatum *", "Date de début / facturation *", "Fecha de inicio / cobro *", "Дата начала / оплаты *");
        phrase("Bağlı E-posta veya Sağlayıcı Notu", "Associated Email or Vendor Note", "Verknüpfte E-Mail oder Notiz", "E-mail associé ou note", "Correo asociado o nota", "Привязанный Email или заметка");
        phrase("Abonelik aktif olarak takip edilsin", "Subscription is active", "Abonnement ist aktiv", "L'abonnement est actif", "La suscripción está activa", "Подписка активна");
        phrase("Toplam Lisans (Seat)", "Total License Seats", "Gesamte Lizenzplätze", "Total des sièges", "Total de asientos", "Всего лицензий (мест)");
        phrase("Kullanılan Lisans", "Used License Seats", "Genutzte Lizenzplätze", "Sièges utilisés", "Asientos usados", "Используется мест");
        phrase("Departman / Ekip", "Department / Team", "Abteilung / Team", "Département / Équipe", "Departamento / Equipo", "Отдел / Команда");
        phrase("Vazgeç", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Отмена");
        phrase("Geri", "Back", "Zurück", "Retour", "Atrás", "Назад");
        phrase("İleri", "Next", "Weiter", "Suivant", "Siguiente", "Далее");
        phrase("Kaydet ve Tamamla", "Save Subscription", "Abo speichern", "Enregistrer l'abonnement", "Guardar suscripción", "Сохранить подписку");
        phrase("1. Servis ve Kategori", "1. Service & Category", "1. Dienst & Kategorie", "1. Service & Catégorie", "1. Servicio y Categoría", "1. Сервис и категория");
        phrase("2. Ücret ve Ödeme Periyodu", "2. Price & Billing Cycle", "2. Preis & Abrechnungszyklus", "2. Prix & Cycle", "2. Precio y Ciclo", "2. Стоимость и период");
        phrase("3. Tarih ve Detaylar", "3. Date & Details", "3. Datum & Details", "3. Date & Détails", "3. Fecha y Detalles", "3. Дата и детали");
        phrase("4. Özet ve Kaydet", "4. Review & Save", "4. Überprüfen & Speichern", "4. Vérifier & Enregistrer", "4. Revisar y Guardar", "4. Проверка и сохранение");
        phrase("Kayıt Özeti — Lütfen bilgileri kontrol edin", "Subscription Summary — Please review", "Zusammenfassung — Bitte überprüfen", "Résumé — Veuillez vérifier", "Resumen — Por favor revisa", "Сводка — проверьте данные");
        phrase("Servis Adı", "Service Name", "Dienstname", "Nom du service", "Nombre del servicio", "Сервис");
        phrase("Tutar & Birim", "Amount & Currency", "Betrag & Währung", "Montant & Devise", "Importe y Moneda", "Сумма и валюта");
        phrase("Periyot", "Billing Cycle", "Zyklus", "Périodicité", "Ciclo", "Период");
        phrase("Başlangıç Tarihi", "Start Date", "Startdatum", "Date de début", "Fecha de inicio", "Дата начала");
        phrase("E-posta / Hesap", "Account / Email", "Konto / E-Mail", "Compte / E-mail", "Cuenta / Correo", "Аккаунт / Email");
        phrase("Departman", "Department", "Abteilung", "Département", "Departamento", "Отдел");
        phrase("Lisans Koltuk", "License Seats", "Lizenzplätze", "Sièges de licence", "Asientos de licencia", "Места лицензий");

        // Currency names
        phrase("Türk Lirası", "Turkish Lira", "Türkische Lira", "Livre Turque", "Lira Turca", "Турецкая лира");
        phrase("ABD Doları", "US Dollar", "US-Dollar", "Dollar Américain", "Dólar Estadounidense", "Доллар США");
        phrase("Euro", "Euro", "Euro", "Euro", "Euro", "Евро");
        phrase("İngiliz Sterlini", "British Pound", "Britisches Pfund", "Livre Sterling", "Libra Esterlina", "Фунт стерлингов");
        phrase("İsviçre Frangı", "Swiss Franc", "Schweizer Franken", "Franc Suisse", "Franco Suizo", "Швейцарский франк");
        phrase("Kanada Doları", "Canadian Dollar", "Kanadischer Dollar", "Dollar Canadien", "Dólar Canadiense", "Канадский доллар");
        phrase("Avustralya Doları", "Australian Dollar", "Australischer Dollar", "Dollar Australien", "Dólar Australiano", "Австралийский доллар");
        phrase("Japon Yeni", "Japanese Yen", "Japanischer Yen", "Yen Japonais", "Yen Japonés", "Японская иена");
        phrase("Çin Yuanı", "Chinese Yuan", "Chinesischer Yuan", "Yuan Chinois", "Yuan Chino", "Китайский юань");
        phrase("Suudi Arabistan Riyali", "Saudi Riyal", "Saudi-Riyal", "Riyal Saoudien", "Riyal Saudí", "Саудовский риял");
        phrase("İsveç Kronu", "Swedish Krona", "Schwedische Krone", "Couronne Suédoise", "Corona Sueca", "Шведская крона");
        phrase("Rus Rublesi", "Russian Ruble", "Russischer Rubel", "Rouble Russe", "Rublo Ruso", "Российский рубль");

        // TCMB Provider
        phrase("TCMB Canlı Kur", "TCMB Live Rates", "TCMB Live-Kurse", "Taux TCMB en Direct", "Tasas TCMB en Vivo", "Живой курс TCMB");
        phrase("TCMB Önbellek", "TCMB Cached Rates", "TCMB Zwischenspeicher", "Taux TCMB en Cache", "Tasas TCMB en Caché", "Кэш курсов TCMB");
        phrase("Çevrimdışı / Sabit Kur", "Offline / Fixed Rates", "Offline / Feste Kurse", "Hors ligne / Taux Fixes", "Sin conexión / Tasas Fijas", "Офлайн / Фикс. курс");
    }

    private static void registerTokens() {
        token("Monthly total across", "Monatliche Summe über", "Total mensuel sur", "Total mensual en", "Сумма в месяц по");
        token("active subscriptions", "aktive Abonnements", "abonnements actifs", "suscripciones activas", "активным подпискам");
        token("Annual Projection:", "Jahresprognose:", "Projection annuelle :", "Proyección anual:", "Годовой прогноз:");
        token("Remaining", "Verbleibend", "Restant", "Restante", "Остаток");
        token("Over!", "Überschritten!", "Dépassé !", "¡Excedido!", "Превышение!");
        token("Usage:", "Nutzung:", "Utilisation :", "Uso:", "Использование:");
        token("Active /", "Aktiv /", "Actifs /", "Activos /", "Активно /");
        token("Records", "Einträge", "Enregistrements", "Registros", "Записей");
        token("FX Exposure:", "Währungsrisiko:", "Risque FX :", "Exposición FX:", "Валютный риск:");
        token("Foreign Currency", "Fremdwährung", "Devise étrangère", "Moneda extranjera", "Иностранная валюта");
        token("days left", "Tage übrig", "jours restants", "días restantes", "дн. осталось");
        token("Days Left", "Tage übrig", "Jours restants", "Días restantes", "дн. осталось");
        token("Upcoming", "Anstehend", "À venir", "Próximos", "Предстоящие");
        token("No Upcoming Bills", "Keine Zahlungen", "Aucun paiement proche", "Sin cobros próximos", "Нет ближайших платежей");
        token("Cancel Plan", "Kündigungsplan", "Plan résiliation", "Plan cancelación", "План отмены");
        token("Corporate Budget Limit", "Unternehmensbudget-Limit", "Limite budgétaire", "Límite de presupuesto", "Лимит бюджета");
        token("Workspace: ", "Arbeitsbereich: ", "Espace : ", "Espacio: ", "Рабочая область: ");
        token("Total Seats:", "Gesamtplätze:", "Sièges totaux :", "Asientos totales:", "Всего мест:");
        token("Used:", "Genutzt:", "Utilisés :", "Usados:", "Занято:");
        token("Utilization", "Auslastung", "Utilisation", "Ocupación", "Загрузка");
        token("Available:", "Frei:", "Disponibles :", "Disponibles:", "Свободно:");
        token("Seats", "Plätze", "Sièges", "Asientos", "Мест");
        token("Cost per Seat:", "Kosten pro Platz:", "Coût par siège :", "Costo por asiento:", "Цена за место:");
        token("Estimated Annual Spend:", "Geschätzte Jahreskosten:", "Dépense annuelle estimée :", "Gasto anual estimado:", "Прогноз за год:");
        token("Switching all monthly subscriptions to annual could save", "Ein Wechsel aller Monatsabos auf Jahresabos spart", "Passer tous les abonnements mensuels à l'annuel permet d'économiser", "Cambiar todas las suscripciones mensuales a anuales ahorraría", "Перевод всех месячных подписок на годовые сэкономит");
        token("Current Annual Cost:", "Aktuelle Jahreskosten:", "Coût annuel actuel :", "Costo anual actual:", "Текущая цена за год:");
        token("Discounted Annual Plan:", "Rabattierter Jahresplan:", "Forfait annuel remisé :", "Plan anual con descuento:", "Годовой план со скидкой:");
    }

    public static String getLanguageCode() {
        String code = AppConfigManager.getInstance().getLanguageCode();
        return code == null ? "tr" : code.toLowerCase(Locale.ROOT);
    }

    public static boolean isTurkish() {
        return "tr".equalsIgnoreCase(getLanguageCode());
    }

    /**
     * Türkçe dışındaki tüm uluslararası dillerde (en, de, fr, es, ru) true döner.
     */
    public static boolean isEnglish() {
        return !isTurkish();
    }

    public static Locale getLocale() {
        return switch (getLanguageCode()) {
            case "en" -> Locale.US;
            case "de" -> Locale.GERMANY;
            case "fr" -> Locale.FRANCE;
            case "es" -> new Locale("es", "ES");
            case "ru" -> new Locale("ru", "RU");
            default -> new Locale("tr", "TR");
        };
    }

    public static String getLanguageBadgeLabel() {
        return switch (getLanguageCode()) {
            case "en" -> "EN • English";
            case "de" -> "DE • Deutsch";
            case "fr" -> "FR • Français";
            case "es" -> "ES • Español";
            case "ru" -> "RU • Русский";
            default -> "TR • Türkçe";
        };
    }

    public static String t(String keyOrTr, String fallbackOrEn) {
        String lang = getLanguageCode();
        if (TR.containsKey(keyOrTr)) {
            return switch (lang) {
                case "en" -> EN.getOrDefault(keyOrTr, fallbackOrEn);
                case "de" -> DE.getOrDefault(keyOrTr, EN.getOrDefault(keyOrTr, fallbackOrEn));
                case "fr" -> FR.getOrDefault(keyOrTr, EN.getOrDefault(keyOrTr, fallbackOrEn));
                case "es" -> ES.getOrDefault(keyOrTr, EN.getOrDefault(keyOrTr, fallbackOrEn));
                case "ru" -> RU.getOrDefault(keyOrTr, EN.getOrDefault(keyOrTr, fallbackOrEn));
                default -> TR.getOrDefault(keyOrTr, fallbackOrEn);
            };
        }
        return trEn(keyOrTr, fallbackOrEn);
    }

    public static String trEn(String trText, String enText) {
        String lang = getLanguageCode();
        if ("tr".equals(lang)) {
            return trText;
        }
        if ("en".equals(lang)) {
            return enText;
        }
        Map<String, String> dict = switch (lang) {
            case "de" -> PHRASE_DE;
            case "fr" -> PHRASE_FR;
            case "es" -> PHRASE_ES;
            case "ru" -> PHRASE_RU;
            default -> null;
        };
        if (dict != null) {
            String exact = dict.get(enText);
            if (exact == null) {
                exact = dict.get(trText);
            }
            if (exact != null) {
                return exact;
            }
            // Dynamic token translation fallback on top of enText
            Map<String, String> tokens = switch (lang) {
                case "de" -> TOKEN_DE;
                case "fr" -> TOKEN_FR;
                case "es" -> TOKEN_ES;
                case "ru" -> TOKEN_RU;
                default -> Map.of();
            };
            String translated = enText;
            for (Map.Entry<String, String> entry : tokens.entrySet()) {
                if (translated.contains(entry.getKey())) {
                    translated = translated.replace(entry.getKey(), entry.getValue());
                }
            }
            return translated;
        }
        return enText;
    }

    public static String formatDate(LocalDate date) {
        if (date == null) {
            return "-";
        }
        DateTimeFormatter fmt = "en".equals(getLanguageCode())
                ? DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.US)
                : DateTimeFormatter.ofPattern("dd.MM.yyyy", getLocale());
        return date.format(fmt);
    }

    public static String formatAmount(BigDecimal amount, String symbol) {
        if (amount == null) {
            return "0.00 " + symbol;
        }
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(getLocale());
        DecimalFormat df = new DecimalFormat("#,##0.00", symbols);
        return df.format(amount) + " " + symbol;
    }

    public static String formatCurrency(double amount, String symbol) {
        return formatAmount(BigDecimal.valueOf(amount), symbol);
    }
}
