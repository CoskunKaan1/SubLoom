package tr.edu.marmara.blm2005.subguard.ui;

import tr.edu.marmara.blm2005.subguard.model.AnnualSubscription;
import tr.edu.marmara.blm2005.subguard.model.FinancialRecord;
import tr.edu.marmara.blm2005.subguard.model.OneTimeExpense;
import tr.edu.marmara.blm2005.subguard.model.Subscription;
import tr.edu.marmara.blm2005.subguard.service.BudgetAnalysisService;

import javax.swing.table.AbstractTableModel;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Finansal kayıtları ve abonelikleri JTable üzerinde çok biçimli (Polymorphic) olarak gösteren tablo modeli.
 */
public class FinancialRecordTableModel extends AbstractTableModel {

    private static final String[] COLUMNS = {
            "ID",
            "Abonelik / Kayıt Adı",
            "Tür / Periyot",
            "Kategori",
            "Orijinal Tutar",
            "Aylık TL Etkisi",
            "Sonraki Ödeme / Tarih",
            "Bağlı E-Posta / Satıcı",
            "Durum"
    };

    private List<FinancialRecord> records = new ArrayList<>();
    private final BudgetAnalysisService budgetService;

    public FinancialRecordTableModel(BudgetAnalysisService budgetService) {
        this.budgetService = budgetService;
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
        return COLUMNS.length;
    }

    @Override
    public String getColumnName(int column) {
        return COLUMNS[column];
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        FinancialRecord record = records.get(rowIndex);
        LocalDate today = LocalDate.now();

        return switch (columnIndex) {
            case 0 -> record.getId();
            case 1 -> record.getTitle();
            case 2 -> {
                if (record instanceof AnnualSubscription annual && annual.getDiscountPercent().compareTo(BigDecimal.ZERO) > 0) {
                    yield record.getRecordTypeLabel() + " (-%" + annual.getDiscountPercent().stripTrailingZeros().toPlainString() + ")";
                }
                yield record.getRecordTypeLabel();
            }
            case 3 -> record.getCategory().getDisplayName();
            case 4 -> String.format("%.2f %s", record.getBaseAmount(), record.getCurrency().getSymbol());
            case 5 -> String.format("%.2f ₺", record.calculateMonthlyCostInTRY(budgetService.getExchangeRateProvider()));
            case 6 -> {
                if (record instanceof Subscription sub) {
                    if (!sub.isActive()) {
                        yield "Duraklatıldı";
                    }
                    long days = sub.getDaysUntilNextBilling(today);
                    yield sub.getNextBillingDate(today) + " (" + days + " gün)";
                } else if (record instanceof OneTimeExpense expense) {
                    yield expense.getPurchaseDate().toString();
                }
                yield "-";
            }
            case 7 -> {
                if (record instanceof Subscription sub) {
                    yield sub.getAssociatedEmail();
                } else if (record instanceof OneTimeExpense expense) {
                    yield expense.getVendor();
                }
                yield "-";
            }
            case 8 -> {
                if (record instanceof Subscription sub) {
                    yield sub.isActive() ? "Aktif" : "Pasif";
                }
                yield "Tek Seferlik";
            }
            default -> "";
        };
    }
}
