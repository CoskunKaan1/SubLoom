package com.subguard.ui.settings;

import com.subguard.model.AgreementAcceptance;
import com.subguard.model.UserAccount;
import com.subguard.repository.AccountRepository;
import com.subguard.service.LegalContractService;
import com.subguard.service.LegalContractService.ContractDocument;
import com.subguard.ui.ContractViewerDialog;
import com.subguard.util.I18n;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Ayarlar Sekmesi 5: Sözleşmeler, Gizlilik Onayları ve Açık Kaynak Lisansları.
 */
public final class ContractsSettingsTab {

    private ContractsSettingsTab() {
    }

    public static Node build(Stage dialog, UserAccount account, AccountRepository accountRepository) {
        VBox card = SettingsTabHelper.createCardContainer(
                I18n.trEn("Sözleşmeler ve Gizlilik", "Contracts & Privacy"),
                I18n.trEn("Kabul ettiğiniz sözleşme sürümlerini inceleyin ve tam yasal metinleri görüntüleyin.",
                        "Review your accepted agreement versions and read the full legal texts.")
        );

        VBox listBox = new VBox(8);
        List<AgreementAcceptance> acceptances = accountRepository.findAcceptancesByAccount(account.getId());
        Map<String, AgreementAcceptance> mapByCode = acceptances.stream()
                .collect(Collectors.toMap(AgreementAcceptance::getContractCode, a -> a, (a, b) -> b));

        for (ContractDocument doc : LegalContractService.getContractsForAccountType(account.getAccountType())) {
            AgreementAcceptance acc = mapByCode.get(doc.code());
            HBox row = new HBox(12);
            row.getStyleClass().add("elevated-card");
            row.setAlignment(Pos.CENTER_LEFT);

            VBox info = new VBox(3);
            HBox.setHgrow(info, Priority.ALWAYS);
            Label lblT = new Label(doc.title() + " (" + doc.version() + ")");
            lblT.getStyleClass().add("section-title");
            lblT.setWrapText(true);

            String statusText;
            if (acc != null && acc.isAccepted()) {
                statusText = I18n.trEn("Onaylandı • Sürüm: ", "Accepted • Version: ")
                        + acc.getContractVersion() + " • " + acc.getAcceptedAt().replace('T', ' ');
            } else {
                statusText = doc.mandatory()
                        ? I18n.trEn("Zorunlu Sözleşme", "Mandatory Agreement")
                        : I18n.trEn("İsteğe Bağlı (Onaylanmadı)", "Optional (Not Opted In)");
            }
            Label lblS = new Label(statusText);
            lblS.getStyleClass().add("card-metric-sub");
            info.getChildren().addAll(lblT, lblS);

            Button btnRead = new Button(I18n.trEn("Metni Oku", "Read Text"));
            btnRead.getStyleClass().add("btn-secondary");
            btnRead.setMinWidth(Region.USE_PREF_SIZE);
            btnRead.setOnAction(e -> ContractViewerDialog.showFx(dialog, doc, statusText));

            row.getChildren().addAll(info, btnRead);
            listBox.getChildren().add(row);
        }

        ScrollPane scroll = new ScrollPane(listBox);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        HBox footer = new HBox(10);
        Button btnOss = new Button(I18n.trEn("Açık Kaynak Lisansları", "Open Source Licenses"));
        btnOss.getStyleClass().add("btn-secondary");
        btnOss.setOnAction(e -> showOpenSourceLicenses(dialog));
        footer.getChildren().add(btnOss);

        card.getChildren().addAll(scroll, footer);
        return card;
    }

    private static void showOpenSourceLicenses(Stage dialog) {
        ContractDocument ossDoc = new ContractDocument(
                "OPEN_SOURCE_LICENSES",
                "2026.10",
                false,
                I18n.trEn("Açık Kaynak Bileşenler ve Lisanslar", "Open Source Components & Licenses"),
                "MIT & Apache License 2.0",
                """
                SUBLOOM AÇIK KAYNAK BİLEŞEN LİSANSLARI

                1. SubLoom Core Application — MIT License
                2. OpenJFX (JavaFX UI Toolkit) — GPLv2 with Classpath Exception
                3. SQLite JDBC Driver (Xerial) — Apache License 2.0
                4. Apache PDFBox / FontBox — Apache License 2.0
                5. Google API Client & Gmail API Services — Apache License 2.0
                6. Angus Mail / Jakarta Mail — EPL 2.0 / GPLv2 with Classpath Exception
                7. JUnit 5 (Jupiter) — Eclipse Public License v2.0
                """
        );
        ContractViewerDialog.showFx(dialog, ossDoc, "MIT & Apache 2.0");
    }
}
