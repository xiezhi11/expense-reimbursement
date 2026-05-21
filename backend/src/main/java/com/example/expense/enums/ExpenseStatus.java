package com.example.expense.enums;

import lombok.Getter;

@Getter
public enum ExpenseStatus {

    DRAFT("DRAFT", "草稿", "info"),
    PENDING_APPROVAL("PENDING_APPROVAL", "待主管审批", "warning"),
    MANAGER_APPROVED("MANAGER_APPROVED", "主管已通过", "primary"),
    MANAGER_REJECTED("MANAGER_REJECTED", "主管已驳回", "danger"),
    PENDING_SPECIAL_APPROVAL("PENDING_SPECIAL_APPROVAL", "待超额审批", "warning"),
    SPECIAL_APPROVED("SPECIAL_APPROVED", "超额已通过", "primary"),
    SPECIAL_REJECTED("SPECIAL_REJECTED", "超额已驳回", "danger"),
    PENDING_FINANCE("PENDING_FINANCE", "待财务复核", "warning"),
    FINANCE_APPROVED("FINANCE_APPROVED", "财务已通过", "success"),
    FINANCE_REJECTED("FINANCE_REJECTED", "财务已驳回", "danger"),
    COMPLETED("COMPLETED", "已完成", "success");

    private final String code;
    private final String text;
    private final String tagType;

    ExpenseStatus(String code, String text, String tagType) {
        this.code = code;
        this.text = text;
        this.tagType = tagType;
    }

    public static ExpenseStatus fromCode(String code) {
        for (ExpenseStatus status : values()) {
            if (status.getCode().equals(code)) {
                return status;
            }
        }
        throw new IllegalArgumentException("未知状态: " + code);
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

    public boolean isTerminal() {
        return this == COMPLETED || this == FINANCE_APPROVED;
    }

    public boolean canEdit() {
        return this == DRAFT || this == MANAGER_REJECTED || this == SPECIAL_REJECTED || this == FINANCE_REJECTED;
    }

    public boolean canDelete() {
        return this == DRAFT;
    }

    public boolean isSpecialApprovalRequired() {
        return this == PENDING_SPECIAL_APPROVAL || this == SPECIAL_APPROVED || this == SPECIAL_REJECTED;
    }
}
