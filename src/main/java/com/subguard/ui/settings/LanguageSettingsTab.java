package com.subguard.ui.settings;

import com.subguard.util.I18n;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * Ayarlar Sekmesi 2: Dil Tercihleri (6 Dil — Zengin Kart Izgarası).
 */
public final class LanguageSettingsTab {

    private LanguageSettingsTab() {
    }

    public static Node build(Consumer<String> onChangeLanguage) {
        VBox card = SettingsTabHelper.createCardContainer(
                I18n.trEn("Dil Tercihleri", "Language Preferences"),
                I18n.trEn("Uygulama arayüz dilini değiştirin. Para biriminiz dil seçiminden bağımsız olarak korunur.",
                        "Change the interface language. Your currency remains independent of language.")
        );

        ToggleGroup group = new ToggleGroup();
        String currentCode = I18n.getLanguageCode();

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(12);
        ColumnConstraints col1 = new ColumnConstraints();
        col1.setPercentWidth(50);
        col1.setHgrow(Priority.ALWAYS);
        ColumnConstraints col2 = new ColumnConstraints();
        col2.setPercentWidth(50);
        col2.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(col1, col2);

        int idx = 0;
        for (I18n.LanguageOption opt : I18n.SUPPORTED_LANGUAGES) {
            boolean selected = opt.code().equalsIgnoreCase(currentCode);
            VBox langCard = createLanguageOptionCard(opt, group, selected, onChangeLanguage);
            grid.add(langCard, idx % 2, idx / 2);
            idx++;
        }

        ScrollPane scroll = new ScrollPane(grid);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        card.getChildren().add(scroll);
        return card;
    }

    private static VBox createLanguageOptionCard(I18n.LanguageOption opt,
                                                 ToggleGroup group,
                                                 boolean selected,
                                                 Consumer<String> onChangeLanguage) {
        VBox itemCard = new VBox(8);
        itemCard.getStyleClass().add(selected ? "account-card-selected" : "account-card");
        itemCard.setPadding(new Insets(14, 16, 14, 16));
        itemCard.setMaxWidth(Double.MAX_VALUE);

        HBox topRow = new HBox(10);
        topRow.setAlignment(Pos.CENTER_LEFT);

        RadioButton rb = new RadioButton();
        rb.setToggleGroup(group);
        rb.setSelected(selected);

        Label codeBadge = new Label(opt.code().toUpperCase(Locale.ROOT));
        codeBadge.getStyleClass().add(selected ? "badge-primary" : "badge-info");
        codeBadge.setMinWidth(Region.USE_PREF_SIZE);

        Label titleLbl = new Label(opt.nativeName());
        titleLbl.setStyle("-fx-font-weight: 800; -fx-font-size: 13.5px;");
        titleLbl.setWrapText(true);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        topRow.getChildren().addAll(rb, codeBadge, titleLbl, spacer);
        if (selected) {
            Label activeBadge = new Label(I18n.trEn("✓ Aktif", "✓ Active"));
            activeBadge.getStyleClass().add("badge-success");
            activeBadge.setMinWidth(Region.USE_PREF_SIZE);
            topRow.getChildren().add(activeBadge);
        }

        Label subLbl = new Label(I18n.getLocalizedSubtitle(opt));
        subLbl.getStyleClass().add("card-metric-sub");
        subLbl.setWrapText(true);

        itemCard.getChildren().addAll(topRow, subLbl);

        Runnable triggerSelect = () -> {
            if (!opt.code().equalsIgnoreCase(I18n.getLanguageCode())) {
                rb.setSelected(true);
                onChangeLanguage.accept(opt.code());
            }
        };
        rb.setOnAction(e -> triggerSelect.run());
        itemCard.setOnMouseClicked(e -> triggerSelect.run());
        return itemCard;
    }
}
