package com.subguard.repository.sqlite;

import com.subguard.core.port.AuditAndPriceHistoryPort;
import com.subguard.core.port.AuditAndPricePort;
import com.subguard.exception.DataPersistenceException;
import com.subguard.model.AuditLogEntry;
import com.subguard.model.Currency;
import com.subguard.model.PriceHistoryEntry;
import com.subguard.repository.DatabaseMigrationManager;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Alt-Repository (Adapter): {@code subscription_price_history} ve {@code audit_log}
 * tablolarının okuma ve yazma işlemlerini yürüten sınıf.
 */
public class SqliteAuditAndPriceHistoryRepository implements AuditAndPriceHistoryPort, AuditAndPricePort {

    private final String jdbcUrl;
    private boolean sqliteAvailable;
    private String currentWorkspaceId = "default";
    private final List<PriceHistoryEntry> fallbackPriceHistory = new ArrayList<>();
    private final List<AuditLogEntry> fallbackAuditLogs = new ArrayList<>();
    private Function<String, String> subscriptionTitleResolver = id -> id;

    public SqliteAuditAndPriceHistoryRepository(Path dbFilePath, boolean sqliteAvailable) {
        Path normalized = Objects.requireNonNull(dbFilePath, "Veritabanı dosya yolu boş olamaz").toAbsolutePath().normalize();
        this.jdbcUrl = "jdbc:sqlite:" + normalized;
        this.sqliteAvailable = sqliteAvailable;
    }

    public SqliteAuditAndPriceHistoryRepository(String jdbcUrl, boolean sqliteAvailable) {
        this.jdbcUrl = Objects.requireNonNull(jdbcUrl, "jdbcUrl boş olamaz");
        this.sqliteAvailable = sqliteAvailable;
    }

    public void setSubscriptionTitleResolver(Function<String, String> subscriptionTitleResolver) {
        this.subscriptionTitleResolver = subscriptionTitleResolver == null ? (id -> id) : subscriptionTitleResolver;
    }

    public void setSqliteAvailable(boolean sqliteAvailable) {
        this.sqliteAvailable = sqliteAvailable;
    }

    public String getCurrentWorkspaceId() {
        return currentWorkspaceId;
    }

    public void setCurrentWorkspaceId(String workspaceId) {
        this.currentWorkspaceId = (workspaceId == null || workspaceId.isBlank()) ? "default" : workspaceId.trim();
    }

    public void removeFallbackPriceHistoryForSubscription(String subscriptionId) {
        if (subscriptionId != null) {
            fallbackPriceHistory.removeIf(h -> subscriptionId.equals(h.getSubscriptionId()));
        }
    }

    @Override
    public void recordPriceChange(String subscriptionId,
                                  String subscriptionTitle,
                                  BigDecimal oldPrice,
                                  BigDecimal newPrice,
                                  Currency currency,
                                  LocalDate effectiveDate,
                                  String changeSource) {
        if (oldPrice == null || newPrice == null || oldPrice.compareTo(newPrice) == 0) {
            return;
        }
        String title = subscriptionTitle;
        if (title == null || title.isBlank() || title.equals(subscriptionId)) {
            title = subscriptionTitleResolver.apply(subscriptionId);
        }
        PriceHistoryEntry entry = new PriceHistoryEntry(
                currentWorkspaceId,
                subscriptionId,
                title,
                oldPrice,
                newPrice,
                currency,
                effectiveDate == null ? LocalDate.now() : effectiveDate,
                changeSource
        );
        savePriceHistoryEntry(entry);
    }

    @Override
    public PriceHistoryEntry savePriceHistoryEntry(PriceHistoryEntry entry) {
        if (entry == null || entry.getOldPrice().compareTo(entry.getNewPrice()) == 0) {
            return entry;
        }
        String resolvedTitle = entry.getSubscriptionTitle();
        if (resolvedTitle == null || resolvedTitle.isBlank() || resolvedTitle.equals(entry.getSubscriptionId())) {
            resolvedTitle = subscriptionTitleResolver.apply(entry.getSubscriptionId());
        }
        PriceHistoryEntry bound = new PriceHistoryEntry(
                entry.getId(),
                currentWorkspaceId,
                entry.getSubscriptionId(),
                resolvedTitle,
                entry.getOldPrice(),
                entry.getNewPrice(),
                entry.getCurrency(),
                entry.getEffectiveDate(),
                entry.getCreatedAt(),
                entry.getChangeSource()
        );
        if (!sqliteAvailable) {
            fallbackPriceHistory.add(bound);
            return bound;
        }
        String sql = """
                INSERT INTO subscription_price_history
                (id, workspace_id, subscription_id, subscription_title, old_price, new_price, currency, effective_date, created_at, change_source)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, bound.getId());
            ps.setString(2, bound.getWorkspaceId());
            ps.setString(3, bound.getSubscriptionId());
            ps.setString(4, bound.getSubscriptionTitle());
            ps.setString(5, bound.getOldPrice().toPlainString());
            ps.setString(6, bound.getNewPrice().toPlainString());
            ps.setString(7, bound.getCurrency().name());
            ps.setString(8, bound.getEffectiveDate().toString());
            ps.setString(9, bound.getCreatedAt());
            ps.setString(10, bound.getChangeSource());
            ps.executeUpdate();
            return bound;
        } catch (SQLException e) {
            throw new DataPersistenceException("Fiyat geçmişi kaydedilemedi: " + e.getMessage(), e);
        }
    }

    @Override
    public List<PriceHistoryEntry> findPriceHistoryBySubscription(String subscriptionId) {
        if (subscriptionId == null || subscriptionId.isBlank()) {
            return Collections.emptyList();
        }
        if (!sqliteAvailable) {
            return fallbackPriceHistory.stream()
                    .filter(h -> h.getWorkspaceId().equals(currentWorkspaceId) && h.getSubscriptionId().equals(subscriptionId))
                    .sorted(Comparator.comparing(PriceHistoryEntry::getEffectiveDate)
                            .thenComparing(PriceHistoryEntry::getCreatedAt))
                    .collect(Collectors.toList());
        }
        List<PriceHistoryEntry> list = new ArrayList<>();
        String sql = """
                SELECT * FROM subscription_price_history
                WHERE workspace_id = ? AND subscription_id = ?
                ORDER BY effective_date ASC, created_at ASC
                """;
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, currentWorkspaceId);
            ps.setString(2, subscriptionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRowToPriceHistory(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataPersistenceException("Fiyat geçmişi okunamadı: " + e.getMessage(), e);
        }
    }

    @Override
    public List<PriceHistoryEntry> findAllPriceHistory() {
        if (!sqliteAvailable) {
            return fallbackPriceHistory.stream()
                    .filter(h -> h.getWorkspaceId().equals(currentWorkspaceId))
                    .sorted(Comparator.comparing(PriceHistoryEntry::getEffectiveDate)
                            .thenComparing(PriceHistoryEntry::getCreatedAt))
                    .collect(Collectors.toList());
        }
        List<PriceHistoryEntry> list = new ArrayList<>();
        String sql = """
                SELECT * FROM subscription_price_history
                WHERE workspace_id = ?
                ORDER BY effective_date ASC, created_at ASC
                """;
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, currentWorkspaceId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRowToPriceHistory(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataPersistenceException("Çalışma alanı fiyat geçmişi okunamadı: " + e.getMessage(), e);
        }
    }

    @Override
    public AuditLogEntry logAction(String actionType, String targetEntity, String details) {
        return saveAuditLog(new AuditLogEntry(currentWorkspaceId, actionType, targetEntity, details));
    }

    @Override
    public AuditLogEntry saveAuditLog(AuditLogEntry entry) {
        if (entry == null) return null;
        AuditLogEntry bound = new AuditLogEntry(
                entry.getId(),
                currentWorkspaceId,
                entry.getActionType(),
                entry.getTargetEntity(),
                entry.getDetails(),
                entry.getTimestamp()
        );
        if (!sqliteAvailable) {
            fallbackAuditLogs.add(0, bound);
            return bound;
        }
        String sql = "INSERT INTO audit_log (id, workspace_id, action_type, target_entity, details, timestamp) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, bound.getId());
            ps.setString(2, bound.getWorkspaceId());
            ps.setString(3, bound.getActionType());
            ps.setString(4, bound.getTargetEntity());
            ps.setString(5, bound.getDetails());
            ps.setString(6, bound.getTimestamp());
            ps.executeUpdate();
            return bound;
        } catch (SQLException e) {
            throw new DataPersistenceException("Denetim kaydı yazılamadı: " + e.getMessage(), e);
        }
    }

    @Override
    public List<AuditLogEntry> findAllAuditLogs() {
        if (!sqliteAvailable) {
            return fallbackAuditLogs.stream()
                    .filter(a -> a.getWorkspaceId().equals(currentWorkspaceId))
                    .collect(Collectors.toList());
        }
        List<AuditLogEntry> list = new ArrayList<>();
        String sql = "SELECT * FROM audit_log WHERE workspace_id = ? ORDER BY timestamp DESC LIMIT 250";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, currentWorkspaceId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new AuditLogEntry(
                            rs.getString("id"),
                            rs.getString("workspace_id"),
                            rs.getString("action_type"),
                            rs.getString("target_entity"),
                            rs.getString("details"),
                            rs.getString("timestamp")
                    ));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataPersistenceException("Denetim kayıtları okunamadı: " + e.getMessage(), e);
        }
    }

    private PriceHistoryEntry mapRowToPriceHistory(ResultSet rs) throws SQLException {
        return new PriceHistoryEntry(
                rs.getString("id"),
                rs.getString("workspace_id"),
                rs.getString("subscription_id"),
                rs.getString("subscription_title"),
                new BigDecimal(rs.getString("old_price")),
                new BigDecimal(rs.getString("new_price")),
                Currency.valueOf(rs.getString("currency")),
                LocalDate.parse(rs.getString("effective_date")),
                rs.getString("created_at"),
                rs.getString("change_source")
        );
    }
}
