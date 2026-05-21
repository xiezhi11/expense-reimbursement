package com.example.expense.service;

import com.example.expense.config.ExpenseStateMachine;
import com.example.expense.entity.Attachment;
import com.example.expense.entity.Expense;
import com.example.expense.enums.ExpenseStatus;
import com.example.expense.repository.AttachmentRepository;
import com.example.expense.repository.ExpenseRepository;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class AttachmentService {

    @Autowired
    private AttachmentRepository attachmentRepository;

    @Autowired
    private ExpenseRepository expenseRepository;

    @Autowired
    private ExpenseStateMachine stateMachine;

    private String uploadDir = "./src/main/resources/uploads/";

    @PostConstruct
    public void init() {
        File dir = new File(uploadDir);
        if (!dir.exists()) {
            dir.mkdirs();
        }
    }

    private Expense findExpenseWithLock(Long expenseId) {
        return expenseRepository.findByIdWithLock(expenseId)
                .orElseThrow(() -> new RuntimeException("报销单不存在"));
    }

    private void validateConcurrency(Expense expense, Integer expectedVersion) {
        if (expectedVersion != null && !expectedVersion.equals(expense.getVersion())) {
            throw new OptimisticLockingFailureException(
                "数据已被其他用户修改，请刷新后重试。当前版本: " + expense.getVersion() + ", 预期版本: " + expectedVersion);
        }
    }

    private void updateHasAttachmentStatus(Expense expense) {
        long count = attachmentRepository.countByExpenseId(expense.getId());
        boolean newHasAttachment = count > 0;
        if (newHasAttachment != expense.getHasAttachment()) {
            expense.setHasAttachment(newHasAttachment);
            expense.setUpdateTime(LocalDateTime.now());
            expenseRepository.save(expense);
        }
    }

    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public Attachment upload(Long expenseId, MultipartFile file, Long userId, String userName, String role, Integer expectedVersion) throws Exception {
        Expense expense = findExpenseWithLock(expenseId);

        validateConcurrency(expense, expectedVersion);

        if (expense.isTerminal()) {
            throw new RuntimeException("已完成的单据不允许上传附件");
        }

        if (!stateMachine.canEdit(expense, userId, role)) {
            throw new RuntimeException("当前状态或权限不允许上传附件");
        }

        stateMachine.validateStateIntegrity(expense);

        String originalFileName = file.getOriginalFilename();
        if (originalFileName == null || !originalFileName.contains(".")) {
            throw new RuntimeException("文件名不合法");
        }

        String fileExtension = originalFileName.substring(originalFileName.lastIndexOf("."));
        String newFileName = UUID.randomUUID().toString() + fileExtension;
        String filePath = uploadDir + newFileName;

        Path path = Paths.get(filePath);
        Files.write(path, file.getBytes());

        Attachment attachment = new Attachment();
        attachment.setExpenseId(expenseId);
        attachment.setFileName(originalFileName);
        attachment.setFileType(file.getContentType());
        attachment.setFileSize(file.getSize());
        attachment.setFilePath(filePath);
        attachment.setUploadTime(LocalDateTime.now());
        attachment.setUploaderId(userId);
        attachment.setUploaderName(userName);

        Attachment savedAttachment = attachmentRepository.save(attachment);

        if (!expense.getHasAttachment()) {
            expense.setHasAttachment(true);
            expense.setUpdateTime(LocalDateTime.now());
            expenseRepository.save(expense);
        } else {
            expense.setUpdateTime(LocalDateTime.now());
            expenseRepository.save(expense);
        }

        return savedAttachment;
    }

    public List<Attachment> getByExpenseId(Long expenseId, Long userId, String role) {
        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new RuntimeException("报销单不存在"));
        if (!stateMachine.canView(expense, userId, role)) {
            throw new RuntimeException("无权限查看此报销单的附件");
        }
        return attachmentRepository.findByExpenseIdOrderByUploadTimeDesc(expenseId);
    }

    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public void delete(Long id, Long userId, String role, Integer expectedVersion) {
        Attachment attachment = attachmentRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("附件不存在"));

        Expense expense = findExpenseWithLock(attachment.getExpenseId());

        validateConcurrency(expense, expectedVersion);

        if (expense.isTerminal()) {
            throw new RuntimeException("已完成的单据不允许删除附件");
        }

        if (!stateMachine.canEdit(expense, userId, role)) {
            throw new RuntimeException("当前状态或权限不允许删除附件");
        }

        stateMachine.validateStateIntegrity(expense);

        try {
            File file = new File(attachment.getFilePath());
            if (file.exists()) {
                file.delete();
            }
        } catch (Exception e) {
            // ignore
        }

        attachmentRepository.delete(attachment);

        updateHasAttachmentStatus(expense);
    }

    public byte[] download(Long id, Long userId, String role) throws Exception {
        Attachment attachment = attachmentRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("附件不存在"));
        Expense expense = expenseRepository.findById(attachment.getExpenseId())
                .orElseThrow(() -> new RuntimeException("报销单不存在"));
        if (!stateMachine.canView(expense, userId, role)) {
            throw new RuntimeException("无权限下载此附件");
        }
        Path path = Paths.get(attachment.getFilePath());
        return Files.readAllBytes(path);
    }

    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public void deleteByExpenseIdWithLock(Long expenseId) {
        Expense expense = findExpenseWithLock(expenseId);
        List<Attachment> attachments = attachmentRepository.findByExpenseIdOrderByUploadTimeDesc(expenseId);
        for (Attachment attachment : attachments) {
            try {
                File file = new File(attachment.getFilePath());
                if (file.exists()) {
                    file.delete();
                }
            } catch (Exception e) {
                // ignore
            }
        }
        attachmentRepository.deleteByExpenseId(expenseId);
        expense.setHasAttachment(false);
        expense.setUpdateTime(LocalDateTime.now());
        expenseRepository.save(expense);
    }

    public boolean validateAttachmentConsistency(Long expenseId) {
        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new RuntimeException("报销单不存在"));
        long actualCount = attachmentRepository.countByExpenseId(expenseId);
        boolean expectedHasAttachment = actualCount > 0;
        return expectedHasAttachment == expense.getHasAttachment();
    }

    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public boolean fixAttachmentConsistency(Long expenseId) {
        Expense expense = findExpenseWithLock(expenseId);
        long actualCount = attachmentRepository.countByExpenseId(expenseId);
        boolean expectedHasAttachment = actualCount > 0;
        if (expectedHasAttachment != expense.getHasAttachment()) {
            expense.setHasAttachment(expectedHasAttachment);
            expense.setUpdateTime(LocalDateTime.now());
            expenseRepository.save(expense);
            return true;
        }
        return false;
    }

    public Map<String, Object> getConsistencyReport(Long expenseId) {
        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new RuntimeException("报销单不存在"));
        long actualCount = attachmentRepository.countByExpenseId(expenseId);
        boolean expectedHasAttachment = actualCount > 0;
        boolean isConsistent = expectedHasAttachment == expense.getHasAttachment();

        Map<String, Object> report = new HashMap<>();
        report.put("expenseId", expenseId);
        report.put("expenseNo", expense.getExpenseNo());
        report.put("hasAttachment", expense.getHasAttachment());
        report.put("actualAttachmentCount", actualCount);
        report.put("expectedHasAttachment", expectedHasAttachment);
        report.put("isConsistent", isConsistent);
        report.put("status", expense.getStatus());
        report.put("statusText", expense.getStatusText());
        return report;
    }
}
