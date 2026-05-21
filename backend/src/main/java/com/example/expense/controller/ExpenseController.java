package com.example.expense.controller;

import com.example.expense.entity.ApprovalRecord;
import com.example.expense.entity.Expense;
import com.example.expense.service.ExpenseService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/expense")
@CrossOrigin
public class ExpenseController {

    @Autowired
    private ExpenseService expenseService;

    @PostMapping("/draft")
    public Map<String, Object> createDraft(@RequestBody Expense expense,
                                           @RequestParam Long userId,
                                           @RequestParam String userName,
                                           @RequestParam String role) {
        Map<String, Object> result = new HashMap<>();
        try {
            Expense saved = expenseService.createDraft(expense, userId, userName, role);
            result.put("success", true);
            result.put("data", saved);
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

    @PutMapping("/draft/{id}")
    public Map<String, Object> updateDraft(@PathVariable Long id,
                                           @RequestBody Expense expense,
                                           @RequestParam Long userId,
                                           @RequestParam String role,
                                           @RequestParam(required = false) Integer version) {
        Map<String, Object> result = new HashMap<>();
        try {
            Expense saved = expenseService.updateDraft(id, expense, userId, role, version);
            result.put("success", true);
            result.put("data", saved);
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

    @PostMapping("/submit/{id}")
    public Map<String, Object> submit(@PathVariable Long id,
                                      @RequestParam Long userId,
                                      @RequestParam String role,
                                      @RequestParam(required = false) Integer version) {
        Map<String, Object> result = new HashMap<>();
        try {
            Expense saved = expenseService.submit(id, userId, role, version);
            result.put("success", true);
            result.put("data", saved);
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

    @PostMapping("/approve/{id}")
    public Map<String, Object> approve(@PathVariable Long id,
                                       @RequestBody Map<String, String> params,
                                       @RequestParam Long userId,
                                       @RequestParam String userName,
                                       @RequestParam String role,
                                       @RequestParam(required = false) Integer version) {
        Map<String, Object> result = new HashMap<>();
        try {
            String opinion = params.get("opinion");
            Expense saved = expenseService.approve(id, opinion, userId, userName, role, version);
            result.put("success", true);
            result.put("data", saved);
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

    @PostMapping("/reject/manager/{id}")
    public Map<String, Object> rejectByManager(@PathVariable Long id,
                                                @RequestBody Map<String, String> params,
                                                @RequestParam Long userId,
                                                @RequestParam String userName,
                                                @RequestParam String role,
                                                @RequestParam(required = false) Integer version) {
        Map<String, Object> result = new HashMap<>();
        try {
            String reason = params.get("reason");
            Expense saved = expenseService.rejectByManager(id, reason, userId, userName, role, version);
            result.put("success", true);
            result.put("data", saved);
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

    @PostMapping("/finance/approve/{id}")
    public Map<String, Object> financeApprove(@PathVariable Long id,
                                              @RequestBody Map<String, String> params,
                                              @RequestParam Long userId,
                                              @RequestParam String userName,
                                              @RequestParam String role,
                                              @RequestParam(required = false) Integer version) {
        Map<String, Object> result = new HashMap<>();
        try {
            String opinion = params.get("opinion");
            Expense saved = expenseService.financeApprove(id, opinion, userId, userName, role, version);
            result.put("success", true);
            result.put("data", saved);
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

    @PostMapping("/reject/finance/{id}")
    public Map<String, Object> rejectByFinance(@PathVariable Long id,
                                                @RequestBody Map<String, String> params,
                                                @RequestParam Long userId,
                                                @RequestParam String userName,
                                                @RequestParam String role,
                                                @RequestParam(required = false) Integer version) {
        Map<String, Object> result = new HashMap<>();
        try {
            String reason = params.get("reason");
            Expense saved = expenseService.rejectByFinance(id, reason, userId, userName, role, version);
            result.put("success", true);
            result.put("data", saved);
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

    @PostMapping("/special/approve/{id}")
    public Map<String, Object> specialApprove(@PathVariable Long id,
                                              @RequestBody Map<String, String> params,
                                              @RequestParam Long userId,
                                              @RequestParam String userName,
                                              @RequestParam String role,
                                              @RequestParam(required = false) Integer version) {
        Map<String, Object> result = new HashMap<>();
        try {
            String opinion = params.get("opinion");
            Expense saved = expenseService.specialApprove(id, opinion, userId, userName, role, version);
            result.put("success", true);
            result.put("data", saved);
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

    @PostMapping("/special/reject/{id}")
    public Map<String, Object> specialReject(@PathVariable Long id,
                                              @RequestBody Map<String, String> params,
                                              @RequestParam Long userId,
                                              @RequestParam String userName,
                                              @RequestParam String role,
                                              @RequestParam(required = false) Integer version) {
        Map<String, Object> result = new HashMap<>();
        try {
            String reason = params.get("reason");
            Expense saved = expenseService.specialReject(id, reason, userId, userName, role, version);
            result.put("success", true);
            result.put("data", saved);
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
    public Map<String, Object> getById(@PathVariable Long id,
                                       @RequestParam Long userId,
                                       @RequestParam String role) {
        Map<String, Object> result = new HashMap<>();
        try {
            Expense expense = expenseService.getById(id, userId, role);
            result.put("success", true);
            result.put("data", expense);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    @GetMapping("/my")
    public List<Expense> getMyExpenses(@RequestParam Long userId) {
        return expenseService.getByUserId(userId);
    }

    @GetMapping("/pending-approval")
    public Map<String, Object> getPendingApproval(@RequestParam String role) {
        Map<String, Object> result = new HashMap<>();
        try {
            List<Expense> list = expenseService.getPendingApproval(role);
            result.put("success", true);
            result.put("data", list);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    @GetMapping("/pending-finance")
    public Map<String, Object> getPendingFinance(@RequestParam String role) {
        Map<String, Object> result = new HashMap<>();
        try {
            List<Expense> list = expenseService.getPendingFinance(role);
            result.put("success", true);
            result.put("data", list);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    @GetMapping("/pending-special-approval")
    public Map<String, Object> getPendingSpecialApproval(@RequestParam String role) {
        Map<String, Object> result = new HashMap<>();
        try {
            List<Expense> list = expenseService.getPendingSpecialApproval(role);
            result.put("success", true);
            result.put("data", list);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    @GetMapping("/all")
    public Map<String, Object> getAll(@RequestParam String role) {
        Map<String, Object> result = new HashMap<>();
        try {
            List<Expense> list = expenseService.getAll(role);
            result.put("success", true);
            result.put("data", list);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    @PostMapping("/query")
    public List<Expense> query(@RequestBody Map<String, Object> params,
                               @RequestParam Long userId,
                               @RequestParam String role) {
        return expenseService.query(params, userId, role);
    }

    @PostMapping("/statistics")
    public Map<String, BigDecimal> getStatistics(@RequestBody Map<String, Object> params,
                                                 @RequestParam Long userId,
                                                 @RequestParam String role) {
        return expenseService.getStatistics(params, userId, role);
    }

    @DeleteMapping("/draft/{id}")
    public Map<String, Object> deleteDraft(@PathVariable Long id,
                                           @RequestParam Long userId,
                                           @RequestParam String role,
                                           @RequestParam(required = false) Integer version) {
        Map<String, Object> result = new HashMap<>();
        try {
            expenseService.deleteDraft(id, userId, role, version);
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

    @GetMapping("/{id}/records")
    public Map<String, Object> getApprovalRecords(@PathVariable Long id,
                                                  @RequestParam Long userId,
                                                  @RequestParam String role) {
        Map<String, Object> result = new HashMap<>();
        try {
            List<ApprovalRecord> records = expenseService.getApprovalRecords(id, userId, role);
            result.put("success", true);
            result.put("data", records);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    @GetMapping("/{id}/records/grouped")
    public Map<String, Object> getApprovalRecordsGrouped(@PathVariable Long id,
                                                         @RequestParam Long userId,
                                                         @RequestParam String role) {
        Map<String, Object> result = new HashMap<>();
        try {
            Map<String, Object> groupedData = expenseService.getApprovalRecordsGroupedByVersion(id, userId, role);
            result.put("success", true);
            result.put("data", groupedData);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    @PostMapping("/export")
    public ResponseEntity<byte[]> exportExcel(@RequestBody Map<String, Object> params,
                                              @RequestParam Long userId,
                                              @RequestParam String role) {
        try {
            byte[] data = expenseService.exportExcel(params, userId, role);
            String fileName = URLEncoder.encode("报销单列表.xlsx", StandardCharsets.UTF_8);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + fileName)
                    .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .body(data);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    @GetMapping("/state-diagram")
    public Map<String, Object> getStateDiagram() {
        Map<String, Object> result = new HashMap<>();
        try {
            result.put("success", true);
            result.put("data", expenseService.getStateTransitionDiagram());
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    @PostMapping("/validate-integrity/{id}")
    public Map<String, Object> validateIntegrity(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        try {
            expenseService.validateStateIntegrity(id);
            result.put("success", true);
            result.put("message", "状态完整性校验通过");
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }
}
