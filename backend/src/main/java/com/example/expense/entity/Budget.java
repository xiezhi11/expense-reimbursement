package com.example.expense.entity;

import com.example.expense.enums.BudgetPeriod;
import com.example.expense.enums.BudgetStatus;
import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "budget", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"department", "expenseType", "period", "periodStartDate"})
})
public class Budget {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String department;

    @Column(nullable = false)
    private String expenseType;

    @Column(nullable = false)
    private String period;

    @Column(nullable = false)
    private LocalDate periodStartDate;

    @Column(nullable = false)
    private LocalDate periodEndDate;

    @Column(nullable = false)
    private BigDecimal totalAmount;

    @Column(nullable = false)
    private BigDecimal usedAmount = BigDecimal.ZERO;

    @Column(nullable = false)
    private BigDecimal reservedAmount = BigDecimal.ZERO;

    @Column(nullable = false)
    private BigDecimal warningThreshold = new BigDecimal("0.8");

    @Column(nullable = false)
    private BigDecimal exceedThreshold = new BigDecimal("1.0");

    @Column(length = 500)
    private String description;

    @Column(nullable = false)
    private String status = BudgetStatus.NORMAL.getCode();

    @Column(nullable = false)
    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @Version
    private Integer version;

    @Transient
    public BudgetPeriod getPeriodEnum() {
        return BudgetPeriod.fromCode(this.period);
    }

    @Transient
    public BudgetStatus getStatusEnum() {
        return BudgetStatus.fromCode(this.status);
    }

    @Transient
    public BigDecimal getAvailableAmount() {
        return totalAmount.subtract(usedAmount).subtract(reservedAmount);
    }

    @Transient
    public BigDecimal getUsageRate() {
        if (totalAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        return usedAmount.add(reservedAmount).divide(totalAmount, 4, BigDecimal.ROUND_HALF_UP);
    }

    @Transient
    public String getStatusText() {
        return BudgetStatus.getTextByCode(this.status);
    }

    @Transient
    public String getStatusTagType() {
        return BudgetStatus.getTagTypeByCode(this.status);
    }

    @Transient
    public String getPeriodText() {
        return BudgetPeriod.fromCode(this.period).getText();
    }

    public void updateStatus() {
        BigDecimal usageRate = getUsageRate();
        if (usageRate.compareTo(BigDecimal.ONE) >= 0) {
            this.status = BudgetStatus.DEPLETED.getCode();
        } else if (usageRate.compareTo(exceedThreshold) >= 0) {
            this.status = BudgetStatus.EXCEEDED.getCode();
        } else if (usageRate.compareTo(warningThreshold) >= 0) {
            this.status = BudgetStatus.WARNING.getCode();
        } else {
            this.status = BudgetStatus.NORMAL.getCode();
        }
    }

    public boolean canUse(BigDecimal amount) {
        return getAvailableAmount().compareTo(amount) >= 0;
    }

    public BigDecimal getOverAmount(BigDecimal amount) {
        BigDecimal available = getAvailableAmount();
        if (available.compareTo(amount) >= 0) {
            return BigDecimal.ZERO;
        }
        return amount.subtract(available);
    }
}
