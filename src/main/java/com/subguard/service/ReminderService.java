package com.subguard.service;

import com.subguard.model.FinancialRecord;
import com.subguard.model.Subscription;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.*;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Polls the active workspace while the application is running. Does not cancel subscriptions. */
public final class ReminderService implements AutoCloseable {
    public record Reminder(String workspaceId, String recordId, String title, String kind,
                           LocalDate targetDate, int daysBefore) {
        public String key() { return recordId + ":" + kind; }
        public String occurrence() { return targetDate + ":" + daysBefore; }
    }

    public interface DeliveryStore {
        boolean wasDelivered(Reminder reminder);
        void markDelivered(Reminder reminder);
    }

    private static final Logger LOG = Logger.getLogger(ReminderService.class.getName());
    private final String workspaceId;
    private final Supplier<List<FinancialRecord>> records;
    private final Clock clock;
    private final DeliveryStore store;
    private final Predicate<Reminder> notifier;
    private ScheduledExecutorService executor;
    private boolean closed;

    public ReminderService(String workspaceId, Supplier<List<FinancialRecord>> records, Clock clock,
                           DeliveryStore store, Predicate<Reminder> notifier) {
        this.workspaceId = Objects.requireNonNull(workspaceId);
        this.records = Objects.requireNonNull(records);
        this.clock = Objects.requireNonNull(clock);
        this.store = Objects.requireNonNull(store);
        this.notifier = Objects.requireNonNull(notifier);
    }

    public static ZoneId resolveZoneId(String timeZone) {
        if (timeZone != null && !timeZone.isBlank()) {
            try {
                return ZoneId.of(timeZone.trim());
            } catch (RuntimeException ignored) {
            }
        }
        return ZoneId.systemDefault();
    }

    public synchronized void start() {
        if (closed || executor != null) return;
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "subguard-reminders");
            thread.setDaemon(true);
            return thread;
        });
        // The existing startup summary remains unchanged; scheduled reminders are checked afterwards.
        executor.scheduleWithFixedDelay(() -> {
            try { checkNow(); }
            catch (RuntimeException e) { LOG.log(Level.WARNING, "Hatırlatıcı kontrolü başarısız; yeniden denenecek.", e); }
        }, 60, 60, TimeUnit.SECONDS);
    }

    public synchronized void checkNow() {
        if (closed) return;
        List<FinancialRecord> currentRecords = records.get();
        if (currentRecords == null) return;
        LocalDate today = LocalDate.now(clock);
        for (FinancialRecord record : currentRecords) {
            if (!(record instanceof Subscription sub) || !sub.isActive()
                    || !workspaceId.equals(sub.getWorkspaceId())) continue;
            sendIfDue(sub, "renewal", sub.getNextBillingDate(today), today);
            if (sub.isCancellationPlanned()) {
                LocalDate target = sub.getPlannedCancellationDate();
                sendIfDue(sub, "cancellation", target == null ? sub.getNextBillingDate(today) : target, today);
            }
        }
    }

    private void sendIfDue(Subscription sub, String kind, LocalDate target, LocalDate today) {
        if (today.isBefore(target.minusDays(sub.getReminderDaysBefore()))) return;
        Reminder reminder = new Reminder(workspaceId, sub.getId(), sub.getTitle(), kind,
                target, sub.getReminderDaysBefore());
        if (!store.wasDelivered(reminder) && notifier.test(reminder)) store.markDelivered(reminder);
    }

    @Override
    public synchronized void close() {
        closed = true;
        if (executor != null) executor.shutdownNow();
    }
}
