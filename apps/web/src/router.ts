import { createRouter, createWebHistory } from 'vue-router'
import { pinia } from '@/stores'
import { useSessionStore } from '@/stores/session'

const AppShell = () => import('@/layouts/AppShell.vue')
const AuditLogView = () => import('@/views/AuditLogView.vue')
const DashboardView = () => import('@/views/DashboardView.vue')
const FulfillmentView = () => import('@/views/FulfillmentView.vue')
const InventoryView = () => import('@/views/InventoryView.vue')
const LoginView = () => import('@/views/LoginView.vue')
const MasterDataView = () => import('@/views/MasterDataView.vue')
const OrdersView = () => import('@/views/OrdersView.vue')
const ProcurementView = () => import('@/views/ProcurementView.vue')
const RolePermissionView = () => import('@/views/RolePermissionView.vue')
const UserManagementView = () => import('@/views/UserManagementView.vue')

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: LoginView,
      meta: { public: true, title: '登录' },
    },
    {
      path: '/',
      component: AppShell,
      children: [
        {
          path: '',
          name: 'dashboard',
          component: DashboardView,
          meta: { title: '运营工作台' },
        },
        {
          path: 'master-data',
          name: 'master-data',
          component: MasterDataView,
          meta: {
            title: '主数据',
            permissions: ['masterdata:manage', 'supplier:manage'],
          },
        },
        {
          path: 'procurement',
          name: 'procurement',
          component: ProcurementView,
          meta: {
            title: '采购管理',
            permission: 'purchase:view',
          },
        },
        {
          path: 'inventory',
          name: 'inventory',
          component: InventoryView,
          meta: {
            title: '库存管理',
            permission: 'inventory:view',
          },
        },
        {
          path: 'orders',
          name: 'orders',
          component: OrdersView,
          meta: {
            title: '订单管理',
            permission: 'order:view',
          },
        },
        {
          path: 'fulfillment',
          name: 'fulfillment',
          component: FulfillmentView,
          meta: {
            title: '履约管理',
            permission: 'fulfillment:pick',
          },
        },
        {
          path: 'system',
          name: 'system',
          component: UserManagementView,
          meta: {
            title: '用户管理',
            permission: 'system:manage',
          },
        },
        {
          path: 'audit',
          name: 'audit',
          component: AuditLogView,
          meta: {
            title: '操作日志',
            permission: 'operation:audit',
          },
        },
        {
          path: 'roles',
          name: 'roles',
          component: RolePermissionView,
          meta: {
            title: '角色与权限',
            permission: 'system:manage',
          },
        },
      ],
    },
    {
      path: '/:pathMatch(.*)*',
      redirect: '/',
    },
  ],
})

router.beforeEach(async (to) => {
  const session = useSessionStore(pinia)

  if (to.meta.public) {
    if (to.name === 'login' && session.token) {
      try {
        if (!session.user) {
          await session.restore()
        }
        return { name: 'dashboard' }
      } catch {
        return true
      }
    }
    return true
  }

  if (!session.token) {
    return {
      name: 'login',
      query: { redirect: to.fullPath },
    }
  }

  if (!session.user && !session.initialized) {
    try {
      await session.restore()
    } catch {
      return {
        name: 'login',
        query: { redirect: to.fullPath },
      }
    }
  }

  const permission = to.meta.permission
  if (typeof permission === 'string' && !session.hasPermission(permission)) {
    return { name: 'dashboard' }
  }
  const permissions = to.meta.permissions
  if (
    Array.isArray(permissions) &&
    !permissions.some((item) => session.hasPermission(String(item)))
  ) {
    return { name: 'dashboard' }
  }

  return true
})

router.afterEach((to) => {
  document.title = to.meta.title
    ? `${String(to.meta.title)} · FlowNex`
    : 'FlowNex 运营中台'
})

export default router
