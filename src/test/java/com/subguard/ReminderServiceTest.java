package com.subguard;

import com.subguard.model.*;
import com.subguard.model.Currency;
import com.subguard.service.FileReminderDeliveryStore;
import com.subguard.service.ReminderService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

class ReminderServiceTest {
    @TempDir Path directory;
    private final List<FinancialRecord> records = new ArrayList<>();
    private final List<ReminderService.Reminder> delivered = new ArrayList<>();

    private Subscription addSubscription(String id, String workspace, LocalDate start, int days) {
        var sub = new MonthlySubscription(id, id, new BigDecimal("100"), Currency.TRY, Category.SOFTWARE,
                start, start, true, "test@example.com");
        sub.setWorkspaceId(workspace); sub.setReminderDaysBefore(days); records.add(sub);
        return sub;
    }

    private ReminderService service(String workspace, String date) {
        return service(workspace, date, r -> { delivered.add(r); return true; });
    }

    private ReminderService service(String workspace, String date, Predicate<ReminderService.Reminder> notifier) {
        Clock clock = Clock.fixed(Instant.parse(date + "T12:00:00Z"), ZoneOffset.UTC);
        return new ReminderService(workspace, () -> records, clock,
                new FileReminderDeliveryStore(directory, workspace), notifier);
    }

    @Test
    void usesConfiguredLeadTimeAndPersistsDeliveryAcrossRestarts() {
        addSubscription("subscription", "ws", LocalDate.of(2026, 10, 31), 14);
        try (var before = service("ws", "2026-10-16")) { before.checkNow(); }
        assertTrue(delivered.isEmpty());
        try (var due = service("ws", "2026-10-17")) { due.checkNow(); due.checkNow(); }
        assertEquals(1, delivered.size());
        try (var restarted = service("ws", "2026-10-20")) { restarted.checkNow(); }
        assertEquals(1, delivered.size());
        try (var nextMonth = service("ws", "2026-11-16")) { nextMonth.checkNow(); }
        assertEquals(2, delivered.size());
        assertEquals(LocalDate.of(2026, 11, 30), delivered.get(1).targetDate());
    }

    @Test
    void usesCancellationDateAndCatchesAnOverduePlanOnNextOpen() {
        var sub = addSubscription("subscription", "ws", LocalDate.of(2026, 10, 31), 3);
        sub.scheduleCancellationPlan(LocalDate.of(2026, 10, 20), 3, "Cancel before renewal");
        try (var before = service("ws", "2026-10-16")) { before.checkNow(); }
        assertTrue(delivered.isEmpty());
        try (var missed = service("ws", "2026-10-22")) { missed.checkNow(); }
        assertEquals(1, delivered.size());
        assertEquals("cancellation", delivered.get(0).kind());
        assertEquals(LocalDate.of(2026, 10, 20), delivered.get(0).targetDate());
        try (var reopened = service("ws", "2026-10-23")) { reopened.checkNow(); }
        assertEquals(1, delivered.size());
        sub.clearCancellationPlan();
        try (var cleared = service("ws", "2026-10-24")) { cleared.checkNow(); }
        assertEquals(1, delivered.size());
    }

    @Test
    void inactiveAndOtherWorkspacesNeverNotifyAndLogoutStopsPolling() {
        var inactive = addSubscription("inactive", "ws", LocalDate.of(2026, 10, 20), 14);
        inactive.setActive(false);
        addSubscription("other", "other-ws", LocalDate.of(2026, 10, 20), 14);
        var current = service("ws", "2026-10-20");
        current.checkNow(); assertTrue(delivered.isEmpty());
        current.start(); current.close();
        inactive.setActive(true);
        current.checkNow(); current.start();
        assertTrue(delivered.isEmpty());
    }

    @Test
    void failedDeliveryIsRetriedAndZeroDayReminderWaitsForTheDueDate() {
        addSubscription("subscription", "ws", LocalDate.of(2026, 10, 20), 0);
        try (var early = service("ws", "2026-10-19")) { early.checkNow(); }
        assertTrue(delivered.isEmpty());
        try (var unsupported = service("ws", "2026-10-20", r -> false)) { unsupported.checkNow(); }
        try (var retry = service("ws", "2026-10-20")) { retry.checkNow(); retry.checkNow(); }
        assertEquals(1, delivered.size());
    }

    @Test
    void changedPlanCanNotifyAgainWithoutCrossWorkspaceSuppression() {
        var sub = addSubscription("same-id", "ws", LocalDate.of(2026, 10, 31), 3);
        sub.scheduleCancellationPlan(LocalDate.of(2026, 10, 20), 3, "first");
        try (var first = service("ws", "2026-10-17")) { first.checkNow(); }
        sub.scheduleCancellationPlan(LocalDate.of(2026, 10, 21), 3, "changed");
        try (var changed = service("ws", "2026-10-18")) { changed.checkNow(); }
        assertEquals(2, delivered.size());
        var other = addSubscription("same-id", "other", LocalDate.of(2026, 10, 31), 3);
        other.scheduleCancellationPlan(LocalDate.of(2026, 10, 21), 3, "other");
        try (var secondWorkspace = service("other", "2026-10-18")) { secondWorkspace.checkNow(); }
        assertEquals(3, delivered.size());
    }

    @Test
    void respectsAccountTimeZoneAtTheDateBoundaryAndFallsBackSafelyForInvalidZone() {
        addSubscription("subscription", "ws", LocalDate.of(2026, 10, 20), 0);
        Clock istanbul = Clock.fixed(Instant.parse("2026-10-19T21:30:00Z"),
                ReminderService.resolveZoneId("Europe/Istanbul"));
        try (var service = new ReminderService("ws", () -> records, istanbul,
                new FileReminderDeliveryStore(directory, "ws"), r -> { delivered.add(r); return true; })) {
            service.checkNow();
        }
        assertEquals(1, delivered.size());
        assertEquals(ZoneId.systemDefault(), ReminderService.resolveZoneId("Invalid/Timezone_ID"));
        assertEquals(ZoneId.systemDefault(), ReminderService.resolveZoneId(""));
    }
}
