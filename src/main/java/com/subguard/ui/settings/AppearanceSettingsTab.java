package com.subguard.ui.settings;

import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.ui.ThemePalette;
import com.subguard.util.I18n;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

/**
 * Ayarlar Sekmesi 1: Görünüm ve Tema (3 Karanlık, 3 Aydınlık ve Windows Sistem Teması).
 */
public final class AppearanceSettingsTab {

    private AppearanceSettingsTab() {
    }

    public static Node build(Consumer<String> onApplyThemeMode) {
        VBox card = SettingsTabHelper.createCardContainer(
                I18n.trEn("Görünüm ve Tema", "Appearance & Theme"),
                I18n.trEn("SubLoom renk paletini seçin. Değişiklik tüm ekranlara anında uygulanır.",
                        "Select the SubLoom color theme. Changes apply immediately across all screens.")
        );

        String currentMode = AppConfigManager.getInstance().getThemeMode();
        ToggleGroup group = new ToggleGroup();

        Label lblDarkGroup = new Label(I18n.trEn("KARANLIK TEMALAR", "DARK THEMES"));
        lblDarkGroup.getStyleClass().add("sidebar-section-label");

        RadioButton rbDark = SettingsTabHelper.createStyledThemeRadio(
                I18n.trEn("Karanlık Tema (Midnight Slate)", "Dark Theme (Midnight Slate)"),
                I18n.trEn("Derin gece mavisi yüzeyler ve yüksek kontrastlı metinler", "Deep midnight slate surfaces and high-contrast typography"),
                group, "DARK".equalsIgnoreCase(currentMode), ThemePalette.ThemePreset.DARK);

        RadioButton rbDarkObsidian = SettingsTabHelper.createStyledThemeRadio(
                I18n.trEn("Karanlık Tema — Obsidyen Karbon (OLED)", "Dark Theme — Obsidian Carbon (OLED)"),
                I18n.trEn("Saf siyaha yakın karbon yüzeyler ve canlı mor-eflatun vurgular", "True-black carbon surfaces with vibrant violet accents"),
                group, "DARK_OBSIDIAN".equalsIgnoreCase(currentMode), ThemePalette.ThemePreset.DARK_OBSIDIAN);

        RadioButton rbDarkEmerald = SettingsTabHelper.createStyledThemeRadio(
                I18n.trEn("Karanlık Tema — Zümrüt Gece (Emerald Night)", "Dark Theme — Emerald Night (Nordic Pine)"),
                I18n.trEn("Derin çam yeşili yüzeyler ve finansal zümrüt-turkuaz vurgular", "Deep pine-teal surfaces with financial emerald & cyan accents"),
                group, "DARK_EMERALD".equalsIgnoreCase(currentMode), ThemePalette.ThemePreset.DARK_EMERALD);

        Label lblLightGroup = new Label(I18n.trEn("AYDINLIK TEMALAR", "LIGHT THEMES"));
        lblLightGroup.getStyleClass().add("sidebar-section-label");

        RadioButton rbLight = SettingsTabHelper.createStyledThemeRadio(
                I18n.trEn("Açık Tema (Crisp Daylight Slate)", "Light Theme (Crisp Daylight Slate)"),
                I18n.trEn("Ferah gün ışığı görünümü ve net kart sınırları", "Crisp daylight surfaces and clean borders"),
                group, "LIGHT".equalsIgnoreCase(currentMode), ThemePalette.ThemePreset.LIGHT);

        RadioButton rbLightWarm = SettingsTabHelper.createStyledThemeRadio(
                I18n.trEn("Açık Tema — Sıcak Fildişi (Warm Ivory)", "Light Theme — Warm Ivory (Paper & Amber)"),
                I18n.trEn("Göz yormayan sıcak kağıt/krem tonları ve kehribar-bakır vurgular", "Eye-friendly warm paper surfaces with terracotta & amber accents"),
                group, "LIGHT_WARM".equalsIgnoreCase(currentMode), ThemePalette.ThemePreset.LIGHT_WARM);

        RadioButton rbLightNordic = SettingsTabHelper.createStyledThemeRadio(
                I18n.trEn("Açık Tema — Kuzey Buzulu (Nordic Breeze)", "Light Theme — Nordic Breeze (Glacier & Ocean)"),
                I18n.trEn("Serin buzul mavisi yüzeyler ve okyanus mavisi kurumsal vurgular", "Cool glacier-blue surfaces with corporate ocean-blue accents"),
                group, "LIGHT_NORDIC".equalsIgnoreCase(currentMode), ThemePalette.ThemePreset.LIGHT_NORDIC);

        Label lblSystemGroup = new Label(I18n.trEn("OTOMATİK", "AUTOMATIC"));
        lblSystemGroup.getStyleClass().add("sidebar-section-label");

        RadioButton rbSystem = SettingsTabHelper.createStyledRadio(
                I18n.trEn("Sistem Temasını İzle (Windows Ayarı)", "Follow System Theme (OS Setting)"),
                I18n.trEn("İşletim sistemi görünüm tercihine göre otomatik geçiş yapar", "Automatically matches your operating system theme"),
                group, "SYSTEM".equalsIgnoreCase(currentMode));

        rbDark.setOnAction(e -> onApplyThemeMode.accept("DARK"));
        rbDarkObsidian.setOnAction(e -> onApplyThemeMode.accept("DARK_OBSIDIAN"));
        rbDarkEmerald.setOnAction(e -> onApplyThemeMode.accept("DARK_EMERALD"));
        rbLight.setOnAction(e -> onApplyThemeMode.accept("LIGHT"));
        rbLightWarm.setOnAction(e -> onApplyThemeMode.accept("LIGHT_WARM"));
        rbLightNordic.setOnAction(e -> onApplyThemeMode.accept("LIGHT_NORDIC"));
        rbSystem.setOnAction(e -> onApplyThemeMode.accept("SYSTEM"));

        VBox options = new VBox(8,
                lblDarkGroup, rbDark, rbDarkObsidian, rbDarkEmerald,
                lblLightGroup, rbLight, rbLightWarm, rbLightNordic,
                lblSystemGroup, rbSystem
        );
        card.getChildren().add(options);
        return card;
    }
}
