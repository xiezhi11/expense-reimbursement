package com.example.expense.controller;

import com.example.expense.entity.Budget;
import com.example.expense.entity.BudgetUsage;
import com.example.expense.service.BudgetService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/budget")
public class BudgetController {

    @Autowired
    private BudgetService budgetService;

    private void requireAdmin(String role) {
        if (!"ADMIN".equals(role)) {
            throw new RuntimeException("无权限操作预算");
        }
    }

    @PostMapping
    public Map<String, Object> createBudget(@RequestBody Budget budget,
                                            @RequestParam String role) {
        Map<String, Object> result = new HashMap<>();
        try {
            requireAdmin(role);
            Budget created = budgetService.createBudget(budget);
            result.put("success", true);
            result.put("data", created);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    @PutMapping("/{id}")
    public Map<String, Object> updateBudget(@PathVariable Long id,
                                           @RequestBody Budget budget,
                                           @RequestParam String role,
                                           @RequestParam(required = false) Integer version) {
        Map<String, Object> result = new HashMap<>();
        try {
            requireAdmin(role);
            Budget updated = budgetService.updateBudget(id, budget, version);
            result.put("success", true);
            result.put("data", updated);
        } catch (OptimisticLockingFailureException e) {
            result.put("success", false);
            result.put("message", "数据已被其他用户修改，请刷新后重试");
            result.put("errorCode", "CONCURRENCY_CONFLICT");
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> deleteBudget(@PathVariable Long id,
                                           @RequestParam String role,
                                           @RequestParam(required = false) Integer version) {
        Map<String, Object> result = new HashMap<>();
        try {
            requireAdmin(role);
            budgetService.deleteBudget(id, version);
            result.put("success", true);
        } catch (OptimisticLockingFailureException e) {
            result.put("success", false);
            result.put("message", "数据已被其他用户修改，请刷新后重试");
            result.put("errorCode", "CONCURRENCY_CONFLICT");
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    @GetMapping("/{id}")
    public Map<String, Object> getById(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        try {
            Budget budget = budgetService.getById(id);
            result.put("success", true);
            result.put("data", budget);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    @GetMapping
    public Map<String, Object> getAllBudgets(
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String expenseType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        Map<String, Object> result = new HashMap<>();
        try {
            Object data;
            if (department != null && date != null) {
                data = budgetService.getBudgetSummary(department, date);
            } else if (department != null || expenseType != null) {
                data = budgetService.getBudgets(department, expenseType);
            } else {
                data = budgetService.getAllBudgets();
            }
            result.put("success", true);
            result.put("data", data);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    @GetMapping("/check")
    public Map<String, Object> checkBudget(
            @RequestParam String department,
            @RequestParam String expenseType,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam BigDecimal amount) {
        Map<String, Object> result = new HashMap<>();
        try {
            Map<String, Object> checkResult = budgetService.checkBudget(department, expenseType, date, amount);
            result.put("success", true);
            result.put("data", checkResult);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    @GetMapping("/{id}/usage")
    public Map<String, Object> getBudgetUsage(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        try {
            List<BudgetUsage> usages = budgetService.getBudgetUsageByBudgetId(id);
            result.put("success", true);
            result.put("data", usages);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    @GetMapping("/usage/expense/{expenseId}")
    public Map<String, Object> getBudgetUsageByExpense(@PathVariable Long expenseId) {
        Map<String, Object> result = new HashMap<>();
        try {
            List<BudgetUsage> usages = budgetService.getBudgetUsageByExpenseId(expenseId);
            result.put("success", true);
            result.put("data", usages);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    @PostMapping("/{id}/adjust")
    public Map<String, Object> adjustBudget(@PathVariable Long id,
                                            @RequestParam BigDecimal adjustAmount,
                                            @RequestParam String role,
                                            @RequestParam(required = false) String remark) {
        Map<String, Object> result = new HashMap<>();
        try {
            requireAdmin(role);
            budgetService.adjustBudget(id, adjustAmount, remark);
            result.put("success", true);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    @GetMapping("/statistics")
    public Map<String, Object> getBudgetStatistics(
            @RequestParam(required = false) String department,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        Map<String, Object> result = new HashMap<>();
        try {
            Map<String, Object> stats = budgetService.getBudgetStatistics(department, startDate, endDate);
            result.put("success", true);
            result.put("data", stats);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }
}
