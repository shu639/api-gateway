import { createRouter, createWebHashHistory } from 'vue-router'
import AdminLayout from '../layouts/AdminLayout.vue'
import LoginView from '../views/LoginView.vue'
import DashboardView from '../views/DashboardView.vue'
import RoutesView from '../views/RoutesView.vue'
import KeysView from '../views/KeysView.vue'
import LogsView from '../views/LogsView.vue'
import BreakersView from '../views/BreakersView.vue'

const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: LoginView,
      meta: { public: true, title: '登录' }
    },
    {
      path: '/',
      component: AdminLayout,
      redirect: '/dashboard',
      children: [
        {
          path: 'dashboard',
          name: 'dashboard',
          component: DashboardView,
          meta: { title: '仪表盘' }
        },
        {
          path: 'routes',
          name: 'routes',
          component: RoutesView,
          meta: { title: '路由管理' }
        },
        {
          path: 'keys',
          name: 'keys',
          component: KeysView,
          meta: { title: 'API Key' }
        },
        {
          path: 'logs',
          name: 'logs',
          component: LogsView,
          meta: { title: '访问日志' }
        },
        {
          path: 'breakers',
          name: 'breakers',
          component: BreakersView,
          meta: { title: '熔断状态' }
        }
      ]
    },
    {
      path: '/:pathMatch(.*)*',
      redirect: '/dashboard'
    }
  ]
})

router.beforeEach((to) => {
  const token = localStorage.getItem('adminToken')
  if (to.meta.public !== true && !token) {
    return { path: '/login' }
  }
  if (to.path === '/login' && token) {
    return { path: '/dashboard' }
  }
  return true
})

export default router
