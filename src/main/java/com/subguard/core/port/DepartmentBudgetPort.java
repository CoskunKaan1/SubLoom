package com.subguard.core.port;

import com.subguard.model.Currency;
import com.subguard.model.DepartmentBudget;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Clean Architecture Domain Portu: Kurumsal departman bütçe tavanlarının
 * (department_budget) yönetim sözleşmesi.
 */
public interface DepartmentBudgetPort {

    default Optional<DepartmentBudget> getBudgetForDepartment(String department) {
        return findDepartmentBudget(department);
    }

    default DepartmentBudget setDepartmentBudget(String department, BigDecimal monthlyLimit, Currency currency) {
        return saveDepartmentBudget(new DepartmentBudget(department, monthlyLimit, currency));
    }

    default List<DepartmentBudget> getDepartmentBudgets() {
        return findAllDepartmentBudgets();
    }

    DepartmentBudget saveDepartmentBudget(DepartmentBudget budget);

    Optional<DepartmentBudget> findDepartmentBudget(String department);

    List<DepartmentBudget> findAllDepartmentBudgets();

    void deleteDepartmentBudget(String department);
}
