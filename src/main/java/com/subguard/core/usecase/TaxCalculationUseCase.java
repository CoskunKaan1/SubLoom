package com.subguard.core.usecase;

import com.subguard.model.Currency;
import com.subguard.model.FinancialRecord;
import com.subguard.model.Subscription;
import com.subguard.pattern.strategy.ExchangeRateProvider;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.Objects;

/**
 * Clean Architecture Use-Case: Şirket hesapları ve profesyonel finansal raporlama için
 * Katma Değer Vergisi (KDV), Yurt Dışı SaaS Sorumlu Sıfatıyla KDV (KDV-2) ve Stopaj (Muhtasar)
 * hesaplamalarını saf Java katmanında gerçekleştiren iş mantığı sınıfı.
 * Hiçbir JavaFX veya UI paketine bağımlı değildir.
 */
public class TaxCalculationUseCase {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    /**
     * Tek bir finansal kaydın veya aboneliğin detaylı vergi dökümü.
     *
     * @param netAmount              Efektif net taban harcama (koltuk çarpanı dahil)
     * @param vatRate                KDV oranı (%) (ör. 20, 10, 0)
     * @param vatAmount              Hesaplanan KDV tutarı
     * @param reverseChargeVat       Yurt dışı SaaS sorumlu sıfatıyla KDV (KDV-2) uygulanıyor mu?
     * @param reverseChargeVatAmount KDV-2 kapsamında vergi dairesine ödenecek sorumlu sıfatıyla KDV tutarı
     * @param withholdingRate        Stopaj oranı (%) (ör. 20, 15, 0)
     * @param withholdingAmount      Stopaj kesintisi tutarı (Muhtasar beyanname ile vergi dairesine ödenecek)
     * @param vendorPayableAmount    Satıcıya/Sağlayıcıya fiilen ödenecek net nakit tutarı
     * @param totalCashOutflow       Toplam brüt nakit çıkışı (Net + KDV)
     * @param currency               Hesaplamanın yapıldığı para birimi
     */
    public record TaxBreakdown(
            BigDecimal netAmount,
            BigDecimal vatRate,
            BigDecimal vatAmount,
            boolean reverseChargeVat,
            BigDecimal reverseChargeVatAmount,
            BigDecimal withholdingRate,
            BigDecimal withholdingAmount,
            BigDecimal vendorPayableAmount,
            BigDecimal totalCashOutflow,
            Currency currency
    ) {}

    /**
     * Çoklu abonelik ve harcama kayıtları için toplu vergi ve nakit yükü özeti.
     */
    public record TaxSummary(
            BigDecimal totalNetAmount,
            BigDecimal totalStandardVatAmount,
            BigDecimal totalReverseChargeVatAmount,
            BigDecimal totalWithholdingAmount,
            BigDecimal totalVendorPayable,
            BigDecimal totalGrossCashOutflow,
            Currency currency
    ) {}

    /**
     * Verilen kaydın kendi orijinal para birimindeki vergi dökümünü hesaplar.
     */
    public TaxBreakdown calculateRecordTaxes(FinancialRecord record) {
        Objects.requireNonNull(record, "record boş olamaz");
        BigDecimal netAmount = record.getEffectiveBaseAmount();
        return computeTaxBreakdown(
                netAmount,
                record.getVatRate(),
                record.isReverseChargeVat(),
                record.getWithholdingRate(),
                record.getCurrency()
        );
    }

    /**
     * Verilen kaydın efektif taban tutarını hedef para birimine dönüştürerek vergi dökümünü hesaplar.
     */
    public TaxBreakdown calculateRecordTaxes(FinancialRecord record,
                                            ExchangeRateProvider rateProvider,
                                            Currency targetCurrency) {
        Objects.requireNonNull(record, "record boş olamaz");
        Objects.requireNonNull(rateProvider, "rateProvider boş olamaz");
        Currency target = targetCurrency == null ? Currency.TRY : targetCurrency;

        BigDecimal baseNet = record.getEffectiveBaseAmount();
        BigDecimal convertedNet = record.getCurrency() == target
                ? baseNet
                : rateProvider.convert(baseNet, record.getCurrency(), target);

        return computeTaxBreakdown(
                convertedNet,
                record.getVatRate(),
                record.isReverseChargeVat(),
                record.getWithholdingRate(),
                target
        );
    }

    /**
     * Aboneliğin aylık yakım (monthly burn) maliyeti üzerinden hedef para biriminde aylık vergi yükünü hesaplar.
     */
    public TaxBreakdown calculateMonthlySubscriptionTaxes(Subscription subscription,
                                                         ExchangeRateProvider rateProvider,
                                                         Currency targetCurrency) {
        Objects.requireNonNull(subscription, "subscription boş olamaz");
        Objects.requireNonNull(rateProvider, "rateProvider boş olamaz");
        Currency target = targetCurrency == null ? Currency.TRY : targetCurrency;

        BigDecimal monthlyNet = subscription.calculateMonthlyCost(rateProvider, target);
        return computeTaxBreakdown(
                monthlyNet,
                subscription.getVatRate(),
                subscription.isReverseChargeVat(),
                subscription.getWithholdingRate(),
                target
        );
    }

    /**
     * Verilen tüm kayıtların (veya seçili aktif aboneliklerin) hedef para birimindeki kümülatif vergi özetini hesaplar.
     */
    public TaxSummary calculateAggregateTaxes(Collection<? extends FinancialRecord> records,
                                              ExchangeRateProvider rateProvider,
                                              Currency targetCurrency) {
        Currency target = targetCurrency == null ? Currency.TRY : targetCurrency;
        BigDecimal sumNet = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal sumStandardVat = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal sumReverseVat = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal sumWithholding = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal sumVendorPayable = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal sumTotalOutflow = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        if (records == null || records.isEmpty()) {
            return new TaxSummary(sumNet, sumStandardVat, sumReverseVat, sumWithholding, sumVendorPayable, sumTotalOutflow, target);
        }

        for (FinancialRecord rec : records) {
            TaxBreakdown b = calculateRecordTaxes(rec, rateProvider, target);
            sumNet = sumNet.add(b.netAmount());
            if (b.reverseChargeVat()) {
                sumReverseVat = sumReverseVat.add(b.reverseChargeVatAmount());
            } else {
                sumStandardVat = sumStandardVat.add(b.vatAmount());
            }
            sumWithholding = sumWithholding.add(b.withholdingAmount());
            sumVendorPayable = sumVendorPayable.add(b.vendorPayableAmount());
            sumTotalOutflow = sumTotalOutflow.add(b.totalCashOutflow());
        }

        return new TaxSummary(
                sumNet.setScale(2, RoundingMode.HALF_UP),
                sumStandardVat.setScale(2, RoundingMode.HALF_UP),
                sumReverseVat.setScale(2, RoundingMode.HALF_UP),
                sumWithholding.setScale(2, RoundingMode.HALF_UP),
                sumVendorPayable.setScale(2, RoundingMode.HALF_UP),
                sumTotalOutflow.setScale(2, RoundingMode.HALF_UP),
                target
        );
    }

    private static TaxBreakdown computeTaxBreakdown(BigDecimal netAmount,
                                                    BigDecimal vatRate,
                                                    boolean reverseChargeVat,
                                                    BigDecimal withholdingRate,
                                                    Currency currency) {
        BigDecimal safeNet = netAmount == null ? BigDecimal.ZERO : netAmount.setScale(2, RoundingMode.HALF_UP);
        BigDecimal safeVatRate = vatRate == null || vatRate.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : vatRate;
        BigDecimal safeWithholdingRate = withholdingRate == null || withholdingRate.compareTo(BigDecimal.ZERO) < 0
                ? BigDecimal.ZERO : withholdingRate;

        // KDV Tutarı: Net * (Oran / 100)
        BigDecimal vatAmount = safeNet.multiply(safeVatRate)
                .divide(HUNDRED, 2, RoundingMode.HALF_UP);

        // Stopaj Tutarı: Net * (Stopaj Oranı / 100)
        BigDecimal withholdingAmount = safeNet.multiply(safeWithholdingRate)
                .divide(HUNDRED, 2, RoundingMode.HALF_UP);

        BigDecimal reverseChargeVatAmount;
        BigDecimal vendorPayableAmount;

        if (reverseChargeVat) {
            // Yurt dışı SaaS KDV-2: KDV satıcıya ödenmez, sorumlu sıfatıyla şirketin vergi dairesine beyan edilir
            reverseChargeVatAmount = vatAmount;
            // Satıcıya ödenecek fatura bedeli: Net - Stopaj (stopaj varsa)
            vendorPayableAmount = safeNet.subtract(withholdingAmount).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        } else {
            // Standart KDV: Satıcı faturasına KDV eklenir, stopaj varsa netten düşülüp devlete yatırılır
            reverseChargeVatAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            vendorPayableAmount = safeNet.add(vatAmount).subtract(withholdingAmount).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        }

        // Toplam Şirket Nakit Çıkışı (Satıcı + Vergi Dairesi): Net Tutar + KDV Tutarı
        BigDecimal totalCashOutflow = safeNet.add(vatAmount).setScale(2, RoundingMode.HALF_UP);

        return new TaxBreakdown(
                safeNet,
                safeVatRate,
                vatAmount,
                reverseChargeVat,
                reverseChargeVatAmount,
                safeWithholdingRate,
                withholdingAmount,
                vendorPayableAmount,
                totalCashOutflow,
                currency
        );
    }
}
