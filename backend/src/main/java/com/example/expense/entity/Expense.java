package com.example.expense.entity;

import com.example.expense.enums.ExpenseStatus;
import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "expense")
public class Expense {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String expenseNo;

    @Column(nullable = false)
    private Long applicantId;

    @Column(nullable = false)
    private String applicantName;

    @Column(nullable = false)
    private String expenseType;

    @Column(nullable = false)
    private BigDecimal amount;

    @Column(nullable = false)
    private LocalDate occurrenceDate;

    @Column(length = 1000)
    private String description;

    @Column(nullable = false)
    private String status;

    private String rejectNode;

    private String rejectReason;

    private Long approverId;
    private String approverName;
    private LocalDateTime approveTime;
    private String approveOpinion;

    private Long financeId;
    private String financeName;
    private LocalDateTime financeTime;
    private String financeOpinion;

    private Long specialApproverId;
    private String specialApproverName;
    private LocalDateTime specialApproveTime;
    private String specialApproveOpinion;

    private String budgetOverLevel;
    private BigDecimal budgetOverAmount;

    @Column(nullable = false)
    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @Column(nullable = false)
    private Boolean hasAttachment = false;

    @Column(nullable = false)
    private Integer submitCount = 1;

    @Version
    private Integer version;

    @Transient
    public ExpenseStatus getStatusEnum() {
        return ExpenseStatus.fromCode(this.status);
    }

    @Transient
    public boolean isTerminal() {
        return getStatusEnum().isTerminal();
    }

    @Transient
    public boolean canEdit() {
        return getStatusEnum().canEdit();
    }

    @Transient
    public boolean canDelete() {
        return getStatusEnum().canDelete();
    }

    @Transient
    public String getStatusText() {
        return ExpenseStatus.getTextByCode(this.status);
    }

    @Transient
    public String getStatusTagType() {
        return ExpenseStatus.getTagTypeByCode(this.status);
    }
}
