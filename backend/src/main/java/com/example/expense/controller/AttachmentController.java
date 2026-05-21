package com.example.expense.controller;

import com.example.expense.entity.Attachment;
import com.example.expense.service.AttachmentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/attachment")
@CrossOrigin
public class AttachmentController {

    @Autowired
    private AttachmentService attachmentService;

    @PostMapping("/upload")
    public Map<String, Object> upload(@RequestParam Long expenseId,
                                      @RequestParam MultipartFile file,
                                      @RequestParam Long userId,
                                      @RequestParam String userName,
                                      @RequestParam String role,
                                      @RequestParam(required = false) Integer version) {
        Map<String, Object> result = new HashMap<>();
        try {
            Attachment attachment = attachmentService.upload(expenseId, file, userId, userName, role, version);
            result.put("success", true);
            result.put("data", attachment);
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

    @GetMapping("/expense/{expenseId}")
    public Map<String, Object> getByExpenseId(@PathVariable Long expenseId,
                                              @RequestParam Long userId,
                                              @RequestParam String role) {
        Map<String, Object> result = new HashMap<>();
        try {
            List<Attachment> attachments = attachmentService.getByExpenseId(expenseId, userId, role);
            result.put("success", true);
            result.put("data", attachments);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Long id,
                                      @RequestParam Long userId,
                                      @RequestParam String role,
                                      @RequestParam(required = false) Integer version) {
        Map<String, Object> result = new HashMap<>();
        try {
            attachmentService.delete(id, userId, role, version);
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

    @GetMapping("/download/{id}")
    public ResponseEntity<byte[]> download(@PathVariable Long id,
                                           @RequestParam Long userId,
                                           @RequestParam String role) {
        try {
            List<Attachment> attachments = attachmentService.getByExpenseId(id, userId, role);
            if (attachments.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            Attachment attachment = attachments.get(0);
            byte[] data = attachmentService.download(id, userId, role);
            String fileName = URLEncoder.encode(attachment.getFileName(), StandardCharsets.UTF_8);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + fileName)
                    .contentType(MediaType.parseMediaType(attachment.getFileType()))
                    .body(data);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    @GetMapping("/consistency/{expenseId}")
    public Map<String, Object> validateConsistency(@PathVariable Long expenseId) {
        Map<String, Object> result = new HashMap<>();
        try {
            boolean isConsistent = attachmentService.validateAttachmentConsistency(expenseId);
            result.put("success", true);
            result.put("isConsistent", isConsistent);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    @PostMapping("/consistency/fix/{expenseId}")
    public Map<String, Object> fixConsistency(@PathVariable Long expenseId) {
        Map<String, Object> result = new HashMap<>();
        try {
            boolean wasFixed = attachmentService.fixAttachmentConsistency(expenseId);
            result.put("success", true);
            result.put("wasFixed", wasFixed);
            result.put("message", wasFixed ? "已修复附件状态不一致问题" : "数据状态一致，无需修复");
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    @GetMapping("/consistency/report/{expenseId}")
    public Map<String, Object> getConsistencyReport(@PathVariable Long expenseId) {
        Map<String, Object> result = new HashMap<>();
        try {
            Map<String, Object> report = attachmentService.getConsistencyReport(expenseId);
            result.put("success", true);
            result.put("data", report);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }
}
