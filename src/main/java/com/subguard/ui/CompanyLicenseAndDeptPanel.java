package com.subguard.ui;

import com.subguard.exception.BudgetExceededException;
import com.subguard.model.Currency;
import com.subguard.model.DepartmentBudget;
import com.subguard.model.ExecutiveReportData;
import com.subguard.model.ExecutiveReportData.IdleSeatSummary;
import com.subguard.model.FinancialRecord;
import com.subguard.model.Subscription;
import com.subguard.pattern.observer.BudgetObserver;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.BudgetAnalysisService.DepartmentBudgetStatus;
import com.subguard.service.BudgetAnalysisService.DepartmentBudgetSummary;
import com.subguard.service.ReportExportService;
import com.subguard.service.ServiceTemplateCatalog;
import com.subguard.util.I18n;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Şirket Yönetimi (AccountType.COMPANY) Arayüzüne Özel JavaFX Modülü:
 * 1. Kurumsal Lisans Koltukları, Kullanım Doluluğu, Atıl Koltuk Maliyeti ve Çalışan Offboarding Sorgulama Aracı
 * 2. Departman / Ekip Bazlı Aylık ve Yıllık Maliyet Dağılımı + Departman Bütçe Limitleri
 * (Kullanıcı tarafından genişliği ayarlanabilir SplitPane mimarisi).
 */
public class CompanyLicenseAndDeptPanel extends HBox implements BudgetObserver {

    private final BudgetAnalysisService budgetService;
    private final Runnable onDataModified;
    private Consumer<String> onDepartmentDrillDown;
    private String companyName = "Kurumsal Çalışma Alanı";

    private final VBox licenseListContainer = new VBox(8);
    private final VBox deptListContainer = new VBox(8);
    private final Label lblLicenseSummaryBanner = new Label();
    private final TextField txtEmployeeOffboardingSearch = new TextField();

    private final Label lblLeftTitle = new Label();
    private final Label lblLeftSub = new Label();
    private final Button btnOffboardAll = new Button();
    private final Label lblRightTitle = new Label();
    private final Label lblRightSub = new Label();
    private final Button btnSetDeptBudget = new Button();
    private final Button btnExportPdf = new Button();

    public CompanyLicenseAndDeptPanel(BudgetAnalysisService budgetService, Runnable onDataModified) {
        super(0);
        this.budgetService = budgetService;
        this.onDataModified = onDataModified;

        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        VBox leftCard = createLicenseUtilizationCard();
        VBox rightCard = createDepartmentBreakdownCard();
        leftCard.setMinWidth(320);
        rightCard.setMinWidth(320);

        SplitPane splitPane = new SplitPane(leftCard, rightCard);
        splitPane.setDividerPositions(0.52);
        splitPane.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        HBox.setHgrow(splitPane, Priority.ALWAYS);

        getChildren().add(splitPane);
        refreshContent();
    }

    public void setCompanyName(String companyName) {
        if (companyName != null && !companyName.isBlank()) {
            this.companyName = companyName.trim();
        }
    }

    public void setOnDepartmentDrillDown(Consumer<String> onDepartmentDrillDown) {
        this.onDepartmentDrillDown = onDepartmentDrillDown;
    }

    private VBox createLicenseUtilizationCard() {
        VBox card = new VBox(10);
        card.getStyleClass().add("surface-card");
        card.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        VBox header = new VBox(6);
        lblLeftTitle.setText(I18n.trEn("LİSANS KOLTUKLARI & ÇALIŞAN OFFBOARDING", "LICENSE SEATS & EMPLOYEE OFFBOARDING"));
        lblLeftTitle.getStyleClass().add("section-title");
        lblLeftTitle.setWrapText(true);
        lblLeftSub.setText(I18n.trEn("Koltuk kapasitesi, atıl koltuk maliyeti ve işten ayrılan çalışanların lisanslarını tek tıkla kaldırma",
                "Seat capacity, idle seat cost, and 1-click employee license offboarding"));
        lblLeftSub.getStyleClass().add("page-subtitle");
        lblLeftSub.setWrapText(true);

        lblLicenseSummaryBanner.getStyleClass().add("badge-info");
        lblLicenseSummaryBanner.setMaxWidth(Double.MAX_VALUE);
        lblLicenseSummaryBanner.setWrapText(true);
        lblLicenseSummaryBanner.setPadding(new Insets(8, 12, 8, 12));

        // Çalışan Lisans Sorgulama & Offboarding Satırı
        HBox offboardBar = new HBox(8);
        offboardBar.setAlignment(Pos.CENTER_LEFT);
        txtEmployeeOffboardingSearch.setPromptText(I18n.trEn(
                "Çalışan e-postası ara (örn: ahmet@sirket.com)...",
                "Search employee email for offboarding (e.g. john@company.com)..."
        ));
        HBox.setHgrow(txtEmployeeOffboardingSearch, Priority.ALWAYS);
        txtEmployeeOffboardingSearch.textProperty().addListener((obs, o, n) -> populateLicenses());

        btnOffboardAll.setText(I18n.trEn("Tüm Lisanslardan Çıkar", "Offboard Employee"));
        btnOffboardAll.getStyleClass().add("btn-danger");
        btnOffboardAll.setMinWidth(Region.USE_PREF_SIZE);
        btnOffboardAll.setOnAction(e -> {
            String query = txtEmployeeOffboardingSearch.getText();
            if (query == null || query.isBlank()) return;
            int removedCount = budgetService.offboardMemberFromAllSubscriptions(query.trim());
            if (removedCount > 0) {
                if (onDataModified != null) onDataModified.run();
                refreshContent();
            }
            Alert info = new Alert(Alert.AlertType.INFORMATION,
                    removedCount > 0
                            ? I18n.trEn("'" + query.trim() + "' kullanıcısı " + removedCount + " abonelikten çıkarıldı ve koltuk sayıları güncellendi.",
                            "Removed '" + query.trim() + "' from " + removedCount + " subscriptions and updated seat counts.")
                            : I18n.trEn("Bu e-postaya atanmış aktif lisans bulunamadı.", "No active licenses assigned to this email."),
                    ButtonType.OK);
            ThemePalette.styleDialog(info);
            info.showAndWait();
        });

        offboardBar.getChildren().addAll(txtEmployeeOffboardingSearch, btnOffboardAll);
        header.getChildren().addAll(lblLeftTitle, lblLeftSub, lblLicenseSummaryBanner, offboardBar);

        ScrollPane scroll = new ScrollPane(licenseListContainer);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        card.getChildren().addAll(header, scroll);
        return card;
    }

    private VBox createDepartmentBreakdownCard() {
        VBox card = new VBox(12);
        card.getStyleClass().add("surface-card");
        card.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        VBox headerBox = new VBox(8);

        VBox headerText = new VBox(3);
        lblRightTitle.setText(I18n.trEn("DEPARTMAN MALİYETLERİ VE BÜTÇE LİMİTLERİ", "DEPARTMENT COSTS & BUDGET LIMITS"));
        lblRightTitle.getStyleClass().add("section-title");
        lblRightTitle.setWrapText(true);
        lblRightSub.setText(I18n.trEn("Departman bazlı aylık harcama, atanmış bütçe limiti, kullanım yüzdesi ve aşım durumu",
                "Department monthly spend, assigned budget limit, usage percentage, and overrun status"));
        lblRightSub.getStyleClass().add("page-subtitle");
        lblRightSub.setWrapText(true);
        headerText.getChildren().addAll(lblRightTitle, lblRightSub);

        FlowPane btnBar = new FlowPane(8, 8);
        btnBar.setAlignment(Pos.CENTER_LEFT);

        btnSetDeptBudget.setText(I18n.trEn("Departman Bütçesi Belirle", "Set Department Budget"));
        btnSetDeptBudget.getStyleClass().add("btn-primary");
        btnSetDeptBudget.setMinWidth(Region.USE_PREF_SIZE);
        FxAnimations.attachButtonMicroInteraction(btnSetDeptBudget);
        btnSetDeptBudget.setOnAction(e -> promptSetDepartmentBudget(null));

        btnExportPdf.setText(I18n.trEn("Yönetici Özeti PDF İndir", "Export Executive PDF"));
        btnExportPdf.getStyleClass().add("btn-secondary");
        btnExportPdf.setMinWidth(Region.USE_PREF_SIZE);
        FxAnimations.attachButtonMicroInteraction(btnExportPdf);
        btnExportPdf.setOnAction(e -> exportExecutivePdfReport());

        btnBar.getChildren().addAll(btnSetDeptBudget, btnExportPdf);
        headerBox.getChildren().addAll(headerText, btnBar);

        ScrollPane scroll = new ScrollPane(deptListContainer);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        card.getChildren().addAll(headerBox, scroll);
        return card;
    }

    public final void applyThemeStyles() {
        refreshContent();
    }

    public final void refreshContent() {
        lblLeftTitle.setText(I18n.trEn("LİSANS KOLTUKLARI & ÇALIŞAN OFFBOARDING", "LICENSE SEATS & EMPLOYEE OFFBOARDING"));
        lblLeftSub.setText(I18n.trEn("Koltuk kapasitesi, atıl koltuk maliyeti ve işten ayrılan çalışanların lisanslarını tek tıkla kaldırma",
                "Seat capacity, idle seat cost, and 1-click employee license offboarding"));
        txtEmployeeOffboardingSearch.setPromptText(I18n.trEn(
                "Çalışan e-postası ara (örn: ahmet@sirket.com)...",
                "Search employee email for offboarding (e.g. john@company.com)..."
        ));
        btnOffboardAll.setText(I18n.trEn("Tüm Lisanslardan Çıkar", "Offboard Employee"));
        lblRightTitle.setText(I18n.trEn("DEPARTMAN MALİYETLERİ VE BÜTÇE LİMİTLERİ", "DEPARTMENT COSTS & BUDGET LIMITS"));
        lblRightSub.setText(I18n.trEn("Departman bazlı aylık harcama, atanmış bütçe limiti, kullanım yüzdesi ve aşım durumu",
                "Department monthly spend, assigned budget limit, usage percentage, and overrun status"));
        btnSetDeptBudget.setText(I18n.trEn("Departman Bütçesi Belirle", "Set Department Budget"));
        btnExportPdf.setText(I18n.trEn("Yönetici Özeti PDF İndir", "Export Executive PDF"));
        populateLicenses();
        populateDepartments();
    }

    private void populateLicenses() {
        licenseListContainer.getChildren().clear();
        Currency baseCurrency = budgetService.getBaseCurrency();
        String baseSym = baseCurrency.getSymbol();

        IdleSeatSummary seatSummary = budgetService.calculateIdleSeatSummary();
        int totalSeats = seatSummary.totalPurchasedSeats();
        int usedSeats = seatSummary.totalUsedSeats();
        int idleSeats = seatSummary.totalIdleSeats();
        int utilPct = totalSeats > 0 ? Math.round((usedSeats * 100f) / totalSeats) : 0;

        lblLicenseSummaryBanner.setText(I18n.trEn(
                String.format("Toplam: %d Koltuk  •  Kullanılan: %d (%%%d)  •  Atıl: %d Koltuk  •  Tahmini Atıl Maliyet: %s/ay",
                        totalSeats, usedSeats, utilPct, idleSeats,
                        I18n.formatAmount(seatSummary.estimatedMonthlyIdleCostInBaseCurrency(), baseSym)),
                String.format("Total Seats: %d  •  Used: %d (%d%%)  •  Idle: %d Seats  •  Est. Idle Cost: %s/mo",
                        totalSeats, usedSeats, utilPct, idleSeats,
                        I18n.formatAmount(seatSummary.estimatedMonthlyIdleCostInBaseCurrency(), baseSym))
        ));

        String memberFilter = txtEmployeeOffboardingSearch.getText() == null
                ? "" : txtEmployeeOffboardingSearch.getText().trim();

        List<Subscription> activeSubs = budgetService.getAllRecords().stream()
                .filter(Subscription.class::isInstance)
                .map(Subscription.class::cast)
                .filter(Subscription::isActive)
                .filter(sub -> memberFilter.isEmpty() || sub.hasAssignedMember(memberFilter))
                .toList();

        if (activeSubs.isEmpty()) {
            Label empty = new Label(memberFilter.isEmpty()
                    ? I18n.trEn("Aktif şirket aboneliği bulunmuyor.", "No active company subscriptions.")
                    : I18n.trEn("'" + memberFilter + "' için eşleşen lisans kaydı bulunamadı.", "No licenses matching '" + memberFilter + "'."));
            empty.getStyleClass().add("page-subtitle");
            empty.setWrapText(true);
            empty.setPadding(new Insets(16, 4, 16, 4));
            licenseListContainer.getChildren().add(empty);
            return;
        }

        for (Subscription sub : activeSubs) {
            HBox item = new HBox(12);
            item.getStyleClass().add("elevated-card");
            item.setAlignment(Pos.CENTER_LEFT);

            StackPane brandIcon = FxIcons.createServiceBrandAvatar(
                    sub.getTitle(), 36, ThemePalette.fxCategoryColor(sub.getCategory()));

            int used = sub.getLicenseUsedSeats();
            int total = sub.getLicenseTotalSeats();
            int pct = total > 0 ? Math.round((used * 100f) / total) : 100;
            String badgeClass = pct < 60 ? "badge-warning" : "badge-success";

            Label badge = new Label(used + " / " + total + I18n.trEn(" Lisans", " Seats"));
            badge.getStyleClass().add(badgeClass);
            badge.setMinWidth(Region.USE_PREF_SIZE);
            badge.setAlignment(Pos.CENTER);

            VBox mid = new VBox(3);
            HBox.setHgrow(mid, Priority.ALWAYS);

            Label lblName = new Label(sub.getTitle() + "  •  " + I18n.translateDepartment(sub.getDepartment()));
            lblName.getStyleClass().add("section-title");
            lblName.setWrapText(true);

            BigDecimal monthlyBase = sub.calculateMonthlyCost(budgetService.getExchangeRateProvider(), baseCurrency);
            BigDecimal perSeatBase = total > 0
                    ? monthlyBase.divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP)
                    : monthlyBase;

            String membersInfo = sub.getAssignedMembers() == null || sub.getAssignedMembers().isBlank()
                    ? ""
                    : "  |  " + I18n.trEn("Üyeler: ", "Members: ") + sub.getAssignedMembers();
            String noticeInfo = sub.getContractNoticeDays() > 0
                    ? "  |  " + I18n.trEn(
                            "⏳ İhbar: " + sub.getContractNoticeDays() + " gün (Son Bildirim: " + sub.getContractNoticeDeadlineDate(LocalDate.now()) + ")",
                            "⏳ Notice: " + sub.getContractNoticeDays() + "d (Deadline: " + sub.getContractNoticeDeadlineDate(LocalDate.now()) + ")")
                    : "";

            Label lblMeta = new Label(I18n.trEn(
                    String.format("Doluluk: %%%d  |  Koltuk Başı: %s/ay%s%s", pct, I18n.formatAmount(perSeatBase, baseSym), membersInfo, noticeInfo),
                    String.format("Utilization: %d%%  |  Cost/Seat: %s/mo%s%s", pct, I18n.formatAmount(perSeatBase, baseSym), membersInfo, noticeInfo)
            ));
            lblMeta.getStyleClass().add("card-metric-sub");
            lblMeta.setWrapText(true);
            mid.getChildren().addAll(lblName, lblMeta);
            if (sub.isWithinContractNoticeWindow(LocalDate.now())) {
                long daysLeft = sub.getDaysUntilContractNoticeDeadline(LocalDate.now());
                Label lblNoticeWarn = new Label(daysLeft < 0
                        ? I18n.trEn("⚠ Sözleşme fesih ihbar tarihi geçti! (" + sub.getContractNoticeDeadlineDate(LocalDate.now()) + ")",
                                    "⚠ Contract notice deadline passed! (" + sub.getContractNoticeDeadlineDate(LocalDate.now()) + ")")
                        : I18n.trEn("⏳ Sözleşme fesih ihbar son tarihine " + daysLeft + " gün kaldı (" + sub.getContractNoticeDeadlineDate(LocalDate.now()) + ")",
                                    "⏳ " + daysLeft + " days left until contract notice deadline (" + sub.getContractNoticeDeadlineDate(LocalDate.now()) + ")"));
                lblNoticeWarn.getStyleClass().add(daysLeft <= 3 ? "badge-danger" : "badge-warning");
                mid.getChildren().add(lblNoticeWarn);
            }

            VBox rightCol = new VBox(5);
            rightCol.setAlignment(Pos.CENTER_RIGHT);
            rightCol.setMinWidth(Region.USE_PREF_SIZE);

            Button btnEditSeats = new Button(I18n.trEn("Koltuk & Departman", "Seats & Dept"));
            btnEditSeats.getStyleClass().add("btn-secondary");
            btnEditSeats.setMinWidth(Region.USE_PREF_SIZE);
            btnEditSeats.setStyle("-fx-font-size: 11px; -fx-padding: 4 10 4 10;");
            FxAnimations.attachButtonMicroInteraction(btnEditSeats);
            btnEditSeats.setOnAction(e -> promptUpdateSeats(sub));

            rightCol.getChildren().addAll(badge, btnEditSeats);
            item.getChildren().addAll(brandIcon, mid, rightCol);
            licenseListContainer.getChildren().add(item);
        }
    }

    private Set<String> collectAllAvailableDepartments() {
        Set<String> knownDepts = new LinkedHashSet<>(ServiceTemplateCatalog.CORPORATE_DEPARTMENTS);
        knownDepts.addAll(budgetService.getDepartmentBreakdownInBaseCurrency().keySet());
        for (DepartmentBudget db : budgetService.getDepartmentBudgets()) {
            knownDepts.add(db.getDepartment());
        }
        return knownDepts;
    }

    private void promptUpdateSeats(Subscription sub) {
        Dialog<ButtonType> dialog = new Dialog<>();
        if (getScene() != null && getScene().getWindow() != null) {
            dialog.initOwner(getScene().getWindow());
        }
        dialog.setTitle(sub.getTitle() + " — " + I18n.trEn("Departman, Lisans ve Çalışan Ataması", "Department, License Seats & Members"));

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(14));

        ComboBox<String> cmbDept = new ComboBox<>(FXCollections.observableArrayList(collectAllAvailableDepartments()));
        cmbDept.setEditable(true);
        cmbDept.setMaxWidth(Double.MAX_VALUE);
        cmbDept.setValue(sub.getDepartment() != null && !sub.getDepartment().isBlank() ? sub.getDepartment() : "Mühendislik");

        TextField txtTotal = new TextField(String.valueOf(sub.getLicenseTotalSeats()));
        TextField txtUsed = new TextField(String.valueOf(sub.getLicenseUsedSeats()));
        TextField txtNoticeDays = new TextField(String.valueOf(sub.getContractNoticeDays()));
        txtNoticeDays.setPromptText("0, 15, 30, 60...");
        TextField txtMembers = new TextField(sub.getAssignedMembers());
        txtMembers.setPromptText("ahmet@sirket.com, ayse@sirket.com");
        txtMembers.setPrefWidth(280);

        FlowPane memberChips = new FlowPane(6, 6);
        memberChips.setMaxWidth(280);
        Runnable refreshChips = new Runnable() {
            @Override
            public void run() {
                memberChips.getChildren().clear();
                String raw = txtMembers.getText();
                if (raw == null || raw.isBlank()) return;
                for (String email : raw.split("[,;\n]+")) {
                    String cl = email.trim();
                    if (cl.isEmpty()) continue;
                    Button chip = new Button(cl + " ✕");
                    chip.getStyleClass().add("btn-secondary");
                    chip.setStyle("-fx-font-size: 10.5px; -fx-padding: 2 8 2 8;");
                    chip.setOnAction(ev -> {
                        java.util.List<String> list = new java.util.ArrayList<>();
                        for (String part : txtMembers.getText().split("[,;\n]+")) {
                            String p = part.trim();
                            if (!p.isEmpty() && !p.equalsIgnoreCase(cl)) list.add(p);
                        }
                        txtMembers.setText(String.join(", ", list));
                        run();
                    });
                    memberChips.getChildren().add(chip);
                }
            }
        };
        refreshChips.run();

        HBox quickAddRow = new HBox(6);
        TextField txtNewMember = new TextField();
        txtNewMember.setPromptText(I18n.trEn("Yeni çalışan e-postası...", "New employee email..."));
        HBox.setHgrow(txtNewMember, Priority.ALWAYS);
        Button btnAddMember = new Button(I18n.trEn("+ Koltuk Ata", "+ Assign Seat"));
        btnAddMember.getStyleClass().add("btn-tinted-primary");
        btnAddMember.setOnAction(ev -> {
            String candidate = txtNewMember.getText() == null ? "" : txtNewMember.getText().trim();
            if (!candidate.isEmpty()) {
                String current = txtMembers.getText() == null ? "" : txtMembers.getText().trim();
                txtMembers.setText(current.isEmpty() ? candidate : current + ", " + candidate);
                txtNewMember.clear();
                refreshChips.run();
                int memberCount = memberChips.getChildren().size();
                try {
                    int u = Integer.parseInt(txtUsed.getText().trim());
                    if (memberCount > u) txtUsed.setText(String.valueOf(memberCount));
                } catch (Exception ignored) {
                }
            }
        });
        quickAddRow.getChildren().addAll(txtNewMember, btnAddMember);

        grid.add(new Label(I18n.trEn("Departman / Ekip:", "Department / Team:")), 0, 0);
        grid.add(cmbDept, 1, 0);
        grid.add(new Label(I18n.trEn("Toplam Lisans Koltuğu:", "Total License Seats:")), 0, 1);
        grid.add(txtTotal, 1, 1);
        grid.add(new Label(I18n.trEn("Kullanılan Lisans Koltuğu:", "Used License Seats:")), 0, 2);
        grid.add(txtUsed, 1, 2);
        grid.add(new Label(I18n.trEn("Sözleşme İhbar Süresi (Gün):", "Contract Notice Period (Days):")), 0, 3);
        grid.add(txtNoticeDays, 1, 3);
        grid.add(new Label(I18n.trEn("Atanan Çalışan E-postaları:", "Assigned Employee Emails:")), 0, 4);
        grid.add(txtMembers, 1, 4);
        grid.add(new Label(I18n.trEn("Hızlı Koltuk Ata / Çıkar:", "Quick Seat Assign / Remove:")), 0, 5);
        VBox assignBox = new VBox(6, quickAddRow, memberChips);
        grid.add(assignBox, 1, 5);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        ThemePalette.styleDialog(dialog);

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            try {
                int total = Integer.parseInt(txtTotal.getText().trim());
                int used = Integer.parseInt(txtUsed.getText().trim());
                int noticeDays = txtNoticeDays.getText().isBlank() ? 0 : Integer.parseInt(txtNoticeDays.getText().trim());
                String selectedDept = cmbDept.getEditor().getText() != null && !cmbDept.getEditor().getText().isBlank()
                        ? cmbDept.getEditor().getText().trim()
                        : cmbDept.getValue();
                if (selectedDept != null && !selectedDept.isBlank()) {
                    sub.setDepartment(selectedDept);
                }
                sub.setLicenseTotalSeats(total);
                sub.setLicenseUsedSeats(used);
                sub.setContractNoticeDays(noticeDays);
                sub.setAssignedMembers(txtMembers.getText());
                budgetService.updateRecord(sub);
                if (onDataModified != null) onDataModified.run();
                refreshContent();
            } catch (NumberFormatException ex) {
                Alert err = new Alert(Alert.AlertType.ERROR,
                        I18n.trEn("Lütfen geçerli tam sayılar girin.", "Please enter valid integer seat counts."),
                        ButtonType.OK);
                ThemePalette.styleDialog(err);
                err.showAndWait();
            }
        }
    }

    private void promptSetDepartmentBudget(String presetDepartment) {
        Dialog<ButtonType> dialog = new Dialog<>();
        if (getScene() != null && getScene().getWindow() != null) {
            dialog.initOwner(getScene().getWindow());
        }
        dialog.setTitle(I18n.trEn("Departman Aylık Bütçe Limiti", "Department Monthly Budget Limit"));

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        Set<String> knownDepts = collectAllAvailableDepartments();

        ComboBox<String> cmbDept = new ComboBox<>(FXCollections.observableArrayList(knownDepts));
        cmbDept.setEditable(true);
        cmbDept.setMaxWidth(Double.MAX_VALUE);
        if (presetDepartment != null && !presetDepartment.isBlank()) {
            cmbDept.setValue(presetDepartment);
        } else if (!knownDepts.isEmpty()) {
            cmbDept.setValue(knownDepts.iterator().next());
        }

        TextField txtLimit = new TextField("5000.00");
        ComboBox<Currency> cmbCurrency = new ComboBox<>(FXCollections.observableArrayList(Currency.values()));
        cmbCurrency.setValue(budgetService.getBaseCurrency());

        Runnable syncExisting = () -> {
            String d = cmbDept.getEditor().getText() != null && !cmbDept.getEditor().getText().isBlank()
                    ? cmbDept.getEditor().getText().trim()
                    : cmbDept.getValue();
            if (d != null) {
                budgetService.getDepartmentBudgets().stream()
                        .filter(b -> b.getDepartment().equalsIgnoreCase(d))
                        .findFirst()
                        .ifPresent(b -> {
                            txtLimit.setText(b.getMonthlyBudgetLimit().toPlainString());
                            cmbCurrency.setValue(b.getBudgetCurrency());
                        });
            }
        };
        syncExisting.run();
        cmbDept.setOnAction(e -> syncExisting.run());

        grid.add(new Label(I18n.trEn("Departman / Birim:", "Department / Unit:")), 0, 0);
        grid.add(cmbDept, 1, 0);
        grid.add(new Label(I18n.trEn("Aylık Bütçe Limiti:", "Monthly Budget Limit:")), 0, 1);
        grid.add(txtLimit, 1, 1);
        grid.add(new Label(I18n.trEn("Bütçe Para Birimi:", "Budget Currency:")), 0, 2);
        grid.add(cmbCurrency, 1, 2);

        ButtonType removeType = new ButtonType(I18n.trEn("Limiti Kaldır", "Remove Limit"), ButtonBar.ButtonData.LEFT);
        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(removeType, ButtonType.OK, ButtonType.CANCEL);
        ThemePalette.styleDialog(dialog);

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isEmpty() || res.get() == ButtonType.CANCEL) {
            return;
        }
        String selectedDept = cmbDept.getEditor().getText() != null && !cmbDept.getEditor().getText().isBlank()
                ? cmbDept.getEditor().getText().trim()
                : cmbDept.getValue();
        if (selectedDept == null || selectedDept.isBlank()) {
            return;
        }
        if (res.get() == removeType) {
            budgetService.removeDepartmentBudget(selectedDept);
            if (onDataModified != null) onDataModified.run();
            refreshContent();
            return;
        }
        try {
            BigDecimal limit = new BigDecimal(txtLimit.getText().trim().replace(",", "."));
            if (limit.compareTo(BigDecimal.ZERO) <= 0) {
                throw new NumberFormatException("Non-positive budget");
            }
            budgetService.saveDepartmentBudget(selectedDept, limit, cmbCurrency.getValue());
            if (onDataModified != null) onDataModified.run();
            refreshContent();
        } catch (NumberFormatException ex) {
            Alert err = new Alert(Alert.AlertType.ERROR,
                    I18n.trEn("Lütfen 0'dan büyük geçerli bir bütçe tutarı girin.", "Please enter a valid positive budget amount."),
                    ButtonType.OK);
            ThemePalette.styleDialog(err);
            err.showAndWait();
        }
    }

    private void exportExecutivePdfReport() {
        Window owner = getScene() != null ? getScene().getWindow() : null;
        FileChooser chooser = new FileChooser();
        chooser.setTitle(I18n.trEn("Kurumsal Yönetici Özeti PDF Raporu", "Executive Summary PDF Report"));
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF (*.pdf)", "*.pdf"));
        chooser.setInitialFileName("subloom_executive_summary_" + LocalDate.now() + ".pdf");
        File target = chooser.showSaveDialog(owner);
        if (target == null) {
            return;
        }
        try {
            ExecutiveReportData data = budgetService.buildExecutiveReportData(companyName, LocalDate.now());
            ReportExportService.exportExecutiveSummaryPdf(data, target);
            Alert ok = new Alert(Alert.AlertType.INFORMATION,
                    I18n.trEn("Yönetici Özeti PDF raporu başarıyla oluşturuldu:\n", "Executive Summary PDF report created:\n")
                            + target.getAbsolutePath(),
                    ButtonType.OK);
            ThemePalette.styleDialog(ok);
            ok.showAndWait();
        } catch (Exception ex) {
            Alert err = new Alert(Alert.AlertType.ERROR,
                    I18n.trEn("PDF raporu oluşturulurken hata oluştu: ", "Failed to generate PDF report: ") + ex.getMessage(),
                    ButtonType.OK);
            ThemePalette.styleDialog(err);
            err.showAndWait();
        }
    }

    private void populateDepartments() {
        deptListContainer.getChildren().clear();
        Currency baseCurrency = budgetService.getBaseCurrency();
        String baseSym = baseCurrency.getSymbol();

        Map<String, BigDecimal> depts = budgetService.getDepartmentBreakdownInBaseCurrency();
        List<DepartmentBudgetSummary> summaries = budgetService.getDepartmentBudgetSummaries();
        BigDecimal totalMonthly = budgetService.calculateTotalMonthlyCost();

        if (depts.isEmpty() && summaries.isEmpty()) {
            Label empty = new Label(I18n.trEn("Departman maliyet verisi bulunmuyor.", "No department cost data available."));
            empty.getStyleClass().add("page-subtitle");
            empty.setWrapText(true);
            empty.setPadding(new Insets(16, 4, 16, 4));
            deptListContainer.getChildren().add(empty);
            return;
        }

        javafx.scene.paint.Color[] palette = {
                ThemePalette.fxPrimary(),
                ThemePalette.fxPurple(),
                ThemePalette.fxInfo(),
                ThemePalette.fxSuccess(),
                ThemePalette.fxWarning(),
                ThemePalette.fxDanger()
        };

        if (!depts.isEmpty() && totalMonthly.compareTo(BigDecimal.ZERO) > 0) {
            HBox pieHeaderCard = new HBox(16);
            pieHeaderCard.getStyleClass().add("elevated-card");
            pieHeaderCard.setAlignment(Pos.CENTER_LEFT);

            double size = 128.0;
            javafx.scene.canvas.Canvas canvas = new javafx.scene.canvas.Canvas(size, size);
            javafx.scene.canvas.GraphicsContext gc = canvas.getGraphicsContext2D();

            double pad = 6.0;
            double diameter = size - pad * 2;
            double startAngle = 90.0;
            int cIdx = 0;

            VBox legendCol = new VBox(5);
            legendCol.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(legendCol, Priority.ALWAYS);

            for (Map.Entry<String, BigDecimal> entry : depts.entrySet()) {
                BigDecimal val = entry.getValue();
                double ratio = val.doubleValue() / totalMonthly.doubleValue();
                double sweep = ratio * 360.0;
                javafx.scene.paint.Color sliceCol = palette[cIdx % palette.length];
                gc.setFill(sliceCol);
                gc.fillArc(pad, pad, diameter, diameter, startAngle, -sweep, javafx.scene.shape.ArcType.ROUND);
                startAngle -= sweep;

                BigDecimal pct = val.multiply(new BigDecimal("100")).divide(totalMonthly, 1, RoundingMode.HALF_UP);
                HBox legRow = new HBox(8);
                legRow.setAlignment(Pos.CENTER_LEFT);
                Region dot = new Region();
                dot.setMinSize(10, 10);
                dot.setMaxSize(10, 10);
                String hex = ThemePalette.toHex(sliceCol);
                dot.setStyle("-fx-background-color: " + hex + "; -fx-background-radius: 3px;");
                Label lName = new Label(I18n.translateDepartment(entry.getKey()) + " (%" + pct.toPlainString() + ") — " + I18n.formatAmount(val, baseSym));
                lName.setStyle("-fx-font-weight: 700; -fx-font-size: 11.5px;");
                lName.setWrapText(true);
                legRow.getChildren().addAll(dot, lName);
                legendCol.getChildren().add(legRow);
                cIdx++;
            }

            double innerD = diameter * 0.58;
            double innerOff = (size - innerD) / 2.0;
            gc.setFill(ThemePalette.fxBgElevated());
            gc.fillOval(innerOff, innerOff, innerD, innerD);

            StackPane donutStack = new StackPane();
            donutStack.setMinSize(size, size);
            donutStack.setMaxSize(size, size);
            Label centerLbl = new Label(I18n.formatAmount(totalMonthly, baseSym));
            centerLbl.setStyle("-fx-font-weight: 800; -fx-font-size: 11px;");
            donutStack.getChildren().addAll(canvas, centerLbl);

            pieHeaderCard.getChildren().addAll(donutStack, legendCol);
            deptListContainer.getChildren().add(pieHeaderCard);
        }

        for (DepartmentBudgetSummary summary : summaries) {
            String deptName = summary.department();
            String deptDisplay = I18n.translateDepartment(deptName);
            BigDecimal monthlyCost = summary.monthlySpendInBaseCurrency();
            BigDecimal annualCost = monthlyCost.multiply(new BigDecimal("12")).setScale(2, RoundingMode.HALF_UP);

            VBox itemCard = new VBox(6);
            itemCard.getStyleClass().add("elevated-card");
            itemCard.setStyle("-fx-cursor: hand;");
            Tooltip.install(itemCard, new Tooltip(
                    deptDisplay + " — " + I18n.trEn("Tıklayarak bu departmanın aboneliklerini filtreleyin.", "Click to filter subscriptions by this department.")
            ));
            itemCard.setOnMouseClicked(e -> {
                if (onDepartmentDrillDown != null) {
                    onDepartmentDrillDown.accept(deptName);
                }
            });

            HBox topRow = new HBox(10);
            topRow.setAlignment(Pos.CENTER_LEFT);

            Label lblDept = new Label(deptDisplay + " ↗");
            lblDept.getStyleClass().add("section-title");
            lblDept.setWrapText(true);

            Label statusBadge = new Label(formatBudgetStatusLabel(summary.status()));
            statusBadge.getStyleClass().add(resolveStatusBadgeClass(summary.status()));
            statusBadge.setMinWidth(Region.USE_PREF_SIZE);

            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);

            Label lblAmt = new Label(I18n.formatAmount(monthlyCost, baseSym) + I18n.trEn(" / ay", " / mo"));
            lblAmt.setStyle("-fx-font-weight: 700; -fx-font-size: 13px;");
            lblAmt.setMinWidth(Region.USE_PREF_SIZE);

            Button btnBudget = new Button(I18n.trEn("Bütçe Limiti", "Budget Limit"));
            btnBudget.getStyleClass().add("btn-secondary");
            btnBudget.setMinWidth(Region.USE_PREF_SIZE);
            btnBudget.setOnAction(e -> {
                e.consume();
                promptSetDepartmentBudget(deptName);
            });

            topRow.getChildren().addAll(lblDept, statusBadge, spacer, lblAmt, btnBudget);
            itemCard.getChildren().add(topRow);

            if (summary.hasBudgetLimit()) {
                double ratio = summary.usagePercent().doubleValue() / 100.0;
                ProgressBar bar = new ProgressBar(Math.max(0.02, Math.min(1.0, ratio)));
                bar.setMaxWidth(Double.MAX_VALUE);
                bar.setPrefHeight(6);

                String detailText;
                if (summary.status() == DepartmentBudgetStatus.EXCEEDED) {
                    detailText = I18n.trEn(
                            String.format("Bütçe: %s  •  Kullanım: %%%s  •  Aşım: +%s",
                                    I18n.formatAmount(summary.budgetLimitInBaseCurrency(), baseSym),
                                    summary.usagePercent().toPlainString(),
                                    I18n.formatAmount(summary.exceededAmountInBaseCurrency(), baseSym)),
                            String.format("Budget: %s  •  Usage: %s%%  •  Exceeded: +%s",
                                    I18n.formatAmount(summary.budgetLimitInBaseCurrency(), baseSym),
                                    summary.usagePercent().toPlainString(),
                                    I18n.formatAmount(summary.exceededAmountInBaseCurrency(), baseSym))
                    );
                } else {
                    detailText = I18n.trEn(
                            String.format("Bütçe: %s  •  Kullanım: %%%s  •  Kalan: %s",
                                    I18n.formatAmount(summary.budgetLimitInBaseCurrency(), baseSym),
                                    summary.usagePercent().toPlainString(),
                                    I18n.formatAmount(summary.remainingBudgetInBaseCurrency(), baseSym)),
                            String.format("Budget: %s  •  Usage: %s%%  •  Remaining: %s",
                                    I18n.formatAmount(summary.budgetLimitInBaseCurrency(), baseSym),
                                    summary.usagePercent().toPlainString(),
                                    I18n.formatAmount(summary.remainingBudgetInBaseCurrency(), baseSym))
                    );
                }
                Label lblBudgetSub = new Label(detailText);
                lblBudgetSub.getStyleClass().add("card-metric-sub");
                lblBudgetSub.setWrapText(true);
                itemCard.getChildren().addAll(bar, lblBudgetSub);
            } else {
                Label lblAnnualSub = new Label(I18n.trEn(
                        "Yıllık Tahmini Yük: " + I18n.formatAmount(annualCost, baseSym),
                        "Estimated Annual Spend: " + I18n.formatAmount(annualCost, baseSym)
                ));
                lblAnnualSub.getStyleClass().add("card-metric-sub");
                lblAnnualSub.setWrapText(true);
                itemCard.getChildren().add(lblAnnualSub);
            }

            deptListContainer.getChildren().add(itemCard);
        }
    }

    private String formatBudgetStatusLabel(DepartmentBudgetStatus status) {
        return switch (status) {
            case NORMAL -> I18n.trEn("Normal (Limit İçi)", "Within Budget");
            case WARNING -> I18n.trEn("Uyarı (%80+)", "Warning (80%+)");
            case EXCEEDED -> I18n.trEn("Bütçe Limiti Aşıldı", "Budget Exceeded");
            case UNSET, UNCONFIGURED -> I18n.trEn("Limit Tanımsız", "No Limit Set");
        };
    }

    private String resolveStatusBadgeClass(DepartmentBudgetStatus status) {
        return switch (status) {
            case NORMAL -> "badge-success";
            case WARNING -> "badge-warning";
            case EXCEEDED -> "badge-danger";
            case UNSET, UNCONFIGURED -> "badge-purple";
        };
    }

    @Override
    public void onRecordAdded(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        refreshContent();
    }

    @Override
    public void onRecordRemoved(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        refreshContent();
    }

    @Override
    public void onRecordUpdated(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
        refreshContent();
    }

    @Override
    public void onBudgetLimitChanged(BigDecimal newLimitInTRY, BigDecimal currentMonthlyTotalInTRY) {
        refreshContent();
    }

    @Override
    public void onExchangeRatesUpdated(BigDecimal currentMonthlyTotalInTRY) {
        refreshContent();
    }

    @Override
    public void onBudgetExceeded(BudgetExceededException exception) {
        refreshContent();
    }
}
