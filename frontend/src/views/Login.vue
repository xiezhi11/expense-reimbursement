<template>
    <div class="login-container">
        <el-card class="login-card">
            <h2 class="login-title">费用报销审批系统</h2>
            <el-form :model="loginForm" label-width="80px" @submit.prevent="handleLogin">
                <el-form-item label="用户名">
                    <el-input v-model="loginForm.username" placeholder="请输入用户名" />
                </el-form-item>
                <el-form-item label="密码">
                    <el-input v-model="loginForm.password" type="password" placeholder="请输入密码" />
                </el-form-item>
                <el-form-item>
                    <el-button type="primary" @click="handleLogin" style="width: 100%">登录</el-button>
                </el-form-item>
            </el-form>
            <div class="login-tips">
                <p>测试账号：</p>
                <p>员工：employee / 123456</p>
                <p>主管：manager / 123456</p>
                <p>财务：finance / 123456</p>
                <p>管理员：admin / 123456</p>
            </div>
        </el-card>
    </div>
</template>

<script>
import axios from 'axios'
import { useRouter } from 'vue-router'

export default {
    name: 'Login',
    setup() {
        const router = useRouter()
        const loginForm = {
            username: '',
            password: ''
        }

        const handleLogin = async () => {
            try {
                const res = await axios.post('/api/user/login', loginForm)
                if (res.data.success) {
                    localStorage.setItem('user', JSON.stringify(res.data.user))
                    router.push('/')
                } else {
                    alert(res.data.message || '登录失败')
                }
            } catch (e) {
                alert('登录失败')
            }
        }

        return { loginForm, handleLogin }
    }
}
</script>

<style scoped>
.login-container {
    display: flex;
    justify-content: center;
    align-items: center;
    min-height: 100vh;
    background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
}

.login-card {
    width: 400px;
    padding: 20px;
}

.login-title {
    text-align: center;
    margin-bottom: 30px;
    color: #303133;
}

.login-tips {
    margin-top: 20px;
    padding: 15px;
    background-color: #f5f7fa;
    border-radius: 4px;
    font-size: 12px;
    color: #909399;
}

.login-tips p {
    margin: 5px 0;
}
</style>
