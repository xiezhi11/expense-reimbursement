package com.example.expense.repository;

import com.example.expense.entity.Expense;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ExpenseRepository extends JpaRepository<Expense, Long>, JpaSpecificationExecutor<Expense> {
    Optional<Expense> findByExpenseNo(String expenseNo);
    List<Expense> findByApplicantIdOrderByCreateTimeDesc(Long applicantId);
    List<Expense> findByStatusOrderByCreateTimeDesc(String status);

    @Query("SELECT e FROM Expense e WHERE e.status IN ?1 ORDER BY e.createTime DESC")
    List<Expense> findByStatusInOrderByCreateTimeDesc(List<String> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Expense e WHERE e.id = :id")
    Optional<Expense> findByIdWithLock(@Param("id") Long id);
}
