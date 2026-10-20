package com.subguard.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.subguard.service.LegalContractService.ContractDocument;
import com.subguard.util.I18n;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Sözleşme metinlerini (Kullanım Koşulları, Gizlilik Politikası, Kurumsal Koşullar)
 * tam boy, rahat okunabilir bir JavaFX modal belge görünümünde açan diyalog.
 */
public class ContractViewerDialog extends JDialog {

    public static void showFx(javafx.stage.Window owner,
                              ContractDocument document,
                              String acceptedInfoBadge) {
        showFx(owner, document, acceptedInfoBadge, null);
    }

    public static void showFx(javafx.stage.Window owner,
                              ContractDocument document,
                              String acceptedInfoBadge,
                              Runnable onAcceptCallback) {
        Stage stage = new Stage();
        if (owner != null) {
            stage.initOwner(owner);
        }
        stage.initModality(Modality.APPLICATION_MODAL);
        stage.setTitle("SubLoom — " + document.title());
        stage.setMinWidth(680);
        stage.setMinHeight(500);

        BorderPane root = new BorderPane();
        root.setPadding(new Insets(20, 24, 20, 24));

        // Üst Başlık Kartı
        HBox headerCard = new HBox(14);
        headerCard.getStyleClass().add("sg-card");
        headerCard.setPadding(new Insets(16, 20, 16, 20));
        headerCard.setAlignment(Pos.CENTER_LEFT);

        VBox titleBox = new VBox(4);
        Label lblTitle = new Label(document.title());
        lblTitle.getStyleClass().add("sg-title-md");

        Label lblSub = new Label(document.shortSummary() + "  •  "
                + I18n.trEn("Sürüm: ", "Version: ") + document.version());
        lblSub.getStyleClass().add("sg-muted");
        titleBox.getChildren().addAll(lblTitle, lblSub);
        HBox.setHgrow(titleBox, Priority.ALWAYS);
        headerCard.getChildren().add(titleBox);

        String badgeText = acceptedInfoBadge != null && !acceptedInfoBadge.isBlank()
                ? acceptedInfoBadge
                : (document.mandatory() ? I18n.trEn("Zorunlu Sözleşme", "Mandatory") : I18n.trEn("İsteğe Bağlı", "Optional"));
        Label badge = new Label(badgeText);
        badge.getStyleClass().add(document.mandatory() ? "pill-badge-primary" : "pill-badge-success");
        headerCard.getChildren().add(badge);

        // Belge Metin Alanı
        TextArea textArea = new TextArea(document.fullText());
        textArea.setEditable(false);
        textArea.setWrapText(true);
        textArea.setStyle("-fx-font-family: 'Segoe UI', sans-serif; -fx-font-size: 13px;");
        VBox.setVgrow(textArea, Priority.ALWAYS);

        VBox centerWrap = new VBox(14, headerCard, textArea);
        centerWrap.setPadding(new Insets(0, 0, 14, 0));

        // Alt Bar
        HBox bottom = new HBox(12);
        bottom.setAlignment(Pos.CENTER_LEFT);
        Label lblNote = new Label(I18n.trEn(
                "Bilgi: Sözleşme sürümü ve onay zaman damgası yerel veritabanında saklanır.",
                "Info: Contract version and acceptance timestamp are stored in your local database."
        ));
        lblNote.getStyleClass().add("sg-muted");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button btnClose = new Button(I18n.trEn("Okudum ve Kapat", "Read & Close"));
        btnClose.getStyleClass().add("btn-primary");
        FxAnimations.attachButtonMicroInteraction(btnClose);
        btnClose.setOnAction(e -> {
            stage.close();
            if (onAcceptCallback != null) {
                onAcceptCallback.run();
            }
        });

        bottom.getChildren().addAll(lblNote, spacer, btnClose);

        root.setCenter(centerWrap);
        root.setBottom(bottom);

        Scene scene = new Scene(root, 800, 600);
        ThemePalette.applyFxTheme(scene);
        stage.setScene(scene);
        FxAnimations.playPageTransition(root);
        stage.showAndWait();
    }

    public ContractViewerDialog(Window owner, ContractDocument document, String acceptedInfoBadge) {
        super(owner, document.title(), ModalityType.APPLICATION_MODAL);
        setLayout(new BorderLayout(0, 12));
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(ThemePalette.bgBase());
        root.setBorder(new EmptyBorder(18, 22, 18, 22));

        JPanel headerCard = new JPanel(new BorderLayout(12, 4));
        ThemePalette.styleCard(headerCard, 14, 14, 18, 14, 18);

        JPanel titleBox = new JPanel(new GridLayout(2, 1, 0, 2));
        titleBox.setOpaque(false);
        JLabel lblTitle = new JLabel(document.title());
        lblTitle.setFont(lblTitle.getFont().deriveFont(Font.BOLD, 16f));
        lblTitle.setForeground(ThemePalette.textPrimary());

        JLabel lblSub = new JLabel(document.shortSummary() + "  •  "
                + I18n.trEn("Sürüm: ", "Version: ") + document.version());
        lblSub.setFont(lblSub.getFont().deriveFont(Font.PLAIN, 12f));
        lblSub.setForeground(ThemePalette.textMuted());

        titleBox.add(lblTitle);
        titleBox.add(lblSub);
        headerCard.add(titleBox, BorderLayout.CENTER);

        if (acceptedInfoBadge != null && !acceptedInfoBadge.isBlank()) {
            JLabel badge = new JLabel(acceptedInfoBadge, SwingConstants.CENTER);
            badge.setFont(badge.getFont().deriveFont(Font.BOLD, 11.5f));
            badge.setForeground(ThemePalette.success());
            ThemePalette.styleTintedBox(badge, 999, ThemePalette.success(), 6, 12, 6, 12);
            headerCard.add(badge, BorderLayout.EAST);
        }

        JTextArea textArea = new JTextArea(document.fullText());
        textArea.setEditable(false);
        textArea.setLineWrap(true);
        textArea.setWrapStyleWord(true);
        textArea.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        textArea.setBackground(ThemePalette.bgCard());
        textArea.setForeground(ThemePalette.textPrimary());
        textArea.setBorder(new EmptyBorder(16, 18, 16, 18));
        textArea.setCaretPosition(0);

        JScrollPane scrollPane = new JScrollPane(textArea);
        scrollPane.getViewport().setBackground(ThemePalette.bgCard());
        ThemePalette.styleCard(scrollPane, 14, 2, 2, 2, 2);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        JLabel lblNote = new JLabel(I18n.trEn(
                "Bilgi: Sözleşme sürümü ve onay zaman damgası yerel veritabanında saklanır.",
                "Info: Contract version and acceptance timestamp are stored in your local database."
        ));
        lblNote.setFont(lblNote.getFont().deriveFont(Font.PLAIN, 11.5f));
        lblNote.setForeground(ThemePalette.textMuted());

        JButton btnClose = new JButton(I18n.trEn("Okudum, Kapat", "Done Reading"));
        btnClose.putClientProperty(FlatClientProperties.STYLE, "arc: 10; buttonType: default; margin: 7,18,7,18");
        btnClose.setFont(btnClose.getFont().deriveFont(Font.BOLD, 12.5f));
        btnClose.addActionListener(e -> dispose());

        bottom.add(lblNote, BorderLayout.WEST);
        bottom.add(btnClose, BorderLayout.EAST);

        root.add(headerCard, BorderLayout.NORTH);
        root.add(scrollPane, BorderLayout.CENTER);
        root.add(bottom, BorderLayout.SOUTH);

        setContentPane(root);
        setSize(780, 580);
        setMinimumSize(new Dimension(640, 460));
        setLocationRelativeTo(owner);
    }

    public ContractViewerDialog(Window owner, ContractDocument document, Runnable onAcceptCallback) {
        this(owner, document, document.mandatory()
                ? I18n.trEn("Zorunlu Sözleşme", "Mandatory")
                : I18n.trEn("İsteğe Bağlı", "Optional"));
        if (onAcceptCallback != null) {
            addWindowListener(new java.awt.event.WindowAdapter() {
                @Override
                public void windowClosed(java.awt.event.WindowEvent e) {
                    onAcceptCallback.run();
                }
            });
        }
    }
}
