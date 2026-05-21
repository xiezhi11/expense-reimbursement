package com.example.expense.enums;

import lombok.Getter;

import java.time.LocalDate;

@Getter
public enum BudgetPeriod {

    MONTHLY("MONTHLY", "月度"),
    QUARTERLY("QUARTERLY", "季度"),
    YEARLY("YEARLY", "年度");

    private final String code;
    private final String text;

    BudgetPeriod(String code, String text) {
        this.code = code;
        this.text = text;
    }

    public static BudgetPeriod fromCode(String code) {
        for (BudgetPeriod period : values()) {
            if (period.getCode().equals(code)) {
                return period;
            }
        }
        throw new IllegalArgumentException("未知预算周期: " + code);
    }

    public LocalDate getStartDate(LocalDate date) {
        return switch (this) {
            case MONTHLY -> date.withDayOfMonth(1);
            case QUARTERLY -> {
                int quarter = (date.getMonthValue() - 1) / 3;
                yield date.withMonth(quarter * 3 + 1).withDayOfMonth(1);
            }
            case YEARLY -> date.withDayOfYear(1);
        };
    }

    public LocalDate getEndDate(LocalDate date) {
        return switch (this) {
            case MONTHLY -> date.withDayOfMonth(date.lengthOfMonth());
            case QUARTERLY -> {
                int quarter = (date.getMonthValue() - 1) / 3;
                int endMonth = quarter * 3 + 3;
                yield date.withMonth(endMonth).withDayOfMonth(date.withMonth(endMonth).lengthOfMonth());
            }
            case YEARLY -> date.withDayOfYear(date.lengthOfYear());
        };
    }
}
