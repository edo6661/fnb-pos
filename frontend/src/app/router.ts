import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useAuthStore } from '@/stores/authStore'
import type { UserRole } from '@/features/auth/types/auth.types'
import AppShell from '@/components/layout/AppShell.vue'
import LandingView from '@/features/landing/views/LandingView.vue'
import LoginView from '@/features/auth/views/LoginView.vue'
import MenuMasterView from '@/features/master/views/MenuMasterView.vue'
import TableMasterView from '@/features/master/views/TableMasterView.vue'
import PosView from '@/features/pos/views/PosView.vue'
import TablesView from '@/features/tables/views/TablesView.vue'
import ShiftsView from '@/features/shifts/views/ShiftsView.vue'
import TransactionsView from '@/features/transactions/views/TransactionsView.vue'
import InventoryView from '@/features/inventory/views/InventoryView.vue'
import AuditLogsView from '@/features/audit/views/AuditLogsView.vue'
import WebhookLogsView from '@/features/webhooks/views/WebhookLogsView.vue'
import DashboardView from '@/features/dashboard/views/DashboardView.vue'
import AiCopilotView from '@/features/ai-copilot/views/AiCopilotView.vue'

declare module 'vue-router' {
  interface RouteMeta {
    public?: boolean
    guestOnly?: boolean
    requiresAuth?: boolean
    roles?: UserRole[]
    requiresOperationalBranch?: boolean
    titleKey?: string
  }
}

const routes: RouteRecordRaw[] = [
  {
    path: '/',
    name: 'landing',
    component: LandingView,
    meta: { public: true },
  },
  {
    path: '/login',
    name: 'login',
    component: LoginView,
    meta: { guestOnly: true },
  },
  {
    path: '/',
    component: AppShell,
    meta: { requiresAuth: true },
    children: [
      {
        path: 'pos',
        name: 'pos',
        component: PosView,
        meta: {
          roles: ['CASHIER', 'OWNER'],
          requiresOperationalBranch: true,
          titleKey: 'nav.items.pos',
        },
      },
      {
        path: 'tables',
        name: 'tables',
        component: TablesView,
        meta: {
          roles: ['CASHIER', 'OWNER'],
          requiresOperationalBranch: true,
          titleKey: 'nav.items.tables',
        },
      },
      {
        path: 'shifts',
        name: 'shifts',
        component: ShiftsView,
        meta: {
          roles: ['CASHIER', 'OWNER'],
          requiresOperationalBranch: true,
          titleKey: 'nav.items.shifts',
        },
      },
      {
        path: 'transactions',
        name: 'transactions',
        component: TransactionsView,
        meta: {
          roles: ['CASHIER', 'OWNER'],
          titleKey: 'nav.items.transactions',
        },
      },
      {
        path: 'dashboard',
        name: 'dashboard',
        component: DashboardView,
        meta: {
          roles: ['OWNER'],
          titleKey: 'nav.items.dashboard',
        },
      },
      {
        path: 'master',
        redirect: '/master/menus',
      },
      {
        path: 'master/menus',
        name: 'master-menus',
        component: MenuMasterView,
        meta: {
          roles: ['OWNER'],
          titleKey: 'nav.items.menus',
        },
      },
      {
        path: 'master/tables',
        name: 'master-tables',
        component: TableMasterView,
        meta: {
          roles: ['OWNER'],
          requiresOperationalBranch: true,
          titleKey: 'nav.items.tableMaster',
        },
      },
      {
        path: 'inventory',
        name: 'inventory',
        component: InventoryView,
        meta: {
          roles: ['OWNER'],
          titleKey: 'nav.items.inventory',
        },
      },
      {
        path: 'audit-logs',
        name: 'audit-logs',
        component: AuditLogsView,
        meta: {
          roles: ['OWNER'],
          titleKey: 'nav.items.auditLogs',
        },
      },
      {
        path: 'webhooks',
        name: 'webhooks',
        component: WebhookLogsView,
        meta: {
          roles: ['OWNER'],
          titleKey: 'nav.items.webhooks',
        },
      },
      {
        path: 'ai-copilot',
        name: 'ai-copilot',
        component: AiCopilotView,
        meta: {
          roles: ['OWNER'],
          titleKey: 'nav.items.aiCopilot',
        },
      },
    ],
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/',
  },
]

export const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior(to) {
    if (to.hash) {
      return { el: to.hash, behavior: 'smooth' }
    }
    return { top: 0 }
  },
})

router.beforeEach(async (to) => {
  const authStore = useAuthStore()
  await authStore.hydrateSession()

  if (to.meta.requiresAuth && !authStore.isAuthenticated) {
    return {
      name: 'login',
      query: to.fullPath !== '/' ? { redirect: to.fullPath } : undefined,
    }
  }

  if (to.meta.guestOnly && authStore.isAuthenticated) {
    return authStore.getDefaultHomeRoute()
  }

  const allowedRoles = to.meta.roles
  if (allowedRoles && authStore.user && !allowedRoles.includes(authStore.user.role)) {
    return authStore.getDefaultHomeRoute()
  }

  return true
})
