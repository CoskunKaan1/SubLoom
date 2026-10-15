package tr.edu.marmara.blm2005.subguard.pattern.observer;

import tr.edu.marmara.blm2005.subguard.exception.BudgetExceededException;
import tr.edu.marmara.blm2005.subguard.model.FinancialRecord;

import java.math.BigDecimal;

/**
 * Observer Tasarım Deseni: Bütçe değişimlerini, kur güncellemelerini ve limit aşım uyarılarını dinleyen arayüz.
 */
public interface BudgetObserver {
    void onRecordAdded(FinancialRecord record, BigDecimal newMonthlyTotalInTRY);

    void onRecordRemoved(FinancialRecord record, BigDecimal newMonthlyTotalInTRY);

    void onBudgetExceeded(BudgetExceededException exception);

    default void onRecordUpdated(FinancialRecord record, BigDecimal newMonthlyTotalInTRY) {
    }

    default void onBudgetLimitChanged(BigDecimal newLimitInTRY, BigDecimal currentMonthlyTotalInTRY) {
    }

    default void onExchangeRatesUpdated(BigDecimal currentMonthlyTotalInTRY) {
    }
}
