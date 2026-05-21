package com.example.expense.enums;

import lombok.Getter;

import java.math.BigDecimal;

@Getter
public enum BudgetApprovalLevel {

    LEVEL1("LEVEL1", "部门经理审批", BigDecimal.valueOf(0), BigDecimal.valueOf(5000), "MANAGER"),
    LEVEL2("LEVEL2", "财务总监审批", BigDecimal.valueOf(5000), BigDecimal.valueOf(20000), "FINANCE"),
    LEVEL3("LEVEL3", "总经理审批", BigDecimal.valueOf(20000), null, "ADMIN");

    private final String code;
    private final String text;
    private final BigDecimal minAmount;
    private final BigDecimal maxAmount;
    private final String requiredRole;

    BudgetApprovalLevel(String code, String text, BigDecimal minAmount, BigDecimal maxAmount, String requiredRole) {
        this.code = code;
        this.text = text;
        this.minAmount = minAmount;
        this.maxAmount = maxAmount;
        this.requiredRole = requiredRole;
    }

    public static BudgetApprovalLevel getRequiredLevel(BigDecimal overAmount) {
        if (overAmount == null || overAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        if (overAmount.compareTo(BigDecimal.valueOf(20000)) >= 0) {
            return LEVEL3;
        } else if (overAmount.compareTo(BigDecimal.valueOf(5000)) >= 0) {
            return LEVEL2;
        } else {
            return LEVEL1;
        }
    }

    public static BudgetApprovalLevel fromCode(String code) {
        for (BudgetApprovalLevel level : values()) {
            if (level.getCode().equals(code)) {
                return level;
            }
        }
        throw new IllegalArgumentException("未知审批级别: " + code);
    }

    public boolean isAmountInRange(BigDecimal amount) {
        if (amount == null) return false;
        boolean aboveMin = amount.compareTo(minAmount) >= 0;
        boolean belowMax = maxAmount == null || amount.compareTo(maxAmount) < 0;
        return aboveMin && belowMax;
    }
}
