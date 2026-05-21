package com.example.expense.service;

import com.example.expense.config.ExpenseStateMachine;
import com.example.expense.entity.ApprovalRecord;
import com.example.expense.entity.Expense;
import com.example.expense.entity.User;
import com.example.expense.enums.ApprovalNode;
import com.example.expense.enums.ExpenseStatus;
import com.example.expense.repository.ApprovalRecordRepository;
import com.example.expense.repository.AttachmentRepository;
import com.example.expense.repository.ExpenseRepository;
import com.example.expense.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;

@Service
public class ExpenseService {

    @Autowired
    private ExpenseRepository expenseRepository;

    @Autowired
    private AttachmentRepository attachmentRepository;

    @Autowired
    private ApprovalRecordRepository approvalRecordRepository;

    @Autowired
    private ExpenseStateMachine stateMachine;

    @Autowired
    private AttachmentService attachmentService;

    @Autowired
    private BudgetService budgetService;

    @Autowired
    private UserRepository userRepository;

    private String generateExpenseNo() {
        return "BX" + System.currentTimeMillis();
    }

    private Expense findByIdWithLock(Long id) {
        return expenseRepository.findByIdWithLock(id)
                .orElseThrow(() -> new RuntimeException("报销单不存在"));
    }

    private void validateConcurrency(Expense expense, Integer expectedVersion) {
        if (expectedVersion != null && !expectedVersion.equals(expense.getVersion())) {
            throw new OptimisticLockingFailureException(
                "数据已被其他用户修改，请刷新后重试。当前版本: " + expense.getVersion() + ", 预期版本: " + expectedVersion);
        }
    }

    @Transactional
    public Expense createDraft(Expense expense, Long userId, String userName, String role) {
        if (!"EMPLOYEE".equals(role)) {
            throw new RuntimeException("只有员工可以创建报销单");
        }
        expense.setExpenseNo(generateExpenseNo());
        expense.setApplicantId(userId);
        expense.setApplicantName(userName);
        expense.setStatus(ExpenseStatus.DRAFT.getCode());
        expense.setCreateTime(LocalDateTime.now());
        expense.setUpdateTime(LocalDateTime.now());
        expense.setRejectNode(null);
        expense.setRejectReason(null);
        return expenseRepository.save(expense);
    }

    @Transactional
    public Expense updateDraft(Long id, Expense expense, Long userId, String role, Integer expectedVersion) {
        Expense existing = findByIdWithLock(id);

        validateConcurrency(existing, expectedVersion);

        if (!stateMachine.canEdit(existing, userId, role)) {
            throw new RuntimeException("当前状态或权限不允许修改");
        }

        if (existing.isTerminal()) {
            throw new RuntimeException("已完成的单据不允许修改");
        }

        stateMachine.validateStateIntegrity(existing);

        String oldStatus = existing.getStatus();
        String newStatus = stateMachine.getNextStatusOnReedit(existing);
        Integer currentVersion = existing.getSubmitCount();

        if (newStatus != null && !oldStatus.equals(ExpenseStatus.DRAFT.getCode())) {
            existing.setStatus(newStatus);
            existing.setRejectNode(null);
            existing.setRejectReason(null);

            ApprovalRecord record = new ApprovalRecord();
            record.setExpenseId(id);
            record.setNode(ApprovalNode.REEDIT.getCode());
            record.setAction("重新编辑");
            record.setOperatorId(userId);
            record.setOperatorName(existing.getApplicantName());
            record.setOperateTime(LocalDateTime.now());
            record.setFromStatus(oldStatus);
            record.setToStatus(newStatus);
            record.setVersion(currentVersion);
            approvalRecordRepository.save(record);
        }

        existing.setExpenseType(expense.getExpenseType());
        existing.setAmount(expense.getAmount());
        existing.setOccurrenceDate(expense.getOccurrenceDate());
        existing.setDescription(expense.getDescription());
        existing.setUpdateTime(LocalDateTime.now());

        return expenseRepository.save(existing);
    }

    @Transactional
    public Expense submit(Long id, Long userId, String role, Integer expectedVersion) {
        Expense existing = findByIdWithLock(id);

        validateConcurrency(existing, expectedVersion);

        if (!"EMPLOYEE".equals(role)) {
            throw new RuntimeException("只有员工可以提交报销单");
        }

        if (!existing.getApplicantId().equals(userId)) {
            throw new RuntimeException("无权限提交此报销单");
        }

        if (existing.isTerminal()) {
            throw new RuntimeException("已完成的单据不允许重复提交");
        }

        if (!stateMachine.canSubmit(existing)) {
            throw new RuntimeException("当前状态不允许提交");
        }

        stateMachine.validateStateIntegrity(existing);

        Integer currentVersion = existing.getSubmitCount();
        if (hasNodeBeenProcessedForVersion(id, currentVersion, ApprovalNode.SUBMIT.getCode())) {
            throw new RuntimeException("该单据已提交，不允许重复提交");
        }

        long attachmentCount = attachmentRepository.countByExpenseId(id);
        if (attachmentCount == 0) {
            throw new RuntimeException("请先上传发票附件");
        }

        if (existing.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new RuntimeException("报销金额必须大于0");
        }

        if (existing.getOccurrenceDate().isAfter(LocalDate.now())) {
            throw new RuntimeException("发生日期不能晚于当前日期");
        }

        String oldStatus = existing.getStatus();
        String newStatus = ExpenseStatus.PENDING_APPROVAL.getCode();

        boolean isReedit = ExpenseStatus.MANAGER_REJECTED.getCode().equals(oldStatus)
            || ExpenseStatus.SPECIAL_REJECTED.getCode().equals(oldStatus)
            || ExpenseStatus.FINANCE_REJECTED.getCode().equals(oldStatus)
            || hasNodeBeenProcessedForVersion(id, currentVersion, ApprovalNode.REEDIT.getCode());

        Integer newVersion = currentVersion;
        if (isReedit) {
            newVersion = currentVersion + 1;
            existing.setSubmitCount(newVersion);

            ApprovalRecord reeditRecord = new ApprovalRecord();
            reeditRecord.setExpenseId(id);
            reeditRecord.setNode(ApprovalNode.REEDIT.getCode());
            reeditRecord.setAction("重新编辑");
            reeditRecord.setOperatorId(userId);
            reeditRecord.setOperatorName(existing.getApplicantName());
            reeditRecord.setOperateTime(LocalDateTime.now());
            reeditRecord.setFromStatus(oldStatus);
            reeditRecord.setToStatus(ExpenseStatus.DRAFT.getCode());
            reeditRecord.setVersion(currentVersion);
            approvalRecordRepository.save(reeditRecord);

            existing.setRejectNode(null);
            existing.setRejectReason(null);
            existing.setBudgetOverLevel(null);
            existing.setBudgetOverAmount(null);
        }

        existing.setStatus(newStatus);
        existing.setUpdateTime(LocalDateTime.now());
        existing.setHasAttachment(true);

        ApprovalRecord record = new ApprovalRecord();
        record.setExpenseId(id);
        record.setNode(ApprovalNode.SUBMIT.getCode());
        record.setAction(isReedit ? "重新提交" : "提交");
        record.setOperatorId(userId);
        record.setOperatorName(existing.getApplicantName());
        record.setOperateTime(LocalDateTime.now());
        record.setFromStatus(oldStatus);
        record.setToStatus(newStatus);
        record.setVersion(newVersion);
        approvalRecordRepository.save(record);

        Expense saved = expenseRepository.save(existing);
        stateMachine.validateStateIntegrity(saved);
        return saved;
    }

    @Transactional
    public Expense approve(Long id, String opinion, Long userId, String userName, String role, Integer expectedVersion) {
        Expense existing = findByIdWithLock(id);

        validateConcurrency(existing, expectedVersion);

        Integer currentVersion = existing.getSubmitCount();

        if (!stateMachine.canManagerApprove(existing, userId, role, currentVersion)) {
            if (existing.isTerminal()) {
                throw new RuntimeException("已完成的单据不允许重复审批");
            }
            if (hasNodeBeenProcessedForVersion(id, currentVersion, ApprovalNode.MANAGER_APPROVAL.getCode())) {
                throw new RuntimeException("该单据已被审批，不允许重复操作");
            }
            throw new RuntimeException("当前状态或权限不允许审批");
        }

        stateMachine.validateStateIntegrity(existing);

        if (hasNodeBeenProcessedForVersion(id, currentVersion, ApprovalNode.MANAGER_APPROVAL.getCode())) {
            throw new RuntimeException("该单据已被审批，不允许重复操作");
        }

        String oldStatus = existing.getStatus();

        String department = getUserDepartment(existing.getApplicantId());
        Map<String, Object> budgetCheck = budgetService.checkBudget(
            department, existing.getExpenseType(), existing.getOccurrenceDate(), existing.getAmount());

        String newStatus;
        boolean isOverBudget = budgetCheck.containsKey("isOverBudget") &&
                               Boolean.TRUE.equals(budgetCheck.get("isOverBudget"));

        if (isOverBudget) {
            newStatus = stateMachine.getNextStatusOnManagerApproveOver(existing);
            if (newStatus == null) {
                throw new RuntimeException("状态流转异常");
            }

            existing.setBudgetOverLevel(budgetCheck.get("approvalLevel") != null ?
                budgetCheck.get("approvalLevel").toString() : null);
            existing.setBudgetOverAmount(budgetCheck.get("overAmount") != null ?
                (BigDecimal) budgetCheck.get("overAmount") : BigDecimal.ZERO);
        } else {
            newStatus = stateMachine.getNextStatusOnManagerApprove(existing);
            if (newStatus == null) {
                throw new RuntimeException("状态流转异常");
            }

            if (budgetCheck.containsKey("budgetId")) {
                Long budgetId = ((Number) budgetCheck.get("budgetId")).longValue();
                budgetService.reserveBudget(budgetId, existing, existing.getAmount());
            }
        }

        if (newStatus == null) {
            throw new RuntimeException("状态流转异常");
        }

        existing.setStatus(newStatus);
        existing.setApproverId(userId);
        existing.setApproverName(userName);
        existing.setApproveTime(LocalDateTime.now());
        existing.setApproveOpinion(opinion);
        existing.setUpdateTime(LocalDateTime.now());

        ApprovalRecord record = new ApprovalRecord();
        record.setExpenseId(id);
        record.setNode(ApprovalNode.MANAGER_APPROVAL.getCode());
        record.setAction(isOverBudget ? "审批通过(超额)" : "审批通过");
        record.setOperatorId(userId);
        record.setOperatorName(userName);
        record.setOpinion(opinion);
        record.setOperateTime(LocalDateTime.now());
        record.setFromStatus(oldStatus);
        record.setToStatus(newStatus);
        record.setVersion(currentVersion);
        approvalRecordRepository.save(record);

        Expense saved = expenseRepository.save(existing);
        stateMachine.validateStateIntegrity(saved);
        return saved;
    }

    @Transactional
    public Expense rejectByManager(Long id, String reason, Long userId, String userName, String role, Integer expectedVersion) {
        Expense existing = findByIdWithLock(id);

        validateConcurrency(existing, expectedVersion);

        Integer currentVersion = existing.getSubmitCount();

        if (!stateMachine.canManagerReject(existing, userId, role, currentVersion)) {
            if (existing.isTerminal()) {
                throw new RuntimeException("已完成的单据不允许操作");
            }
            if (hasNodeBeenProcessedForVersion(id, currentVersion, ApprovalNode.MANAGER_REJECT.getCode())) {
                throw new RuntimeException("该单据已被驳回，不允许重复操作");
            }
            throw new RuntimeException("当前状态或权限不允许驳回");
        }

        if (reason == null || reason.trim().isEmpty()) {
            throw new RuntimeException("请填写驳回原因");
        }

        stateMachine.validateStateIntegrity(existing);

        if (hasNodeBeenProcessedForVersion(id, currentVersion, ApprovalNode.MANAGER_REJECT.getCode())) {
            throw new RuntimeException("该单据已被驳回，不允许重复操作");
        }

        String oldStatus = existing.getStatus();
        String newStatus = stateMachine.getNextStatusOnManagerReject(existing);
        if (newStatus == null) {
            throw new RuntimeException("状态流转异常");
        }

        existing.setStatus(newStatus);
        existing.setApproverId(userId);
        existing.setApproverName(userName);
        existing.setApproveTime(LocalDateTime.now());
        existing.setApproveOpinion(reason);
        existing.setRejectNode(ApprovalNode.MANAGER_REJECT.getCode());
        existing.setRejectReason(reason);
        existing.setUpdateTime(LocalDateTime.now());

        ApprovalRecord record = new ApprovalRecord();
        record.setExpenseId(id);
        record.setNode(ApprovalNode.MANAGER_REJECT.getCode());
        record.setAction("审批驳回");
        record.setOperatorId(userId);
        record.setOperatorName(userName);
        record.setOpinion(reason);
        record.setOperateTime(LocalDateTime.now());
        record.setFromStatus(oldStatus);
        record.setToStatus(newStatus);
        record.setVersion(currentVersion);
        approvalRecordRepository.save(record);

        Expense saved = expenseRepository.save(existing);
        stateMachine.validateStateIntegrity(saved);
        return saved;
    }

    @Transactional
    public Expense financeApprove(Long id, String opinion, Long userId, String userName, String role, Integer expectedVersion) {
        Expense existing = findByIdWithLock(id);

        validateConcurrency(existing, expectedVersion);

        Integer currentVersion = existing.getSubmitCount();

        if (!stateMachine.canFinanceApprove(existing, userId, role, currentVersion)) {
            if (existing.isTerminal()) {
                throw new RuntimeException("已完成的单据不允许重复复核");
            }
            if (hasNodeBeenProcessedForVersion(id, currentVersion, ApprovalNode.FINANCE_APPROVAL.getCode())) {
                throw new RuntimeException("该单据已被复核，不允许重复操作");
            }
            throw new RuntimeException("当前状态或权限不允许复核");
        }

        stateMachine.validateStateIntegrity(existing);

        if (hasNodeBeenProcessedForVersion(id, currentVersion, ApprovalNode.FINANCE_APPROVAL.getCode())) {
            throw new RuntimeException("该单据已被复核，不允许重复操作");
        }

        String oldStatus = existing.getStatus();
        String newStatus = stateMachine.getNextStatusOnFinanceApprove(existing);
        if (newStatus == null) {
            throw new RuntimeException("状态流转异常");
        }

        existing.setStatus(newStatus);
        existing.setFinanceId(userId);
        existing.setFinanceName(userName);
        existing.setFinanceTime(LocalDateTime.now());
        existing.setFinanceOpinion(opinion);
        existing.setUpdateTime(LocalDateTime.now());

        ApprovalRecord record = new ApprovalRecord();
        record.setExpenseId(id);
        record.setNode(ApprovalNode.FINANCE_APPROVAL.getCode());
        record.setAction("复核通过");
        record.setOperatorId(userId);
        record.setOperatorName(userName);
        record.setOpinion(opinion);
        record.setOperateTime(LocalDateTime.now());
        record.setFromStatus(oldStatus);
        record.setToStatus(newStatus);
        record.setVersion(currentVersion);
        approvalRecordRepository.save(record);

        budgetService.confirmBudgetUsage(id);

        Expense saved = expenseRepository.save(existing);
        stateMachine.validateStateIntegrity(saved);
        return saved;
    }

    @Transactional
    public Expense rejectByFinance(Long id, String reason, Long userId, String userName, String role, Integer expectedVersion) {
        Expense existing = findByIdWithLock(id);

        validateConcurrency(existing, expectedVersion);

        Integer currentVersion = existing.getSubmitCount();

        if (!stateMachine.canFinanceReject(existing, userId, role, currentVersion)) {
            if (existing.isTerminal()) {
                throw new RuntimeException("已完成的单据不允许操作");
            }
            if (hasNodeBeenProcessedForVersion(id, currentVersion, ApprovalNode.FINANCE_REJECT.getCode())) {
                throw new RuntimeException("该单据已被驳回，不允许重复操作");
            }
            throw new RuntimeException("当前状态或权限不允许驳回");
        }

        if (reason == null || reason.trim().isEmpty()) {
            throw new RuntimeException("请填写驳回原因");
        }

        stateMachine.validateStateIntegrity(existing);

        if (hasNodeBeenProcessedForVersion(id, currentVersion, ApprovalNode.FINANCE_REJECT.getCode())) {
            throw new RuntimeException("该单据已被驳回，不允许重复操作");
        }

        String oldStatus = existing.getStatus();
        String newStatus = stateMachine.getNextStatusOnFinanceReject(existing);
        if (newStatus == null) {
            throw new RuntimeException("状态流转异常");
        }

        existing.setStatus(newStatus);
        existing.setFinanceId(userId);
        existing.setFinanceName(userName);
        existing.setFinanceTime(LocalDateTime.now());
        existing.setFinanceOpinion(reason);
        existing.setRejectNode(ApprovalNode.FINANCE_REJECT.getCode());
        existing.setRejectReason(reason);
        existing.setUpdateTime(LocalDateTime.now());

        ApprovalRecord record = new ApprovalRecord();
        record.setExpenseId(id);
        record.setNode(ApprovalNode.FINANCE_REJECT.getCode());
        record.setAction("复核驳回");
        record.setOperatorId(userId);
        record.setOperatorName(userName);
        record.setOpinion(reason);
        record.setOperateTime(LocalDateTime.now());
        record.setFromStatus(oldStatus);
        record.setToStatus(newStatus);
        record.setVersion(currentVersion);
        approvalRecordRepository.save(record);

        budgetService.releaseBudgetUsage(id);

        Expense saved = expenseRepository.save(existing);
        stateMachine.validateStateIntegrity(saved);
        return saved;
    }

    @Transactional
    public Expense specialApprove(Long id, String opinion, Long userId, String userName, String role, Integer expectedVersion) {
        Expense existing = findByIdWithLock(id);

        validateConcurrency(existing, expectedVersion);

        Integer currentVersion = existing.getSubmitCount();

        if (!stateMachine.canSpecialApprove(existing, userId, role, currentVersion)) {
            if (existing.isTerminal()) {
                throw new RuntimeException("已完成的单据不允许重复审批");
            }
            if (hasNodeBeenProcessedForVersion(id, currentVersion, ApprovalNode.SPECIAL_APPROVAL.getCode())) {
                throw new RuntimeException("该单据已被超额审批，不允许重复操作");
            }
            throw new RuntimeException("当前状态或权限不允许超额审批");
        }

        stateMachine.validateStateIntegrity(existing);

        if (hasNodeBeenProcessedForVersion(id, currentVersion, ApprovalNode.SPECIAL_APPROVAL.getCode())) {
            throw new RuntimeException("该单据已被超额审批，不允许重复操作");
        }

        String oldStatus = existing.getStatus();
        String newStatus = stateMachine.getNextStatusOnSpecialApprove(existing);
        if (newStatus == null) {
            throw new RuntimeException("状态流转异常");
        }

        existing.setStatus(newStatus);
        existing.setSpecialApproverId(userId);
        existing.setSpecialApproverName(userName);
        existing.setSpecialApproveTime(LocalDateTime.now());
        existing.setSpecialApproveOpinion(opinion);
        existing.setUpdateTime(LocalDateTime.now());

        ApprovalRecord record = new ApprovalRecord();
        record.setExpenseId(id);
        record.setNode(ApprovalNode.SPECIAL_APPROVAL.getCode());
        record.setAction("超额审批通过");
        record.setOperatorId(userId);
        record.setOperatorName(userName);
        record.setOpinion(opinion);
        record.setOperateTime(LocalDateTime.now());
        record.setFromStatus(oldStatus);
        record.setToStatus(newStatus);
        record.setVersion(currentVersion);
        approvalRecordRepository.save(record);

        String department = getUserDepartment(existing.getApplicantId());
        Map<String, Object> budgetCheck = budgetService.checkBudget(
            department, existing.getExpenseType(), existing.getOccurrenceDate(), existing.getAmount());
        if (budgetCheck.containsKey("budgetId")) {
            Long budgetId = ((Number) budgetCheck.get("budgetId")).longValue();
            budgetService.reserveBudget(budgetId, existing, existing.getAmount());
        }

        Expense saved = expenseRepository.save(existing);
        stateMachine.validateStateIntegrity(saved);
        return saved;
    }

    @Transactional
    public Expense specialReject(Long id, String reason, Long userId, String userName, String role, Integer expectedVersion) {
        Expense existing = findByIdWithLock(id);

        validateConcurrency(existing, expectedVersion);

        Integer currentVersion = existing.getSubmitCount();

        if (!stateMachine.canSpecialReject(existing, userId, role, currentVersion)) {
            if (existing.isTerminal()) {
                throw new RuntimeException("已完成的单据不允许操作");
            }
            if (hasNodeBeenProcessedForVersion(id, currentVersion, ApprovalNode.SPECIAL_REJECT.getCode())) {
                throw new RuntimeException("该单据已被超额驳回，不允许重复操作");
            }
            throw new RuntimeException("当前状态或权限不允许超额驳回");
        }

        if (reason == null || reason.trim().isEmpty()) {
            throw new RuntimeException("请填写驳回原因");
        }

        stateMachine.validateStateIntegrity(existing);

        if (hasNodeBeenProcessedForVersion(id, currentVersion, ApprovalNode.SPECIAL_REJECT.getCode())) {
            throw new RuntimeException("该单据已被超额驳回，不允许重复操作");
        }

        String oldStatus = existing.getStatus();
        String newStatus = stateMachine.getNextStatusOnSpecialReject(existing);
        if (newStatus == null) {
            throw new RuntimeException("状态流转异常");
        }

        existing.setStatus(newStatus);
        existing.setSpecialApproverId(userId);
        existing.setSpecialApproverName(userName);
        existing.setSpecialApproveTime(LocalDateTime.now());
        existing.setSpecialApproveOpinion(reason);
        existing.setRejectNode(ApprovalNode.SPECIAL_REJECT.getCode());
        existing.setRejectReason(reason);
        existing.setUpdateTime(LocalDateTime.now());

        ApprovalRecord record = new ApprovalRecord();
        record.setExpenseId(id);
        record.setNode(ApprovalNode.SPECIAL_REJECT.getCode());
        record.setAction("超额审批驳回");
        record.setOperatorId(userId);
        record.setOperatorName(userName);
        record.setOpinion(reason);
        record.setOperateTime(LocalDateTime.now());
        record.setFromStatus(oldStatus);
        record.setToStatus(newStatus);
        record.setVersion(currentVersion);
        approvalRecordRepository.save(record);

        Expense saved = expenseRepository.save(existing);
        stateMachine.validateStateIntegrity(saved);
        return saved;
    }

    public Expense getById(Long id, Long userId, String role) {
        Expense expense = expenseRepository.findById(id).orElse(null);
        if (expense != null && !stateMachine.canView(expense, userId, role)) {
            throw new RuntimeException("无权限查看此报销单");
        }
        return expense;
    }

    public List<Expense> getByUserId(Long userId) {
        return expenseRepository.findByApplicantIdOrderByCreateTimeDesc(userId);
    }

    public List<Expense> getPendingApproval(String role) {
        if (!"MANAGER".equals(role) && !"ADMIN".equals(role)) {
            throw new RuntimeException("无权限查看待审批单据");
        }
        return expenseRepository.findByStatusOrderByCreateTimeDesc(ExpenseStatus.PENDING_APPROVAL.getCode());
    }

    public List<Expense> getPendingFinance(String role) {
        if (!"FINANCE".equals(role) && !"ADMIN".equals(role)) {
            throw new RuntimeException("无权限看待复核单据");
        }
        return expenseRepository.findByStatusOrderByCreateTimeDesc(ExpenseStatus.PENDING_FINANCE.getCode());
    }

    public List<Expense> getPendingSpecialApproval(String role) {
        if (!"ADMIN".equals(role)) {
            throw new RuntimeException("无权限看待超额审批单据");
        }
        return expenseRepository.findByStatusOrderByCreateTimeDesc(ExpenseStatus.PENDING_SPECIAL_APPROVAL.getCode());
    }

    public List<Expense> getAll(String role) {
        if (!"ADMIN".equals(role)) {
            throw new RuntimeException("无权限查看全部单据");
        }
        return expenseRepository.findAll(Sort.by(Sort.Direction.DESC, "createTime"));
    }

    public List<Expense> query(Map<String, Object> params, Long userId, String role) {
        Specification<Expense> spec = buildSpecification(params, userId, role);
        return expenseRepository.findAll(spec, Sort.by(Sort.Direction.DESC, "createTime"));
    }

    public Map<String, BigDecimal> getStatistics(Map<String, Object> params, Long userId, String role) {
        List<Expense> list = query(params, userId, role);
        Map<String, BigDecimal> stats = new HashMap<>();
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal pending = BigDecimal.ZERO;
        BigDecimal approved = BigDecimal.ZERO;
        BigDecimal rejected = BigDecimal.ZERO;
        BigDecimal completed = BigDecimal.ZERO;

        for (Expense e : list) {
            total = total.add(e.getAmount());
        if (ExpenseStatus.PENDING_APPROVAL.getCode().equals(e.getStatus())) {
                pending = pending.add(e.getAmount());
            }
            if (ExpenseStatus.MANAGER_APPROVED.getCode().equals(e.getStatus()) ||
                ExpenseStatus.PENDING_SPECIAL_APPROVAL.getCode().equals(e.getStatus()) ||
                ExpenseStatus.SPECIAL_APPROVED.getCode().equals(e.getStatus()) ||
                ExpenseStatus.PENDING_FINANCE.getCode().equals(e.getStatus())) {
                approved = approved.add(e.getAmount());
            }
            if (ExpenseStatus.MANAGER_REJECTED.getCode().equals(e.getStatus()) ||
                ExpenseStatus.SPECIAL_REJECTED.getCode().equals(e.getStatus()) ||
                ExpenseStatus.FINANCE_REJECTED.getCode().equals(e.getStatus())) {
                rejected = rejected.add(e.getAmount());
            }
            if (ExpenseStatus.FINANCE_APPROVED.getCode().equals(e.getStatus()) ||
                ExpenseStatus.COMPLETED.getCode().equals(e.getStatus())) {
                completed = completed.add(e.getAmount());
            }
        }

        stats.put("total", total);
        stats.put("pending", pending);
        stats.put("approved", approved);
        stats.put("rejected", rejected);
        stats.put("completed", completed);
        stats.put("count", BigDecimal.valueOf(list.size()));
        return stats;
    }

    @Transactional
    public void deleteDraft(Long id, Long userId, String role, Integer expectedVersion) {
        Expense existing = findByIdWithLock(id);

        validateConcurrency(existing, expectedVersion);

        if (!stateMachine.canDelete(existing, userId, role)) {
            if (existing.isTerminal()) {
                throw new RuntimeException("已完成的单据不允许删除");
            }
            throw new RuntimeException("只能删除草稿状态的报销单");
        }

        attachmentService.deleteByExpenseIdWithLock(id);
        approvalRecordRepository.deleteByExpenseId(id);
        expenseRepository.delete(existing);
    }

    public List<ApprovalRecord> getApprovalRecords(Long expenseId, Long userId, String role) {
        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new RuntimeException("报销单不存在"));
        if (!stateMachine.canView(expense, userId, role)) {
            throw new RuntimeException("无权限查看此报销单");
        }
        return approvalRecordRepository.findByExpenseIdOrderByOperateTimeAsc(expenseId);
    }

    public Map<String, Object> getApprovalRecordsGroupedByVersion(Long expenseId, Long userId, String role) {
        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new RuntimeException("报销单不存在"));
        if (!stateMachine.canView(expense, userId, role)) {
            throw new RuntimeException("无权限查看此报销单");
        }

        List<ApprovalRecord> allRecords = approvalRecordRepository.findByExpenseIdOrderByOperateTimeAsc(expenseId);

        Map<Integer, List<ApprovalRecord>> versionGroups = new LinkedHashMap<>();
        for (ApprovalRecord record : allRecords) {
            Integer version = record.getVersion();
            versionGroups.computeIfAbsent(version, k -> new ArrayList<>()).add(record);
        }

        List<Map<String, Object>> groupedList = new ArrayList<>();
        for (Map.Entry<Integer, List<ApprovalRecord>> entry : versionGroups.entrySet()) {
            Map<String, Object> group = new LinkedHashMap<>();
            group.put("version", entry.getKey());
            group.put("records", entry.getValue());
            group.put("submitTime", entry.getValue().get(0).getOperateTime());
            groupedList.add(group);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("expenseId", expenseId);
        result.put("expenseNo", expense.getExpenseNo());
        result.put("currentVersion", expense.getSubmitCount());
        result.put("totalVersions", versionGroups.size());
        result.put("groups", groupedList);
        result.put("allRecords", allRecords);
        return result;
    }

    public byte[] exportExcel(Map<String, Object> params, Long userId, String role) {
        List<Expense> list = query(params, userId, role);
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("报销单列表");

            Row headerRow = sheet.createRow(0);
            String[] headers = {"报销单号", "申请人", "费用类型", "报销金额", "发生日期", "报销说明",
                    "当前状态", "预算超额金额", "超额审批级别", "超额审批人", "超额审批意见", "超额审批时间",
                    "审批人", "审批意见", "审批时间",
                    "财务人", "财务意见", "财务时间", "驳回原因", "创建时间"};
            for (int i = 0; i < headers.length; i++) {
                headerRow.createCell(i).setCellValue(headers[i]);
            }

            DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
            DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

            int rowNum = 1;
            for (Expense e : list) {
                Row row = sheet.createRow(rowNum++);
                row.createCell(0).setCellValue(e.getExpenseNo());
                row.createCell(1).setCellValue(e.getApplicantName());
                row.createCell(2).setCellValue(e.getExpenseType());
                row.createCell(3).setCellValue(e.getAmount().doubleValue());
                row.createCell(4).setCellValue(e.getOccurrenceDate().format(dateFormatter));
                row.createCell(5).setCellValue(e.getDescription() != null ? e.getDescription() : "");
                row.createCell(6).setCellValue(e.getStatusText());
                row.createCell(7).setCellValue(e.getBudgetOverAmount() != null ? e.getBudgetOverAmount().doubleValue() : 0);
                row.createCell(8).setCellValue(e.getBudgetOverLevel() != null ? e.getBudgetOverLevel() : "");
                row.createCell(9).setCellValue(e.getSpecialApproverName() != null ? e.getSpecialApproverName() : "");
                row.createCell(10).setCellValue(e.getSpecialApproveOpinion() != null ? e.getSpecialApproveOpinion() : "");
                row.createCell(11).setCellValue(e.getSpecialApproveTime() != null ? e.getSpecialApproveTime().format(dateTimeFormatter) : "");
                row.createCell(12).setCellValue(e.getApproverName() != null ? e.getApproverName() : "");
                row.createCell(13).setCellValue(e.getApproveOpinion() != null ? e.getApproveOpinion() : "");
                row.createCell(14).setCellValue(e.getApproveTime() != null ? e.getApproveTime().format(dateTimeFormatter) : "");
                row.createCell(15).setCellValue(e.getFinanceName() != null ? e.getFinanceName() : "");
                row.createCell(16).setCellValue(e.getFinanceOpinion() != null ? e.getFinanceOpinion() : "");
                row.createCell(17).setCellValue(e.getFinanceTime() != null ? e.getFinanceTime().format(dateTimeFormatter) : "");
                row.createCell(18).setCellValue(e.getRejectReason() != null ? e.getRejectReason() : "");
                row.createCell(19).setCellValue(e.getCreateTime().format(dateTimeFormatter));
            }

            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("导出Excel失败", e);
        }
    }

    private Specification<Expense> buildSpecification(Map<String, Object> params, Long userId, String role) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (!"ADMIN".equals(role)) {
                if ("EMPLOYEE".equals(role)) {
                    predicates.add(cb.equal(root.get("applicantId"), userId));
                } else if ("MANAGER".equals(role)) {
                    predicates.add(root.get("status").in(
                        ExpenseStatus.PENDING_APPROVAL.getCode(),
                        ExpenseStatus.MANAGER_APPROVED.getCode(),
                        ExpenseStatus.MANAGER_REJECTED.getCode(),
                        ExpenseStatus.PENDING_SPECIAL_APPROVAL.getCode(),
                        ExpenseStatus.SPECIAL_APPROVED.getCode(),
                        ExpenseStatus.SPECIAL_REJECTED.getCode()
                    ));
                } else if ("FINANCE".equals(role)) {
                    predicates.add(root.get("status").in(
                        ExpenseStatus.PENDING_FINANCE.getCode(),
                        ExpenseStatus.FINANCE_APPROVED.getCode(),
                        ExpenseStatus.FINANCE_REJECTED.getCode(),
                        ExpenseStatus.COMPLETED.getCode()
                    ));
                }
            }

            if (params.get("applicantId") != null && !params.get("applicantId").toString().isEmpty()) {
                predicates.add(cb.equal(root.get("applicantId"), params.get("applicantId")));
            }
            if (params.get("status") != null && !params.get("status").toString().isEmpty()) {
                predicates.add(cb.equal(root.get("status"), params.get("status")));
            }
            if (params.get("expenseType") != null && !params.get("expenseType").toString().isEmpty()) {
                predicates.add(cb.equal(root.get("expenseType"), params.get("expenseType")));
            }
            if (params.get("startDate") != null && !params.get("startDate").toString().isEmpty()) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("occurrenceDate"),
                        LocalDate.parse(params.get("startDate").toString())));
            }
            if (params.get("endDate") != null && !params.get("endDate").toString().isEmpty()) {
                predicates.add(cb.lessThanOrEqualTo(root.get("occurrenceDate"),
                        LocalDate.parse(params.get("endDate").toString())));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private String getUserDepartment(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("申请人不存在，无法匹配预算部门"));
        if (user.getDepartment() == null || user.getDepartment().trim().isEmpty()) {
            throw new RuntimeException("申请人未配置部门，无法匹配预算");
        }
        return user.getDepartment();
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

    public Map<String, List<String>> getStateTransitionDiagram() {
        return stateMachine.getStateTransitionDiagram();
    }

    public void validateStateIntegrity(Long id) {
        Expense expense = expenseRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("报销单不存在"));
        stateMachine.validateStateIntegrity(expense);
    }
}
