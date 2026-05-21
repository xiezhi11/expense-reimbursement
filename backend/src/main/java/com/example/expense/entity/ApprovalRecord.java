package com.example.expense.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "approval_record")
public class ApprovalRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long expenseId;

    @Column(nullable = false)
    private String node;

    @Column(nullable = false)
    private String action;

    private Long operatorId;
    private String operatorName;

    @Column(length = 1000)
    private String opinion;

    @Column(nullable = false)
    private LocalDateTime operateTime;

    private String fromStatus;
    private String toStatus;

    @Column(nullable = false)
    private Integer version = 1;
}
