package com.example.expense.config;

import com.example.expense.entity.ApprovalRecord;
import com.example.expense.entity.Expense;
import com.example.expense.enums.ApprovalNode;
import com.example.expense.enums.ExpenseStatus;
import com.example.expense.repository.ApprovalRecordRepository;
import com.example.expense.repository.AttachmentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class ExpenseStateMachine {

    @Autowired
    private ApprovalRecordRepository approvalRecordRepository;

    @Autowired
    private AttachmentRepository attachmentRepository;

    private static final Map<String, List<String>> VALID_TRANSITIONS = new HashMap<>();

    private static final Map<String, String> NEXT_STATUS_ON_SUBMIT = new HashMap<>();
    private static final Map<String, String> NEXT_STATUS_ON_MANAGER_APPROVE = new HashMap<>();
    private static final Map<String, String> NEXT_STATUS_ON_MANAGER_APPROVE_OVER = new HashMap<>();
    private static final Map<String, String> NEXT_STATUS_ON_MANAGER_REJECT = new HashMap<>();
    private static final Map<String, String> NEXT_STATUS_ON_SPECIAL_APPROVE = new HashMap<>();
    private static final Map<String, String> NEXT_STATUS_ON_SPECIAL_REJECT = new HashMap<>();
    private static final Map<String, String> NEXT_STATUS_ON_FINANCE_APPROVE = new HashMap<>();
    private static final Map<String, String> NEXT_STATUS_ON_FINANCE_REJECT = new HashMap<>();
    private static final Map<String, String> NEXT_STATUS_ON_REEDIT = new HashMap<>();

    static {
        VALID_TRANSITIONS.put(ExpenseStatus.DRAFT.getCode(), Arrays.asList(
            ExpenseStatus.PENDING_APPROVAL.getCode()
        ));
        VALID_TRANSITIONS.put(ExpenseStatus.PENDING_APPROVAL.getCode(), Arrays.asList(
            ExpenseStatus.MANAGER_APPROVED.getCode(),
            ExpenseStatus.PENDING_SPECIAL_APPROVAL.getCode(),
            ExpenseStatus.MANAGER_REJECTED.getCode()
        ));
        VALID_TRANSITIONS.put(ExpenseStatus.MANAGER_APPROVED.getCode(), Arrays.asList(
            ExpenseStatus.PENDING_FINANCE.getCode()
        ));
        VALID_TRANSITIONS.put(ExpenseStatus.MANAGER_REJECTED.getCode(), Arrays.asList(
            ExpenseStatus.DRAFT.getCode()
        ));
        VALID_TRANSITIONS.put(ExpenseStatus.PENDING_SPECIAL_APPROVAL.getCode(), Arrays.asList(
            ExpenseStatus.SPECIAL_APPROVED.getCode(),
            ExpenseStatus.SPECIAL_REJECTED.getCode()
        ));
        VALID_TRANSITIONS.put(ExpenseStatus.SPECIAL_APPROVED.getCode(), Arrays.asList(
            ExpenseStatus.PENDING_FINANCE.getCode()
        ));
        VALID_TRANSITIONS.put(ExpenseStatus.SPECIAL_REJECTED.getCode(), Arrays.asList(
            ExpenseStatus.DRAFT.getCode()
        ));
        VALID_TRANSITIONS.put(ExpenseStatus.PENDING_FINANCE.getCode(), Arrays.asList(
            ExpenseStatus.FINANCE_APPROVED.getCode(),
            ExpenseStatus.FINANCE_REJECTED.getCode()
        ));
        VALID_TRANSITIONS.put(ExpenseStatus.FINANCE_APPROVED.getCode(), Arrays.asList(
            ExpenseStatus.COMPLETED.getCode()
        ));
        VALID_TRANSITIONS.put(ExpenseStatus.FINANCE_REJECTED.getCode(), Arrays.asList(
            ExpenseStatus.DRAFT.getCode()
        ));
        VALID_TRANSITIONS.put(ExpenseStatus.COMPLETED.getCode(), Collections.emptyList());

        NEXT_STATUS_ON_SUBMIT.put(ExpenseStatus.DRAFT.getCode(), ExpenseStatus.PENDING_APPROVAL.getCode());

        NEXT_STATUS_ON_MANAGER_APPROVE.put(ExpenseStatus.PENDING_APPROVAL.getCode(), ExpenseStatus.MANAGER_APPROVED.getCode());
        NEXT_STATUS_ON_MANAGER_APPROVE_OVER.put(ExpenseStatus.PENDING_APPROVAL.getCode(), ExpenseStatus.PENDING_SPECIAL_APPROVAL.getCode());

        NEXT_STATUS_ON_MANAGER_REJECT.put(ExpenseStatus.PENDING_APPROVAL.getCode(), ExpenseStatus.MANAGER_REJECTED.getCode());

        NEXT_STATUS_ON_SPECIAL_APPROVE.put(ExpenseStatus.PENDING_SPECIAL_APPROVAL.getCode(), ExpenseStatus.SPECIAL_APPROVED.getCode());
        NEXT_STATUS_ON_SPECIAL_REJECT.put(ExpenseStatus.PENDING_SPECIAL_APPROVAL.getCode(), ExpenseStatus.SPECIAL_REJECTED.getCode());

        NEXT_STATUS_ON_FINANCE_APPROVE.put(ExpenseStatus.PENDING_FINANCE.getCode(), ExpenseStatus.COMPLETED.getCode());

        NEXT_STATUS_ON_FINANCE_REJECT.put(ExpenseStatus.PENDING_FINANCE.getCode(), ExpenseStatus.FINANCE_REJECTED.getCode());

        NEXT_STATUS_ON_REEDIT.put(ExpenseStatus.MANAGER_REJECTED.getCode(), ExpenseStatus.DRAFT.getCode());
        NEXT_STATUS_ON_REEDIT.put(ExpenseStatus.SPECIAL_REJECTED.getCode(), ExpenseStatus.DRAFT.getCode());
        NEXT_STATUS_ON_REEDIT.put(ExpenseStatus.FINANCE_REJECTED.getCode(), ExpenseStatus.DRAFT.getCode());
    }

    public boolean canTransition(Expense expense, String targetStatus) {
        String currentStatus = expense.getStatus();
        List<String> validTargets = VALID_TRANSITIONS.get(currentStatus);
        if (validTargets == null) {
            return false;
        }
        return validTargets.contains(targetStatus);
    }

    public boolean canSubmit(Expense expense) {
        ExpenseStatus status = ExpenseStatus.fromCode(expense.getStatus());
        if (status != ExpenseStatus.DRAFT) {
            return false;
        }
        return true;
    }

    public boolean canManagerApprove(Expense expense, Long operatorId, String role) {
        return canManagerApprove(expense, operatorId, role, expense.getSubmitCount());
    }

    public boolean canManagerApprove(Expense expense, Long operatorId, String role, Integer version) {
        if (!"MANAGER".equals(role)) {
            return false;
        }
        ExpenseStatus status = ExpenseStatus.fromCode(expense.getStatus());
        if (status != ExpenseStatus.PENDING_APPROVAL) {
            return false;
        }
        if (hasNodeBeenProcessedForVersion(expense.getId(), version, ApprovalNode.MANAGER_APPROVAL.getCode())) {
            return false;
        }
        return true;
    }

    public boolean canManagerReject(Expense expense, Long operatorId, String role) {
        return canManagerReject(expense, operatorId, role, expense.getSubmitCount());
    }

    public boolean canManagerReject(Expense expense, Long operatorId, String role, Integer version) {
        if (!"MANAGER".equals(role)) {
            return false;
        }
        ExpenseStatus status = ExpenseStatus.fromCode(expense.getStatus());
        if (status != ExpenseStatus.PENDING_APPROVAL) {
            return false;
        }
        if (hasNodeBeenProcessedForVersion(expense.getId(), version, ApprovalNode.MANAGER_REJECT.getCode())) {
            return false;
        }
        return true;
    }

    public boolean canSpecialApprove(Expense expense, Long operatorId, String role) {
        return canSpecialApprove(expense, operatorId, role, expense.getSubmitCount());
    }

    public boolean canSpecialApprove(Expense expense, Long operatorId, String role, Integer version) {
        if (!"ADMIN".equals(role)) {
            return false;
        }
        ExpenseStatus status = ExpenseStatus.fromCode(expense.getStatus());
        if (status != ExpenseStatus.PENDING_SPECIAL_APPROVAL) {
            return false;
        }
        if (hasNodeBeenProcessedForVersion(expense.getId(), version, ApprovalNode.SPECIAL_APPROVAL.getCode())) {
            return false;
        }
        return true;
    }

    public boolean canSpecialReject(Expense expense, Long operatorId, String role) {
        return canSpecialReject(expense, operatorId, role, expense.getSubmitCount());
    }

    public boolean canSpecialReject(Expense expense, Long operatorId, String role, Integer version) {
        if (!"ADMIN".equals(role)) {
            return false;
        }
        ExpenseStatus status = ExpenseStatus.fromCode(expense.getStatus());
        if (status != ExpenseStatus.PENDING_SPECIAL_APPROVAL) {
            return false;
        }
        if (hasNodeBeenProcessedForVersion(expense.getId(), version, ApprovalNode.SPECIAL_REJECT.getCode())) {
            return false;
        }
        return true;
    }

    public boolean canFinanceApprove(Expense expense, Long operatorId, String role) {
        return canFinanceApprove(expense, operatorId, role, expense.getSubmitCount());
    }

    public boolean canFinanceApprove(Expense expense, Long operatorId, String role, Integer version) {
        if (!"FINANCE".equals(role)) {
            return false;
        }
        ExpenseStatus status = ExpenseStatus.fromCode(expense.getStatus());
        if (status != ExpenseStatus.PENDING_FINANCE) {
            return false;
        }
        if (hasNodeBeenProcessedForVersion(expense.getId(), version, ApprovalNode.FINANCE_APPROVAL.getCode())) {
            return false;
        }
        return true;
    }

    public boolean canFinanceReject(Expense expense, Long operatorId, String role) {
        return canFinanceReject(expense, operatorId, role, expense.getSubmitCount());
    }

    public boolean canFinanceReject(Expense expense, Long operatorId, String role, Integer version) {
        if (!"FINANCE".equals(role)) {
            return false;
        }
        ExpenseStatus status = ExpenseStatus.fromCode(expense.getStatus());
        if (status != ExpenseStatus.PENDING_FINANCE) {
            return false;
        }
        if (hasNodeBeenProcessedForVersion(expense.getId(), version, ApprovalNode.FINANCE_REJECT.getCode())) {
            return false;
        }
        return true;
    }

    public boolean canEdit(Expense expense, Long operatorId, String role) {
        if (!"EMPLOYEE".equals(role)) {
            return false;
        }
        if (!expense.getApplicantId().equals(operatorId)) {
            return false;
        }
        ExpenseStatus status = ExpenseStatus.fromCode(expense.getStatus());
        return status.canEdit();
    }

    public boolean canDelete(Expense expense, Long operatorId, String role) {
        if (!"EMPLOYEE".equals(role)) {
            return false;
        }
        if (!expense.getApplicantId().equals(operatorId)) {
            return false;
        }
        ExpenseStatus status = ExpenseStatus.fromCode(expense.getStatus());
        return status.canDelete();
    }

    public boolean canView(Expense expense, Long operatorId, String role) {
        if ("ADMIN".equals(role)) {
            return true;
        }
        if ("EMPLOYEE".equals(role)) {
            return expense.getApplicantId().equals(operatorId);
        }
        if ("MANAGER".equals(role)) {
            ExpenseStatus status = ExpenseStatus.fromCode(expense.getStatus());
            return status == ExpenseStatus.PENDING_APPROVAL ||
                   status == ExpenseStatus.MANAGER_APPROVED ||
                   status == ExpenseStatus.MANAGER_REJECTED ||
                   status == ExpenseStatus.PENDING_SPECIAL_APPROVAL;
        }
        if ("FINANCE".equals(role)) {
            ExpenseStatus status = ExpenseStatus.fromCode(expense.getStatus());
            return status == ExpenseStatus.PENDING_FINANCE ||
                   status == ExpenseStatus.FINANCE_APPROVED ||
                   status == ExpenseStatus.FINANCE_REJECTED ||
                   status == ExpenseStatus.COMPLETED ||
                   status == ExpenseStatus.SPECIAL_APPROVED;
        }
        return false;
    }

    public String getNextStatusOnSubmit(Expense expense) {
        return NEXT_STATUS_ON_SUBMIT.get(expense.getStatus());
    }

    public String getNextStatusOnManagerApprove(Expense expense) {
        return NEXT_STATUS_ON_MANAGER_APPROVE.get(expense.getStatus());
    }

    public String getNextStatusOnManagerApproveOver(Expense expense) {
        return NEXT_STATUS_ON_MANAGER_APPROVE_OVER.get(expense.getStatus());
    }

    public String getNextStatusOnManagerReject(Expense expense) {
        return NEXT_STATUS_ON_MANAGER_REJECT.get(expense.getStatus());
    }

    public String getNextStatusOnSpecialApprove(Expense expense) {
        return NEXT_STATUS_ON_SPECIAL_APPROVE.get(expense.getStatus());
    }

    public String getNextStatusOnSpecialReject(Expense expense) {
        return NEXT_STATUS_ON_SPECIAL_REJECT.get(expense.getStatus());
    }

    public String getNextStatusOnFinanceApprove(Expense expense) {
        return NEXT_STATUS_ON_FINANCE_APPROVE.get(expense.getStatus());
    }

    public String getNextStatusOnFinanceReject(Expense expense) {
        return NEXT_STATUS_ON_FINANCE_REJECT.get(expense.getStatus());
    }

    public String getNextStatusOnReedit(Expense expense) {
        return NEXT_STATUS_ON_REEDIT.get(expense.getStatus());
    }

    private boolean hasNodeBeenProcessed(Long expenseId, String nodeCode) {
        List<ApprovalRecord> records = approvalRecordRepository.findByExpenseIdOrderByOperateTimeAsc(expenseId);
        for (ApprovalRecord record : records) {
            if (nodeCode.equals(record.getNode())) {
                return true;
            }
        }
        return false;
    }

    private boolean hasNodeBeenProcessedForVersion(Long expenseId, Integer version, String nodeCode) {
        return approvalRecordRepository.existsByExpenseIdAndVersionAndNode(expenseId, version, nodeCode);
    }

    public void validateStateIntegrity(Expense expense) {
        ExpenseStatus status = ExpenseStatus.fromCode(expense.getStatus());
        List<ApprovalRecord> records = approvalRecordRepository.findByExpenseIdOrderByOperateTimeAsc(expense.getId());

        if (status == ExpenseStatus.MANAGER_APPROVED || status == ExpenseStatus.PENDING_FINANCE) {
            boolean hasManagerApproval = records.stream()
                .anyMatch(r -> ApprovalNode.MANAGER_APPROVAL.getCode().equals(r.getNode()));
            if (!hasManagerApproval) {
                throw new IllegalStateException("状态异常：主管已通过但无审批记录");
            }
        }

        if (status == ExpenseStatus.MANAGER_REJECTED) {
            boolean hasManagerReject = records.stream()
                .anyMatch(r -> ApprovalNode.MANAGER_REJECT.getCode().equals(r.getNode()));
            if (!hasManagerReject) {
                throw new IllegalStateException("状态异常：主管已驳回但无驳回记录");
            }
        }

        if (status == ExpenseStatus.PENDING_SPECIAL_APPROVAL || status == ExpenseStatus.SPECIAL_APPROVED) {
            boolean hasManagerApproval = records.stream()
                .anyMatch(r -> ApprovalNode.MANAGER_APPROVAL.getCode().equals(r.getNode()));
            if (!hasManagerApproval) {
                throw new IllegalStateException("状态异常：待超额审批但无主管审批记录");
            }
        }

        if (status == ExpenseStatus.SPECIAL_APPROVED || status == ExpenseStatus.PENDING_FINANCE) {
            boolean hasSpecialApproval = records.stream()
                .anyMatch(r -> ApprovalNode.SPECIAL_APPROVAL.getCode().equals(r.getNode()));
            if (!hasSpecialApproval && !records.stream()
                .anyMatch(r -> ApprovalNode.MANAGER_APPROVAL.getCode().equals(r.getNode()) &&
                    r.getToStatus().equals(ExpenseStatus.PENDING_FINANCE.getCode()))) {
                throw new IllegalStateException("状态异常：超额已通过但无超额审批记录");
            }
        }

        if (status == ExpenseStatus.SPECIAL_REJECTED) {
            boolean hasSpecialReject = records.stream()
                .anyMatch(r -> ApprovalNode.SPECIAL_REJECT.getCode().equals(r.getNode()));
            if (!hasSpecialReject) {
                throw new IllegalStateException("状态异常：超额已驳回但无驳回记录");
            }
        }

        if (status == ExpenseStatus.FINANCE_APPROVED || status == ExpenseStatus.COMPLETED) {
            boolean hasFinanceApproval = records.stream()
                .anyMatch(r -> ApprovalNode.FINANCE_APPROVAL.getCode().equals(r.getNode()));
            if (!hasFinanceApproval) {
                throw new IllegalStateException("状态异常：财务已通过但无复核记录");
            }
        }

        if (status == ExpenseStatus.FINANCE_REJECTED) {
            boolean hasFinanceReject = records.stream()
                .anyMatch(r -> ApprovalNode.FINANCE_REJECT.getCode().equals(r.getNode()));
            if (!hasFinanceReject) {
                throw new IllegalStateException("状态异常：财务已驳回但无驳回记录");
            }
        }

        long actualAttachmentCount = attachmentRepository.countByExpenseId(expense.getId());
        boolean expectedHasAttachment = actualAttachmentCount > 0;
        if (expectedHasAttachment != expense.getHasAttachment()) {
            throw new IllegalStateException(
                String.format("附件状态不一致：hasAttachment=%b, 实际附件数量=%d",
                    expense.getHasAttachment(), actualAttachmentCount));
        }

        if (status != ExpenseStatus.DRAFT && status != ExpenseStatus.MANAGER_REJECTED &&
            status != ExpenseStatus.SPECIAL_REJECTED && status != ExpenseStatus.FINANCE_REJECTED) {
            if (actualAttachmentCount == 0) {
                throw new IllegalStateException("状态异常：非草稿/已驳回状态的单据必须有附件");
            }
        }
    }

    public Map<String, List<String>> getStateTransitionDiagram() {
        return Collections.unmodifiableMap(VALID_TRANSITIONS);
    }
}
