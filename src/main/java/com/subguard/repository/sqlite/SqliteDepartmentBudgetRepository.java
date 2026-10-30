package com.subguard.repository.sqlite;

import com.subguard.core.port.DepartmentBudgetPort;
import com.subguard.exception.DataPersistenceException;
import com.subguard.model.Currency;
import com.subguard.model.DepartmentBudget;
import com.subguard.repository.DatabaseMigrationManager;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Alt-Repository (Adapter): {@code department_budget} tablosu üzerindeki kurumsal
 * departman tavan bütçe sorgularını yürüten sınıf.
 */
public class SqliteDepartmentBudgetRepository implements DepartmentBudgetPort {

    private final String jdbcUrl;
    private boolean sqliteAvailable;
    private String currentWorkspaceId = "default";
    private final Map<String, DepartmentBudget> fallbackDeptBudgets = new LinkedHashMap<>();

    public SqliteDepartmentBudgetRepository(Path dbFilePath, boolean sqliteAvailable) {
        Path normalized = Objects.requireNonNull(dbFilePath, "Veritabanı dosya yolu boş olamaz").toAbsolutePath().normalize();
        this.jdbcUrl = "jdbc:sqlite:" + normalized;
        this.sqliteAvailable = sqliteAvailable;
    }

    public SqliteDepartmentBudgetRepository(String jdbcUrl, boolean sqliteAvailable) {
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

    @Override
    public DepartmentBudget saveDepartmentBudget(DepartmentBudget budget) {
        Objects.requireNonNull(budget, "Departman bütçesi boş olamaz");
        DepartmentBudget bound = new DepartmentBudget(
                budget.getId(),
                currentWorkspaceId,
                budget.getDepartment(),
                budget.getMonthlyBudgetLimit(),
                budget.getBudgetCurrency(),
                LocalDateTime.now().toString()
        );
        if (!sqliteAvailable) {
            fallbackDeptBudgets.put(currentWorkspaceId + "::" + bound.getDepartment().toLowerCase(Locale.ROOT), bound);
            return bound;
        }
        String sql = """
                INSERT INTO department_budget (id, workspace_id, department, monthly_budget_limit, budget_currency, updated_at)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT(workspace_id, department) DO UPDATE SET
                monthly_budget_limit = excluded.monthly_budget_limit,
                budget_currency = excluded.budget_currency,
                updated_at = excluded.updated_at
                """;
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, bound.getId());
            ps.setString(2, bound.getWorkspaceId());
            ps.setString(3, bound.getDepartment());
            ps.setString(4, bound.getMonthlyBudgetLimit().toPlainString());
            ps.setString(5, bound.getBudgetCurrency().name());
            ps.setString(6, bound.getUpdatedAt());
            ps.executeUpdate();
            return bound;
        } catch (SQLException e) {
            throw new DataPersistenceException("Departman bütçesi kaydedilemedi: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<DepartmentBudget> findDepartmentBudget(String department) {
        if (department == null || department.isBlank()) {
            return Optional.empty();
        }
        String cleanDept = department.trim();
        if (!sqliteAvailable) {
            return Optional.ofNullable(fallbackDeptBudgets.get(currentWorkspaceId + "::" + cleanDept.toLowerCase(Locale.ROOT)));
        }
        String sql = "SELECT * FROM department_budget WHERE workspace_id = ? AND lower(department) = lower(?)";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, currentWorkspaceId);
            ps.setString(2, cleanDept);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRowToDepartmentBudget(rs));
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new DataPersistenceException("Departman bütçesi okunamadı: " + e.getMessage(), e);
        }
    }

    @Override
    public List<DepartmentBudget> findAllDepartmentBudgets() {
        if (!sqliteAvailable) {
            String prefix = currentWorkspaceId + "::";
            return fallbackDeptBudgets.entrySet().stream()
                    .filter(e -> e.getKey().startsWith(prefix))
                    .map(Map.Entry::getValue)
                    .collect(Collectors.toList());
        }
        List<DepartmentBudget> list = new ArrayList<>();
        String sql = "SELECT * FROM department_budget WHERE workspace_id = ? ORDER BY department ASC";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, currentWorkspaceId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRowToDepartmentBudget(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataPersistenceException("Departman bütçeleri listelenemedi: " + e.getMessage(), e);
        }
    }

    @Override
    public void deleteDepartmentBudget(String department) {
        if (department == null || department.isBlank()) return;
        String cleanDept = department.trim();
        if (!sqliteAvailable) {
            fallbackDeptBudgets.remove(currentWorkspaceId + "::" + cleanDept.toLowerCase(Locale.ROOT));
            return;
        }
        String sql = "DELETE FROM department_budget WHERE workspace_id = ? AND lower(department) = lower(?)";
        try (Connection conn = DatabaseMigrationManager.openConnection(jdbcUrl);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, currentWorkspaceId);
            ps.setString(2, cleanDept);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataPersistenceException("Departman bütçesi silinemedi: " + e.getMessage(), e);
        }
    }

    private DepartmentBudget mapRowToDepartmentBudget(ResultSet rs) throws SQLException {
        return new DepartmentBudget(
                rs.getString("id"),
                rs.getString("workspace_id"),
                rs.getString("department"),
                new BigDecimal(rs.getString("monthly_budget_limit")),
                Currency.valueOf(rs.getString("budget_currency")),
                rs.getString("updated_at")
        );
    }
}
