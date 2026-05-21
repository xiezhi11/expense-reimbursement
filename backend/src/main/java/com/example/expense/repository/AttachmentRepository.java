package com.example.expense.repository;

import com.example.expense.entity.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AttachmentRepository extends JpaRepository<Attachment, Long> {
    List<Attachment> findByExpenseIdOrderByUploadTimeDesc(Long expenseId);
    void deleteByExpenseId(Long expenseId);
    long countByExpenseId(Long expenseId);
}
