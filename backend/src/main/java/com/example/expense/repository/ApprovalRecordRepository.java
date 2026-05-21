package com.example.expense.repository;

import com.example.expense.entity.ApprovalRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ApprovalRecordRepository extends JpaRepository<ApprovalRecord, Long> {
    List<ApprovalRecord> findByExpenseIdOrderByOperateTimeAsc(Long expenseId);
    List<ApprovalRecord> findByExpenseIdOrderByOperateTimeDesc(Long expenseId);
    List<ApprovalRecord> findByExpenseIdAndVersionOrderByOperateTimeAsc(Long expenseId, Integer version);
    List<ApprovalRecord> findByExpenseIdAndVersionOrderByOperateTimeDesc(Long expenseId, Integer version);
    boolean existsByExpenseIdAndVersionAndNode(Long expenseId, Integer version, String node);
    void deleteByExpenseId(Long expenseId);
    void deleteByExpenseIdAndVersion(Long expenseId, Integer version);
}
