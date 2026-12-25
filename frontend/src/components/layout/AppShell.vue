<script setup lang="ts">
import { computed, nextTick, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { useQueryClient } from '@tanstack/vue-query'
import {
  Activity,
  BarChart3,
  Bot,
  Boxes,
  Building2,
  ClipboardList,
  Clock,
  Coffee,
  Grid2x2,
  Lock,
  LogOut,
  Menu,
  PanelLeftClose,
  PanelLeftOpen,
  ReceiptText,
  ShoppingBag,
  Sparkles,
  UtensilsCrossed,
  Webhook,
  X,
} from '@lucide/vue'
import { LanguageSwitcher, ThemeToggle } from '@/components/ui'
import DemoResetButton from '@/features/demo/components/DemoResetButton.vue'
import QuickTourWidget from '@/features/demo/components/QuickTourWidget.vue'
import OperationalBranchGuardBanner from './OperationalBranchGuardBanner.vue'
import { useAuthStore } from '@/stores/authStore'
import { cn } from '@/lib/cn'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const queryClient = useQueryClient()

const TOUR_DISMISSED_KEY = 'kopinusa:quick-tour-dismissed'
const SIDEBAR_COLLAPSED_KEY = 'kopinusa:sidebar-collapsed'

const mobileMenuOpen = ref(false)
const sidebarCollapsed = ref(
  typeof window !== 'undefined' && localStorage.getItem(SIDEBAR_COLLAPSED_KEY) === 'true',
)
const quickTourOpen = ref(false)
const isLoggingOut = ref(false)
const quickTourDismissed = ref(
  typeof window !== 'undefined' && localStorage.getItem(TOUR_DISMISSED_KEY) === 'true',
)

function toggleSidebar(): void {
  sidebarCollapsed.value = !sidebarCollapsed.value
  if (typeof window !== 'undefined') {
    localStorage.setItem(SIDEBAR_COLLAPSED_KEY, String(sidebarCollapsed.value))
  }
}

function dismissQuickTour(): void {
  quickTourOpen.value = false
  quickTourDismissed.value = true
  if (typeof window !== 'undefined') {
    localStorage.setItem(TOUR_DISMISSED_KEY, 'true')
  }
}

interface NavItem {
  to: string
  labelKey: string
  icon: typeof ShoppingBag
}

const counterNavItems: NavItem[] = [
  { to: '/pos', labelKey: 'nav.items.pos', icon: ShoppingBag },
  { to: '/tables', labelKey: 'nav.items.tables', icon: Grid2x2 },
  { to: '/shifts', labelKey: 'nav.items.shifts', icon: Clock },
  { to: '/transactions', labelKey: 'nav.items.transactions', icon: ReceiptText },
]

const ownerNavItems: NavItem[] = [
  { to: '/dashboard', labelKey: 'nav.items.dashboard', icon: BarChart3 },
  { to: '/master/menus', labelKey: 'nav.items.menus', icon: UtensilsCrossed },
  { to: '/master/tables', labelKey: 'nav.items.tableMaster', icon: ClipboardList },
  { to: '/inventory', labelKey: 'nav.items.inventory', icon: Boxes },
  { to: '/audit-logs', labelKey: 'nav.items.auditLogs', icon: Activity },
  { to: '/webhooks', labelKey: 'nav.items.webhooks', icon: Webhook },
  { to: '/ai-copilot', labelKey: 'nav.items.aiCopilot', icon: Bot },
]

const requiresOperationalBranch = computed(
  () => Boolean(route.meta.requiresOperationalBranch),
)

const roleLabel = computed(() =>
  authStore.isOwner ? t('nav.user.roleOwner') : t('nav.user.roleCashier'),
)

function isActiveRoute(path: string): boolean {
  return route.path === path || route.path.startsWith(`${path}/`)
}

async function handleBranchChange(event: Event): Promise<void> {
  const select = event.target as HTMLSelectElement
  authStore.setActiveBranch(select.value)
  await queryClient.invalidateQueries()
}

async function handleLogout(redirect?: string): Promise<void> {
  // unmount active views and cancel queries before clearing reactive auth/branch state
  isLoggingOut.value = true
  await nextTick()
  await queryClient.cancelQueries()
  queryClient.clear()
  authStore.logout()
  await router.replace({ path: '/login', query: redirect ? { redirect } : undefined })
}

function closeMobileMenu(): void {
  mobileMenuOpen.value = false
}
</script>

<template>
  <div class="flex min-h-screen bg-bg text-ink">
    <!-- Mobile Drawer Backdrop -->
    <div
      v-if="mobileMenuOpen"
      class="fixed inset-0 z-40 bg-black/50 lg:hidden"
      @click="closeMobileMenu"
    />

    <!-- Sidebar -->
    <aside
      :class="
        cn(
          'fixed inset-y-0 left-0 z-50 flex w-64 flex-col border-r border-border bg-surface transition-transform duration-200 lg:sticky lg:top-0 lg:h-screen lg:shrink-0 lg:translate-x-0',
          mobileMenuOpen ? 'translate-x-0' : '-translate-x-full',
          sidebarCollapsed && 'lg:hidden',
        )
      "
    >
      <!-- Brand Header -->
      <div class="flex h-16 items-center justify-between border-b border-border px-5">
        <RouterLink
          :to="authStore.getDefaultHomeRoute()"
          class="flex items-center gap-2.5"
          @click="closeMobileMenu"
        >
          <div class="flex h-9 w-9 items-center justify-center rounded-lg bg-accent text-accent-fg">
            <Coffee class="h-4.5 w-4.5" />
          </div>
          <div class="leading-tight">
            <span class="block text-base font-bold tracking-tight text-ink">
              {{ t('app.brand') }}
            </span>
            <span class="block text-[11px] font-medium text-ink-muted">
              {{ roleLabel }}
            </span>
          </div>
        </RouterLink>

        <button
          type="button"
          class="flex h-11 w-11 items-center justify-center rounded-lg text-ink-muted hover:bg-surface-muted hover:text-ink lg:hidden cursor-pointer"
          :aria-label="t('nav.user.closeMenu')"
          @click="closeMobileMenu"
        >
          <X class="h-4 w-4" />
        </button>
      </div>

      <!-- Navigation -->
      <nav class="flex-1 space-y-6 overflow-y-auto px-3 py-5">
        <div>
          <p class="px-3 text-[11px] font-semibold uppercase tracking-wider text-ink-subtle">
            {{ t('nav.groups.counter') }}
          </p>
          <ul class="mt-2 space-y-1">
            <li
              v-for="item in counterNavItems"
              :key="item.to"
            >
              <RouterLink
                :to="item.to"
                :class="
                  cn(
                    'flex min-h-[42px] items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium transition-colors',
                    isActiveRoute(item.to)
                      ? 'bg-accent-soft text-accent font-semibold'
                      : 'text-ink-muted hover:bg-surface-muted hover:text-ink',
                  )
                "
                @click="closeMobileMenu"
              >
                <component
                  :is="item.icon"
                  class="h-4 w-4 shrink-0"
                />
                <span>{{ t(item.labelKey) }}</span>
              </RouterLink>
            </li>
          </ul>
        </div>

        <div v-if="authStore.isOwner">
          <p class="px-3 text-[11px] font-semibold uppercase tracking-wider text-ink-subtle">
            {{ t('nav.groups.backoffice') }}
          </p>
          <ul class="mt-2 space-y-1">
            <li
              v-for="item in ownerNavItems"
              :key="item.to"
            >
              <RouterLink
                :to="item.to"
                :class="
                  cn(
                    'flex min-h-[42px] items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium transition-colors',
                    isActiveRoute(item.to)
                      ? 'bg-accent-soft text-accent font-semibold'
                      : 'text-ink-muted hover:bg-surface-muted hover:text-ink',
                  )
                "
                @click="closeMobileMenu"
              >
                <component
                  :is="item.icon"
                  class="h-4 w-4 shrink-0"
                />
                <span>{{ t(item.labelKey) }}</span>
              </RouterLink>
            </li>
          </ul>
        </div>
      </nav>

      <!-- Docked Quick Tour Trigger -->
      <div
        v-if="!quickTourDismissed"
        class="border-t border-border px-3 py-2.5"
      >
        <button
          type="button"
          class="motion-press flex min-h-11 w-full items-center justify-between gap-2 rounded-lg border border-border-strong bg-surface px-3 py-2 text-xs font-semibold text-ink transition-colors hover:border-accent hover:text-accent cursor-pointer"
          @click="quickTourOpen = !quickTourOpen; closeMobileMenu()"
        >
          <span class="flex items-center gap-2">
            <Sparkles class="h-4 w-4 shrink-0 text-accent" />
            <span>{{ t('demo.tour.pillTitle') }}</span>
          </span>
          <span class="rounded-full bg-accent-soft px-2 py-0.5 font-mono text-[11px] font-semibold text-accent">
            2m
          </span>
        </button>
      </div>

      <!-- User Footer -->
      <div class="border-t border-border p-3">
        <div class="flex items-center justify-between gap-2 rounded-lg bg-surface-muted/60 px-3 py-2">
          <div class="min-w-0">
            <p class="truncate text-sm font-semibold text-ink">
              {{ authStore.user?.fullName }}
            </p>
            <p class="truncate font-mono text-[11px] text-ink-muted">
              @{{ authStore.user?.username }}
            </p>
          </div>
          <button
            type="button"
            class="flex h-11 w-11 shrink-0 items-center justify-center rounded-lg text-ink-muted hover:bg-danger-bg hover:text-danger-ink cursor-pointer"
            :title="t('nav.user.logout')"
            :aria-label="t('nav.user.logout')"
            @click="handleLogout()"
          >
            <LogOut class="h-4 w-4" />
          </button>
        </div>
      </div>
    </aside>

    <!-- Main Column -->
    <div class="flex min-w-0 flex-1 flex-col">
      <!-- Topbar -->
      <header class="sticky top-0 z-30 flex min-h-16 items-center justify-between gap-2 border-b border-border bg-surface px-3 sm:gap-3 sm:px-6">
        <div class="flex min-w-0 items-center gap-2 sm:gap-3">
          <button
            type="button"
            class="flex h-11 w-11 shrink-0 items-center justify-center rounded-lg border border-border bg-surface text-ink hover:bg-surface-muted lg:hidden cursor-pointer"
            :aria-label="t('nav.user.openMenu')"
            @click="mobileMenuOpen = true"
          >
            <Menu class="h-5 w-5" />
          </button>

          <button
            type="button"
            class="hidden h-11 w-11 shrink-0 items-center justify-center rounded-lg border border-border bg-surface text-ink-muted hover:bg-surface-muted hover:text-ink lg:flex cursor-pointer"
            :aria-label="sidebarCollapsed ? t('nav.user.expandSidebar') : t('nav.user.collapseSidebar')"
            :title="sidebarCollapsed ? t('nav.user.expandSidebar') : t('nav.user.collapseSidebar')"
            :aria-expanded="!sidebarCollapsed"
            @click="toggleSidebar"
          >
            <PanelLeftOpen
              v-if="sidebarCollapsed"
              class="h-4.5 w-4.5"
            />
            <PanelLeftClose
              v-else
              class="h-4.5 w-4.5"
            />
          </button>

          <!-- Branch Switcher -->
          <div class="flex min-w-0 items-center gap-2">
            <Building2 class="hidden h-4 w-4 shrink-0 text-ink-muted sm:block" />
            <label
              for="branch-switcher"
              class="sr-only"
            >
              {{ t('nav.branch.label') }}
            </label>

            <template v-if="authStore.isOwner">
              <select
                id="branch-switcher"
                :value="authStore.activeBranchId ?? 'ALL'"
                class="min-h-11 max-w-[136px] truncate rounded-lg border border-border-strong bg-surface px-2.5 text-sm font-medium text-ink focus:border-accent focus:outline-none sm:max-w-none sm:px-3 cursor-pointer"
                @change="handleBranchChange"
              >
                <option
                  v-for="branch in authStore.branches"
                  :key="branch.id"
                  :value="branch.id"
                >
                  {{ branch.name }}
                </option>
                <option value="ALL">
                  {{ t('nav.branch.allBranches') }}
                </option>
              </select>
            </template>

            <template v-else>
              <div
                class="inline-flex min-h-11 max-w-[136px] items-center gap-1.5 rounded-lg border border-border bg-surface-muted px-2.5 text-sm font-medium text-ink sm:max-w-none sm:gap-2 sm:px-3"
                :title="t('nav.branch.lockedHint')"
              >
                <Lock class="h-3.5 w-3.5 shrink-0 text-ink-muted" />
                <span class="truncate">{{ authStore.activeBranch?.name || authStore.user?.assignedBranch?.name }}</span>
              </div>
            </template>
          </div>
        </div>

        <div class="flex shrink-0 items-center gap-1.5 sm:gap-2">
          <DemoResetButton />
          <LanguageSwitcher />
          <ThemeToggle />
        </div>
      </header>

      <!-- Page Content -->
      <main class="flex-1 p-4 sm:p-6">
        <div class="mx-auto max-w-7xl">
          <OperationalBranchGuardBanner v-if="requiresOperationalBranch" />
          <RouterView v-if="!isLoggingOut && authStore.isAuthenticated" />
        </div>
      </main>
    </div>

    <QuickTourWidget
      v-model:open="quickTourOpen"
      :avoid-bottom-bar="route.name === 'pos'"
      @switch-role="handleLogout"
      @dismiss="dismissQuickTour"
    />
  </div>
</template>
