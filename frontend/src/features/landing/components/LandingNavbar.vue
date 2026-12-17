<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ArrowRight, Coffee, Menu, X } from '@lucide/vue'
import { LanguageSwitcher, ThemeToggle } from '@/components/ui'
import { useAuthStore } from '@/stores/authStore'

const { t } = useI18n()
const authStore = useAuthStore()

const mobileMenuOpen = ref(false)

const navLinks = [
  { href: '#workspace-preview', key: 'landing.nav.screens' },
  { href: '#counter-flow', key: 'landing.nav.counterFlow' },
  { href: '#ai-copilot', key: 'landing.nav.aiCopilot' },
  { href: '#roles', key: 'landing.nav.roles' },
  { href: '#faq', key: 'landing.nav.faq' },
] as const

const primaryCtaTarget = computed(() =>
  authStore.isAuthenticated ? authStore.getDefaultHomeRoute() : '/login',
)

const primaryCtaLabel = computed(() =>
  authStore.isAuthenticated ? t('landing.nav.openWorkspace') : t('landing.nav.tryDemo'),
)

function closeMobileMenu(): void {
  mobileMenuOpen.value = false
}
</script>

<template>
  <header class="landing-sticky-container">
    <div class="landing-sticky-bar">
      <div class="mx-auto flex h-16 max-w-7xl items-center justify-between gap-4 px-4 sm:px-6 lg:px-8">
        <!-- Brand Mark -->
        <RouterLink
          to="/"
          class="flex shrink-0 items-center gap-2.5 text-ink"
          @click="closeMobileMenu"
        >
          <div class="flex h-9 w-9 items-center justify-center rounded-xl bg-accent text-accent-fg">
            <Coffee
              class="h-4 w-4"
              aria-hidden="true"
            />
          </div>
          <div class="flex items-center gap-2">
            <span class="text-base font-bold tracking-tight text-ink">
              {{ t('app.brand') }}
            </span>
            <span class="hidden rounded-md border border-border-strong bg-surface-muted px-1.5 py-0.5 font-mono text-[11px] font-semibold tracking-wide text-ink-muted sm:inline-block">
              {{ t('landing.nav.badge') }}
            </span>
          </div>
        </RouterLink>

        <!-- Desktop Anchor Links -->
        <nav
          aria-label="Primary"
          class="hidden items-center gap-1 lg:flex"
        >
          <a
            v-for="item in navLinks"
            :key="item.href"
            :href="item.href"
            class="rounded-lg px-3 py-2 text-sm font-medium text-ink-muted transition-colors hover:bg-surface-muted hover:text-ink"
          >
            {{ t(item.key) }}
          </a>
        </nav>

        <!-- Right Controls & Primary CTA -->
        <div class="flex items-center gap-2">
          <LanguageSwitcher />
          <ThemeToggle />

          <RouterLink
            :to="primaryCtaTarget"
            class="motion-press hidden min-h-11 items-center gap-1.5 rounded-lg bg-primary px-4 text-xs font-semibold text-primary-fg hover:bg-primary-hover sm:inline-flex"
          >
            <span>{{ primaryCtaLabel }}</span>
            <ArrowRight
              class="h-3.5 w-3.5"
              aria-hidden="true"
            />
          </RouterLink>

          <button
            type="button"
            class="motion-press inline-flex min-h-11 min-w-11 items-center justify-center rounded-lg border border-border-strong bg-surface text-ink hover:bg-surface-muted lg:hidden cursor-pointer"
            :aria-expanded="mobileMenuOpen"
            :aria-label="mobileMenuOpen ? t('landing.nav.menuClose') : t('landing.nav.menuOpen')"
            @click="mobileMenuOpen = !mobileMenuOpen"
          >
            <X
              v-if="mobileMenuOpen"
              class="h-4 w-4"
              aria-hidden="true"
            />
            <Menu
              v-else
              class="h-4 w-4"
              aria-hidden="true"
            />
          </button>
        </div>
      </div>

      <!-- Mobile Navigation Drawer -->
      <div
        v-if="mobileMenuOpen"
        class="border-t border-border bg-surface px-4 py-3 lg:hidden"
      >
        <nav
          aria-label="Mobile"
          class="flex flex-col gap-1"
        >
          <a
            v-for="item in navLinks"
            :key="item.href"
            :href="item.href"
            class="flex min-h-11 items-center rounded-lg px-3 text-sm font-medium text-ink-muted hover:bg-surface-muted hover:text-ink"
            @click="closeMobileMenu"
          >
            {{ t(item.key) }}
          </a>
          <RouterLink
            :to="primaryCtaTarget"
            class="motion-press mt-2 flex min-h-11 items-center justify-center gap-2 rounded-lg bg-primary px-4 text-sm font-semibold text-primary-fg hover:bg-primary-hover sm:hidden"
            @click="closeMobileMenu"
          >
            <span>{{ primaryCtaLabel }}</span>
            <ArrowRight
              class="h-4 w-4"
              aria-hidden="true"
            />
          </RouterLink>
        </nav>
      </div>
    </div>
  </header>
</template>
