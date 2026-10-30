package com.subguard.ui;

import com.subguard.model.Category;
import com.subguard.model.FinancialRecord;
import com.subguard.model.MonthlySubscription;
import com.subguard.model.Subscription;
import com.subguard.model.UserAccount;
import com.subguard.pattern.strategy.ExchangeRateProvider;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.ServiceTemplateCatalog;
import com.subguard.ui.viewmodel.SubscriptionListViewModel;
import com.subguard.util.I18n;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Abonelikler ve Genel Bakış çalışma alanı görünümü:
 * Arama/kategori/durum filtre araç çubuğunu {@link SubscriptionListViewModel} ile reaktif
 * bağlar; Bireysel modda kart listesini, Şirket modunda {@link TableView} bileşenini yönetir.
 */
public class SubscriptionsWorkspaceView extends VBox {

    private final SubscriptionListViewModel listViewModel;
    private final BudgetAnalysisService budgetService;
    private final ExchangeRateProvider rateProvider;
    private final UserAccount activeAccount;

    private final TextField txtSearch = new TextField();
    private final ComboBox<Object> cmbCategoryFilter = new ComboBox<>();
    private final ComboBox<String> cmbStatusFilter = new ComboBox<>();

    private final VBox personalCardsContainer = new VBox(10);
    private final TableView<FinancialRecord> companyTable = new TableView<>();
    private boolean suppressTableSelectionSync = false;

    private final Button btnAddInline = new Button();
    private final Button btnCancelPlan = new Button();
    private final Button btnEdit = new Button();
    private final Button btnToggleActive = new Button();
    private final Button btnQuickAnnual = new Button();
    private final Button btnDelete = new Button();
    private final MenuButton menuRecordActions = new MenuButton();
    private final MenuItem miCancelPlan = new MenuItem();
    private final MenuItem miToggleActive = new MenuItem();
    private final MenuItem miQuickAnnual = new MenuItem();
    private final MenuItem miDeleteRecord = new MenuItem();

    private TableColumn<FinancialRecord, String> colTitle;
    private TableColumn<FinancialRecord, String> colDept;
    private TableColumn<FinancialRecord, String> colCat;
    private TableColumn<FinancialRecord, String> colOrig;
    private TableColumn<FinancialRecord, String> colTry;
    private TableColumn<FinancialRecord, String> colNext;
    private TableColumn<FinancialRecord, String> colSeats;
    private TableColumn<FinancialRecord, String> colStatus;

    private final Runnable onAddAction;
    private final Runnable onEditAction;
    private final Runnable onPlanCancellationAction;
    private final Runnable onToggleActiveAction;
    private final Runnable onQuickAnnualAction;
    private final Runnable onDeleteAction;

    public SubscriptionsWorkspaceView(SubscriptionListViewModel listViewModel,
                                      BudgetAnalysisService budgetService,
                                      ExchangeRateProvider rateProvider,
                                      UserAccount activeAccount,
                                      DashboardSummaryPanel summaryPanel,
                                      PersonalOverviewPanel personalCategoryStrip,
                                      Runnable onAddAction,
                                      Runnable onEditAction,
                                      Runnable onPlanCancellationAction,
                                      Runnable onToggleActiveAction,
                                      Runnable onQuickAnnualAction,
                                      Runnable onDeleteAction) {
        super(14);
        this.listViewModel = listViewModel;
        this.budgetService = budgetService;
        this.rateProvider = rateProvider;
        this.activeAccount = activeAccount;
        this.onAddAction = onAddAction;
        this.onEditAction = onEditAction;
        this.onPlanCancellationAction = onPlanCancellationAction;
        this.onToggleActiveAction = onToggleActiveAction;
        this.onQuickAnnualAction = onQuickAnnualAction;
        this.onDeleteAction = onDeleteAction;

        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        getChildren().add(summaryPanel);

        VBox tableCard = new VBox(12);
        tableCard.getStyleClass().add("surface-card");
        VBox.setVgrow(tableCard, Priority.ALWAYS);

        HBox toolbar = buildToolbar();
        tableCard.getChildren().add(toolbar);

        if (activeAccount.isPersonalAccount()) {
            ScrollPane cardsScroll = new ScrollPane(personalCardsContainer);
            cardsScroll.setFitToWidth(true);
            VBox.setVgrow(cardsScroll, Priority.ALWAYS);
            tableCard.getChildren().add(cardsScroll);
            getChildren().addAll(tableCard, personalCategoryStrip);
        } else {
            configureCompanyTable();
            VBox.setVgrow(companyTable, Priority.ALWAYS);
            tableCard.getChildren().add(companyTable);
            getChildren().add(tableCard);
        }

        txtSearch.textProperty().bindBidirectional(listViewModel.searchQueryProperty());
        updateContextButtonsState();
    }

    private HBox buildToolbar() {
        HBox toolbar = new HBox(8);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        txtSearch.setPromptText(I18n.t("search.placeholder", "Abonelik adı, e-posta veya sağlayıcı ara..."));
        txtSearch.setPrefWidth(185);
        txtSearch.setMinWidth(110);
        HBox.setHgrow(txtSearch, Priority.ALWAYS);

        cmbCategoryFilter.getItems().add(I18n.t("filter.all.categories", "Tüm Kategoriler"));
        for (Category cat : Category.values()) {
            cmbCategoryFilter.getItems().add(cat);
        }
        cmbCategoryFilter.getSelectionModel().selectFirst();
        cmbCategoryFilter.setMinWidth(Region.USE_PREF_SIZE);
        cmbCategoryFilter.setOnAction(e -> {
            Object val = cmbCategoryFilter.getValue();
            listViewModel.setSelectedCategoryFilter((val instanceof Category c) ? c : null);
        });

        cmbStatusFilter.getItems().addAll(
                I18n.t("filter.all.statuses", "Tümü"),
                I18n.t("status.active", "Aktif"),
                I18n.t("status.paused", "Pasif"),
                I18n.t("status.cancel.planned", "İptal Planlandı"),
                I18n.t("status.onetime", "Tek Seferlik")
        );
        cmbStatusFilter.getSelectionModel().selectFirst();
        cmbStatusFilter.setMinWidth(Region.USE_PREF_SIZE);
        cmbStatusFilter.setOnAction(e -> listViewModel.setSelectedStatusFilter(cmbStatusFilter.getValue()));

        btnAddInline.setText(I18n.t("btn.add.personal", "Abonelik Ekle"));
        btnAddInline.setGraphic(FxIcons.svg(FxIcons.Plus, 14, Color.WHITE));
        btnAddInline.getStyleClass().add("btn-primary");
        btnAddInline.setMinWidth(Region.USE_PREF_SIZE);
        FxAnimations.attachButtonMicroInteraction(btnAddInline);
        btnAddInline.setOnAction(e -> onAddAction.run());

        btnEdit.setText(I18n.t("btn.edit", "Düzenle"));
        btnEdit.setGraphic(FxIcons.edit(14, ThemePalette.fxTextPrimary()));
        btnEdit.getStyleClass().add("btn-secondary");
        btnEdit.setMinWidth(Region.USE_PREF_SIZE);
        FxAnimations.attachButtonMicroInteraction(btnEdit);
        btnEdit.setOnAction(e -> onEditAction.run());

        btnCancelPlan.setText(I18n.t("btn.cancel.plan", "İptal Planla / Hatırlatıcı"));
        btnCancelPlan.getStyleClass().add("btn-warning");
        btnCancelPlan.setMinWidth(Region.USE_PREF_SIZE);
        btnCancelPlan.setOnAction(e -> onPlanCancellationAction.run());

        btnToggleActive.setText(I18n.t("btn.toggle", "Duraklat / Aktif"));
        btnToggleActive.getStyleClass().add("btn-secondary");
        btnToggleActive.setMinWidth(Region.USE_PREF_SIZE);
        btnToggleActive.setOnAction(e -> onToggleActiveAction.run());

        btnQuickAnnual.setText(I18n.t("btn.annual", "Yıllığa Geçir"));
        btnQuickAnnual.getStyleClass().add("btn-secondary");
        btnQuickAnnual.setMinWidth(Region.USE_PREF_SIZE);
        btnQuickAnnual.setOnAction(e -> onQuickAnnualAction.run());

        btnDelete.setText(I18n.t("btn.delete", "Sil"));
        btnDelete.setGraphic(FxIcons.svg(FxIcons.Trash, 14, Color.WHITE));
        btnDelete.getStyleClass().add("btn-danger");
        btnDelete.setMinWidth(Region.USE_PREF_SIZE);
        FxAnimations.attachButtonMicroInteraction(btnDelete);
        btnDelete.setOnAction(e -> onDeleteAction.run());

        miCancelPlan.setText(I18n.t("btn.cancel.plan", "İptal Planla / Hatırlatıcı"));
        miCancelPlan.setGraphic(FxIcons.svg(FxIcons.Bell, 14, ThemePalette.fxWarning()));
        miCancelPlan.setOnAction(e -> onPlanCancellationAction.run());

        miToggleActive.setText(I18n.t("btn.toggle", "Duraklat / Aktif"));
        miToggleActive.setGraphic(FxIcons.svg(FxIcons.Refresh, 14, ThemePalette.fxInfo()));
        miToggleActive.setOnAction(e -> onToggleActiveAction.run());

        miQuickAnnual.setText(I18n.t("btn.annual", "Yıllığa Geçir"));
        miQuickAnnual.setGraphic(FxIcons.svg(FxIcons.Sparkles, 14, ThemePalette.fxPrimary()));
        miQuickAnnual.setOnAction(e -> onQuickAnnualAction.run());

        miDeleteRecord.setText(I18n.t("btn.delete", "Sil"));
        miDeleteRecord.setGraphic(FxIcons.svg(FxIcons.Trash, 14, ThemePalette.fxDanger()));
        miDeleteRecord.setOnAction(e -> onDeleteAction.run());

        menuRecordActions.setText(I18n.t("btn.actions.menu", "Diğer İşlemler"));
        menuRecordActions.setGraphic(FxIcons.svg(FxIcons.Settings, 14, ThemePalette.fxTextPrimary()));
        menuRecordActions.getStyleClass().add("btn-secondary");
        menuRecordActions.setMinWidth(Region.USE_PREF_SIZE);
        menuRecordActions.getItems().clear();
        menuRecordActions.getItems().addAll(miCancelPlan, miToggleActive);
        if (activeAccount.isCompanyAccount()) {
            menuRecordActions.getItems().add(miQuickAnnual);
        }
        menuRecordActions.getItems().addAll(new SeparatorMenuItem(), miDeleteRecord);

        HBox actionBox = new HBox(8, btnAddInline, btnEdit, menuRecordActions, btnDelete);
        actionBox.setAlignment(Pos.CENTER_LEFT);

        toolbar.getChildren().addAll(txtSearch, cmbCategoryFilter, cmbStatusFilter, actionBox);
        return toolbar;
    }

    private void configureCompanyTable() {
        companyTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        companyTable.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        companyTable.setPlaceholder(new Label(I18n.trEn("Henüz kayıt bulunmuyor.", "No records found.")));

        colTitle = new TableColumn<>(I18n.trEn("Servis / Yazılım", "Service / Software"));
        colTitle.setMinWidth(175);
        colTitle.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTitle()));
        colTitle.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null || getTableRow() == null || getTableRow().getItem() == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    FinancialRecord rec = getTableRow().getItem();
                    Color catColor = ThemePalette.toFxColor(ThemePalette.categoryColor(rec.getCategory()));
                    StackPane logo = FxIcons.createServiceBrandAvatar(item, 28, catColor);
                    Label lbl = new Label(item);
                    lbl.setStyle("-fx-font-weight: 800; -fx-font-size: 12.5px;");
                    HBox box = new HBox(10, logo, lbl);
                    box.setAlignment(Pos.CENTER_LEFT);
                    setText(null);
                    setGraphic(box);
                }
            }
        });

        colDept = new TableColumn<>(I18n.trEn("Departman / E-Posta", "Department / Email"));
        colDept.setMinWidth(130);
        colDept.setCellValueFactory(c -> {
            FinancialRecord r = c.getValue();
            if (r instanceof Subscription s) {
                return new SimpleStringProperty(I18n.translateDepartment(s.getDepartment()) + " • " + s.getAssociatedEmail());
            }
            return new SimpleStringProperty(r.getDepartment() != null ? I18n.translateDepartment(r.getDepartment()) : "—");
        });

        colCat = new TableColumn<>(I18n.trEn("Kategori", "Category"));
        colCat.setMinWidth(100);
        colCat.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCategory().getDisplayName()));

        colOrig = new TableColumn<>(I18n.trEn("Sözleşme Tutarı", "Contract Amount"));
        colOrig.setMinWidth(95);
        colOrig.setCellValueFactory(c -> new SimpleStringProperty(
                String.format("%.2f %s", c.getValue().getBaseAmount(), c.getValue().getCurrency().getSymbol())
        ));

        String baseCode = budgetService.getBaseCurrency().name();
        String baseSym = budgetService.getBaseCurrency().getSymbol();
        colTry = new TableColumn<>(
                I18n.trEn("Aylık Maliyet (" + baseCode + ")", "Monthly Cost (" + baseCode + ")")
        );
        colTry.setMinWidth(105);
        colTry.setCellValueFactory(c -> new SimpleStringProperty(
                I18n.formatAmount(
                        c.getValue().calculateMonthlyCost(rateProvider, budgetService.getBaseCurrency()),
                        budgetService.getBaseCurrency().getSymbol()
                ) + I18n.trEn(" / ay", " / mo")
        ));

        colNext = new TableColumn<>(I18n.trEn("Sonraki Tahsilat", "Next Billing"));
        colNext.setMinWidth(105);
        colNext.setCellValueFactory(c -> {
            if (c.getValue() instanceof Subscription s && s.isActive()) {
                long days = s.getDaysUntilNextBilling(LocalDate.now());
                LocalDate next = s.getNextBillingDate(LocalDate.now());
                return new SimpleStringProperty(next + " (" + days + " " + I18n.trEn("gün", "d") + ")");
            }
            return new SimpleStringProperty("—");
        });

        colSeats = new TableColumn<>(I18n.trEn("Lisans Koltuğu", "License Seats"));
        colSeats.setMinWidth(85);
        colSeats.setCellValueFactory(c -> {
            if (c.getValue() instanceof Subscription s) {
                return new SimpleStringProperty(s.getLicenseUsedSeats() + " / " + s.getLicenseTotalSeats());
            }
            return new SimpleStringProperty("—");
        });

        colStatus = new TableColumn<>(I18n.trEn("Durum", "Status"));
        colStatus.setMinWidth(85);
        colStatus.setCellValueFactory(c -> {
            if (c.getValue() instanceof Subscription s) {
                if (!s.isActive()) return new SimpleStringProperty(I18n.t("status.paused", "Pasif"));
                if (s.isCancellationPlanned()) return new SimpleStringProperty(I18n.t("status.cancel.planned", "İptal Planlandı"));
                return new SimpleStringProperty(I18n.t("status.active", "Aktif"));
            }
            return new SimpleStringProperty(I18n.t("status.onetime", "Tek Seferlik"));
        });

        List<TableColumn<FinancialRecord, String>> allCols = List.of(
                colTitle, colDept, colCat, colOrig, colTry, colNext, colSeats, colStatus
        );
        for (TableColumn<FinancialRecord, String> col : allCols) {
            col.setStyle("-fx-alignment: CENTER; -fx-text-alignment: CENTER;");
        }
        companyTable.getColumns().setAll(allCols);

        companyTable.getSelectionModel().getSelectedItems().addListener((ListChangeListener<FinancialRecord>) c -> {
            if (suppressTableSelectionSync) return;
            List<FinancialRecord> tableSel = companyTable.getSelectionModel().getSelectedItems();
            Set<String> selIds = listViewModel.getSelectedRecordIds();
            selIds.clear();
            if (tableSel != null && !tableSel.isEmpty()) {
                for (FinancialRecord r : tableSel) {
                    if (r != null) selIds.add(r.getId());
                }
                listViewModel.setSelectedRecord(tableSel.get(tableSel.size() - 1));
            } else {
                listViewModel.setSelectedRecord(null);
            }
            updateContextButtonsState();
        });

        companyTable.setRowFactory(tv -> {
            TableRow<FinancialRecord> row = new TableRow<>();
            row.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> {
                if (!row.isEmpty()
                        && e.getClickCount() == 1
                        && e.getButton() == MouseButton.PRIMARY
                        && !e.isControlDown() && !e.isMetaDown() && !e.isShiftDown()
                        && row.isSelected()
                        && tv.getSelectionModel().getSelectedItems().size() == 1) {
                    tv.getSelectionModel().clearSelection();
                    listViewModel.clearSelection();
                    updateContextButtonsState();
                    e.consume();
                }
            });
            return row;
        });

        companyTable.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2 && companyTable.getSelectionModel().getSelectedItem() != null) {
                onEditAction.run();
            }
        });
    }

    public void renderDisplayedRecords(List<FinancialRecord> records) {
        btnEdit.setGraphic(FxIcons.edit(14, ThemePalette.fxTextPrimary()));
        menuRecordActions.setGraphic(FxIcons.svg(FxIcons.Settings, 14, ThemePalette.fxTextPrimary()));
        miCancelPlan.setGraphic(FxIcons.svg(FxIcons.Bell, 14, ThemePalette.fxWarning()));
        miToggleActive.setGraphic(FxIcons.svg(FxIcons.Refresh, 14, ThemePalette.fxInfo()));
        miQuickAnnual.setGraphic(FxIcons.svg(FxIcons.Sparkles, 14, ThemePalette.fxPrimary()));
        miDeleteRecord.setGraphic(FxIcons.svg(FxIcons.Trash, 14, ThemePalette.fxDanger()));
        if (activeAccount.isPersonalAccount()) {
            populatePersonalSubscriptionCards(records);
        } else {
            suppressTableSelectionSync = true;
            try {
                companyTable.setItems(FXCollections.observableArrayList(records));
                companyTable.refresh();
            } finally {
                suppressTableSelectionSync = false;
            }
        }
        updateContextButtonsState();
    }

    private void populatePersonalSubscriptionCards(List<FinancialRecord> records) {
        personalCardsContainer.getChildren().clear();

        if (records.isEmpty()) {
            VBox emptyBox = new VBox(8);
            emptyBox.getStyleClass().add("elevated-card");
            emptyBox.setAlignment(Pos.CENTER);
            emptyBox.setPadding(new Insets(28));
            Label lblE = new Label(I18n.trEn(
                    "Henüz abonelik bulunmuyor. '+ Abonelik Ekle' butonuyla ilk aboneliğinizi ekleyebilirsiniz.",
                    "No subscriptions found. Click '+ Add Subscription' to add your first subscription."));
            lblE.getStyleClass().add("page-subtitle");
            lblE.setWrapText(true);
            emptyBox.getChildren().add(lblE);
            personalCardsContainer.getChildren().add(emptyBox);
            return;
        }

        Set<String> selectedRecordIds = listViewModel.getSelectedRecordIds();
        FinancialRecord selectedRecord = listViewModel.getSelectedRecord();

        for (FinancialRecord rec : records) {
            HBox rowCard = new HBox(12);
            rowCard.setUserData(rec.getId());
            boolean isSelected = selectedRecordIds.contains(rec.getId())
                    || (selectedRecord != null && selectedRecord.getId().equals(rec.getId()));
            rowCard.getStyleClass().add(isSelected ? "account-card-selected" : "account-card");
            rowCard.setAlignment(Pos.CENTER);
            rowCard.setPadding(new Insets(12, 16, 12, 16));

            Color catColor = ThemePalette.toFxColor(ThemePalette.categoryColor(rec.getCategory()));
            StackPane avatar = FxIcons.createServiceBrandAvatar(rec.getTitle(), 42, catColor);

            VBox titleInfo = new VBox(3);
            titleInfo.setAlignment(Pos.CENTER);
            HBox.setHgrow(titleInfo, Priority.ALWAYS);

            HBox nameAndCat = new HBox(8);
            nameAndCat.setAlignment(Pos.CENTER);
            Label lblTitle = new Label(rec.getTitle());
            lblTitle.setStyle("-fx-font-size: 14px; -fx-font-weight: 800; -fx-alignment: CENTER; -fx-text-alignment: CENTER;");

            Label lblCatPill = new Label(rec.getCategory().getDisplayName());
            lblCatPill.getStyleClass().add("badge-primary");
            lblCatPill.setStyle("-fx-font-size: 10.5px;");
            nameAndCat.getChildren().addAll(lblTitle, lblCatPill);

            String subMeta = rec.getRecordTypeLabel() + "  •  " + I18n.translatePaymentMethod(rec.getPaymentMethod());
            if (rec instanceof Subscription s && s.getAssociatedEmail() != null && !s.getAssociatedEmail().isBlank()) {
                subMeta += "  •  " + s.getAssociatedEmail();
            }
            Label lblSubMeta = new Label(subMeta);
            lblSubMeta.getStyleClass().add("card-metric-sub");
            lblSubMeta.setStyle("-fx-alignment: CENTER; -fx-text-alignment: CENTER;");
            titleInfo.getChildren().addAll(nameAndCat, lblSubMeta);

            FlowPane badgesBox = new FlowPane(6, 4);
            badgesBox.setAlignment(Pos.CENTER);
            HBox.setHgrow(badgesBox, Priority.ALWAYS);

            if (rec instanceof Subscription s) {
                if (s.isActive()) {
                    long days = s.getDaysUntilNextBilling(LocalDate.now());
                    LocalDate nextDate = s.getNextBillingDate(LocalDate.now());
                    String dayText = days == 0
                            ? I18n.trEn("Bugün • ", "Today • ") + nextDate
                            : days + I18n.trEn(" gün kaldı • ", " days left • ") + nextDate;
                    Label nextBadge = new Label(dayText);
                    nextBadge.getStyleClass().add(days <= 3 ? "badge-danger" : (days <= 7 ? "badge-warning" : "badge-info"));
                    badgesBox.getChildren().add(nextBadge);
                }

                if (s.isCancellationPlanned()) {
                    Label cancelBadge = new Label(I18n.trEn("İptal Planlandı: ", "Cancel Planned: ") + s.getPlannedCancellationDate());
                    cancelBadge.getStyleClass().add("badge-warning");
                    badgesBox.getChildren().add(cancelBadge);
                } else {
                    Label statusBadge = new Label(s.isActive()
                            ? I18n.trEn("● Aktif", "● Active")
                            : I18n.trEn("○ Duraklatıldı", "○ Paused"));
                    statusBadge.getStyleClass().add(s.isActive() ? "badge-success" : "badge-info");
                    badgesBox.getChildren().add(statusBadge);
                }
            }

            VBox priceBox = new VBox(2);
            priceBox.setAlignment(Pos.CENTER);
            priceBox.setMinWidth(115);
            BigDecimal monthlyBase = rec.calculateMonthlyCost(rateProvider, budgetService.getBaseCurrency());
            Label lblTry = new Label(I18n.formatAmount(monthlyBase, budgetService.getBaseCurrency().getSymbol())
                    + I18n.trEn(" / ay", " / mo"));
            lblTry.setStyle("-fx-font-size: 14px; -fx-font-weight: 800; -fx-alignment: CENTER; -fx-text-alignment: CENTER;");

            Label lblOrig = new Label(I18n.formatAmount(rec.getBaseAmount(), rec.getCurrency().getSymbol()));
            lblOrig.getStyleClass().add("card-metric-sub");
            lblOrig.setStyle("-fx-alignment: CENTER; -fx-text-alignment: CENTER;");
            priceBox.getChildren().addAll(lblTry, lblOrig);

            HBox inlineActions = new HBox(6);
            inlineActions.setAlignment(Pos.CENTER);

            Button btnCardEdit = new Button("", FxIcons.edit(13, ThemePalette.fxTextSecondary()));
            btnCardEdit.getStyleClass().add("btn-ghost");
            btnCardEdit.setTooltip(new Tooltip(I18n.trEn("Düzenle", "Edit")));
            btnCardEdit.setOnAction(ev -> {
                ev.consume();
                selectedRecordIds.clear();
                selectedRecordIds.add(rec.getId());
                listViewModel.setSelectedRecord(rec);
                updateContextButtonsState();
                onEditAction.run();
            });

            Button btnCardRemind = new Button("", FxIcons.bell(13, ThemePalette.fxWarning()));
            btnCardRemind.getStyleClass().add("btn-ghost");
            btnCardRemind.setTooltip(new Tooltip(I18n.trEn("Hatırlatıcı / İptal Planla", "Plan Cancellation / Reminder")));
            btnCardRemind.setVisible(rec instanceof Subscription);
            btnCardRemind.setManaged(rec instanceof Subscription);
            btnCardRemind.setOnAction(ev -> {
                ev.consume();
                listViewModel.setSelectedRecord(rec);
                updateContextButtonsState();
                onPlanCancellationAction.run();
            });

            Button btnCardDelete = new Button("", FxIcons.trash(13, ThemePalette.fxDanger()));
            btnCardDelete.getStyleClass().add("btn-ghost");
            btnCardDelete.setTooltip(new Tooltip(I18n.trEn("Sil", "Delete")));
            btnCardDelete.setOnAction(ev -> {
                ev.consume();
                selectedRecordIds.clear();
                selectedRecordIds.add(rec.getId());
                listViewModel.setSelectedRecord(rec);
                updateContextButtonsState();
                onDeleteAction.run();
            });

            inlineActions.getChildren().addAll(btnCardEdit, btnCardRemind, btnCardDelete);

            rowCard.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2) {
                    selectedRecordIds.clear();
                    selectedRecordIds.add(rec.getId());
                    listViewModel.setSelectedRecord(rec);
                    syncPersonalCardsSelectionVisuals();
                    updateContextButtonsState();
                    onEditAction.run();
                    return;
                }
                if (e.isControlDown() || e.isMetaDown() || e.isShiftDown()) {
                    if (selectedRecordIds.contains(rec.getId())) {
                        selectedRecordIds.remove(rec.getId());
                        FinancialRecord cur = listViewModel.getSelectedRecord();
                        if (cur != null && rec.getId().equals(cur.getId())) {
                            listViewModel.setSelectedRecord(listViewModel.getSelectedRecordObjects().stream().findFirst().orElse(null));
                        }
                    } else {
                        selectedRecordIds.add(rec.getId());
                        listViewModel.setSelectedRecord(rec);
                    }
                } else {
                    if (selectedRecordIds.size() == 1 && selectedRecordIds.contains(rec.getId())) {
                        listViewModel.clearSelection();
                    } else {
                        selectedRecordIds.clear();
                        selectedRecordIds.add(rec.getId());
                        listViewModel.setSelectedRecord(rec);
                    }
                }
                syncPersonalCardsSelectionVisuals();
                updateContextButtonsState();
            });

            rowCard.getChildren().addAll(avatar, titleInfo, badgesBox, priceBox, inlineActions);
            personalCardsContainer.getChildren().add(rowCard);
        }
    }

    public void syncPersonalCardsSelectionVisuals() {
        Set<String> selectedIds = listViewModel.getSelectedRecordIds();
        for (Node child : personalCardsContainer.getChildren()) {
            if (child instanceof HBox card && card.getUserData() instanceof String recId) {
                boolean match = selectedIds.contains(recId);
                card.getStyleClass().removeAll("account-card-selected", "account-card");
                card.getStyleClass().add(match ? "account-card-selected" : "account-card");
            }
        }
    }

    public void clearSelectionVisuals() {
        listViewModel.clearSelection();
        if (activeAccount.isPersonalAccount()) {
            syncPersonalCardsSelectionVisuals();
        } else {
            companyTable.getSelectionModel().clearSelection();
        }
        updateContextButtonsState();
    }

    public final void updateContextButtonsState() {
        List<FinancialRecord> selList = listViewModel.getSelectedRecordObjects();
        int selCount = selList.size();
        boolean hasSelection = selCount > 0;
        boolean isMulti = selCount > 1;

        FinancialRecord selectedRecord = listViewModel.getSelectedRecord();
        if (!hasSelection) {
            listViewModel.setSelectedRecord(null);
            selectedRecord = null;
        } else if (selectedRecord == null || !listViewModel.getSelectedRecordIds().contains(selectedRecord.getId())) {
            selectedRecord = selList.get(0);
            listViewModel.setSelectedRecord(selectedRecord);
        }

        btnEdit.setDisable(!hasSelection);
        btnEdit.setText(isMulti
                ? I18n.trEn("Toplu Düzenle (" + selCount + ")", "Bulk Edit (" + selCount + ")")
                : I18n.t("btn.edit", "Düzenle"));

        btnDelete.setDisable(!hasSelection);
        btnDelete.setText(isMulti
                ? I18n.trEn("Toplu Sil (" + selCount + ")", "Delete (" + selCount + ")")
                : I18n.t("btn.delete", "Sil"));

        btnToggleActive.setDisable(!hasSelection);
        menuRecordActions.setDisable(!hasSelection);
        miToggleActive.setDisable(!hasSelection);
        miToggleActive.setText(isMulti
                ? I18n.trEn("Toplu Duraklat / Aktif Et (" + selCount + ")", "Bulk Toggle Active (" + selCount + ")")
                : I18n.t("btn.toggle", "Duraklat / Aktif"));
        miDeleteRecord.setDisable(!hasSelection);
        miDeleteRecord.setText(isMulti
                ? I18n.trEn("Seçili Kayıtları Sil (" + selCount + ")", "Delete Selected (" + selCount + ")")
                : I18n.t("btn.delete", "Sil"));

        boolean isSingleSubscription = !isMulti && selectedRecord instanceof Subscription;
        Optional<ServiceTemplateCatalog.AnnualPlanMapping> annualMapping =
                (!isMulti && selectedRecord instanceof MonthlySubscription m && m.isActive())
                        ? ServiceTemplateCatalog.findAnnualPlanMapping(m)
                        : Optional.empty();
        boolean isMonthlyWithCatalogAnnual = annualMapping.isPresent();
        if (annualMapping.isPresent()) {
            String pctStr = annualMapping.get().calculateDiscountPercent().setScale(1, RoundingMode.HALF_UP).toPlainString();
            String label = I18n.trEn("Yıllığa Geçir (%" + pctStr + ")", "Switch to Annual (" + pctStr + "%)");
            btnQuickAnnual.setText(label);
            miQuickAnnual.setText(label);
        } else {
            String label = I18n.t("btn.annual", "Yıllığa Geçir");
            btnQuickAnnual.setText(label);
            miQuickAnnual.setText(label);
        }
        btnCancelPlan.setDisable(!isSingleSubscription);
        miCancelPlan.setDisable(!isSingleSubscription);
        btnQuickAnnual.setDisable(!isMonthlyWithCatalogAnnual);
        miQuickAnnual.setDisable(!isMonthlyWithCatalogAnnual);
    }

    public void refreshLocalizedTexts() {
        txtSearch.setPromptText(I18n.t("search.placeholder", "Abonelik adı, e-posta veya sağlayıcı ara..."));

        Object currentCat = cmbCategoryFilter.getValue();
        cmbCategoryFilter.getItems().setAll(I18n.t("filter.all.categories", "Tüm Kategoriler"));
        for (Category cat : Category.values()) {
            cmbCategoryFilter.getItems().add(cat);
        }
        if (currentCat instanceof Category c) {
            cmbCategoryFilter.setValue(c);
        } else {
            cmbCategoryFilter.getSelectionModel().selectFirst();
        }

        int statusIdx = Math.max(0, cmbStatusFilter.getSelectionModel().getSelectedIndex());
        cmbStatusFilter.getItems().setAll(
                I18n.t("filter.all.statuses", "Tümü"),
                I18n.t("status.active", "Aktif"),
                I18n.t("status.paused", "Pasif"),
                I18n.t("status.cancel.planned", "İptal Planlandı"),
                I18n.t("status.onetime", "Tek Seferlik")
        );
        cmbStatusFilter.getSelectionModel().select(Math.min(statusIdx, cmbStatusFilter.getItems().size() - 1));

        btnAddInline.setText(I18n.t("btn.add.personal", "Abonelik Ekle"));
        btnCancelPlan.setText(I18n.t("btn.cancel.plan", "İptal Planla / Hatırlatıcı"));
        btnToggleActive.setText(I18n.t("btn.toggle", "Duraklat / Aktif"));
        miCancelPlan.setText(I18n.t("btn.cancel.plan", "İptal Planla / Hatırlatıcı"));
        menuRecordActions.setText(I18n.t("btn.actions.menu", "Diğer İşlemler"));

        if (colTitle != null) {
            String baseCode = budgetService.getBaseCurrency().name();
            companyTable.setPlaceholder(new Label(I18n.trEn("Henüz kayıt bulunmuyor.", "No records found.")));
            colTitle.setText(I18n.trEn("Servis / Yazılım", "Service / Software"));
            colDept.setText(I18n.trEn("Departman / E-Posta", "Department / Email"));
            colCat.setText(I18n.trEn("Kategori", "Category"));
            colOrig.setText(I18n.trEn("Sözleşme Tutarı", "Contract Amount"));
            colTry.setText(I18n.trEn("Aylık Maliyet (" + baseCode + ")", "Monthly Cost (" + baseCode + ")"));
            colNext.setText(I18n.trEn("Sonraki Tahsilat", "Next Billing"));
            colSeats.setText(I18n.trEn("Lisans Koltuğu", "License Seats"));
            colStatus.setText(I18n.trEn("Durum", "Status"));
            companyTable.refresh();
        }
        updateContextButtonsState();
    }

    public TextField getSearchField() {
        return txtSearch;
    }

    public void selectCategoryFilter(Category category) {
        cmbCategoryFilter.setValue(category);
        listViewModel.setSelectedCategoryFilter(category);
    }

    public void setSearchFilterText(String text) {
        txtSearch.setText(text);
    }
}
