package com.subguard.repository.sqlite;

import com.subguard.core.port.PaymentLedgerPort;
import com.subguard.exception.DataPersistenceException;
import com.subguard.model.Currency;
import com.subguard.model.PaymentHistoryEntry;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Alt-Repository (Adapter): {@code payment_history} tablosuna ait ödeme günlüğü (Payment Ledger)
 * ve mükerrer ödeme engelleme sorgularını yürüten sınıf.
 */
public class SqlitePaymentLedgerRepository implements PaymentLedgerPort {

    private final String jdbcUrl;
    private boolean sqliteAvailable;
    private String currentWorkspaceId = "default";
    private final List<PaymentHistoryEntry> fallbackPaymentHistory = new ArrayList<>();

    public SqlitePaymentLedgerRepository(Path dbFilePath, boolean sqliteAvailable) {
        Path normalized = Objects.requireNonNull(dbFilePath, "Veritabanı dosya yolu boş olamaz").toAbsolutePath().normalize();
        this.jdbcUrl = "jdbc:sqlite:" + normalized;
        this.sqliteAvailable = sqliteAvailable;
    }

    public SqlitePaymentLedgerRepository(String jdbcUrl, boolean sqliteAvailable) {
        this.jdbcUrl = Objects.requireNonNull(jdbcUrl, "jdbcUrl boş olamaz");
        this.sqliteAvailable = sqliteAvailable;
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

    public void removeFallbackPaymentsForSubscription(String subscriptionId) {
        if (subscriptionId != null) {
            fallbackPaymentHistory.removeIf(p -> subscriptionId.equals(p.getSubscriptionId()));
        }
    }

    @Override
    public PaymentHistoryEntry savePaymentHistory(PaymentHistoryEntry entry) {
        if (entry == null) return null;
        PaymentHistoryEntry bound = new PaymentHistoryEntry(
                entry.getId(),
                currentWorkspaceId,
                entry.getSubscriptionId(),
                entry.getSubscriptionTitle(),
                entry.getAmount(),
                entry.getCurrency(),
                entry.getAmountInBaseCurrency(),
                entry.getBaseCurrency(),
                entry.getPaymentDate(),
                entry.getPaymentMethod(),
                entry.getNotes(),
                entry.getCreatedAt()
        );
        if (!sqliteAvailable) {
            for (PaymentHistoryEntry ex : fallbackPaymentHistory) {
                if (ex.getWorkspaceId().equals(currentWorkspaceId)
                        && ex.getSubscriptionId().equals(bound.getSubscriptionId())
                        && ex.getPaymentDate().equals(bound.getPaymentDate())) {
                    return ex;
                }
            }
            fallbackPaymentHistory.add(bound);
            return bound;
        }
        String checkSql = "SELECT * FROM payment_history WHERE workspace_id = ? AND subscription_id = ? AND payment_date = ? LIMIT 1";
        String sql = """
                INSERT OR IGNORE INTO payment_history
                (id, workspace_id, subscription_id, subscription_title, amount, currency, amount_in_base_currency, base_currency, payment_date, payment_method, notes, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl)) {
            try (PreparedStatement chk = conn.prepareStatement(checkSql)) {
                chk.setString(1, currentWorkspaceId);
                chk.setString(2, bound.getSubscriptionId());
                chk.setString(3, bound.getPaymentDate().toString());
                try (ResultSet rs = chk.executeQuery()) {
                    if (rs.next()) {
                        return mapRowToPaymentHistory(rs);
                    }
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, bound.getId());
                ps.setString(2, bound.getWorkspaceId());
                ps.setString(3, bound.getSubscriptionId());
                ps.setString(4, bound.getSubscriptionTitle());
                ps.setString(5, bound.getAmount().toPlainString());
                ps.setString(6, bound.getCurrency().name());
                ps.setString(7, bound.getAmountInBaseCurrency().toPlainString());
                ps.setString(8, bound.getBaseCurrency().name());
                ps.setString(9, bound.getPaymentDate().toString());
                ps.setString(10, bound.getPaymentMethod());
                ps.setString(11, bound.getNotes());
                ps.setString(12, bound.getCreatedAt());
                ps.executeUpdate();
                return bound;
            }
        } catch (SQLException e) {
            throw new DataPersistenceException("Ödeme geçmişi kaydedilemedi: " + e.getMessage(), e);
        }
    }

    @Override
    public void deletePaymentHistory(String paymentId) {
        if (paymentId == null || paymentId.isBlank()) return;
        if (!sqliteAvailable) {
            fallbackPaymentHistory.removeIf(p -> p.getWorkspaceId().equals(currentWorkspaceId) && p.getId().equals(paymentId));
            return;
        }
        String sql = "DELETE FROM payment_history WHERE id = ? AND workspace_id = ?";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, paymentId);
            ps.setString(2, currentWorkspaceId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataPersistenceException("Ödeme kaydı silinemedi: " + e.getMessage(), e);
        }
    }

    @Override
    public List<PaymentHistoryEntry> findPaymentHistoryBySubscription(String subscriptionId) {
        if (subscriptionId == null || subscriptionId.isBlank()) return Collections.emptyList();
        if (!sqliteAvailable) {
            return fallbackPaymentHistory.stream()
                    .filter(p -> p.getWorkspaceId().equals(currentWorkspaceId) && p.getSubscriptionId().equals(subscriptionId))
                    .sorted(Comparator.comparing(PaymentHistoryEntry::getPaymentDate).reversed())
                    .collect(Collectors.toList());
        }
        List<PaymentHistoryEntry> list = new ArrayList<>();
        String sql = "SELECT * FROM payment_history WHERE workspace_id = ? AND subscription_id = ? ORDER BY payment_date DESC, created_at DESC";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, currentWorkspaceId);
            ps.setString(2, subscriptionId);
            try (ResultSet rs = ps.executeQuery()) {
                Set<String> seenCycleKeys = new LinkedHashSet<>();
                while (rs.next()) {
                    PaymentHistoryEntry pe = mapRowToPaymentHistory(rs);
                    String cycleKey = pe.getSubscriptionId() + "::" + pe.getPaymentDate();
                    if (seenCycleKeys.add(cycleKey)) {
                        list.add(pe);
                    }
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataPersistenceException("Ödeme geçmişi okunamadı: " + e.getMessage(), e);
        }
    }

    @Override
    public List<PaymentHistoryEntry> findAllPaymentHistory() {
        return findPaymentsByWorkspace(currentWorkspaceId);
    }

    @Override
    public List<PaymentHistoryEntry> findPaymentsByWorkspace(String workspaceId) {
        String targetWorkspace = (workspaceId == null || workspaceId.isBlank()) ? currentWorkspaceId : workspaceId.trim();
        if (!sqliteAvailable) {
            return fallbackPaymentHistory.stream()
                    .filter(p -> p.getWorkspaceId().equals(targetWorkspace))
                    .sorted(Comparator.comparing(PaymentHistoryEntry::getPaymentDate).reversed())
                    .collect(Collectors.toList());
        }
        List<PaymentHistoryEntry> list = new ArrayList<>();
        String sql = "SELECT * FROM payment_history WHERE workspace_id = ? ORDER BY payment_date DESC, created_at DESC";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, targetWorkspace);
            try (ResultSet rs = ps.executeQuery()) {
                Set<String> seenCycleKeys = new LinkedHashSet<>();
                while (rs.next()) {
                    PaymentHistoryEntry pe = mapRowToPaymentHistory(rs);
                    String cycleKey = pe.getSubscriptionId() + "::" + pe.getPaymentDate();
                    if (seenCycleKeys.add(cycleKey)) {
                        list.add(pe);
                    }
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataPersistenceException("Ödeme geçmişi okunamadı: " + e.getMessage(), e);
        }
    }

    private PaymentHistoryEntry mapRowToPaymentHistory(ResultSet rs) throws SQLException {
        return new PaymentHistoryEntry(
                rs.getString("id"),
                rs.getString("workspace_id"),
                rs.getString("subscription_id"),
                rs.getString("subscription_title"),
                new BigDecimal(rs.getString("amount")),
                Currency.valueOf(rs.getString("currency")),
                new BigDecimal(rs.getString("amount_in_base_currency")),
                Currency.valueOf(rs.getString("base_currency")),
                LocalDate.parse(rs.getString("payment_date")),
                rs.getString("payment_method"),
                rs.getString("notes"),
                rs.getString("created_at")
        );
    }
}
