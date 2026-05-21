<template>
    <div class="pending-special-approval">
        <el-card>
            <template #header>
                <div class="card-header">
                    <span>待超额审批</span>
                    <el-badge :value="list.length" class="badge">
                        <el-button type="primary" @click="loadData">刷新</el-button>
                    </el-badge>
                </div>
            </template>

            <el-table :data="list" border v-if="list.length > 0">
                <el-table-column prop="expenseNo" label="报销单号" width="150" />
                <el-table-column prop="applicantName" label="申请人" width="100" />
                <el-table-column prop="expenseType" label="费用类型" width="100" />
                <el-table-column prop="amount" label="报销金额" width="120">
                    <template #default="{ row }">
                        <span style="color: #f56c6c; font-weight: bold;">¥{{ row.amount?.toFixed(2) }}</span>
                    </template>
                </el-table-column>
                <el-table-column label="超额金额" width="120">
                    <template #default="{ row }">
                        <span style="color: #f56c6c;">¥{{ row.budgetOverAmount?.toFixed(2) }}</span>
                    </template>
                </el-table-column>
                <el-table-column label="审批级别" width="150">
                    <template #default="{ row }">
                        <el-tag type="danger">{{ getApprovalLevelText(row.budgetOverLevel) }}</el-tag>
                    </template>
                </el-table-column>
                <el-table-column prop="occurrenceDate" label="发生日期" width="120" />
                <el-table-column prop="description" label="报销说明" show-overflow-tooltip />
                <el-table-column prop="approverName" label="审批人" width="100" />
                <el-table-column label="操作" width="210">
                    <template #default="{ row }">
                        <el-button size="small" type="primary" link @click="goToDetail(row.id)">查看</el-button>
                        <el-button size="small" type="primary" @click="handleApprove(row)">通过</el-button>
                        <el-button size="small" type="danger" @click="handleReject(row)">驳回</el-button>
                    </template>
                </el-table-column>
            </el-table>
            <el-empty v-else description="暂无待超额审批单据" />
        </el-card>

        <el-dialog v-model="dialogVisible" :title="dialogTitle" width="600px">
            <el-descriptions :column="2" border>
                <el-descriptions-item label="报销单号">{{ currentExpense.expenseNo }}</el-descriptions-item>
                <el-descriptions-item label="申请人">{{ currentExpense.applicantName }}</el-descriptions-item>
                <el-descriptions-item label="费用类型">{{ currentExpense.expenseType }}</el-descriptions-item>
                <el-descriptions-item label="报销金额">¥{{ currentExpense.amount?.toFixed(2) }}</el-descriptions-item>
                <el-descriptions-item label="超额金额" :span="2">
                    <span style="color: #f56c6c; font-weight: bold;">¥{{ currentExpense.budgetOverAmount?.toFixed(2) }}</span>
                </el-descriptions-item>
                <el-descriptions-item label="发生日期">{{ currentExpense.occurrenceDate }}</el-descriptions-item>
                <el-descriptions-item label="审批级别">
                    <el-tag type="danger">{{ getApprovalLevelText(currentExpense.budgetOverLevel) }}</el-tag>
                </el-descriptions-item>
                <el-descriptions-item label="报销说明" :span="2">{{ currentExpense.description }}</el-descriptions-item>
            </el-descriptions>

            <el-divider />

            <el-form v-if="isApprove">
                <el-form-item label="审批意见">
                    <el-input v-model="opinion" type="textarea" :rows="3" placeholder="请输入审批意见" />
                </el-form-item>
            </el-form>
            <el-form v-else>
                <el-form-item label="驳回原因" required>
                    <el-input v-model="reason" type="textarea" :rows="3" placeholder="请输入驳回原因" />
                </el-form-item>
            </el-form>

            <template #footer>
                <el-button @click="dialogVisible = false">取消</el-button>
                <el-button type="primary" @click="confirmAction" :loading="loading">确定</el-button>
            </template>
        </el-dialog>
    </div>
</template>

<script>
import axios from 'axios'
import { useRouter } from 'vue-router'
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'

export default {
    name: 'PendingSpecialApproval',
    setup() {
        const router = useRouter()
        const currentUser = JSON.parse(localStorage.getItem('user') || '{}')
        const list = ref([])
        const dialogVisible = ref(false)
        const dialogTitle = ref('')
        const currentExpense = ref({})
        const isApprove = ref(true)
        const opinion = ref('')
        const reason = ref('')
        const loading = ref(false)

        const loadData = async () => {
            try {
                const res = await axios.get(`/api/expense/pending-special-approval`, {
                    params: { role: currentUser.role }
                })
                if (res.data.success) {
                    list.value = res.data.data || []
                }
            } catch (e) {
                ElMessage.error('加载数据失败')
            }
        }

        const getApprovalLevelText = (level) => {
            const map = {
                LEVEL1: '部门经理审批',
                LEVEL2: '财务总监审批',
                LEVEL3: '总经理审批'
            }
            return map[level] || level
        }

        const handleApprove = (row) => {
            currentExpense.value = row
            isApprove.value = true
            dialogTitle.value = '超额审批通过'
            opinion.value = ''
            dialogVisible.value = true
        }

        const handleReject = (row) => {
            currentExpense.value = row
            isApprove.value = false
            dialogTitle.value = '超额审批驳回'
            reason.value = ''
            dialogVisible.value = true
        }

        const goToDetail = (id) => {
            router.push(`/expense/detail/${id}`)
        }

        const confirmAction = async () => {
            try {
                if (!isApprove.value && (!reason.value || reason.value.trim() === '')) {
                    ElMessage.warning('请输入驳回原因')
                    return
                }

                loading.value = true
                let res
                if (isApprove.value) {
                    res = await axios.post(`/api/expense/special/approve/${currentExpense.value.id}`,
                        { opinion: opinion.value },
                        {
                            params: {
                                userId: currentUser.id,
                                userName: currentUser.name,
                                role: currentUser.role,
                                version: currentExpense.value.version
                            }
                        }
                    )
                } else {
                    res = await axios.post(`/api/expense/special/reject/${currentExpense.value.id}`,
                        { reason: reason.value },
                        {
                            params: {
                                userId: currentUser.id,
                                userName: currentUser.name,
                                role: currentUser.role,
                                version: currentExpense.value.version
                            }
                        }
                    )
                }

                if (res.data.success) {
                    ElMessage.success(isApprove.value ? '审批通过' : '驳回成功')
                    dialogVisible.value = false
                    loadData()
                } else {
                    if (res.data.errorCode === 'CONCURRENCY_CONFLICT') {
                        ElMessageBox.alert(
                            '数据已被其他用户修改，请刷新后重试',
                            '并发冲突',
                            { confirmButtonText: '刷新', callback: () => loadData() }
                        )
                    } else {
                        ElMessage.error(res.data.message)
                    }
                }
            } catch (e) {
                ElMessage.error(e.message)
            } finally {
                loading.value = false
            }
        }

        onMounted(() => {
            loadData()
        })

        return {
            list, dialogVisible, dialogTitle, currentExpense,
            isApprove, opinion, reason, loading,
            loadData, getApprovalLevelText, handleApprove, handleReject, goToDetail, confirmAction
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

.badge {
    margin-left: 10px;
}
</style>
