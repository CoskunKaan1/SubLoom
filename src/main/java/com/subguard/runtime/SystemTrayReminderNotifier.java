package com.subguard.runtime;

import com.subguard.service.ReminderService.Reminder;
import com.subguard.util.I18n;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;

/** OS notification adapter, independent of application screens and dialogs. */
public final class SystemTrayReminderNotifier implements Predicate<Reminder>, AutoCloseable {
    private static final Logger LOG = Logger.getLogger(SystemTrayReminderNotifier.class.getName());
    private TrayIcon icon;
    private boolean closed;

    @Override
    public synchronized boolean test(Reminder reminder) {
        if (closed || !SystemTray.isSupported()) return false;
        try {
            if (icon == null) {
                BufferedImage image = null;
                try (java.io.InputStream is = SystemTrayReminderNotifier.class.getResourceAsStream("/logos/subloom.png")) {
                    if (is != null) {
                        image = javax.imageio.ImageIO.read(is);
                    }
                } catch (Exception ignored) {
                }
                if (image == null) {
                    image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D graphics = image.createGraphics();
                    graphics.setColor(new Color(50, 110, 220));
                    graphics.fillRoundRect(1, 1, 14, 14, 6, 6);
                    graphics.dispose();
                }
                icon = new TrayIcon(image, "SubLoom");
                icon.setImageAutoSize(true);
                SystemTray.getSystemTray().add(icon);
            }
            boolean cancellation = "cancellation".equals(reminder.kind());
            String title = cancellation
                    ? I18n.trEn("SubLoom • İptal Hatırlatıcısı", "SubLoom • Cancellation Reminder")
                    : I18n.trEn("SubLoom • Ödeme Hatırlatıcısı", "SubLoom • Payment Reminder");
            String body = reminder.title() + " — " + I18n.formatDate(reminder.targetDate())
                    + (cancellation
                    ? "\n" + I18n.trEn("İptal işlemini sağlayıcı üzerinden tamamlayın.", "Complete cancellation on the provider's page.")
                    : "");
            icon.displayMessage(title, body, TrayIcon.MessageType.INFO);
            return true;
        } catch (AWTException | RuntimeException e) {
            if (icon != null) SystemTray.getSystemTray().remove(icon);
            icon = null;
            LOG.log(Level.WARNING, "Sistem bildirimi gönderilemedi.", e);
            return false;
        }
    }

    @Override
    public synchronized void close() {
        closed = true;
        if (icon != null && SystemTray.isSupported()) SystemTray.getSystemTray().remove(icon);
        icon = null;
    }
}
