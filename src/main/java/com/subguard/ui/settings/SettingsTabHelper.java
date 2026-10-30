package com.subguard.ui.settings;

import com.subguard.ui.ThemePalette;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/**
 * Ayarlar sekmeleri (Settings Tabs) için ortak kart konteyneri ve tema/dil radyo düğmesi
 * oluşturucu yardımcı sınıf.
 */
public final class SettingsTabHelper {

    private SettingsTabHelper() {
    }

    public static VBox createCardContainer(String title, String subtitle) {
        VBox card = new VBox(14);
        card.getStyleClass().add("surface-card");
        card.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        VBox header = new VBox(4);
        Label lblT = new Label(title);
        lblT.getStyleClass().add("section-title");
        lblT.setStyle("-fx-font-size: 16px;");
        Label lblS = new Label(subtitle);
        lblS.getStyleClass().add("page-subtitle");
        lblS.setWrapText(true);
        header.getChildren().addAll(lblT, lblS);

        card.getChildren().add(header);
        return card;
    }

    public static RadioButton createStyledRadio(String title, String subtitle, ToggleGroup group, boolean selected) {
        RadioButton rb = new RadioButton(title + "\n" + subtitle);
        rb.setToggleGroup(group);
        rb.setSelected(selected);
        rb.setWrapText(true);
        rb.setMaxWidth(Double.MAX_VALUE);
        rb.getStyleClass().add(selected ? "account-card-selected" : "elevated-card");
        rb.setStyle("-fx-font-weight: 700; -fx-font-size: 13px; -fx-cursor: hand;");
        return rb;
    }

    public static RadioButton createStyledThemeRadio(String title,
                                                     String subtitle,
                                                     ToggleGroup group,
                                                     boolean selected,
                                                     ThemePalette.ThemePreset preset) {
        RadioButton rb = createStyledRadio(title, subtitle, group, selected);
        if (preset != null) {
            Circle cBg = new Circle(7, preset.getBgBaseColor());
            cBg.setStroke(Color.rgb(148, 163, 184, 0.55));
            cBg.setStrokeWidth(1.0);
            Circle cCard = new Circle(7, preset.getBgCardColor());
            cCard.setStroke(Color.rgb(148, 163, 184, 0.55));
            cCard.setStrokeWidth(1.0);
            Circle cAccent = new Circle(7, preset.getPrimaryColor());
            cAccent.setStroke(Color.rgb(148, 163, 184, 0.55));
            cAccent.setStrokeWidth(1.0);
            HBox swatches = new HBox(4, cBg, cCard, cAccent);
            swatches.setAlignment(Pos.CENTER_LEFT);
            swatches.setPadding(new Insets(0, 6, 0, 2));
            rb.setGraphic(swatches);
            rb.setGraphicTextGap(8);
        }
        return rb;
    }

    public static HBox makeInfoRow(String key, String val) {
        HBox row = new HBox(8);
        Label k = new Label(key);
        k.setStyle("-fx-font-weight: 700; -fx-min-width: 120px;");
        Label v = new Label(val);
        v.getStyleClass().add("card-metric-sub");
        row.getChildren().addAll(k, v);
        return row;
    }
}
