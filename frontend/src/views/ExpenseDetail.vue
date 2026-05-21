<template>
    <div class="expense-detail">
        <el-card>
            <template #header>
                <div class="card-header">
                    <span>报销单详情</span>
                    <div>
                        <el-button @click="goBack">返回</el-button>
                    </div>
                </div>
            </template>

            <el-descriptions :column="2" border class="detail-desc">
                <el-descriptions-item label="报销单号">{{ expense.expenseNo }}</el-descriptions-item>
                <el-descriptions-item label="申请人">{{ expense.applicantName }}</el-descriptions-item>
                <el-descriptions-item label="费用类型">{{ expense.expenseType }}</el-descriptions-item>
                <el-descriptions-item label="报销金额">¥{{ expense.amount?.toFixed(2) }}</el-descriptions-item>
                <el-descriptions-item label="发生日期">{{ expense.occurrenceDate }}</el-descriptions-item>
                <el-descriptions-item label="创建时间">{{ expense.createTime }}</el-descriptions-item>
                <el-descriptions-item label="当前状态">
                    <el-tag :type="getStatusType(expense.status)">
                        {{ getStatusText(expense.status) }}
                    </el-tag>
                </el-descriptions-item>
                <el-descriptions-item label="驳回原因" v-if="expense.rejectReason">
                    <span style="color: #f56c6c">{{ expense.rejectReason }}</span>
                </el-descriptions-item>
                <el-descriptions-item label="预算超额" v-if="expense.budgetOverAmount">
                    <span class="over-budget">¥{{ expense.budgetOverAmount?.toFixed(2) }}</span>
                    <el-tag type="danger" size="small" class="level-tag">{{ getApprovalLevelText(expense.budgetOverLevel) }}</el-tag>
                </el-descriptions-item>
                <el-descriptions-item label="超额审批人" v-if="expense.specialApproverName">{{ expense.specialApproverName }}</el-descriptions-item>
                <el-descriptions-item label="超额审批意见" v-if="expense.specialApproveOpinion" :span="2">{{ expense.specialApproveOpinion }}</el-descriptions-item>
                <el-descriptions-item label="报销说明" :span="2">{{ expense.description }}</el-descriptions-item>
            </el-descriptions>

            <el-divider />

            <div class="section">
                <h3>审批流程</h3>
                <template v-if="groupedRecords.groups && groupedRecords.groups.length > 0">
                    <div v-for="(group, gIndex) in groupedRecords.groups" :key="gIndex" class="version-group">
                        <div class="version-header">
                            <el-tag type="primary" size="small">第 {{ group.version }} 次提交</el-tag>
                            <span class="version-time">{{ formatDateTime(group.submitTime) }}</span>
                        </div>
                        <el-timeline>
                            <el-timeline-item
                                v-for="(record, index) in group.records"
                                :key="index"
                                :timestamp="record.operateTime"
                                :type="getTimelineType(record.action)">
                                <h4>{{ record.action }}</h4>
                                <p>操作人：{{ record.operatorName }}</p>
                                <p v-if="record.opinion">意见：{{ record.opinion }}</p>
                                <p>状态变更：{{ getStatusText(record.fromStatus) }} → {{ getStatusText(record.toStatus) }}</p>
                            </el-timeline-item>
                        </el-timeline>
                        <el-divider v-if="gIndex < groupedRecords.groups.length - 1" />
                    </div>
                </template>
                <el-empty v-else description="暂无审批记录" />
            </div>

            <el-divider />

            <div class="section">
                <h3>发票附件</h3>
                <el-table :data="attachments" border v-if="attachments.length > 0">
                    <el-table-column prop="fileName" label="文件名" />
                    <el-table-column prop="fileSize" label="大小" width="120">
                        <template #default="{ row }">
                            {{ formatFileSize(row.fileSize) }}
                        </template>
                    </el-table-column>
                    <el-table-column prop="uploadTime" label="上传时间" width="180" />
                    <el-table-column prop="uploaderName" label="上传人" width="100" />
                    <el-table-column label="操作" width="120">
                        <template #default="{ row }">
                            <el-button size="small" type="primary" link @click="downloadAttachment(row.id)">下载</el-button>
                        </template>
                    </el-table-column>
                </el-table>
                <el-empty v-else description="暂无附件" />
            </div>
        </el-card>
    </div>
</template>

<script>
import axios from 'axios'
import { useRouter, useRoute } from 'vue-router'
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'

export default {
    name: 'ExpenseDetail',
    setup() {
        const router = useRouter()
        const route = useRoute()
        const currentUser = JSON.parse(localStorage.getItem('user') || '{}')
        const expense = ref({})
        const records = ref([])
        const attachments = ref([])
        const groupedRecords = ref({ groups: [] })

        const formatFileSize = (size) => {
            if (size < 1024) return size + ' B'
            if (size < 1024 * 1024) return (size / 1024).toFixed(2) + ' KB'
            return (size / (1024 * 1024)).toFixed(2) + ' MB'
        }

        const formatDateTime = (dt) => {
            if (!dt) return ''
            return dt
        }

        const loadData = async (id) => {
            try {
                const [expenseRes, recordsRes, groupedRes, attachmentsRes] = await Promise.all([
                    axios.get(`/api/expense/${id}?userId=${currentUser.id}&role=${currentUser.role}`),
                    axios.get(`/api/expense/${id}/records?userId=${currentUser.id}&role=${currentUser.role}`),
                    axios.get(`/api/expense/${id}/records/grouped?userId=${currentUser.id}&role=${currentUser.role}`),
                    axios.get(`/api/attachment/expense/${id}?userId=${currentUser.id}&role=${currentUser.role}`)
                ])
                if (expenseRes.data.success) {
                    expense.value = expenseRes.data.data
                }
                if (recordsRes.data.success) {
                    records.value = recordsRes.data.data
                }
                if (groupedRes.data.success) {
                    groupedRecords.value = groupedRes.data.data
                }
                if (attachmentsRes.data.success) {
                    attachments.value = attachmentsRes.data.data
                }
            } catch (e) {
                ElMessage.error('加载数据失败')
            }
        }

        const downloadAttachment = async (id) => {
            try {
                const res = await axios.get(`/api/attachment/download/${id}?userId=${currentUser.id}&role=${currentUser.role}`, { responseType: 'blob' })
                const url = window.URL.createObjectURL(new Blob([res.data]))
                const link = document.createElement('a')
                link.href = url
                link.setAttribute('download', '附件')
                document.body.appendChild(link)
                link.click()
                document.body.removeChild(link)
            } catch (e) {
                ElMessage.error('下载失败')
            }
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
            return map[status] || status || '-'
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

        const getTimelineType = (action) => {
            if (action.includes('通过')) return 'success'
            if (action.includes('驳回')) return 'danger'
            if (action.includes('提交')) return 'primary'
            return 'info'
        }

        const getApprovalLevelText = (level) => {
            const map = {
                LEVEL1: '部门经理审批',
                LEVEL2: '财务总监审批',
                LEVEL3: '总经理审批'
            }
            return map[level] || level || '-'
        }

        const goBack = () => {
            router.back()
        }

        onMounted(() => {
            loadData(route.params.id)
        })

        return {
            expense, records, attachments, groupedRecords,
            formatFileSize, formatDateTime, downloadAttachment,
            getStatusText, getStatusType, getTimelineType, getApprovalLevelText,
            goBack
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

.detail-desc {
    margin-bottom: 20px;
}

.section h3 {
    margin-bottom: 15px;
    font-size: 16px;
}

.version-group {
    margin-bottom: 10px;
}

.version-header {
    display: flex;
    align-items: center;
    gap: 12px;
    margin-bottom: 10px;
    padding: 8px 12px;
    background-color: #f5f7fa;
    border-radius: 4px;
}

.version-time {
    color: #909399;
    font-size: 13px;
}

.over-budget {
    color: #f56c6c;
    font-weight: 600;
    margin-right: 8px;
}

.level-tag {
    vertical-align: middle;
}
</style>
