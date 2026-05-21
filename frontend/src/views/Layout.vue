<template>
    <el-container class="layout-container">
        <el-header class="layout-header">
            <div class="header-left">
                <h2>费用报销审批系统</h2>
            </div>
            <div class="header-right">
                <span>欢迎，{{ currentUser.name }} ({{ getRoleText(currentUser.role) }})</span>
                <el-button type="text" @click="logout">退出登录</el-button>
            </div>
        </el-header>
        <el-container>
            <el-aside width="220px" class="layout-aside">
                <el-menu
                    :default-active="activeMenu"
                    class="el-menu-vertical-demo"
                    router>
                    <el-menu-item v-if="currentUser.role === 'EMPLOYEE'" index="/expense/list">
                        <el-icon><Document /></el-icon>
                        <span>我的报销单</span>
                    </el-menu-item>
                    <el-menu-item v-if="currentUser.role === 'MANAGER'" index="/approval/pending">
                        <el-icon><Edit /></el-icon>
                        <span>待审批单据</span>
                    </el-menu-item>
                    <el-menu-item v-if="currentUser.role === 'FINANCE'" index="/finance/pending">
                        <el-icon><Money /></el-icon>
                        <span>待复核单据</span>
                    </el-menu-item>
                    <el-menu-item v-if="currentUser.role === 'ADMIN'" index="/special-approval/pending">
                        <el-icon><Warning /></el-icon>
                        <span>待超额审批</span>
                    </el-menu-item>
                    <el-menu-item v-if="currentUser.role === 'ADMIN'" index="/budget/list">
                        <el-icon><Wallet /></el-icon>
                        <span>预算管理</span>
                    </el-menu-item>
                    <el-menu-item v-if="currentUser.role === 'ADMIN'" index="/statistics">
                        <el-icon><DataAnalysis /></el-icon>
                        <span>统计查询</span>
                    </el-menu-item>
                    <el-menu-item v-if="currentUser.role === 'ADMIN'" index="/expense/list">
                        <el-icon><Document /></el-icon>
                        <span>全部报销单</span>
                    </el-menu-item>
                </el-menu>
            </el-aside>
            <el-main class="layout-main">
                <router-view />
            </el-main>
        </el-container>
    </el-container>
</template>

<script>
import { useRouter, useRoute } from 'vue-router'
import { computed } from 'vue'

export default {
    name: 'Layout',
    setup() {
        const router = useRouter()
        const route = useRoute()
        const currentUser = JSON.parse(localStorage.getItem('user') || '{}')

        const activeMenu = computed(() => route.path)

        const getRoleText = (role) => {
            const map = {
                EMPLOYEE: '员工',
                MANAGER: '主管',
                FINANCE: '财务',
                ADMIN: '管理员'
            }
            return map[role] || role
        }

        const logout = () => {
            localStorage.removeItem('user')
            router.push('/login')
        }

        return { currentUser, activeMenu, getRoleText, logout }
    }
}
</script>

<style scoped>
.layout-container {
    height: 100vh;
}

.layout-header {
    background-color: #409eff;
    color: white;
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 0 20px;
}

.header-left h2 {
    margin: 0;
    font-size: 20px;
}

.header-right {
    display: flex;
    align-items: center;
    gap: 15px;
}

.header-right .el-button {
    color: white;
}

.layout-aside {
    background-color: #fff;
    border-right: 1px solid #e6e6e6;
}

.layout-main {
    background-color: #f5f7fa;
    padding: 20px;
    overflow-y: auto;
}
</style>
