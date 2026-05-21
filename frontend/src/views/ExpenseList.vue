<template>
    <div class="expense-list">
        <el-card>
            <template #header>
                <div class="card-header">
                    <span>{{ currentUser.role === 'ADMIN' ? '全部报销单' : '我的报销单' }}</span>
                    <div>
                        <el-button v-if="currentUser.role === 'EMPLOYEE'" type="primary" @click="goToCreate">
                            <el-icon><Plus /></el-icon> 新建报销单
                        </el-button>
                        <el-button type="success" @click="exportExcel">
                            <el-icon><Download /></el-icon> 导出Excel
                        </el-button>
                    </div>
                </div>
            </template>

            <el-form :inline="true" :model="searchForm" class="search-form">
                <el-form-item label="费用类型">
                    <el-select v-model="searchForm.expenseType" placeholder="全部" clearable>
                        <el-option label="差旅费" value="差旅费" />
                        <el-option label="招待费" value="招待费" />
                        <el-option label="办公用品" value="办公用品" />
                        <el-option label="通讯费" value="通讯费" />
                        <el-option label="其他" value="其他" />
                    </el-select>
                </el-form-item>
                <el-form-item label="状态">
                    <el-select v-model="searchForm.status" placeholder="全部" clearable>
                        <el-option label="草稿" value="DRAFT" />
                        <el-option label="待主管审批" value="PENDING_APPROVAL" />
                        <el-option label="主管已通过" value="MANAGER_APPROVED" />
                        <el-option label="主管已驳回" value="MANAGER_REJECTED" />
                        <el-option label="待超额审批" value="PENDING_SPECIAL_APPROVAL" />
                        <el-option label="超额已通过" value="SPECIAL_APPROVED" />
                        <el-option label="超额已驳回" value="SPECIAL_REJECTED" />
                        <el-option label="待财务复核" value="PENDING_FINANCE" />
                        <el-option label="财务已通过" value="FINANCE_APPROVED" />
                        <el-option label="财务已驳回" value="FINANCE_REJECTED" />
                        <el-option label="已完成" value="COMPLETED" />
                    </el-select>
                </el-form-item>
                <el-form-item label="开始日期">
                    <el-date-picker v-model="searchForm.startDate" type="date" placeholder="选择日期" value-format="YYYY-MM-DD" />
                </el-form-item>
                <el-form-item label="结束日期">
                    <el-date-picker v-model="searchForm.endDate" type="date" placeholder="选择日期" value-format="YYYY-MM-DD" />
                </el-form-item>
                <el-form-item>
                    <el-button type="primary" @click="search">查询</el-button>
                    <el-button @click="reset">重置</el-button>
                </el-form-item>
            </el-form>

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
                <el-table-column label="预算超额" width="120">
                    <template #default="{ row }">
                        <span v-if="row.budgetOverAmount" class="over-budget">¥{{ row.budgetOverAmount.toFixed(2) }}</span>
                        <span v-else>-</span>
                    </template>
                </el-table-column>
                <el-table-column prop="status" label="当前状态" width="140">
                    <template #default="{ row }">
                        <el-tag :type="getStatusType(row.status)">
                            {{ getStatusText(row.status) }}
                        </el-tag>
                    </template>
                </el-table-column>
                <el-table-column prop="createTime" label="创建时间" width="180" />
                <el-table-column label="操作" width="200" fixed="right">
                    <template #default="{ row }">
                        <el-button size="small" type="primary" link @click="goToDetail(row.id)">查看</el-button>
                        <el-button v-if="canEdit(row)" size="small" type="primary" link @click="goToEdit(row.id)">编辑</el-button>
                        <el-button v-if="canSubmit(row)" size="small" type="success" link @click="submitExpense(row.id)">提交</el-button>
                        <el-button v-if="canDelete(row)" size="small" type="danger" link @click="deleteExpense(row.id)">删除</el-button>
                    </template>
                </el-table-column>
            </el-table>

            <div v-if="currentUser.role === 'EMPLOYEE'" class="stats-row">
                <el-statistic title="总金额" :value="stats.total || 0" precision="2" prefix="¥" />
                <el-statistic title="待审批" :value="stats.pending || 0" precision="2" prefix="¥" />
                <el-statistic title="已通过" :value="stats.approved || 0" precision="2" prefix="¥" />
                <el-statistic title="已驳回" :value="stats.rejected || 0" precision="2" prefix="¥" />
                <el-statistic title="已完成" :value="stats.completed || 0" precision="2" prefix="¥" />
            </div>
        </el-card>
    </div>
</template>

<script>
import axios from 'axios'
import { useRouter } from 'vue-router'
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'

export default {
    name: 'ExpenseList',
    setup() {
        const router = useRouter()
        const currentUser = JSON.parse(localStorage.getItem('user') || '{}')
        const tableData = ref([])
        const stats = ref({})
        const searchForm = ref({
            expenseType: '',
            status: '',
            startDate: '',
            endDate: ''
        })

        const loadData = async () => {
            try {
                const params = { ...searchForm.value }
                if (currentUser.role === 'EMPLOYEE') {
                    params.applicantId = currentUser.id
                }
                const res = await axios.post(`/api/expense/query?userId=${currentUser.id}&role=${currentUser.role}`, params)
                tableData.value = res.data

                const statsRes = await axios.post(`/api/expense/statistics?userId=${currentUser.id}&role=${currentUser.role}`, params)
                stats.value = statsRes.data
            } catch (e) {
                ElMessage.error('加载数据失败')
            }
        }

        const search = () => {
            loadData()
        }

        const reset = () => {
            searchForm.value = {
                expenseType: '',
                status: '',
                startDate: '',
                endDate: ''
            }
            loadData()
        }

        const goToCreate = () => {
            router.push('/expense/edit')
        }

        const goToEdit = (id) => {
            router.push(`/expense/edit/${id}`)
        }

        const goToDetail = (id) => {
            router.push(`/expense/detail/${id}`)
        }

        const findExpense = (id) => {
            return tableData.value.find(item => item.id === id)
        }

        const submitExpense = async (id) => {
            try {
                const expense = findExpense(id)
                const version = expense?.version
                const res = await axios.post(`/api/expense/submit/${id}?userId=${currentUser.id}&role=${currentUser.role}&version=${version}`)
                if (res.data.success) {
                    ElMessage.success('提交成功')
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
                ElMessage.error('提交失败')
            }
        }

        const deleteExpense = async (id) => {
            try {
                await ElMessageBox.confirm('确定要删除这张草稿吗？', '提示', {
                    type: 'warning'
                })
                const expense = findExpense(id)
                const version = expense?.version
                const res = await axios.delete(`/api/expense/draft/${id}?userId=${currentUser.id}&role=${currentUser.role}&version=${version}`)
                if (res.data.success) {
                    ElMessage.success('删除成功')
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
                if (e !== 'cancel') {
                    ElMessage.error('删除失败')
                }
            }
        }

        const exportExcel = async () => {
            try {
                const params = { ...searchForm.value }
                if (currentUser.role === 'EMPLOYEE') {
                    params.applicantId = currentUser.id
                }
                const res = await axios.post(`/api/expense/export?userId=${currentUser.id}&role=${currentUser.role}`, params, { responseType: 'blob' })
                const url = window.URL.createObjectURL(new Blob([res.data]))
                const link = document.createElement('a')
                link.href = url
                link.setAttribute('download', '报销单列表.xlsx')
                document.body.appendChild(link)
                link.click()
                document.body.removeChild(link)
            } catch (e) {
                ElMessage.error('导出失败')
            }
        }

        const canEdit = (row) => {
            return currentUser.role === 'EMPLOYEE' &&
                   row.applicantId === currentUser.id &&
                   (row.status === 'DRAFT' || row.status === 'MANAGER_REJECTED' || row.status === 'SPECIAL_REJECTED' || row.status === 'FINANCE_REJECTED')
        }

        const canSubmit = (row) => {
            return currentUser.role === 'EMPLOYEE' &&
                   row.applicantId === currentUser.id &&
                   row.status === 'DRAFT'
        }

        const canDelete = (row) => {
            return currentUser.role === 'EMPLOYEE' &&
                   row.applicantId === currentUser.id &&
                   row.status === 'DRAFT'
        }

        const getStatusText = (status) => {
            const map = {
                DRAFT: '草稿',
                PENDING_APPROVAL: '待主管审批',
                MANAGER_APPROVED: '主管已通过',
                MANAGER_REJECTED: '主管已驳回',
                PENDING_SPECIAL_APPROVAL: '待超额审批',
                SPECIAL_APPROVED: '超额已通过',
                SPECIAL_REJECTED: '超额已驳回',
                PENDING_FINANCE: '待财务复核',
                FINANCE_APPROVED: '财务已通过',
                FINANCE_REJECTED: '财务已驳回',
                COMPLETED: '已完成'
            }
            return map[status] || status
        }

        const getStatusType = (status) => {
            const map = {
                DRAFT: 'info',
                PENDING_APPROVAL: 'warning',
                MANAGER_APPROVED: 'primary',
                MANAGER_REJECTED: 'danger',
                PENDING_SPECIAL_APPROVAL: 'warning',
                SPECIAL_APPROVED: 'primary',
                SPECIAL_REJECTED: 'danger',
                PENDING_FINANCE: 'warning',
                FINANCE_APPROVED: 'success',
                FINANCE_REJECTED: 'danger',
                COMPLETED: 'success'
            }
            return map[status] || 'info'
        }

        onMounted(() => {
            loadData()
        })

        return {
            currentUser, tableData, stats, searchForm,
            search, reset, goToCreate, goToEdit, goToDetail,
            submitExpense, deleteExpense, exportExcel,
            canEdit, canSubmit, canDelete,
            getStatusText, getStatusType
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

.search-form {
    margin-bottom: 20px;
}

.stats-row {
    display: flex;
    justify-content: space-around;
    margin-top: 30px;
    padding-top: 20px;
    border-top: 1px solid #ebeef5;
}

.over-budget {
    color: #f56c6c;
    font-weight: 600;
}
</style>
