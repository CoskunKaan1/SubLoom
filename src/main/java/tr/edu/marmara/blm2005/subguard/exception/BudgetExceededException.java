package tr.edu.marmara.blm2005.subguard.exception;

import java.math.BigDecimal;

/**
 * Kullanıcının belirlediği aylık bütçe limiti aşıldığında fırlatılan özel hata sınıfı.
 */
public class BudgetExceededException extends Exception {
    private final BigDecimal monthlyBudgetLimit;
    private final BigDecimal currentMonthlyTotal;
    private final BigDecimal exceededAmount;

    public BudgetExceededException(BigDecimal monthlyBudgetLimit, BigDecimal currentMonthlyTotal) {
        super(String.format(
                "Aylık bütçe limiti aşıldı! Limit: %.2f ₺, Güncel Toplam: %.2f ₺, Aşım Miktarı: %.2f ₺",
                monthlyBudgetLimit,
                currentMonthlyTotal,
                currentMonthlyTotal.subtract(monthlyBudgetLimit)
        ));
        this.monthlyBudgetLimit = monthlyBudgetLimit;
        this.currentMonthlyTotal = currentMonthlyTotal;
        this.exceededAmount = currentMonthlyTotal.subtract(monthlyBudgetLimit);
    }

    public BigDecimal getMonthlyBudgetLimit() {
        return monthlyBudgetLimit;
    }

    public BigDecimal getCurrentMonthlyTotal() {
        return currentMonthlyTotal;
    }

    public BigDecimal getExceededAmount() {
        return exceededAmount;
    }
}
