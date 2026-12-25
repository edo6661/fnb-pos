import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useAuthStore } from '@/stores/authStore'
import type { UserRole } from '@/features/auth/types/auth.types'
import { i18n } from '@/i18n'
import LandingView from '@/features/landing/views/LandingView.vue'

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
    component: () => import('@/features/auth/views/LoginView.vue'),
    meta: { guestOnly: true, titleKey: 'auth.login.title' },
  },
  {
    path: '/',
    component: () => import('@/components/layout/AppShell.vue'),
    meta: { requiresAuth: true },
    children: [
      {
        path: 'pos',
        name: 'pos',
        component: () => import('@/features/pos/views/PosView.vue'),
        meta: {
          roles: ['CASHIER', 'OWNER'],
          requiresOperationalBranch: true,
          titleKey: 'nav.items.pos',
        },
      },
      {
        path: 'tables',
        name: 'tables',
        component: () => import('@/features/tables/views/TablesView.vue'),
        meta: {
          roles: ['CASHIER', 'OWNER'],
          requiresOperationalBranch: true,
          titleKey: 'nav.items.tables',
        },
      },
      {
        path: 'shifts',
        name: 'shifts',
        component: () => import('@/features/shifts/views/ShiftsView.vue'),
        meta: {
          roles: ['CASHIER', 'OWNER'],
          requiresOperationalBranch: true,
          titleKey: 'nav.items.shifts',
        },
      },
      {
        path: 'transactions',
        name: 'transactions',
        component: () => import('@/features/transactions/views/TransactionsView.vue'),
        meta: {
          roles: ['CASHIER', 'OWNER'],
          titleKey: 'nav.items.transactions',
        },
      },
      {
        path: 'dashboard',
        name: 'dashboard',
        component: () => import('@/features/dashboard/views/DashboardView.vue'),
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
        component: () => import('@/features/master/views/MenuMasterView.vue'),
        meta: {
          roles: ['OWNER'],
          titleKey: 'nav.items.menus',
        },
      },
      {
        path: 'master/tables',
        name: 'master-tables',
        component: () => import('@/features/master/views/TableMasterView.vue'),
        meta: {
          roles: ['OWNER'],
          requiresOperationalBranch: true,
          titleKey: 'nav.items.tableMaster',
        },
      },
      {
        path: 'inventory',
        name: 'inventory',
        component: () => import('@/features/inventory/views/InventoryView.vue'),
        meta: {
          roles: ['OWNER'],
          titleKey: 'nav.items.inventory',
        },
      },
      {
        path: 'audit-logs',
        name: 'audit-logs',
        component: () => import('@/features/audit/views/AuditLogsView.vue'),
        meta: {
          roles: ['OWNER'],
          titleKey: 'nav.items.auditLogs',
        },
      },
      {
        path: 'webhooks',
        name: 'webhooks',
        component: () => import('@/features/webhooks/views/WebhookLogsView.vue'),
        meta: {
          roles: ['OWNER'],
          titleKey: 'nav.items.webhooks',
        },
      },
      {
        path: 'ai-copilot',
        name: 'ai-copilot',
        component: () => import('@/features/ai-copilot/views/AiCopilotView.vue'),
        meta: {
          roles: ['OWNER'],
          titleKey: 'nav.items.aiCopilot',
        },
      },
    ],
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('./NotFoundView.vue'),
    meta: { public: true, titleKey: 'app.notFound.title' },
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

const defaultTitle = document.title

router.afterEach((to) => {
  const { titleKey } = to.meta
  const title = titleKey ? i18n.global.t(titleKey) : defaultTitle
  document.title = title.includes('KopiNusa') ? title : `${title} · KopiNusa`
})
