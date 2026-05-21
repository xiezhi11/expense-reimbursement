<template>
    <div class="pending-finance">
        <el-card>
            <template #header>
                <span>待复核单据</span>
            </template>

            <el-table :data="tableData" border style="width: 100%">
                <el-table-column prop="expenseNo" label="报销单号" width="180" />
                <el-table-column prop="applicantName" label="申请人" width="100" />
                <el-table-column prop="expenseType" label="费用类型" width="100" />
                <el-table-column prop="amount" label="报销金额" width="120">
                    <template #default="{ row }">
                        ¥{{ row.amount.toFixed(2) }}
                    </template>
                </el-table-column>
                <el-table-column prop="occurrenceDate" label="发生日期" width="120" />
                <el-table-column prop="approverName" label="审批人" width="100" />
                <el-table-column prop="description" label="报销说明" show-overflow-tooltip />
                <el-table-column prop="createTime" label="提交时间" width="180" />
                <el-table-column label="操作" width="200" fixed="right">
                    <template #default="{ row }">
                        <el-button size="small" type="primary" link @click="goToDetail(row.id)">查看</el-button>
                        <el-button size="small" type="success" link @click="handleApprove(row.id)">通过</el-button>
                        <el-button size="small" type="danger" link @click="handleReject(row.id)">驳回</el-button>
                    </template>
                </el-table-column>
            </el-table>
        </el-card>

        <el-dialog v-model="approveDialogVisible" title="复核通过" width="500px">
            <el-form :model="approveForm" label-width="80px">
                <el-form-item label="复核意见">
                    <el-input v-model="approveForm.opinion" type="textarea" :rows="4" placeholder="请输入复核意见" />
                </el-form-item>
            </el-form>
            <template #footer>
                <el-button @click="approveDialogVisible = false">取消</el-button>
                <el-button type="primary" @click="confirmApprove">确认通过</el-button>
            </template>
        </el-dialog>

        <el-dialog v-model="rejectDialogVisible" title="复核驳回" width="500px">
            <el-form :model="rejectForm" label-width="80px">
                <el-form-item label="驳回原因">
                    <el-input v-model="rejectForm.reason" type="textarea" :rows="4" placeholder="请输入驳回原因" />
                </el-form-item>
            </el-form>
            <template #footer>
                <el-button @click="rejectDialogVisible = false">取消</el-button>
                <el-button type="danger" @click="confirmReject">确认驳回</el-button>
            </template>
        </el-dialog>
    </div>
</template>

<script>
import axios from 'axios'
import { useRouter } from 'vue-router'
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'

export default {
    name: 'PendingFinance',
    setup() {
        const router = useRouter()
        const currentUser = JSON.parse(localStorage.getItem('user') || '{}')
        const tableData = ref([])
        const approveDialogVisible = ref(false)
        const rejectDialogVisible = ref(false)
        const currentExpenseId = ref(null)
        const currentExpenseVersion = ref(null)
        const approveForm = ref({ opinion: '' })
        const rejectForm = ref({ reason: '' })

        const loadData = async () => {
            try {
                const res = await axios.get(`/api/expense/pending-finance?role=${currentUser.role}`)
                if (res.data.success) {
                    tableData.value = res.data.data
                } else {
                    ElMessage.error(res.data.message || '加载数据失败')
                }
            } catch (e) {
                ElMessage.error('加载数据失败')
            }
        }

        const goToDetail = (id) => {
            router.push(`/expense/detail/${id}`)
        }

        const findExpense = (id) => {
            return tableData.value.find(item => item.id === id)
        }

        const handleApprove = (id) => {
            const expense = findExpense(id)
            currentExpenseId.value = id
            currentExpenseVersion.value = expense?.version
            approveForm.value.opinion = ''
            approveDialogVisible.value = true
        }

        const handleReject = (id) => {
            const expense = findExpense(id)
            currentExpenseId.value = id
            currentExpenseVersion.value = expense?.version
            rejectForm.value.reason = ''
            rejectDialogVisible.value = true
        }

        const confirmApprove = async () => {
            try {
                const version = currentExpenseVersion.value
                const res = await axios.post(
                    `/api/expense/finance/approve/${currentExpenseId.value}?userId=${currentUser.id}&userName=${encodeURIComponent(currentUser.name)}&role=${currentUser.role}&version=${version}`,
                    approveForm.value
                )
                if (res.data.success) {
                    ElMessage.success('复核通过')
                    approveDialogVisible.value = false
                    loadData()
                } else {
                    if (res.data.errorCode === 'CONCURRENCY_CONFLICT') {
                        ElMessage.error(res.data.message)
                        loadData()
                    } else {
                        ElMessage.error(res.data.message)
                    }
                }
            } catch (e) {
                ElMessage.error('操作失败')
            }
        }

        const confirmReject = async () => {
            if (!rejectForm.value.reason) {
                ElMessage.warning('请输入驳回原因')
                return
            }
            try {
                const version = currentExpenseVersion.value
                const res = await axios.post(
                    `/api/expense/reject/finance/${currentExpenseId.value}?userId=${currentUser.id}&userName=${encodeURIComponent(currentUser.name)}&role=${currentUser.role}&version=${version}`,
                    rejectForm.value
                )
                if (res.data.success) {
                    ElMessage.success('已驳回')
                    rejectDialogVisible.value = false
                    loadData()
                } else {
                    if (res.data.errorCode === 'CONCURRENCY_CONFLICT') {
                        ElMessage.error(res.data.message)
                        loadData()
                    } else {
                        ElMessage.error(res.data.message)
                    }
                }
            } catch (e) {
                ElMessage.error('操作失败')
            }
        }

        onMounted(() => {
            loadData()
        })

        return {
            tableData, approveDialogVisible, rejectDialogVisible, approveForm, rejectForm,
            goToDetail, handleApprove, handleReject, confirmApprove, confirmReject
        }
    }
}
</script>

<style scoped>
.pending-finance {
    padding: 20px;
}
</style>
