package com.subguard.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Kurumsal departman bazlı aylık bütçe limitini temsil eden model.
 */
public class DepartmentBudget {

    private final String id;
    private final String workspaceId;
    private final String department;
    private final BigDecimal monthlyBudgetLimit;
    private final Currency budgetCurrency;
    private final String updatedAt;

    public DepartmentBudget(String id,
                            String workspaceId,
                            String department,
                            BigDecimal monthlyBudgetLimit,
                            Currency budgetCurrency,
                            String updatedAt) {
        if (department == null || department.isBlank()) {
            throw new IllegalArgumentException("Departman adı boş olamaz.");
        }
        if (monthlyBudgetLimit == null || monthlyBudgetLimit.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Departman aylık bütçe limiti 0'dan büyük olmalıdır.");
        }
        this.id = (id == null || id.isBlank()) ? UUID.randomUUID().toString() : id.trim();
        this.workspaceId = (workspaceId == null || workspaceId.isBlank()) ? "default" : workspaceId.trim();
        this.department = department.trim();
        this.monthlyBudgetLimit = monthlyBudgetLimit.setScale(2, RoundingMode.HALF_UP);
        this.budgetCurrency = Objects.requireNonNullElse(budgetCurrency, Currency.TRY);
        this.updatedAt = (updatedAt == null || updatedAt.isBlank()) ? LocalDateTime.now().toString() : updatedAt.trim();
    }

    public DepartmentBudget(String workspaceId,
                            String department,
                            BigDecimal monthlyBudgetLimit,
                            Currency budgetCurrency) {
        this(UUID.randomUUID().toString(), workspaceId, department, monthlyBudgetLimit, budgetCurrency, LocalDateTime.now().toString());
    }

    public DepartmentBudget(String department,
                            BigDecimal monthlyBudgetLimit,
                            Currency budgetCurrency) {
        this(UUID.randomUUID().toString(), "default", department, monthlyBudgetLimit, budgetCurrency, LocalDateTime.now().toString());
    }

    public String getId() {
        return id;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public String getDepartment() {
        return department;
    }

    public String getDepartmentName() {
        return department;
    }

    public BigDecimal getMonthlyBudgetLimit() {
        return monthlyBudgetLimit;
    }

    public BigDecimal getMonthlyLimit() {
        return monthlyBudgetLimit;
    }

    public Currency getBudgetCurrency() {
        return budgetCurrency;
    }

    public Currency getCurrency() {
        return budgetCurrency;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }
}
