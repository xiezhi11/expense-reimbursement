<template>
    <div class="budget-list">
        <el-card>
            <template #header>
                <div class="card-header">
                    <span>预算管理</span>
                    <div>
                        <el-button type="primary" @click="showAddDialog">新增预算</el-button>
                        <el-button @click="loadData">刷新</el-button>
                    </div>
                </div>
            </template>

            <el-form :inline="true" class="filter-form">
                <el-form-item label="部门">
                    <el-input v-model="filterDepartment" placeholder="请输入部门" clearable />
                </el-form-item>
                <el-form-item label="费用类型">
                    <el-select v-model="filterExpenseType" placeholder="请选择" clearable>
                        <el-option label="差旅费" value="差旅费" />
                        <el-option label="招待费" value="招待费" />
                        <el-option label="办公用品" value="办公用品" />
                        <el-option label="通讯费" value="通讯费" />
                        <el-option label="其他" value="其他" />
                    </el-select>
                </el-form-item>
                <el-form-item>
                    <el-button type="primary" @click="loadData">查询</el-button>
                </el-form-item>
            </el-form>

            <el-table :data="budgets" border v-if="budgets.length > 0">
                <el-table-column prop="department" label="部门" width="120" />
                <el-table-column prop="expenseType" label="费用类型" width="120" />
                <el-table-column prop="periodText" label="周期" width="80">
                    <template #default="{ row }">
                        <el-tag size="small">{{ row.periodText || getPeriodText(row.period) }}</el-tag>
                    </template>
                </el-table-column>
                <el-table-column prop="periodStartDate" label="开始日期" width="120" />
                <el-table-column prop="periodEndDate" label="结束日期" width="120" />
                <el-table-column prop="totalAmount" label="预算金额" width="120">
                    <template #default="{ row }">
                        ¥{{ row.totalAmount?.toFixed(2) }}
                    </template>
                </el-table-column>
                <el-table-column prop="usedAmount" label="已使用" width="120">
                    <template #default="{ row }">
                        ¥{{ row.usedAmount?.toFixed(2) }}
                    </template>
                </el-table-column>
                <el-table-column prop="reservedAmount" label="预留中" width="120">
                    <template #default="{ row }">
                        ¥{{ row.reservedAmount?.toFixed(2) }}
                    </template>
                </el-table-column>
                <el-table-column label="可用金额" width="120">
                    <template #default="{ row }">
                        ¥{{ ((row.totalAmount || 0) - (row.usedAmount || 0) - (row.reservedAmount || 0)).toFixed(2) }}
                    </template>
                </el-table-column>
                <el-table-column label="使用率" width="120">
                    <template #default="{ row }">
                        <el-progress
                            :percentage="((row.usedAmount || 0) + (row.reservedAmount || 0)) / (row.totalAmount || 1) * 100"
                            :status="getStatus(row)"
                        />
                    </template>
                </el-table-column>
                <el-table-column prop="statusText" label="状态" width="100">
                    <template #default="{ row }">
                        <el-tag :type="getStatusTagType(row)">{{ row.statusText || getStatusText(row.status) }}</el-tag>
                    </template>
                </el-table-column>
                <el-table-column label="操作" width="200">
                    <template #default="{ row }">
                        <el-button size="small" @click="showEditDialog(row)">编辑</el-button>
                        <el-button size="small" @click="showAdjustDialog(row)">调整</el-button>
                        <el-button size="small" type="danger" @click="handleDelete(row)">删除</el-button>
                    </template>
                </el-table-column>
            </el-table>
            <el-empty v-else description="暂无预算数据" />

            <el-dialog v-model="dialogVisible" :title="dialogTitle" width="600px">
                <el-form :model="budgetForm" label-width="120px">
                    <el-form-item label="部门">
                        <el-input v-model="budgetForm.department" placeholder="请输入部门" />
                    </el-form-item>
                    <el-form-item label="费用类型">
                        <el-select v-model="budgetForm.expenseType" placeholder="请选择">
                            <el-option label="差旅费" value="差旅费" />
                            <el-option label="招待费" value="招待费" />
                            <el-option label="办公用品" value="办公用品" />
                            <el-option label="通讯费" value="通讯费" />
                            <el-option label="其他" value="其他" />
                        </el-select>
                    </el-form-item>
                    <el-form-item label="预算周期">
                        <el-select v-model="budgetForm.period" placeholder="请选择">
                            <el-option label="月度" value="MONTHLY" />
                            <el-option label="季度" value="QUARTERLY" />
                            <el-option label="年度" value="YEARLY" />
                        </el-select>
                    </el-form-item>
                    <el-form-item label="开始日期">
                        <el-date-picker v-model="budgetForm.periodStartDate" type="date" placeholder="选择日期" value-format="YYYY-MM-DD" />
                    </el-form-item>
                    <el-form-item label="结束日期">
                        <el-date-picker v-model="budgetForm.periodEndDate" type="date" placeholder="选择日期" value-format="YYYY-MM-DD" />
                    </el-form-item>
                    <el-form-item label="预算金额">
                        <el-input-number v-model="budgetForm.totalAmount" :min="0" :precision="2" />
                    </el-form-item>
                    <el-form-item label="预警阈值">
                        <el-input-number v-model="budgetForm.warningThreshold" :min="0" :max="1" :step="0.1" :precision="2" />
                    </el-form-item>
                    <el-form-item label="超额阈值">
                        <el-input-number v-model="budgetForm.exceedThreshold" :min="0" :max="2" :step="0.1" :precision="2" />
                    </el-form-item>
                    <el-form-item label="说明">
                        <el-input v-model="budgetForm.description" type="textarea" :rows="3" />
                    </el-form-item>
                </el-form>
                <template #footer>
                    <el-button @click="dialogVisible = false">取消</el-button>
                    <el-button type="primary" @click="handleSave">确定</el-button>
                </template>
            </el-dialog>

            <el-dialog v-model="adjustDialogVisible" title="预算调整" width="500px">
                <el-form :model="adjustForm" label-width="120px">
                    <el-form-item label="当前预算">
                        <span>¥{{ adjustForm.totalAmount?.toFixed(2) }}</span>
                    </el-form-item>
                    <el-form-item label="调整金额">
                        <el-input-number v-model="adjustForm.adjustAmount" :precision="2" />
                        <div style="color: #909399; font-size: 12px;">正数为增加，负数为减少</div>
                    </el-form-item>
                    <el-form-item label="调整原因">
                        <el-input v-model="adjustForm.remark" type="textarea" :rows="3" />
                    </el-form-item>
                </el-form>
                <template #footer>
                    <el-button @click="adjustDialogVisible = false">取消</el-button>
                    <el-button type="primary" @click="handleAdjust">确定</el-button>
                </template>
            </el-dialog>
        </el-card>
    </div>
</template>

<script>
import axios from 'axios'
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'

export default {
    name: 'BudgetList',
    setup() {
        const currentUser = JSON.parse(localStorage.getItem('user') || '{}')
        const budgets = ref([])
        const filterDepartment = ref('')
        const filterExpenseType = ref('')
        const dialogVisible = ref(false)
        const dialogTitle = ref('新增预算')
        const isEdit = ref(false)
        const editId = ref(null)

        const budgetForm = ref({
            department: '',
            expenseType: '',
            period: 'MONTHLY',
            periodStartDate: '',
            periodEndDate: '',
            totalAmount: 0,
            warningThreshold: 0.8,
            exceedThreshold: 1.0,
            description: ''
        })

        const adjustDialogVisible = ref(false)
        const adjustForm = ref({
            id: null,
            totalAmount: 0,
            adjustAmount: 0,
            remark: ''
        })

        const loadData = async () => {
            try {
                const res = await axios.get(`/api/budget`, {
                    params: {
                        department: filterDepartment.value || undefined,
                        expenseType: filterExpenseType.value || undefined
                    }
                })
                if (res.data.success) {
                    budgets.value = res.data.data || []
                }
            } catch (e) {
                ElMessage.error('加载数据失败')
            }
        }

        const getPeriodText = (period) => {
            const map = { MONTHLY: '月度', QUARTERLY: '季度', YEARLY: '年度' }
            return map[period] || period
        }

        const getStatusText = (status) => {
            const map = { NORMAL: '正常', WARNING: '预警', EXCEEDED: '超额', DEPLETED: '耗尽' }
            return map[status] || status
        }

        const getStatusTagType = (row) => {
            const status = row.status
            const map = { NORMAL: 'success', WARNING: 'warning', EXCEEDED: 'danger', DEPLETED: 'info' }
            return map[status] || 'info'
        }

        const getStatus = (row) => {
            const usage = ((row.usedAmount || 0) + (row.reservedAmount || 0)) / (row.totalAmount || 1)
            if (usage >= 1) return 'exception'
            if (usage >= 0.9) return 'warning'
            if (usage >= 0.8) return ''
            return 'success'
        }

        const showAddDialog = () => {
            isEdit.value = false
            dialogTitle.value = '新增预算'
            budgetForm.value = {
                department: '',
                expenseType: '',
                period: 'MONTHLY',
                periodStartDate: '',
                periodEndDate: '',
                totalAmount: 0,
                warningThreshold: 0.8,
                exceedThreshold: 1.0,
                description: ''
            }
            dialogVisible.value = true
        }

        const showEditDialog = (row) => {
            isEdit.value = true
            dialogTitle.value = '编辑预算'
            editId.value = row.id
            budgetForm.value = { ...row }
            dialogVisible.value = true
        }

        const handleSave = async () => {
            try {
                let res
                if (isEdit.value) {
                    res = await axios.put(`/api/budget/${editId.value}`, budgetForm.value, {
                        params: { role: currentUser.role, version: budgetForm.value.version }
                    })
                } else {
                    res = await axios.post(`/api/budget`, budgetForm.value, {
                        params: { role: currentUser.role }
                    })
                }
                if (res.data.success) {
                    ElMessage.success(isEdit.value ? '更新成功' : '创建成功')
                    dialogVisible.value = false
                    loadData()
                } else {
                    ElMessage.error(res.data.message)
                }
            } catch (e) {
                ElMessage.error(e.message)
            }
        }

        const handleDelete = async (row) => {
            try {
                await ElMessageBox.confirm(`确定要删除该预算吗？`, '提示', {
                    confirmButtonText: '确定',
                    cancelButtonText: '取消',
                    type: 'warning'
                })
                const res = await axios.delete(`/api/budget/${row.id}`, {
                    params: { role: currentUser.role, version: row.version }
                })
                if (res.data.success) {
                    ElMessage.success('删除成功')
                    loadData()
                } else {
                    ElMessage.error(res.data.message)
                }
            } catch (e) {
                if (e !== 'cancel') {
                    ElMessage.error(e.message)
                }
            }
        }

        const showAdjustDialog = (row) => {
            adjustForm.value = {
                id: row.id,
                totalAmount: row.totalAmount,
                adjustAmount: 0,
                remark: ''
            }
            adjustDialogVisible.value = true
        }

        const handleAdjust = async () => {
            try {
                const res = await axios.post(`/api/budget/${adjustForm.value.id}/adjust`, null, {
                    params: {
                        adjustAmount: adjustForm.value.adjustAmount,
                        role: currentUser.role,
                        remark: adjustForm.value.remark
                    }
                })
                if (res.data.success) {
                    ElMessage.success('调整成功')
                    adjustDialogVisible.value = false
                    loadData()
                } else {
                    ElMessage.error(res.data.message)
                }
            } catch (e) {
                ElMessage.error(e.message)
            }
        }

        onMounted(() => {
            loadData()
        })

        return {
            budgets, filterDepartment, filterExpenseType,
            dialogVisible, dialogTitle, budgetForm, isEdit,
            adjustDialogVisible, adjustForm,
            loadData, showAddDialog, showEditDialog, handleSave, handleDelete,
            showAdjustDialog, handleAdjust,
            getPeriodText, getStatusText, getStatusTagType, getStatus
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

.filter-form {
    margin-bottom: 20px;
}
</style>
