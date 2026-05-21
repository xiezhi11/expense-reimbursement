package com.example.expense.enums;

import lombok.Getter;

@Getter
public enum BudgetStatus {

    NORMAL("NORMAL", "正常", "success"),
    WARNING("WARNING", "预警", "warning"),
    EXCEEDED("EXCEEDED", "超额", "danger"),
    DEPLETED("DEPLETED", "耗尽", "info");

    private final String code;
    private final String text;
    private final String tagType;

    BudgetStatus(String code, String text, String tagType) {
        this.code = code;
        this.text = text;
        this.tagType = tagType;
    }

    public static BudgetStatus fromCode(String code) {
        for (BudgetStatus status : values()) {
            if (status.getCode().equals(code)) {
                return status;
            }
        }
        throw new IllegalArgumentException("未知预算状态: " + code);
    }

    public static String getTextByCode(String code) {
        try {
            return fromCode(code).getText();
        } catch (Exception e) {
            return code;
        }
    }

    public static String getTagTypeByCode(String code) {
        try {
            return fromCode(code).getTagType();
        } catch (Exception e) {
            return "info";
        }
    }
}
