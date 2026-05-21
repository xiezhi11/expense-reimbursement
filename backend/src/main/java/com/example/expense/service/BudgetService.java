package com.example.expense.service;

import com.example.expense.entity.Budget;
import com.example.expense.entity.BudgetUsage;
import com.example.expense.entity.Expense;
import com.example.expense.enums.BudgetApprovalLevel;
import com.example.expense.enums.BudgetPeriod;
import com.example.expense.repository.BudgetRepository;
import com.example.expense.repository.BudgetUsageRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class BudgetService {

    @Autowired
    private BudgetRepository budgetRepository;

    @Autowired
    private BudgetUsageRepository budgetUsageRepository;

    @Transactional
    public Budget createBudget(Budget budget) {
        validateBudget(budget);
        budget.setCreateTime(LocalDateTime.now());
        budget.setUsedAmount(BigDecimal.ZERO);
        budget.setReservedAmount(BigDecimal.ZERO);
        budget.updateStatus();
        return budgetRepository.save(budget);
    }

    @Transactional
    public Budget updateBudget(Long id, Budget budgetUpdate, Integer expectedVersion) {
        validateBudget(budgetUpdate);
        Budget existing = budgetRepository.findByIdWithLock(id)
                .orElseThrow(() -> new RuntimeException("预算不存在"));

        if (expectedVersion != null && !expectedVersion.equals(existing.getVersion())) {
            throw new OptimisticLockingFailureException("数据已被其他用户修改，请刷新后重试");
        }

        existing.setDepartment(budgetUpdate.getDepartment());
        existing.setExpenseType(budgetUpdate.getExpenseType());
        existing.setPeriod(budgetUpdate.getPeriod());
        existing.setPeriodStartDate(budgetUpdate.getPeriodStartDate());
        existing.setPeriodEndDate(budgetUpdate.getPeriodEndDate());
        existing.setTotalAmount(budgetUpdate.getTotalAmount());
        existing.setWarningThreshold(budgetUpdate.getWarningThreshold());
        existing.setExceedThreshold(budgetUpdate.getExceedThreshold());
        existing.setDescription(budgetUpdate.getDescription());
        existing.setUpdateTime(LocalDateTime.now());
        existing.updateStatus();

        return budgetRepository.save(existing);
    }

    @Transactional
    public void deleteBudget(Long id, Integer expectedVersion) {
        Budget existing = budgetRepository.findByIdWithLock(id)
                .orElseThrow(() -> new RuntimeException("预算不存在"));

        if (expectedVersion != null && !expectedVersion.equals(existing.getVersion())) {
            throw new OptimisticLockingFailureException("数据已被其他用户修改，请刷新后重试");
        }

        if (existing.getUsedAmount().compareTo(BigDecimal.ZERO) > 0 ||
            existing.getReservedAmount().compareTo(BigDecimal.ZERO) > 0) {
            throw new RuntimeException("已有使用记录，无法删除");
        }

        budgetRepository.delete(existing);
    }

    public Budget getById(Long id) {
        return budgetRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("预算不存在"));
    }

    public List<Budget> getAllBudgets() {
        return budgetRepository.findAll();
    }

    public List<Budget> getBudgetsByDepartment(String department) {
        return budgetRepository.findByDepartment(department);
    }

    public List<Budget> getBudgets(String department, String expenseType) {
        return budgetRepository.findByFilters(department, expenseType);
    }

    public List<Budget> getBudgetsByDepartmentAndDate(String department, LocalDate date) {
        return budgetRepository.findByDepartmentAndDate(department, date);
    }

    public Budget getActiveBudget(String department, String expenseType, LocalDate date) {
        return budgetRepository.findActiveBudgetForDateWithLock(department, expenseType, date)
                .orElse(null);
    }

    @Transactional
    public Map<String, Object> checkBudget(String department, String expenseType,
                                         LocalDate date, BigDecimal amount) {
        validateCheckParams(department, expenseType, date, amount);
        Budget budget = getActiveBudget(department, expenseType, date);
        if (budget == null) {
            Map<String, Object> result = new HashMap<>();
            result.put("hasBudget", false);
            result.put("message", "该部门该费用类型在当前日期无预算设置");
            result.put("canSubmit", true);
            result.put("overApprovalRequired", false);
            return result;
        }

        Map<String, Object> result = new HashMap<>();
        result.put("hasBudget", true);
        result.put("budgetId", budget.getId());
        result.put("department", budget.getDepartment());
        result.put("expenseType", budget.getExpenseType());
        result.put("totalAmount", budget.getTotalAmount());
        result.put("usedAmount", budget.getUsedAmount());
        result.put("reservedAmount", budget.getReservedAmount());
        result.put("availableAmount", budget.getAvailableAmount());
        result.put("usageRate", budget.getUsageRate());
        result.put("budgetStatus", budget.getStatus());
        result.put("budgetStatusText", budget.getStatusText());

        BigDecimal overAmount = budget.getOverAmount(amount);
        result.put("overAmount", overAmount);
        result.put("isOverBudget", overAmount.compareTo(BigDecimal.ZERO) > 0);

        if (overAmount.compareTo(BigDecimal.ZERO) > 0) {
            BudgetApprovalLevel approvalLevel = BudgetApprovalLevel.getRequiredLevel(overAmount);
            result.put("overApprovalRequired", true);
            result.put("approvalLevel", approvalLevel != null ? approvalLevel.getCode() : null);
            result.put("approvalLevelText", approvalLevel != null ? approvalLevel.getText() : null);
            result.put("requiredRole", approvalLevel != null ? approvalLevel.getRequiredRole() : null);
            result.put("message", String.format("预算超额 %.2f 元，需要 %s 审批",
                    overAmount, approvalLevel != null ? approvalLevel.getText() : "");
        } else {
            result.put("overApprovalRequired", false);
            result.put("message", "预算充足");
        }

        if (budget.getStatusEnum() != null &&
            (budget.getStatusEnum() == com.example.expense.enums.BudgetStatus.DEPLETED)) {
            result.put("canSubmit", false);
            result.put("message", "预算已耗尽，无法提交");
        } else {
            result.put("canSubmit", true);
        }

        return result;
    }

    @Transactional
    public BudgetUsage reserveBudget(Long budgetId, Expense expense, BigDecimal amount) {
        Optional<BudgetUsage> existingUsage = budgetUsageRepository
                .findFirstByExpenseIdAndUsageTypeAndStatus(expense.getId(), BudgetUsage.UsageType.RESERVE, BudgetUsage.UsageStatus.PENDING);
        if (existingUsage.isPresent()) {
            return existingUsage.get();
        }

        Budget budget = budgetRepository.findByIdWithLock(budgetId)
                .orElseThrow(() -> new RuntimeException("预算不存在"));

        budget.setReservedAmount(budget.getReservedAmount().add(amount));
        budget.updateStatus();
        budget.setUpdateTime(LocalDateTime.now());
        budgetRepository.save(budget);

        BudgetUsage usage = new BudgetUsage();
        usage.setBudgetId(budgetId);
        usage.setExpenseId(expense.getId());
        usage.setExpenseNo(expense.getExpenseNo());
        usage.setDepartment(budget.getDepartment());
        usage.setExpenseType(budget.getExpenseType());
        usage.setAmount(amount);
        usage.setUsageType(BudgetUsage.UsageType.RESERVE);
        usage.setStatus(BudgetUsage.UsageStatus.PENDING);
        usage.setCreateTime(LocalDateTime.now());
        return budgetUsageRepository.save(usage);
    }

    @Transactional
    public void confirmBudgetUsage(Long expenseId) {
        List<BudgetUsage> usages = budgetUsageRepository.findAllByExpenseIdAndUsageType(
                expenseId, BudgetUsage.UsageType.RESERVE);

        for (BudgetUsage usage : usages) {
            Budget budget = budgetRepository.findByIdWithLock(usage.getBudgetId())
                    .orElse(null);
            if (budget != null) {
                budget.setReservedAmount(safeSubtract(budget.getReservedAmount(), usage.getAmount()));
                budget.setUsedAmount(budget.getUsedAmount().add(usage.getAmount()));
                budget.updateStatus();
                budget.setUpdateTime(LocalDateTime.now());
                budgetRepository.save(budget);
            }

            usage.setUsageType(BudgetUsage.UsageType.CONFIRM);
            usage.setStatus(BudgetUsage.UsageStatus.CONFIRMED);
            usage.setUpdateTime(LocalDateTime.now());
            budgetUsageRepository.save(usage);
        }
    }

    @Transactional
    public void releaseBudgetUsage(Long expenseId) {
        List<BudgetUsage> usages = budgetUsageRepository.findAllByExpenseIdAndUsageType(
                expenseId, BudgetUsage.UsageType.RESERVE);

        for (BudgetUsage usage : usages) {
            Budget budget = budgetRepository.findByIdWithLock(usage.getBudgetId())
                    .orElse(null);
            if (budget != null) {
                budget.setReservedAmount(safeSubtract(budget.getReservedAmount(), usage.getAmount()));
                budget.updateStatus();
                budget.setUpdateTime(LocalDateTime.now());
                budgetRepository.save(budget);
            }

            usage.setUsageType(BudgetUsage.UsageType.RELEASE);
            usage.setStatus(BudgetUsage.UsageStatus.RELEASED);
            usage.setUpdateTime(LocalDateTime.now());
            budgetUsageRepository.save(usage);
        }
    }

    @Transactional
    public void adjustBudget(Long budgetId, BigDecimal adjustAmount, String remark) {
        if (adjustAmount == null || adjustAmount.compareTo(BigDecimal.ZERO) == 0) {
            throw new RuntimeException("调整金额不能为0");
        }
        Budget budget = budgetRepository.findByIdWithLock(budgetId)
                .orElseThrow(() -> new RuntimeException("预算不存在"));

        BigDecimal adjustedTotal = budget.getTotalAmount().add(adjustAmount);
        if (adjustedTotal.compareTo(budget.getUsedAmount().add(budget.getReservedAmount())) < 0) {
            throw new RuntimeException("调整后预算不能小于已使用和预留金额之和");
        }

        budget.setTotalAmount(adjustedTotal);
        budget.updateStatus();
        budget.setUpdateTime(LocalDateTime.now());
        budgetRepository.save(budget);

        BudgetUsage usage = new BudgetUsage();
        usage.setBudgetId(budgetId);
        usage.setExpenseId(0L);
        usage.setExpenseNo("ADJUST");
        usage.setDepartment(budget.getDepartment());
        usage.setExpenseType(budget.getExpenseType());
        usage.setAmount(adjustAmount);
        usage.setUsageType(BudgetUsage.UsageType.ADJUST);
        usage.setStatus(BudgetUsage.UsageStatus.CONFIRMED);
        usage.setRemark(remark);
        usage.setCreateTime(LocalDateTime.now());
        budgetUsageRepository.save(usage);
    }

    public List<BudgetUsage> getBudgetUsageByBudgetId(Long budgetId) {
        return budgetUsageRepository.findByBudgetIdOrderByCreateTimeDesc(budgetId);
    }

    public List<BudgetUsage> getBudgetUsageByExpenseId(Long expenseId) {
        return budgetUsageRepository.findByExpenseId(expenseId);
    }

    public Map<String, Object> getBudgetStatistics(String department, LocalDate startDate, LocalDate endDate) {
        List<Budget> budgets = budgetRepository.findByDateRange(startDate, endDate);
        if (department != null && !department.isEmpty()) {
            budgets = budgets.stream()
                    .filter(b -> department.equals(b.getDepartment()))
                    .toList();
        }

        BigDecimal totalBudget = BigDecimal.ZERO;
        BigDecimal totalUsed = BigDecimal.ZERO;
        BigDecimal totalReserved = BigDecimal.ZERO;

        for (Budget budget : budgets) {
            totalBudget = totalBudget.add(budget.getTotalAmount());
            totalUsed = totalUsed.add(budget.getUsedAmount());
            totalReserved = totalReserved.add(budget.getReservedAmount());
        }

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalBudget", totalBudget);
        stats.put("totalUsed", totalUsed);
        stats.put("totalReserved", totalReserved);
        stats.put("totalAvailable", totalBudget.subtract(totalUsed).subtract(totalReserved));
        stats.put("budgetCount", budgets.size());
        stats.put("budgets", budgets);

        return stats;
    }

    public Map<String, Object> getBudgetSummary(String department, LocalDate date) {
        List<Budget> budgets = getBudgetsByDepartmentAndDate(department, date);

        List<Map<String, Object>> summary = new ArrayList<>();
        for (Budget budget : budgets) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", budget.getId());
            item.put("expenseType", budget.getExpenseType());
            item.put("totalAmount", budget.getTotalAmount());
            item.put("usedAmount", budget.getUsedAmount());
            item.put("reservedAmount", budget.getReservedAmount());
            item.put("availableAmount", budget.getAvailableAmount());
            item.put("usageRate", budget.getUsageRate());
            item.put("status", budget.getStatus());
            item.put("statusText", budget.getStatusText());
            item.put("period", budget.getPeriod());
            item.put("periodText", budget.getPeriodText());
            summary.add(item);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("department", department);
        result.put("date", date);
        result.put("budgets", summary);
        return result;
    }

    private void validateBudget(Budget budget) {
        if (budget.getDepartment() == null || budget.getDepartment().trim().isEmpty()) {
            throw new RuntimeException("部门不能为空");
        }
        if (budget.getExpenseType() == null || budget.getExpenseType().trim().isEmpty()) {
            throw new RuntimeException("费用类型不能为空");
        }
        if (budget.getPeriod() == null || budget.getPeriod().trim().isEmpty()) {
            throw new RuntimeException("预算周期不能为空");
        }
        if (budget.getPeriodStartDate() == null || budget.getPeriodEndDate() == null) {
            throw new RuntimeException("预算起止日期不能为空");
        }
        if (budget.getPeriodEndDate().isBefore(budget.getPeriodStartDate())) {
            throw new RuntimeException("预算结束日期不能早于开始日期");
        }
        if (budget.getTotalAmount() == null || budget.getTotalAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new RuntimeException("预算金额必须大于0");
        }
        if (budget.getWarningThreshold() == null ||
            budget.getWarningThreshold().compareTo(BigDecimal.ZERO) < 0 ||
            budget.getWarningThreshold().compareTo(BigDecimal.ONE) > 0) {
            throw new RuntimeException("预警阈值必须在0到1之间");
        }
        if (budget.getExceedThreshold() == null ||
            budget.getExceedThreshold().compareTo(budget.getWarningThreshold()) < 0) {
            throw new RuntimeException("超额阈值不能小于预警阈值");
        }
    }

    private void validateCheckParams(String department, String expenseType, LocalDate date, BigDecimal amount) {
        if (department == null || department.trim().isEmpty()) {
            throw new RuntimeException("部门不能为空");
        }
        if (expenseType == null || expenseType.trim().isEmpty()) {
            throw new RuntimeException("费用类型不能为空");
        }
        if (date == null) {
            throw new RuntimeException("发生日期不能为空");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RuntimeException("金额必须大于0");
        }
    }

    private BigDecimal safeSubtract(BigDecimal source, BigDecimal amount) {
        BigDecimal result = source.subtract(amount);
        return result.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : result;
    }
}
