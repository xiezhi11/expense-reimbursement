<template>
    <div class="expense-edit">
        <el-card>
            <template #header>
                <div class="card-header">
                    <span>{{ isEdit ? '编辑报销单' : '新建报销单' }}</span>
                    <div>
                        <el-button @click="goBack">返回</el-button>
                    </div>
                </div>
            </template>

            <el-alert v-if="expense.rejectReason" :title="rejectTitle" type="error" show-icon class="reject-alert" />

            <el-form :model="expense" :rules="rules" ref="formRef" label-width="100px" class="expense-form">
                <el-form-item label="费用类型" prop="expenseType">
                    <el-select v-model="expense.expenseType" placeholder="请选择费用类型" style="width: 100%">
                        <el-option label="差旅费" value="差旅费" />
                        <el-option label="招待费" value="招待费" />
                        <el-option label="办公用品" value="办公用品" />
                        <el-option label="通讯费" value="通讯费" />
                        <el-option label="其他" value="其他" />
                    </el-select>
                </el-form-item>
                <el-form-item label="报销金额" prop="amount">
                    <el-input-number v-model="expense.amount" :min="0.01" :precision="2" :step="100" style="width: 100%" />
                </el-form-item>
                <el-form-item label="发生日期" prop="occurrenceDate">
                    <el-date-picker v-model="expense.occurrenceDate" type="date" placeholder="选择日期" value-format="YYYY-MM-DD" style="width: 100%" />
                </el-form-item>
                <el-form-item label="报销说明" prop="description">
                    <el-input v-model="expense.description" type="textarea" :rows="4" placeholder="请输入报销说明" />
                </el-form-item>
            </el-form>

            <el-divider />

            <div class="attachment-section">
                <h3>发票附件</h3>
                <el-upload
                    class="upload-demo"
                    :action="uploadUrl"
                    :data="uploadData"
                    :on-success="handleUploadSuccess"
                    :before-upload="beforeUpload"
                    multiple>
                    <el-button type="primary" :icon="Plus">上传附件</el-button>
                    <template #tip>
                        <div class="el-upload__tip">
                            支持 jpg、png、pdf 等格式，提交前必须上传发票附件
                        </div>
                    </template>
                </el-upload>

                <el-table :data="attachments" border style="width: 100%; margin-top: 15px;">
                    <el-table-column prop="fileName" label="文件名" />
                    <el-table-column prop="fileSize" label="大小" width="100">
                        <template #default="{ row }">
                            {{ formatFileSize(row.fileSize) }}
                        </template>
                    </el-table-column>
                    <el-table-column prop="uploadTime" label="上传时间" width="180" />
                    <el-table-column label="操作" width="120">
                        <template #default="{ row }">
                            <el-button size="small" type="danger" link @click="deleteAttachment(row.id)">删除</el-button>
                        </template>
                    </el-table-column>
                </el-table>
            </div>

            <div class="action-buttons">
                <el-button type="primary" @click="saveDraft">保存草稿</el-button>
                <el-button type="success" @click="submitExpense">提交审批</el-button>
                <el-button @click="goBack">取消</el-button>
            </div>
        </el-card>
    </div>
</template>

<script>
import axios from 'axios'
import { useRouter, useRoute } from 'vue-router'
import { ref, onMounted, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'

export default {
    name: 'ExpenseEdit',
    setup() {
        const router = useRouter()
        const route = useRoute()
        const currentUser = JSON.parse(localStorage.getItem('user') || '{}')
        const formRef = ref(null)
        const isEdit = ref(false)
        const expenseId = ref(null)

        const expense = ref({
            expenseType: '',
            amount: null,
            occurrenceDate: '',
            description: '',
            status: '',
            rejectReason: '',
            rejectNode: ''
        })

        const attachments = ref([])

        const rules = {
            expenseType: [{ required: true, message: '请选择费用类型', trigger: 'change' }],
            amount: [{ required: true, message: '请输入报销金额', trigger: 'blur' }],
            occurrenceDate: [{ required: true, message: '请选择发生日期', trigger: 'change' }]
        }

        const rejectTitle = computed(() => {
            if (expense.value.rejectNode === 'MANAGER_REJECT') {
                return '主管驳回原因：' + (expense.value.rejectReason || '')
            } else if (expense.value.rejectNode === 'FINANCE_REJECT') {
                return '财务驳回原因：' + (expense.value.rejectReason || '')
            }
            return '驳回原因：' + (expense.value.rejectReason || '')
        })

        const uploadUrl = computed(() => '/api/attachment/upload')
        const uploadData = computed(() => ({
            expenseId: expenseId.value,
            userId: currentUser.id,
            userName: currentUser.name,
            role: currentUser.role,
            version: expense.value.version
        }))

        const formatFileSize = (size) => {
            if (size < 1024) return size + ' B'
            if (size < 1024 * 1024) return (size / 1024).toFixed(2) + ' KB'
            return (size / (1024 * 1024)).toFixed(2) + ' MB'
        }

        const loadExpense = async (id) => {
            try {
                const res = await axios.get(`/api/expense/${id}?userId=${currentUser.id}&role=${currentUser.role}`)
                if (!res.data.success) {
                    ElMessage.error(res.data.message || '加载失败')
                    router.back()
                    return
                }
                expense.value = res.data.data
                const editableStatuses = ['DRAFT', 'MANAGER_REJECTED', 'FINANCE_REJECTED']
                if (!editableStatuses.includes(expense.value.status)) {
                    ElMessage.error('当前状态不允许编辑')
                    router.back()
                    return
                }
                loadAttachments(id)
            } catch (e) {
                ElMessage.error('加载数据失败')
            }
        }

        const loadAttachments = async (id) => {
            try {
                const res = await axios.get(`/api/attachment/expense/${id}?userId=${currentUser.id}&role=${currentUser.role}`)
                if (res.data.success) {
                    attachments.value = res.data.data
                }
            } catch (e) {
                // ignore
            }
        }

        const beforeUpload = (file) => {
            if (!expenseId.value) {
                ElMessage.warning('请先保存草稿再上传附件')
                return false
            }
            const isLt10M = file.size / 1024 / 1024 < 10
            if (!isLt10M) {
                ElMessage.error('文件大小不能超过 10MB')
                return false
            }
            return true
        }

        const refreshExpenseData = async () => {
            try {
                const res = await axios.get(`/api/expense/${expenseId.value}?userId=${currentUser.id}&role=${currentUser.role}`)
                if (res.data.success) {
                    expense.value.version = res.data.data.version
                    expense.value.hasAttachment = res.data.data.hasAttachment
                }
            } catch (e) {
                // ignore
            }
        }

        const handleUploadSuccess = (response) => {
            if (response.success) {
                ElMessage.success('上传成功')
                loadAttachments(expenseId.value)
                refreshExpenseData()
            } else {
                if (response.errorCode === 'CONCURRENCY_CONFLICT') {
                    ElMessage.error(response.message)
                    loadData(expenseId.value)
                } else {
                    ElMessage.error(response.message || '上传失败')
                }
            }
        }

        const deleteAttachment = async (id) => {
            try {
                const version = expense.value.version
                const res = await axios.delete(`/api/attachment/${id}?userId=${currentUser.id}&role=${currentUser.role}&version=${version}`)
                if (res.data.success) {
                    ElMessage.success('删除成功')
                    loadAttachments(expenseId.value)
                    refreshExpenseData()
                } else {
                    if (res.data.errorCode === 'CONCURRENCY_CONFLICT') {
                        ElMessage.error(res.data.message)
                        loadData(expenseId.value)
                    } else {
                        ElMessage.error(res.data.message)
                    }
                }
            } catch (e) {
                ElMessage.error('删除失败')
            }
        }

        const saveDraft = async () => {
            try {
                await formRef.value.validate()
                if (isEdit.value) {
                    const version = expense.value.version
                    const res = await axios.put(`/api/expense/draft/${expenseId.value}?userId=${currentUser.id}&role=${currentUser.role}&version=${version}`, expense.value)
                    if (res.data.success) {
                        ElMessage.success('保存成功')
                        expense.value = res.data.data
                    } else {
                        if (res.data.errorCode === 'CONCURRENCY_CONFLICT') {
                            ElMessage.error(res.data.message)
                            loadExpense(expenseId.value)
                        } else {
                            ElMessage.error(res.data.message)
                        }
                    }
                } else {
                    const res = await axios.post(`/api/expense/draft?userId=${currentUser.id}&userName=${encodeURIComponent(currentUser.name)}&role=${currentUser.role}`, expense.value)
                    if (res.data.success) {
                        isEdit.value = true
                        expenseId.value = res.data.data.id
                        expense.value = res.data.data
                        ElMessage.success('保存成功')
                    } else {
                        ElMessage.error(res.data.message)
                    }
                }
            } catch (e) {
                // validation error, ignore
            }
        }

        const submitExpense = async () => {
            try {
                await formRef.value.validate()
                if (!expenseId.value) {
                    ElMessage.warning('请先保存草稿')
                    return
                }
                if (attachments.value.length === 0) {
                    ElMessage.warning('请先上传发票附件')
                    return
                }
                const version = expense.value.version
                const res = await axios.post(`/api/expense/submit/${expenseId.value}?userId=${currentUser.id}&role=${currentUser.role}&version=${version}`)
                if (res.data.success) {
                    ElMessage.success('提交成功')
                    router.push('/expense/list')
                } else {
                    if (res.data.errorCode === 'CONCURRENCY_CONFLICT') {
                        ElMessage.error(res.data.message)
                        loadData(expenseId.value)
                    } else {
                        ElMessage.error(res.data.message)
                    }
                }
            } catch (e) {
                // validation error, ignore
            }
        }

        const goBack = () => {
            router.back()
        }

        onMounted(() => {
            const id = route.params.id
            if (id) {
                isEdit.value = true
                expenseId.value = id
                loadExpense(id)
            }
        })

        return {
            currentUser, formRef, isEdit, expense, attachments, rules, rejectTitle,
            uploadUrl, uploadData, Plus,
            formatFileSize, beforeUpload, handleUploadSuccess, deleteAttachment,
            saveDraft, submitExpense, goBack
        }
    }
}
</script>

<style scoped>
.card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
}

.expense-form {
    max-width: 600px;
    margin: 0 auto;
}

.reject-alert {
    margin-bottom: 20px;
}

.attachment-section {
    margin: 20px 0;
}

.attachment-section h3 {
    margin-bottom: 15px;
    font-size: 16px;
}

.action-buttons {
    text-align: center;
    margin-top: 30px;
}

.action-buttons .el-button {
    margin: 0 10px;
    padding: 12px 30px;
}
</style>
