import { createRouter, createWebHistory } from 'vue-router'
import Login from '../views/Login.vue'
import Layout from '../views/Layout.vue'
import ExpenseList from '../views/ExpenseList.vue'
import ExpenseEdit from '../views/ExpenseEdit.vue'
import ExpenseDetail from '../views/ExpenseDetail.vue'
import PendingApproval from '../views/PendingApproval.vue'
import PendingFinance from '../views/PendingFinance.vue'
import PendingSpecialApproval from '../views/PendingSpecialApproval.vue'
import BudgetList from '../views/BudgetList.vue'
import Statistics from '../views/Statistics.vue'

const routes = [
    {
        path: '/login',
        name: 'Login',
        component: Login
    },
    {
        path: '/',
        component: Layout,
        redirect: '/expense/list',
        children: [
            {
                path: 'expense/list',
                name: 'ExpenseList',
                component: ExpenseList
            },
            {
                path: 'expense/edit/:id?',
                name: 'ExpenseEdit',
                component: ExpenseEdit
            },
            {
                path: 'expense/detail/:id',
                name: 'ExpenseDetail',
                component: ExpenseDetail
            },
            {
                path: 'approval/pending',
                name: 'PendingApproval',
                component: PendingApproval
            },
            {
                path: 'finance/pending',
                name: 'PendingFinance',
                component: PendingFinance
            },
            {
                path: 'special-approval/pending',
                name: 'PendingSpecialApproval',
                component: PendingSpecialApproval
            },
            {
                path: 'budget/list',
                name: 'BudgetList',
                component: BudgetList
            },
            {
                path: 'statistics',
                name: 'Statistics',
                component: Statistics
            }
        ]
    }
]

const router = createRouter({
    history: createWebHistory(),
    routes
})

router.beforeEach((to, from, next) => {
    const user = localStorage.getItem('user')
    if (to.path !== '/login' && !user) {
        next('/login')
    } else {
        next()
    }
})

export default router
