package com.subguard.ui;

import com.subguard.model.FinancialRecord;
import com.subguard.util.I18n;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Ctrl+K ile açılan, yalnızca klavye kısayol kombinasyonlarını gösteren
 * sadeleştirilmiş Hızlı Kısayol & Komut Penceresi (Command Palette).
 */
public class CommandPaletteDialog {

    public record CommandItem(
            String title,
            String subtitle,
            String badge,
            Node icon,
            Runnable action
    ) {}

    private final Stage dialog;
    private final List<CommandItem> allItems = new ArrayList<>();
    private final ObservableList<CommandItem> filteredItems = FXCollections.observableArrayList();

    public static void showFx(Stage owner,
                              List<CommandItem> quickActions,
                              List<FinancialRecord> ignoredRecords,
                              Consumer<FinancialRecord> ignoredConsumer) {
        new CommandPaletteDialog(owner, quickActions, ignoredRecords, ignoredConsumer).show();
    }

    public CommandPaletteDialog(Stage owner,
                                List<CommandItem> quickActions,
                                List<FinancialRecord> ignoredRecords,
                                Consumer<FinancialRecord> ignoredConsumer) {
        dialog = new Stage(StageStyle.TRANSPARENT);
        if (owner != null) {
            dialog.initOwner(owner);
        }
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.setTitle(I18n.trEn("Klavye Kısayolları (Ctrl+K)", "Keyboard Shortcuts (Ctrl+K)"));

        if (quickActions != null) {
            allItems.addAll(quickActions);
        }
        filteredItems.setAll(allItems);

        VBox root = new VBox(12);
        root.setPadding(new Insets(18));
        root.setPrefWidth(560);
        root.setPrefHeight(360);
        root.getStyleClass().add("elevated-card");

        // Üst Başlık ve Kapat Butonu
        HBox topHeader = new HBox(10);
        topHeader.setAlignment(Pos.CENTER_LEFT);

        Label lblHeaderTitle = new Label(I18n.trEn("⌘ Hızlı Klavye Kısayolları", "⌘ Quick Keyboard Shortcuts"));
        lblHeaderTitle.getStyleClass().add("section-title");
        lblHeaderTitle.setStyle("-fx-font-size: 14px; -fx-font-weight: 800;");

        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);

        Button btnCloseTop = new Button(I18n.trEn("✕ Kapat", "✕ Close"));
        btnCloseTop.getStyleClass().add("btn-secondary");
        btnCloseTop.setMinWidth(Region.USE_PREF_SIZE);
        btnCloseTop.setStyle("-fx-font-size: 11.5px; -fx-padding: 4 12 4 12;");
        btnCloseTop.setOnAction(e -> dialog.close());

        topHeader.getChildren().addAll(lblHeaderTitle, headerSpacer, btnCloseTop);

        // Arama Çubuğu
        HBox searchBar = new HBox(10);
        searchBar.setAlignment(Pos.CENTER_LEFT);
        searchBar.setPadding(new Insets(4, 8, 4, 8));

        TextField searchField = new TextField();
        searchField.setPromptText(I18n.trEn("Kısayol ara (örn: Ctrl+N, Ctrl+F, Delete)...", "Filter shortcuts (e.g. Ctrl+N, Ctrl+F, Delete)..."));
        HBox.setHgrow(searchField, Priority.ALWAYS);
        searchBar.getChildren().add(searchField);

        ListView<CommandItem> listView = new ListView<>(filteredItems);
        VBox.setVgrow(listView, Priority.ALWAYS);

        listView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(CommandItem item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                HBox row = new HBox(12);
                row.setAlignment(Pos.CENTER_LEFT);
                row.setPadding(new Insets(8, 10, 8, 10));

                if (item.icon() != null) {
                    row.getChildren().add(item.icon());
                }

                VBox texts = new VBox(2);
                HBox.setHgrow(texts, Priority.ALWAYS);
                Label title = new Label(item.title());
                title.setStyle("-fx-font-size: 13px; -fx-font-weight: 700;");
                title.setWrapText(true);
                Label sub = new Label(item.subtitle());
                sub.getStyleClass().add("card-metric-sub");
                sub.setWrapText(true);
                texts.getChildren().addAll(title, sub);

                Label badge = new Label(item.badge());
                badge.getStyleClass().add("badge-info");
                badge.setMinWidth(Region.USE_PREF_SIZE);

                row.getChildren().addAll(texts, badge);
                setGraphic(row);
            }
        });

        if (!filteredItems.isEmpty()) {
            listView.getSelectionModel().selectFirst();
        }

        searchField.textProperty().addListener((obs, oldVal, newVal) -> {
            String q = newVal == null ? "" : newVal.trim().toLowerCase(Locale.ROOT);
            if (q.isEmpty()) {
                filteredItems.setAll(allItems);
            } else {
                filteredItems.setAll(allItems.stream()
                        .filter(item -> item.title().toLowerCase(Locale.ROOT).contains(q)
                                || item.subtitle().toLowerCase(Locale.ROOT).contains(q)
                                || item.badge().toLowerCase(Locale.ROOT).contains(q))
                        .toList());
            }
            if (!filteredItems.isEmpty()) {
                listView.getSelectionModel().selectFirst();
            }
        });

        Runnable executeSelected = () -> {
            CommandItem selected = listView.getSelectionModel().getSelectedItem();
            if (selected != null) {
                dialog.close();
                if (selected.action() != null) {
                    selected.action().run();
                }
            }
        };

        searchField.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.DOWN) {
                int idx = listView.getSelectionModel().getSelectedIndex();
                if (idx < filteredItems.size() - 1) {
                    listView.getSelectionModel().select(idx + 1);
                    listView.scrollTo(idx + 1);
                }
                e.consume();
            } else if (e.getCode() == KeyCode.UP) {
                int idx = listView.getSelectionModel().getSelectedIndex();
                if (idx > 0) {
                    listView.getSelectionModel().select(idx - 1);
                    listView.scrollTo(idx - 1);
                }
                e.consume();
            } else if (e.getCode() == KeyCode.ENTER) {
                executeSelected.run();
                e.consume();
            } else if (e.getCode() == KeyCode.ESCAPE) {
                dialog.close();
                e.consume();
            }
        });

        listView.setOnMouseClicked(e -> {
            if (e.getClickCount() >= 1 && listView.getSelectionModel().getSelectedItem() != null) {
                executeSelected.run();
            }
        });

        HBox footerRow = new HBox(10);
        footerRow.setAlignment(Pos.CENTER_LEFT);
        Label footerHint = new Label(I18n.trEn("↑↓ ile seçin • Enter ile çalıştırın • Esc veya Kapat ile çıkın",
                "↑↓ Select • Enter Execute • Esc or Close to dismiss"));
        footerHint.getStyleClass().add("card-metric-sub");
        Region footerSpacer = new Region();
        HBox.setHgrow(footerSpacer, Priority.ALWAYS);
        Button btnExecute = new Button(I18n.trEn("Seçili Kısayolu Çalıştır", "Run Selected"));
        btnExecute.getStyleClass().add("btn-primary");
        btnExecute.setMinWidth(Region.USE_PREF_SIZE);
        btnExecute.setOnAction(e -> executeSelected.run());
        footerRow.getChildren().addAll(footerHint, footerSpacer, btnExecute);

        root.getChildren().addAll(topHeader, searchBar, listView, footerRow);

        Scene scene = new Scene(root);
        ThemePalette.applyFxTheme(scene);
        scene.setFill(Color.TRANSPARENT);
        scene.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                dialog.close();
            }
        });
        dialog.setScene(scene);
        dialog.setOnShown(ev -> searchField.requestFocus());
    }

    public void show() {
        dialog.showAndWait();
    }
}
