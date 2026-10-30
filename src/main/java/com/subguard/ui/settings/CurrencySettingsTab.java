package com.subguard.ui.settings;

import com.subguard.exception.InvalidAmountException;
import com.subguard.model.Currency;
import com.subguard.model.UserAccount;
import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.pattern.strategy.TcmbLiveExchangeRateProvider;
import com.subguard.repository.AccountRepository;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.ui.FxAnimations;
import com.subguard.ui.FxIcons;
import com.subguard.ui.ThemePalette;
import com.subguard.util.I18n;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;

/**
 * Ayarlar Sekmesi 3: TCMB Canlı Döviz Kurları, Baz Para Birimi ve Kurumsal Bütçe Limiti.
 */
public final class CurrencySettingsTab {

    private CurrencySettingsTab() {
    }

    public static Node build(Stage dialog,
                             UserAccount account,
                             AccountRepository accountRepository,
                             BudgetAnalysisService budgetService,
                             TcmbLiveExchangeRateProvider rateProvider,
                             Runnable onScheduleRebuildAfterClose) {
        VBox card = SettingsTabHelper.createCardContainer(
                account.isCompanyAccount()
                        ? I18n.trEn("TCMB Global Döviz Kurları ve Kurumsal Bütçe", "TCMB Global FX Rates & Corporate Budget")
                        : I18n.trEn("TCMB Canlı Global Döviz Kurları", "TCMB Live Global Exchange Rates"),
                I18n.trEn("Yabancı para birimindeki (USD, EUR, GBP, CHF, CAD, AUD, JPY, CNY, SAR, SEK, RUB) aboneliklerinizin TL karşılığı TCMB günlük kurları üzerinden hesaplanır.",
                        "Subscriptions in global currencies (USD, EUR, GBP, CHF, CAD, AUD, JPY, CNY, SAR, SEK, RUB) are converted to TRY using TCMB live rates.")
        );

        VBox baseCurBox = new VBox(8);
        baseCurBox.getStyleClass().add("elevated-card");
        Label lblBaseCurTitle = new Label(I18n.get("dashboard.baseCurrency") + " (" + account.getDefaultCurrency().name() + ")");
        lblBaseCurTitle.getStyleClass().add("section-title");
        Label lblBaseCurSub = new Label(I18n.trEn(
                "Finansal özetler, bütçe hesaplamaları, grafikler ve PDF raporları bu para birimi üzerinden gösterilir. Mevcut aboneliklerin kendi para birimleri değiştirilmez.",
                "Financial summaries, budget calculations, charts, and PDF reports use this base currency. Original subscription currencies are never overwritten."
        ));
        lblBaseCurSub.getStyleClass().add("page-subtitle");
        lblBaseCurSub.setWrapText(true);

        HBox baseCurRow = new HBox(10);
        baseCurRow.setAlignment(Pos.CENTER_LEFT);
        ComboBox<Currency> cmbBaseCurrency = new ComboBox<>(FXCollections.observableArrayList(Currency.values()));
        cmbBaseCurrency.setValue(account.getDefaultCurrency());
        Label lblBaseSaved = new Label();
        lblBaseSaved.getStyleClass().add("badge-success");
        lblBaseSaved.setVisible(false);

        Button btnSaveBaseCur = new Button(I18n.trEn("Baz Para Birimini Uygula", "Apply Base Currency"));
        btnSaveBaseCur.getStyleClass().add("btn-primary");
        FxAnimations.attachButtonMicroInteraction(btnSaveBaseCur);
        btnSaveBaseCur.setOnAction(e -> {
            Currency selected = cmbBaseCurrency.getValue();
            if (selected != null) {
                account.setDefaultCurrency(selected);
                accountRepository.updateAccount(account);
                budgetService.setBaseCurrency(selected);
                lblBaseCurTitle.setText(I18n.get("dashboard.baseCurrency") + " (" + selected.name() + ")");
                lblBaseSaved.setText(I18n.trEn("Güncellendi: ", "Updated: ") + selected.name());
                lblBaseSaved.setVisible(true);
                if (onScheduleRebuildAfterClose != null) {
                    onScheduleRebuildAfterClose.run();
                }
            }
        });
        baseCurRow.getChildren().addAll(cmbBaseCurrency, btnSaveBaseCur, lblBaseSaved);
        baseCurBox.getChildren().addAll(lblBaseCurTitle, lblBaseCurSub, baseCurRow);
        card.getChildren().add(baseCurBox);

        VBox fxBox = new VBox(12);
        fxBox.getStyleClass().add("elevated-card");

        HBox fxHeader = new HBox(10);
        fxHeader.setAlignment(Pos.CENTER_LEFT);
        Label lblProvider = new Label(rateProvider.getProviderName());
        lblProvider.getStyleClass().add("section-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label lblStatus = new Label("");
        lblStatus.getStyleClass().add("card-metric-sub");

        Map<Currency, Label> rateValueLabels = new EnumMap<>(Currency.class);
        GridPane ratesGrid = new GridPane();
        ratesGrid.setHgap(10);
        ratesGrid.setVgap(10);

        for (int c = 0; c < 3; c++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(33.33);
            cc.setHgrow(Priority.ALWAYS);
            ratesGrid.getColumnConstraints().add(cc);
        }

        int idx = 0;
        for (Currency cur : Currency.values()) {
            if (cur == Currency.TRY) continue;
            Label valLbl = new Label();
            rateValueLabels.put(cur, valLbl);
            VBox mini = createRateMiniCard(
                    cur.name() + " (" + cur.getSymbol() + ") • " + cur.getDescription(),
                    valLbl
            );
            ratesGrid.add(mini, idx % 3, idx / 3);
            idx++;
        }

        Runnable refreshRateLabels = () -> {
            for (Map.Entry<Currency, Label> entry : rateValueLabels.entrySet()) {
                Currency c = entry.getKey();
                BigDecimal r = rateProvider.getRateToTRY(c);
                String fmt = r.compareTo(BigDecimal.ONE) < 0 ? "%.4f ₺" : "%.2f ₺";
                entry.getValue().setText(String.format(fmt, r));
            }
            lblProvider.setText(rateProvider.getProviderName());
        };
        refreshRateLabels.run();

        Button btnSyncFx = new Button(I18n.trEn("TCMB'den Şimdi Güncelle", "Sync Live from TCMB"),
                FxIcons.svg(FxIcons.Refresh, 14, ThemePalette.fxPrimary()));
        btnSyncFx.getStyleClass().add("btn-secondary");
        FxAnimations.attachButtonMicroInteraction(btnSyncFx);
        btnSyncFx.setOnAction(e -> {
            btnSyncFx.setDisable(true);
            lblStatus.setText(I18n.trEn("TCMB sunucusuna bağlanılıyor...", "Connecting to TCMB..."));
            com.subguard.util.AppExecutors.network().submit(() -> {
                boolean ok = rateProvider.refreshRatesFromTcmb();
                Platform.runLater(() -> {
                    btnSyncFx.setDisable(false);
                    refreshRateLabels.run();
                    budgetService.notifyExchangeRatesUpdated();
                    lblStatus.setText(ok
                            ? I18n.trEn("Günlük TCMB global kurları başarıyla güncellendi.", "Daily TCMB global rates updated successfully.")
                            : I18n.trEn("TCMB servisine ulaşılamadı, önbellekteki kurlar kullanılıyor.", "Could not reach TCMB, using cached rates."));
                });
            });
        });

        fxHeader.getChildren().addAll(lblProvider, spacer, btnSyncFx);

        ScrollPane ratesScroll = new ScrollPane(ratesGrid);
        ratesScroll.setFitToWidth(true);
        ratesScroll.setPrefViewportHeight(190);

        fxBox.getChildren().addAll(fxHeader, ratesScroll, lblStatus);
        VBox.setVgrow(fxBox, Priority.ALWAYS);
        card.getChildren().add(fxBox);

        if (account.isCompanyAccount()) {
            VBox budgetBox = new VBox(10);
            budgetBox.getStyleClass().add("elevated-card");

            String bCurCode = budgetService.getBaseCurrency().name();
            Label lblBTitle = new Label(I18n.trEn(
                    "Kurumsal Aylık Bütçe Limiti (" + bCurCode + ")",
                    "Corporate Monthly Budget Limit (" + bCurCode + ")"
            ));
            lblBTitle.getStyleClass().add("section-title");

            Label lblBSub = new Label(I18n.trEn(
                    "Şirket yazılım giderleriniz bu limiti aştığında bütçe uyarısı verilir.",
                    "A budget warning is triggered when corporate software expenses exceed this limit."));
            lblBSub.getStyleClass().add("page-subtitle");
            lblBSub.setWrapText(true);

            HBox inputRow = new HBox(10);
            inputRow.setAlignment(Pos.CENTER_LEFT);
            TextField txtLimit = new TextField(budgetService.getMonthlyBudgetLimitTRY().toPlainString());
            txtLimit.setPrefWidth(180);

            Label lblSavedMsg = new Label();
            lblSavedMsg.getStyleClass().add("badge-success");
            lblSavedMsg.setVisible(false);

            Button btnSaveLimit = new Button(I18n.trEn("Limiti Kaydet", "Save Limit"));
            btnSaveLimit.getStyleClass().add("btn-primary");
            FxAnimations.attachButtonMicroInteraction(btnSaveLimit);
            btnSaveLimit.setOnAction(e -> {
                try {
                    BigDecimal newLimit = new BigDecimal(txtLimit.getText().trim().replace(",", "."));
                    budgetService.setMonthlyBudgetLimitTRY(newLimit);
                    AppConfigManager.getInstance().setSavedMonthlyBudgetLimitForWorkspace(account.getId(), newLimit);
                    lblSavedMsg.setText(I18n.trEn("Kaydedildi", "Saved"));
                    lblSavedMsg.setVisible(true);
                } catch (NumberFormatException | InvalidAmountException ex) {
                    Alert err = new Alert(Alert.AlertType.ERROR,
                            I18n.trEn("Lütfen geçerli pozitif bir tutar girin.", "Please enter a valid positive amount."),
                            ButtonType.OK);
                    err.initOwner(dialog);
                    ThemePalette.styleDialog(err);
                    err.showAndWait();
                }
            });

            inputRow.getChildren().addAll(txtLimit, btnSaveLimit, lblSavedMsg);
            budgetBox.getChildren().addAll(lblBTitle, lblBSub, inputRow);
            card.getChildren().add(budgetBox);
        }

        return card;
    }

    private static VBox createRateMiniCard(String currencyLabel, Label valueLabel) {
        VBox box = new VBox(4);
        box.getStyleClass().add("surface-card");
        box.setPadding(new Insets(10, 12, 10, 12));
        box.setMaxWidth(Double.MAX_VALUE);

        Label lTitle = new Label(currencyLabel);
        lTitle.getStyleClass().add("card-metric-title");
        lTitle.setWrapText(true);

        valueLabel.getStyleClass().add("card-metric-value");
        valueLabel.setStyle("-fx-font-size: 16.5px;");

        box.getChildren().addAll(lTitle, valueLabel);
        return box;
    }
}
