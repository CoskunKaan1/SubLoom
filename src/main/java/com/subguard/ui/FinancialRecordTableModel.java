package com.subguard.ui;

import com.subguard.model.AccountType;
import com.subguard.model.AnnualSubscription;
import com.subguard.model.FinancialRecord;
import com.subguard.model.OneTimeExpense;
import com.subguard.model.Subscription;
import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.util.I18n;

import javax.swing.table.AbstractTableModel;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Finansal kayıtları ve abonelikleri JTable üzerinde çok biçimli (Polymorphic) olarak gösteren tablo modeli.
 * Hesap türüne (Kişisel Kullanım veya Şirket Yönetimi) göre sütun başlıklarını ve içeriklerini uyarlar.
 */
public class FinancialRecordTableModel extends AbstractTableModel {

    private List<FinancialRecord> records = new ArrayList<>();
    private final BudgetAnalysisService budgetService;
    private AccountType accountType = AccountType.PERSONAL;

    public FinancialRecordTableModel(BudgetAnalysisService budgetService) {
        this.budgetService = budgetService;
    }

    public void setAccountType(AccountType accountType) {
        this.accountType = accountType != null ? accountType : AccountType.PERSONAL;
        fireTableStructureChanged();
    }

    public AccountType getAccountType() {
        return accountType;
    }

    public void setRecords(List<FinancialRecord> newRecords) {
        this.records = new ArrayList<>(newRecords);
        fireTableDataChanged();
    }

    public FinancialRecord getRecordAt(int rowIndex) {
        if (rowIndex < 0 || rowIndex >= records.size()) {
            return null;
        }
        return records.get(rowIndex);
    }

    @Override
    public int getRowCount() {
        return records.size();
    }

    @Override
    public int getColumnCount() {
        return 9;
    }

    @Override
    public String getColumnName(int column) {
        boolean isCompany = accountType != null && accountType.isCompany();
        return switch (column) {
            case 0 -> "ID";
            case 1 -> isCompany
                    ? I18n.t("Yazılım / Abonelik Adı", "Software / Subscription")
                    : I18n.t("Abonelik Adı", "Subscription Name");
            case 2 -> isCompany
                    ? I18n.t("Departman & Lisans", "Dept & Licenses")
                    : I18n.t("Ödeme Periyodu", "Billing Cycle");
            case 3 -> I18n.t("Kategori", "Category");
            case 4 -> I18n.t("Tutar", "Amount");
            case 5 -> isCompany
                    ? I18n.t("Aylık Maliyet (₺)", "Monthly Cost (₺)")
                    : I18n.t("Aylık Karşılık (₺)", "Monthly (₺)");
            case 6 -> isCompany
                    ? I18n.t("Yenileme Tarihi", "Renewal Date")
                    : I18n.t("Sonraki Ödeme", "Next Billing");
            case 7 -> isCompany
                    ? I18n.t("Sorumlu / İptal Planı", "Owner / Cancel Plan")
                    : I18n.t("İptal / Hatırlatıcı", "Cancel / Reminder");
            case 8 -> I18n.t("Durum", "Status");
            default -> "";
        };
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        FinancialRecord record = records.get(rowIndex);
        LocalDate today = AppConfigManager.getInstance().getReferenceDate();
        boolean isCompany = accountType != null && accountType.isCompany();

        return switch (columnIndex) {
            case 0 -> record.getId();
            case 1 -> record.getTitle();
            case 2 -> {
                if (isCompany) {
                    String dept = record.getDepartment();
                    if (record instanceof Subscription sub) {
                        yield dept + " • " + sub.getLicenseUsedSeats() + "/" + sub.getLicenseTotalSeats()
                                + " " + I18n.t("koltuk", "seats");
                    }
                    yield dept;
                } else {
                    if (record instanceof AnnualSubscription annual && annual.getDiscountPercent().compareTo(BigDecimal.ZERO) > 0) {
                        yield record.getRecordTypeLabel() + " (-%" + annual.getDiscountPercent().stripTrailingZeros().toPlainString() + ")";
                    }
                    yield record.getRecordTypeLabel();
                }
            }
            case 3 -> record.getCategory().getLocalizedName();
            case 4 -> String.format("%.2f %s", record.getBaseAmount(), record.getCurrency().getSymbol());
            case 5 -> String.format("%.2f ₺", record.calculateMonthlyCostInTRY(budgetService.getExchangeRateProvider()));
            case 6 -> {
                if (record instanceof Subscription sub) {
                    if (!sub.isActive()) {
                        yield I18n.t("Duraklatıldı", "Paused");
                    }
                    long days = sub.getDaysUntilNextBilling(today);
                    yield I18n.formatDate(sub.getNextBillingDate(today)) + " (" + days + " " + I18n.t("gün", "d") + ")";
                } else if (record instanceof OneTimeExpense expense) {
                    yield I18n.formatDate(expense.getPurchaseDate());
                }
                yield "-";
            }
            case 7 -> {
                if (record instanceof Subscription sub) {
                    if (sub.isCancellationPlanned() && sub.getPlannedCancellationDate() != null) {
                        yield "" + I18n.t("Planlandı: ", "Planned: ") + I18n.formatDate(sub.getPlannedCancellationDate());
                    }
                    if (isCompany) {
                        yield sub.getAssociatedEmail().isEmpty() ? "-" : sub.getAssociatedEmail();
                    }
                    yield I18n.t("Planlanmadı", "None");
                } else if (record instanceof OneTimeExpense expense) {
                    yield expense.getVendor();
                }
                yield "-";
            }
            case 8 -> {
                if (record instanceof Subscription sub) {
                    if (!sub.isActive()) {
                        yield I18n.t("Pasif", "Paused");
                    }
                    if (sub.isCancellationPlanned()) {
                        yield I18n.t("İptal Planlandı", "Cancel Planned");
                    }
                    yield I18n.t("Aktif", "Active");
                }
                yield I18n.t("Tek Seferlik", "One-Time");
            }
            default -> "";
        };
    }
}
