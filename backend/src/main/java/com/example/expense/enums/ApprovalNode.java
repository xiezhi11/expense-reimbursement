package com.example.expense.enums;

import lombok.Getter;

@Getter
public enum ApprovalNode {

    SUBMIT("SUBMIT", "提交", "EMPLOYEE"),
    MANAGER_APPROVAL("MANAGER_APPROVAL", "主管审批", "MANAGER"),
    MANAGER_REJECT("MANAGER_REJECT", "主管驳回", "MANAGER"),
    SPECIAL_APPROVAL("SPECIAL_APPROVAL", "超额审批", "ADMIN"),
    SPECIAL_REJECT("SPECIAL_REJECT", "超额驳回", "ADMIN"),
    FINANCE_APPROVAL("FINANCE_APPROVAL", "财务复核", "FINANCE"),
    FINANCE_REJECT("FINANCE_REJECT", "财务驳回", "FINANCE"),
    REEDIT("REEDIT", "重新编辑", "EMPLOYEE");

    private final String code;
    private final String name;
    private final String requiredRole;

    ApprovalNode(String code, String name, String requiredRole) {
        this.code = code;
        this.name = name;
        this.requiredRole = requiredRole;
    }

    public static ApprovalNode fromCode(String code) {
        for (ApprovalNode node : values()) {
            if (node.getCode().equals(code)) {
                return node;
            }
        }
        throw new IllegalArgumentException("未知节点: " + code);
    }
}
