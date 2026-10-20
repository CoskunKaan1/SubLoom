package com.subguard.ui;

import com.subguard.exception.BudgetExceededException;
import com.subguard.model.FinancialRecord;
import com.subguard.model.Subscription;
import com.subguard.pattern.observer.BudgetObserver;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.util.I18n;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Şirket Yönetimi (AccountType.COMPANY) Arayüzüne Özel JavaFX Modülü:
 * 1. Kurumsal Lisans Koltukları ve Kullanım Doluluğu (Seat Utilization)
 * 2. Departman / Ekip Bazlı Aylık ve Yıllık Maliyet Dağılımı
 */
public class CompanyLicenseAndDeptPanel extends HBox implements BudgetObserver {

    private final BudgetAnalysisService budgetService;
    private final Runnable onDataModified;

    private final VBox licenseListContainer = new VBox(8);
    private final VBox deptListContainer = new VBox(8);
    private final Label lblLicenseSummaryBanner = new Label();

    public CompanyLicenseAndDeptPanel(BudgetAnalysisService budgetService, Runnable onDataModified) {
        super(16);
        this.budgetService = budgetService;
        this.onDataModified = onDataModified;

        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        VBox leftCard = createLicenseUtilizationCard();
        VBox rightCard = createDepartmentBreakdownCard();
        HBox.setHgrow(leftCard, Priority.ALWAYS);
        HBox.setHgrow(rightCard, Priority.ALWAYS);

        getChildren().addAll(leftCard, rightCard);
        refreshContent();
    }

    private VBox createLicenseUtilizationCard() {
        VBox card = new VBox(12);
        card.getStyleClass().add("surface-card");
        card.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        VBox header = new VBox(6);
        Label title = new Label(I18n.trEn("LİSANS KOLTUKLARI VE KULLANIM DOLULUĞU", "LICENSE SEATS & UTILIZATION"));
        title.getStyleClass().add("section-title");
        Label sub = new Label(I18n.trEn("Şirket aboneliklerindeki toplam koltuk (seat) kapasitesi ve aktif kullanım durumu",
                "Total license seat capacity and active utilization across company subscriptions"));
        sub.getStyleClass().add("page-subtitle");

        lblLicenseSummaryBanner.getStyleClass().add("badge-info");
        lblLicenseSummaryBanner.setMaxWidth(Double.MAX_VALUE);
        lblLicenseSummaryBanner.setPadding(new Insets(8, 12, 8, 12));

        header.getChildren().addAll(title, sub, lblLicenseSummaryBanner);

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

        VBox header = new VBox(4);
        Label title = new Label(I18n.trEn("DEPARTMAN VE EKİP MALİYET DAĞILIMI", "DEPARTMENT & TEAM COST BREAKDOWN"));
        title.getStyleClass().add("section-title");
        Label sub = new Label(I18n.trEn("Hangi departman veya ekip için aylık ve yıllık ne kadar yazılım bütçesi ayrılıyor?",
                "Monthly and annual software spend breakdown by department or team"));
        sub.getStyleClass().add("page-subtitle");
        header.getChildren().addAll(title, sub);

        ScrollPane scroll = new ScrollPane(deptListContainer);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        card.getChildren().addAll(header, scroll);
        return card;
    }

    public final void applyThemeStyles() {
        refreshContent();
    }

    public final void refreshContent() {
        populateLicenses();
        populateDepartments();
    }

    private void populateLicenses() {
        licenseListContainer.getChildren().clear();
        int totalSeats = budgetService.getTotalLicenseSeats();
        int usedSeats = budgetService.getUsedLicenseSeats();
        int idleSeats = Math.max(0, totalSeats - usedSeats);
        int utilPct = totalSeats > 0 ? Math.round((usedSeats * 100f) / totalSeats) : 0;

        lblLicenseSummaryBanner.setText(I18n.trEn(
                String.format("Toplam Lisans: %d Koltuk  •  Kullanılan: %d (%%%d Doluluk)  •  Boşta: %d Koltuk",
                        totalSeats, usedSeats, utilPct, idleSeats),
                String.format("Total Seats: %d  •  Used: %d (%d%% Utilization)  •  Available: %d Seats",
                        totalSeats, usedSeats, utilPct, idleSeats)
        ));

        List<Subscription> activeSubs = budgetService.getAllRecords().stream()
                .filter(Subscription.class::isInstance)
                .map(Subscription.class::cast)
                .filter(Subscription::isActive)
                .toList();

        if (activeSubs.isEmpty()) {
            Label empty = new Label(I18n.trEn("Aktif şirket aboneliği bulunmuyor.", "No active company subscriptions."));
            empty.getStyleClass().add("page-subtitle");
            empty.setPadding(new Insets(16, 4, 16, 4));
            licenseListContainer.getChildren().add(empty);
            return;
        }

        for (Subscription sub : activeSubs) {
            HBox item = new HBox(12);
            item.getStyleClass().add("elevated-card");
            item.setAlignment(Pos.CENTER_LEFT);

            int used = sub.getLicenseUsedSeats();
            int total = sub.getLicenseTotalSeats();
            int pct = total > 0 ? Math.round((used * 100f) / total) : 100;
            String badgeClass = pct < 60 ? "badge-warning" : "badge-success";

            Label badge = new Label(used + " / " + total + I18n.trEn(" Lisans", " Seats"));
            badge.getStyleClass().add(badgeClass);
            badge.setMinWidth(96);
            badge.setAlignment(Pos.CENTER);

            VBox mid = new VBox(2);
            HBox.setHgrow(mid, Priority.ALWAYS);
            Label lblName = new Label(sub.getTitle() + "  •  " + sub.getDepartment());
            lblName.getStyleClass().add("section-title");

            BigDecimal monthlyTRY = sub.calculateMonthlyCostInTRY(budgetService.getExchangeRateProvider());
            BigDecimal perSeatTRY = total > 0
                    ? monthlyTRY.divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP)
                    : monthlyTRY;

            Label lblMeta = new Label(I18n.trEn(
                    String.format("Doluluk: %%%d  |  Koltuk Başına Maliyet: %.2f ₺/ay", pct, perSeatTRY),
                    String.format("Utilization: %d%%  |  Cost per Seat: %.2f ₺/mo", pct, perSeatTRY)
            ));
            lblMeta.getStyleClass().add("card-metric-sub");
            mid.getChildren().addAll(lblName, lblMeta);

            Button btnEditSeats = new Button(I18n.trEn("Koltuk Düzenle", "Edit Seats"));
            btnEditSeats.getStyleClass().add("btn-secondary");
            FxAnimations.attachButtonMicroInteraction(btnEditSeats);
            btnEditSeats.setOnAction(e -> promptUpdateSeats(sub));

            item.getChildren().addAll(badge, mid, btnEditSeats);
            licenseListContainer.getChildren().add(item);
        }
    }

    private void promptUpdateSeats(Subscription sub) {
        Dialog<ButtonType> dialog = new Dialog<>();
        if (getScene() != null && getScene().getWindow() != null) {
            dialog.initOwner(getScene().getWindow());
        }
        dialog.setTitle(sub.getTitle() + " — " + I18n.trEn("Lisans Sayısını Güncelle", "Update License Seats"));

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(14));

        TextField txtTotal = new TextField(String.valueOf(sub.getLicenseTotalSeats()));
        TextField txtUsed = new TextField(String.valueOf(sub.getLicenseUsedSeats()));

        grid.add(new Label(I18n.trEn("Toplam Lisans Koltuğu:", "Total License Seats:")), 0, 0);
        grid.add(txtTotal, 1, 0);
        grid.add(new Label(I18n.trEn("Kullanılan Lisans Koltuğu:", "Used License Seats:")), 0, 1);
        grid.add(txtUsed, 1, 1);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            try {
                int total = Integer.parseInt(txtTotal.getText().trim());
                int used = Integer.parseInt(txtUsed.getText().trim());
                sub.setLicenseTotalSeats(total);
                sub.setLicenseUsedSeats(used);
                budgetService.updateRecord(sub);
                if (onDataModified != null) onDataModified.run();
                refreshContent();
            } catch (NumberFormatException ex) {
                Alert err = new Alert(Alert.AlertType.ERROR,
                        I18n.trEn("Lütfen geçerli tam sayılar girin.", "Please enter valid integer seat counts."),
                        ButtonType.OK);
                err.showAndWait();
            }
        }
    }

    private void populateDepartments() {
        deptListContainer.getChildren().clear();
        Map<String, BigDecimal> depts = budgetService.getDepartmentBreakdownInTRY();
        BigDecimal totalMonthly = budgetService.calculateTotalMonthlyCostInTRY();

        if (depts.isEmpty() || totalMonthly.compareTo(BigDecimal.ZERO) <= 0) {
            Label empty = new Label(I18n.trEn("Departman maliyet verisi bulunmuyor.", "No department cost data available."));
            empty.getStyleClass().add("page-subtitle");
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

        // Departman Pasta / Donut Grafiği Özeti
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
            String hex = String.format("#%02x%02x%02x",
                    (int) Math.round(sliceCol.getRed() * 255),
                    (int) Math.round(sliceCol.getGreen() * 255),
                    (int) Math.round(sliceCol.getBlue() * 255));
            dot.setStyle("-fx-background-color: " + hex + "; -fx-background-radius: 3px;");
            Label lName = new Label(entry.getKey() + " (%" + pct.toPlainString() + ")");
            lName.setStyle("-fx-font-weight: 700; -fx-font-size: 11.5px;");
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
        Label centerLbl = new Label(String.format("%.0f ₺", totalMonthly));
        centerLbl.setStyle("-fx-font-weight: 800; -fx-font-size: 12px;");
        donutStack.getChildren().addAll(canvas, centerLbl);

        pieHeaderCard.getChildren().addAll(donutStack, legendCol);
        deptListContainer.getChildren().add(pieHeaderCard);

        for (Map.Entry<String, BigDecimal> entry : depts.entrySet()) {
            String deptName = entry.getKey();
            BigDecimal monthlyCost = entry.getValue();
            BigDecimal annualCost = monthlyCost.multiply(new BigDecimal("12")).setScale(2, RoundingMode.HALF_UP);
            BigDecimal pct = monthlyCost.multiply(new BigDecimal("100")).divide(totalMonthly, 1, RoundingMode.HALF_UP);

            HBox item = new HBox(12);
            item.getStyleClass().add("elevated-card");
            item.setAlignment(Pos.CENTER_LEFT);

            Label badge = new Label("%" + pct.toPlainString());
            badge.getStyleClass().add("badge-purple");
            badge.setMinWidth(68);
            badge.setAlignment(Pos.CENTER);

            VBox mid = new VBox(2);
            HBox.setHgrow(mid, Priority.ALWAYS);
            Label lblDept = new Label(deptName);
            lblDept.getStyleClass().add("section-title");

            Label lblSub = new Label(I18n.trEn(
                    String.format("Yıllık Tahmini Yük: %.2f ₺", annualCost),
                    String.format("Estimated Annual Spend: %.2f ₺", annualCost)
            ));
            lblSub.getStyleClass().add("card-metric-sub");
            mid.getChildren().addAll(lblDept, lblSub);

            Label lblAmt = new Label(String.format(I18n.trEn("%.2f ₺ / ay", "%.2f ₺ / mo"), monthlyCost));
            lblAmt.setStyle("-fx-font-weight: 700; -fx-font-size: 13px;");

            item.getChildren().addAll(badge, mid, lblAmt);
            deptListContainer.getChildren().add(item);
        }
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
