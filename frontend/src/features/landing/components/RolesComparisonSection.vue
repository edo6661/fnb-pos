<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ArrowRight, Check, Lock, MapPin, Shield } from '@lucide/vue'
import { cn } from '@/lib/cn'
import { useAuthStore } from '@/stores/authStore'

type RoleTab = 'cashier' | 'owner'

const { t } = useI18n()
const authStore = useAuthStore()

const activeRole = ref<RoleTab>('cashier')
const itemIndices = [0, 1, 2, 3] as const

const ctaTarget = computed(() =>
  authStore.isAuthenticated ? authStore.getDefaultHomeRoute() : '/login',
)
</script>

<template>
  <section
    id="roles"
    class="scroll-mt-16 border-b border-border bg-bg py-14 sm:py-20"
  >
    <div class="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
      <!-- Header + Segmented Role Toggle -->
      <div class="flex flex-col justify-between gap-6 lg:flex-row lg:items-end">
        <div class="max-w-2xl">
          <p class="font-mono text-xs font-semibold tracking-wider text-accent uppercase">
            {{ t('landing.roles.eyebrow') }}
          </p>
          <h2 class="mt-2.5 text-2xl font-bold tracking-tight text-balance text-ink sm:text-3xl">
            {{ t('landing.roles.title') }}
          </h2>
          <p class="mt-3 text-sm leading-relaxed text-ink-muted sm:text-base">
            {{ t('landing.roles.subtitle') }}
          </p>
        </div>

        <!-- Segmented Toggle -->
        <div
          class="inline-flex w-full rounded-xl border border-border-strong bg-surface-muted p-1 sm:w-auto"
          role="tablist"
          :aria-label="t('landing.roles.eyebrow')"
        >
          <button
            type="button"
            role="tab"
            :aria-selected="activeRole === 'cashier'"
            :class="cn(
              'min-h-10 flex-1 rounded-lg px-4 py-2 text-xs font-semibold transition-colors duration-150 sm:flex-initial sm:text-sm',
              activeRole === 'cashier'
                ? 'bg-primary text-primary-fg'
                : 'text-ink-muted hover:text-ink',
            )"
            @click="activeRole = 'cashier'"
          >
            {{ t('landing.roles.tabs.cashier') }}
          </button>
          <button
            type="button"
            role="tab"
            :aria-selected="activeRole === 'owner'"
            :class="cn(
              'min-h-10 flex-1 rounded-lg px-4 py-2 text-xs font-semibold transition-colors duration-150 sm:flex-initial sm:text-sm',
              activeRole === 'owner'
                ? 'bg-primary text-primary-fg'
                : 'text-ink-muted hover:text-ink',
            )"
            @click="activeRole = 'owner'"
          >
            {{ t('landing.roles.tabs.owner') }}
          </button>
        </div>
      </div>

      <!-- Active Role Detail Panel -->
      <div class="mt-8 grid grid-cols-1 gap-6 rounded-2xl border border-border-strong bg-surface p-6 sm:p-8 lg:grid-cols-12">
        <!-- Left: Role Summary, Branch Scope & CTA -->
        <div class="flex flex-col justify-between gap-6 lg:col-span-5 lg:border-r lg:border-border lg:pr-8">
          <div>
            <span class="inline-flex items-center gap-1.5 rounded-md border border-accent/25 bg-accent-soft px-2.5 py-1 font-mono text-[11px] font-bold tracking-wider text-accent uppercase">
              <Shield
                class="h-3.5 w-3.5"
                aria-hidden="true"
              />
              {{ t(`landing.roles.${activeRole}.badge`) }}
            </span>

            <h3 class="mt-4 text-xl font-bold tracking-tight text-ink">
              {{ t(`landing.roles.${activeRole}.title`) }}
            </h3>
            <p class="mt-2.5 text-sm leading-relaxed text-ink-muted">
              {{ t(`landing.roles.${activeRole}.summary`) }}
            </p>

            <!-- Branch Scope Card -->
            <div class="mt-6 rounded-xl border border-border bg-bg p-4">
              <div class="flex items-center gap-2 font-mono text-[11px] font-semibold tracking-wider text-ink-subtle uppercase">
                <MapPin
                  class="h-3.5 w-3.5 text-accent"
                  aria-hidden="true"
                />
                <span>{{ t('landing.roles.branchScopeLabel') }}</span>
              </div>
              <p class="mt-1.5 font-mono text-xs font-semibold text-ink sm:text-sm">
                {{ t(`landing.roles.${activeRole}.branchScopeValue`) }}
              </p>
            </div>
          </div>

          <div>
            <RouterLink
              :to="ctaTarget"
              class="motion-press inline-flex min-h-11 w-full items-center justify-center gap-2 rounded-xl bg-primary px-5 py-2.5 text-sm font-semibold text-primary-fg hover:bg-primary-hover sm:w-auto"
            >
              <span>{{ t(`landing.roles.${activeRole}.cta`) }}</span>
              <ArrowRight
                class="h-4 w-4"
                aria-hidden="true"
              />
            </RouterLink>
          </div>
        </div>

        <!-- Right: Accessible Routes & Core Capabilities -->
        <div class="grid grid-cols-1 gap-6 sm:grid-cols-2 lg:col-span-7">
          <!-- Accessible Routes -->
          <div>
            <p class="font-mono text-xs font-semibold tracking-wider text-ink-subtle uppercase">
              {{ t('landing.roles.routesLabel') }}
            </p>
            <ul class="mt-3 space-y-2.5">
              <li
                v-for="idx in itemIndices"
                :key="`route-${idx}`"
                class="flex items-start gap-2.5 rounded-xl border border-border bg-bg px-3.5 py-2.5"
              >
                <Lock
                  class="mt-0.5 h-3.5 w-3.5 shrink-0 text-accent"
                  aria-hidden="true"
                />
                <div class="min-w-0">
                  <p class="font-mono text-xs font-semibold text-ink">
                    {{ t(`landing.roles.${activeRole}.routes.${idx}.path`) }}
                  </p>
                  <p class="mt-0.5 text-xs text-ink-muted">
                    {{ t(`landing.roles.${activeRole}.routes.${idx}.label`) }}
                  </p>
                </div>
              </li>
            </ul>
          </div>

          <!-- Core Capabilities -->
          <div>
            <p class="font-mono text-xs font-semibold tracking-wider text-ink-subtle uppercase">
              {{ t('landing.roles.capabilitiesLabel') }}
            </p>
            <ul class="mt-3 space-y-3">
              <li
                v-for="idx in itemIndices"
                :key="`cap-${idx}`"
                class="flex items-start gap-2.5 text-sm leading-relaxed text-ink-muted"
              >
                <span class="mt-0.5 flex h-5 w-5 shrink-0 items-center justify-center rounded-md border border-success-border bg-success-bg text-success-ink">
                  <Check
                    class="h-3 w-3"
                    aria-hidden="true"
                  />
                </span>
                <span>{{ t(`landing.roles.${activeRole}.capabilities.${idx}`) }}</span>
              </li>
            </ul>
          </div>
        </div>
      </div>
    </div>
  </section>
</template>
