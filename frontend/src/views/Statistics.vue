<template>
    <div class="statistics">
        <el-card>
            <template #header>
                <span>统计查询</span>
            </template>

            <el-form :inline="true" :model="searchForm" class="search-form">
                <el-form-item label="申请人">
                    <el-select v-model="searchForm.applicantId" placeholder="全部" clearable>
                        <el-option
                            v-for="user in userList"
                            :key="user.id"
                            :label="user.name"
                            :value="user.id" />
                    </el-select>
                </el-form-item>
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
                    <el-button type="success" @click="exportExcel">导出Excel</el-button>
                </el-form-item>
            </el-form>

            <el-row :gutter="20" class="stats-cards">
                <el-col :span="6">
                    <el-card shadow="hover">
                        <el-statistic title="单据总数" :value="stats.count || 0" />
                    </el-card>
                </el-col>
                <el-col :span="6">
                    <el-card shadow="hover">
                        <el-statistic title="总金额" :value="stats.total || 0" precision="2" prefix="¥" />
                    </el-card>
                </el-col>
                <el-col :span="6">
                    <el-card shadow="hover">
                        <el-statistic title="待审批金额" :value="stats.pending || 0" precision="2" prefix="¥" />
                    </el-card>
                </el-col>
                <el-col :span="6">
                    <el-card shadow="hover">
                        <el-statistic title="已通过金额" :value="stats.approved || 0" precision="2" prefix="¥" />
                    </el-card>
                </el-col>
                <el-col :span="6">
                    <el-card shadow="hover">
                        <el-statistic title="已驳回金额" :value="stats.rejected || 0" precision="2" prefix="¥" />
                    </el-card>
                </el-col>
                <el-col :span="6">
                    <el-card shadow="hover">
                        <el-statistic title="已完成金额" :value="stats.completed || 0" precision="2" prefix="¥" />
                    </el-card>
                </el-col>
            </el-row>

            <el-divider />

            <h3>明细列表</h3>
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
                <el-table-column prop="status" label="当前状态" width="140">
                    <template #default="{ row }">
                        <el-tag :type="getStatusType(row.status)">
                            {{ getStatusText(row.status) }}
                        </el-tag>
                    </template>
                </el-table-column>
                <el-table-column prop="createTime" label="创建时间" width="180" />
                <el-table-column label="操作" width="100" fixed="right">
                    <template #default="{ row }">
                        <el-button size="small" type="primary" link @click="goToDetail(row.id)">查看</el-button>
                    </template>
                </el-table-column>
            </el-table>
        </el-card>
    </div>
</template>

<script>
import axios from 'axios'
import { useRouter } from 'vue-router'
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'

export default {
    name: 'Statistics',
    setup() {
        const router = useRouter()
        const currentUser = JSON.parse(localStorage.getItem('user') || '{}')
        const tableData = ref([])
        const stats = ref({})
        const userList = ref([])
        const searchForm = ref({
            applicantId: '',
            expenseType: '',
            status: '',
            startDate: '',
            endDate: ''
        })

        const loadUsers = async () => {
            try {
                const res = await axios.get('/api/user/list')
                userList.value = res.data
            } catch (e) {
                // ignore
            }
        }

        const loadData = async () => {
            try {
                const params = { ...searchForm.value }
                const [listRes, statsRes] = await Promise.all([
                    axios.post(`/api/expense/query?userId=${currentUser.id}&role=${currentUser.role}`, params),
                    axios.post(`/api/expense/statistics?userId=${currentUser.id}&role=${currentUser.role}`, params)
                ])
                tableData.value = listRes.data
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
                applicantId: '',
                expenseType: '',
                status: '',
                startDate: '',
                endDate: ''
            }
            loadData()
        }

        const exportExcel = async () => {
            try {
                const res = await axios.post(`/api/expense/export?userId=${currentUser.id}&role=${currentUser.role}`, searchForm.value, { responseType: 'blob' })
                const url = window.URL.createObjectURL(new Blob([res.data]))
                const link = document.createElement('a')
                link.href = url
                link.setAttribute('download', '报销单统计.xlsx')
                document.body.appendChild(link)
                link.click()
                document.body.removeChild(link)
            } catch (e) {
                ElMessage.error('导出失败')
            }
        }

        const goToDetail = (id) => {
            router.push(`/expense/detail/${id}`)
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
            loadUsers()
            loadData()
        })

        return {
            tableData, stats, userList, searchForm,
            search, reset, exportExcel, goToDetail,
            getStatusText, getStatusType
        }
    }
}
</script>

<style scoped>
.search-form {
    margin-bottom: 20px;
}

.stats-cards {
    margin-bottom: 20px;
}

.stats-cards .el-col {
    margin-bottom: 20px;
}

h3 {
    margin: 20px 0;
    font-size: 16px;
}
</style>
