package com.example.expense.repository;

import com.example.expense.entity.BudgetUsage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

@Repository
public interface BudgetUsageRepository extends JpaRepository<BudgetUsage, Long> {

    List<BudgetUsage> findByBudgetIdOrderByCreateTimeDesc(Long budgetId);

    List<BudgetUsage> findByExpenseId(Long expenseId);

    Optional<BudgetUsage> findByExpenseIdAndUsageType(Long expenseId, String usageType);

    List<BudgetUsage> findAllByExpenseIdAndUsageType(Long expenseId, String usageType);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<BudgetUsage> findFirstByExpenseIdAndUsageTypeAndStatus(Long expenseId, String usageType, String status);

    List<BudgetUsage> findByDepartment(String department);

    List<BudgetUsage> findByExpenseType(String expenseType);

    List<BudgetUsage> findByStatus(String status);

    List<BudgetUsage> findByDepartmentAndExpenseType(String department, String expenseType);
}
