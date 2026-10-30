package com.subguard;

import com.subguard.core.usecase.SubscriptionManagementUseCase;
import com.subguard.exception.EntityNotFoundException;
import com.subguard.exception.InvalidAmountException;
import com.subguard.model.AnnualSubscription;
import com.subguard.model.AuditLogEntry;
import com.subguard.model.Category;
import com.subguard.model.Currency;
import com.subguard.model.MonthlySubscription;
import com.subguard.model.PriceHistoryEntry;
import com.subguard.model.Subscription;
import com.subguard.repository.InMemoryFinancialRepository;
import com.subguard.service.BudgetAnalysisService.BulkUpdateSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Faz 4.2: Clean Architecture {@link SubscriptionManagementUseCase} birim testleri.
 */
class SubscriptionManagementUseCaseTest {

    private InMemoryFinancialRepository portAdapter;
    private SubscriptionManagementUseCase useCase;

    @BeforeEach
    void setUp() {
        portAdapter = new InMemoryFinancialRepository();
        useCase = new SubscriptionManagementUseCase(portAdapter, portAdapter);
    }

    @Test
    @DisplayName("Yeni abonelik eklendiğinde kaydedilmeli ve denetim izi (Audit Log) oluşturulmalı")
    void shouldAddSubscriptionAndCreateAuditLog() {
        MonthlySubscription sub = new MonthlySubscription(
                "ChatGPT Plus", new BigDecimal("20.00"), Currency.USD,
                Category.SOFTWARE, LocalDate.of(2026, 10, 1), "dev@subloom.io"
        );
        sub.setWorkspaceId("ws-dev");

        useCase.addRecord(sub);

        assertEquals(1, useCase.findAllRecords().size());
        List<AuditLogEntry> logs = portAdapter.findAllAuditLogs();
        assertFalse(logs.isEmpty());
        assertEquals("KAYIT_EKLENDI", logs.get(0).getActionType());
        assertEquals("ChatGPT Plus", logs.get(0).getTargetEntity());
    }

    @Test
    @DisplayName("Abonelik fiyatı güncellendiğinde otomatik olarak fiyat geçmişi (PriceHistoryEntry) üretilmeli")
    void shouldRecordPriceHistoryOnPriceUpdate() {
        MonthlySubscription sub = new MonthlySubscription(
                "Netflix (Standart Plan)", new BigDecimal("149.99"), Currency.TRY,
                Category.STREAMING, LocalDate.of(2026, 1, 15), "user@subloom.io"
        );
        useCase.addRecord(sub);

        MonthlySubscription updated = new MonthlySubscription(
                sub.getId(), sub.getTitle(), new BigDecimal("229.99"), Currency.TRY,
                Category.STREAMING, sub.getCreatedAt(), sub.getBillingStartDate(),
                true, sub.getAssociatedEmail()
        );
        useCase.updateRecord(updated, LocalDate.of(2026, 10, 15), "PRICE_INCREASE");

        List<PriceHistoryEntry> history = portAdapter.findPriceHistoryBySubscription(sub.getId());
        assertEquals(1, history.size());
        assertEquals(new BigDecimal("149.99"), history.get(0).getOldPrice());
        assertEquals(new BigDecimal("229.99"), history.get(0).getNewPrice());
    }

    @Test
    @DisplayName("İptal planlama ve iptal planı temizleme işlemleri doğru çalışmalı")
    void shouldScheduleAndClearCancellationPlan() {
        MonthlySubscription sub = new MonthlySubscription(
                "Adobe Creative Cloud", new BigDecimal("59.99"), Currency.USD,
                Category.SOFTWARE, LocalDate.of(2026, 5, 10), "design@subloom.io"
        );
        useCase.addRecord(sub);

        LocalDate targetCancelDate = LocalDate.of(2026, 11, 5);
        Subscription scheduled = useCase.scheduleCancellationPlan(sub.getId(), targetCancelDate, 7, "Maliyet optimizasyonu");

        assertTrue(scheduled.isCancellationPlanned());
        assertEquals(targetCancelDate, scheduled.getPlannedCancellationDate());
        assertEquals(7, scheduled.getReminderDaysBefore());
        assertEquals("Maliyet optimizasyonu", scheduled.getCancellationReason());

        Subscription cleared = useCase.clearCancellationPlan(sub.getId());
        assertFalse(cleared.isCancellationPlanned());
        assertNull(cleared.getPlannedCancellationDate());
    }

    @Test
    @DisplayName("Toplu düzenleme, aktiflik değiştirme ve silme işlemleri denetim iziyle çalışmalı")
    void shouldPerformBulkOperationsAndDelete() {
        MonthlySubscription s1 = new MonthlySubscription(
                "Slack Pro", new BigDecimal("8.75"), Currency.USD,
                Category.SOFTWARE, LocalDate.now(), "team@subloom.io"
        );
        MonthlySubscription s2 = new MonthlySubscription(
                "Figma Professional", new BigDecimal("15.00"), Currency.USD,
                Category.SOFTWARE, LocalDate.now(), "design@subloom.io"
        );
        useCase.addRecord(s1);
        useCase.addRecord(s2);

        BulkUpdateSpec spec = new BulkUpdateSpec(
                Category.CLOUD, "Mühendislik", "Kurumsal Kart", null,
                false, 14, null, null, null, null, null
        );
        int updated = useCase.bulkUpdateRecords(List.of(s1.getId(), s2.getId()), spec);
        assertEquals(2, updated);

        Subscription reloaded = (Subscription) useCase.findById(s1.getId()).orElseThrow();
        assertEquals("Mühendislik", reloaded.getDepartment());
        assertFalse(reloaded.isActive());
        assertEquals(14, reloaded.getReminderDaysBefore());

        int toggled = useCase.bulkToggleActive(List.of(s1.getId(), s2.getId()));
        assertEquals(2, toggled);
        assertTrue(((Subscription) useCase.findById(s1.getId()).orElseThrow()).isActive());

        int deleted = useCase.bulkDeleteRecords(List.of(s1.getId(), s2.getId()));
        assertEquals(2, deleted);
        assertEquals(0, useCase.findAllRecords().size());
        assertThrows(EntityNotFoundException.class, () -> useCase.deleteRecord(s1.getId()));
    }

    @Test
    @DisplayName("Aylık abonelik katalog eşleşmesiyle yıllık plana dönüştürülmeli ve çalışan offboarding yapılmalı")
    void shouldConvertMonthlyToAnnualAndOffboardMember() {
        MonthlySubscription monthly = new MonthlySubscription(
                "JetBrains All Products Pack (Aylık)", new BigDecimal("28.90"), Currency.USD,
                Category.SOFTWARE, LocalDate.now(), "kaan@company.com"
        );
        monthly.setLicenseTotalSeats(5);
        monthly.setLicenseUsedSeats(3);
        monthly.setAssignedMembers("kaan@company.com, ayse@company.com, ali@company.com");
        useCase.addRecord(monthly);

        int offboarded = useCase.offboardMemberFromAllSubscriptions("ayse@company.com");
        assertEquals(1, offboarded);

        MonthlySubscription afterOffboard = (MonthlySubscription) useCase.findById(monthly.getId()).orElseThrow();
        assertFalse(afterOffboard.hasAssignedMember("ayse@company.com"));
        assertEquals(2, afterOffboard.getLicenseUsedSeats());

        AnnualSubscription annual = useCase.convertMonthlyToAnnual(afterOffboard);
        assertNotNull(annual);
        assertTrue(annual.getDiscountPercent().compareTo(BigDecimal.ZERO) > 0);
        assertEquals(2, annual.getLicenseUsedSeats());
    }

    @Test
    @DisplayName("Geçersiz kayıt doğrulaması uygun istisnaları fırlatmalı")
    void shouldRejectInvalidRecords() {
        assertThrows(IllegalArgumentException.class, () -> useCase.validateRecord(null));
        assertThrows(InvalidAmountException.class, () -> new MonthlySubscription(
                "Test", BigDecimal.ZERO, Currency.TRY, Category.OTHER, LocalDate.now(), "a@b.com"
        ));
    }
}
