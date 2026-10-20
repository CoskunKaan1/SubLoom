package com.subguard.service;

import com.subguard.exception.DataPersistenceException;

import java.io.*;
import java.nio.file.*;
import java.util.Properties;

/** Persists one delivery fingerprint per subscription/event, including across application restarts. */
public final class FileReminderDeliveryStore implements ReminderService.DeliveryStore {
    private final Path file;
    private final Properties deliveries = new Properties();

    public FileReminderDeliveryStore(Path appDataDir, String workspaceId) {
        file = fileFor(appDataDir, workspaceId);
        if (Files.exists(file)) {
            try (InputStream input = Files.newInputStream(file)) { deliveries.load(input); }
            catch (IOException e) { throw new DataPersistenceException("Hatırlatıcı geçmişi okunamadı.", e); }
        }
    }

    public static Path fileFor(Path appDataDir, String workspaceId) {
        String encoded = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString(workspaceId.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return appDataDir.resolve("reminder_deliveries").resolve(encoded + ".properties");
    }

    @Override
    public boolean wasDelivered(ReminderService.Reminder reminder) {
        return reminder.occurrence().equals(deliveries.getProperty(reminder.key()));
    }

    @Override
    public void markDelivered(ReminderService.Reminder reminder) {
        Properties next = new Properties();
        next.putAll(deliveries);
        next.setProperty(reminder.key(), reminder.occurrence());
        Path temporary = null;
        try {
            Files.createDirectories(file.getParent());
            temporary = Files.createTempFile(file.getParent(), "delivery-", ".tmp");
            try (OutputStream output = Files.newOutputStream(temporary)) { next.store(output, "SubGuard reminder deliveries"); }
            try { Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException e) { Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING); }
            deliveries.putAll(next);
        } catch (IOException e) {
            throw new DataPersistenceException("Hatırlatıcı teslim durumu kaydedilemedi.", e);
        } finally {
            if (temporary != null) {
                try { Files.deleteIfExists(temporary); } catch (IOException ignored) { }
            }
        }
    }
}
