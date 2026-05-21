package com.example.expense.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "budget_usage")
public class BudgetUsage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long budgetId;

    @Column(nullable = false)
    private Long expenseId;

    @Column(nullable = false)
    private String expenseNo;

    @Column(nullable = false)
    private String department;

    @Column(nullable = false)
    private String expenseType;

    @Column(nullable = false)
    private BigDecimal amount;

    @Column(nullable = false)
    private String usageType;

    @Column(nullable = false)
    private String status;

    @Column(length = 500)
    private String remark;

    @Column(nullable = false)
    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @Version
    private Integer version;

    public static class UsageType {
        public static final String RESERVE = "RESERVE";
        public static final String CONFIRM = "CONFIRM";
        public static final String RELEASE = "RELEASE";
        public static final String ADJUST = "ADJUST";
    }

    public static class UsageStatus {
        public static final String PENDING = "PENDING";
        public static final String CONFIRMED = "CONFIRMED";
        public static final String RELEASED = "RELEASED";
        public static final String CANCELLED = "CANCELLED";
    }
}
