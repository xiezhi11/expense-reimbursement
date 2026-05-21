package com.example.expense.repository;

import com.example.expense.entity.Budget;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface BudgetRepository extends JpaRepository<Budget, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Budget b WHERE b.id = :id")
    Optional<Budget> findByIdWithLock(@Param("id") Long id);

    Optional<Budget> findByDepartmentAndExpenseTypeAndPeriodAndPeriodStartDate(
            String department, String expenseType, String period, LocalDate periodStartDate);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Budget b WHERE b.department = :department " +
           "AND b.expenseType = :expenseType " +
           "AND b.period = :period " +
           "AND b.periodStartDate = :periodStartDate")
    Optional<Budget> findByUniqueKeyWithLock(
            @Param("department") String department,
            @Param("expenseType") String expenseType,
            @Param("period") String period,
            @Param("periodStartDate") LocalDate periodStartDate);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Budget b WHERE b.department = :department " +
           "AND b.expenseType = :expenseType " +
           "AND b.periodStartDate <= :date " +
           "AND b.periodEndDate >= :date")
    Optional<Budget> findActiveBudgetForDateWithLock(
            @Param("department") String department,
            @Param("expenseType") String expenseType,
            @Param("date") LocalDate date);

    List<Budget> findByDepartment(String department);

    List<Budget> findByExpenseType(String expenseType);

    List<Budget> findByPeriod(String period);

    List<Budget> findByDepartmentAndExpenseType(String department, String expenseType);

    List<Budget> findByStatus(String status);

    @Query("SELECT b FROM Budget b WHERE " +
           "(:department IS NULL OR :department = '' OR b.department = :department) " +
           "AND (:expenseType IS NULL OR :expenseType = '' OR b.expenseType = :expenseType)")
    List<Budget> findByFilters(@Param("department") String department,
                               @Param("expenseType") String expenseType);

    @Query("SELECT b FROM Budget b WHERE b.periodStartDate <= :endDate AND b.periodEndDate >= :startDate")
    List<Budget> findByDateRange(@Param("startDate") LocalDate startDate,
                                 @Param("endDate") LocalDate endDate);

    @Query("SELECT b FROM Budget b WHERE b.department = :department " +
           "AND b.periodStartDate <= :date " +
           "AND b.periodEndDate >= :date")
    List<Budget> findByDepartmentAndDate(
            @Param("department") String department,
            @Param("date") LocalDate date);
}
