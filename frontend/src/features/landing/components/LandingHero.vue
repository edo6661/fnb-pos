<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ArrowDownRight, ArrowRight, Clock3, MapPin, Percent, Receipt } from '@lucide/vue'
import { StatusBadge } from '@/components/ui'
import { formatIDR } from '@/lib/formatIDR'
import { cn } from '@/lib/cn'
import { useAuthStore } from '@/stores/authStore'

type OrderType = 'DINE_IN' | 'TAKE_AWAY'
type PaperWidth = '58mm' | '80mm'

const { t } = useI18n()
const authStore = useAuthStore()

const orderType = ref<OrderType>('DINE_IN')
const paperWidth = ref<PaperWidth>('80mm')

const primaryCtaTarget = computed(() =>
  authStore.isAuthenticated ? authStore.getDefaultHomeRoute() : '/login',
)

const primaryCtaLabel = computed(() =>
  authStore.isAuthenticated ? t('landing.hero.ctaWorkspace') : t('landing.hero.ctaPrimary'),
)

const sampleItems = [
  { nameKey: 'landing.receipt.item1Name', metaKey: 'landing.receipt.item1Meta', total: 68000 },
  { nameKey: 'landing.receipt.item2Name', metaKey: 'landing.receipt.item2Meta', total: 28000 },
  { nameKey: 'landing.receipt.item3Name', metaKey: 'landing.receipt.item3Meta', total: 32000 },
] as const

const subtotal = 128000

// mirror backend integer rounding: service 5% on dine-in only, then 10% pb1 on (subtotal + service)
const serviceCharge = computed(() =>
  orderType.value === 'DINE_IN' ? Math.round(subtotal * 0.05) : 0,
)

const pb1Tax = computed(() =>
  Math.round((subtotal + serviceCharge.value) * 0.1),
)

const grandTotal = computed(() =>
  subtotal + serviceCharge.value + pb1Tax.value,
)
</script>

<template>
  <section class="border-b border-border bg-bg">
    <div class="mx-auto grid max-w-7xl grid-cols-1 items-center gap-10 px-4 py-12 sm:px-6 sm:py-16 lg:grid-cols-12 lg:gap-12 lg:px-8 lg:py-20">
      <!-- Left Column: Editorial Counter Pitch -->
      <div class="lg:col-span-7">
        <div class="inline-flex items-center gap-2 rounded-full border border-border-strong bg-surface px-3 py-1 text-xs font-semibold text-ink-muted">
          <span
            class="h-2 w-2 rounded-full bg-accent"
            aria-hidden="true"
          />
          <span>{{ t('landing.hero.eyebrow') }}</span>
        </div>

        <h1 class="mt-5 max-w-2xl text-3xl font-bold tracking-tight text-balance text-ink sm:text-4xl lg:text-[2.75rem] lg:leading-[1.12]">
          {{ t('landing.hero.headline') }}
        </h1>

        <p class="mt-5 max-w-xl text-sm leading-relaxed text-ink-muted sm:text-base">
          {{ t('landing.hero.subtitle') }}
        </p>

        <!-- Primary & Secondary CTAs -->
        <div class="mt-8 flex flex-wrap items-center gap-3">
          <RouterLink
            :to="primaryCtaTarget"
            class="motion-press inline-flex min-h-11 items-center gap-2 rounded-xl bg-primary px-5 py-2.5 text-sm font-semibold text-primary-fg hover:bg-primary-hover"
          >
            <span>{{ primaryCtaLabel }}</span>
            <ArrowRight
              class="h-4 w-4"
              aria-hidden="true"
            />
          </RouterLink>

          <a
            href="#counter-flow"
            class="motion-press inline-flex min-h-11 items-center gap-2 rounded-xl border border-border-strong bg-surface px-5 py-2.5 text-sm font-semibold text-ink hover:bg-surface-muted"
          >
            <span>{{ t('landing.hero.ctaSecondary') }}</span>
            <ArrowDownRight
              class="h-4 w-4 text-ink-muted"
              aria-hidden="true"
            />
          </a>
        </div>

        <!-- Monospace Operational Proof Bar -->
        <div class="mt-9 grid max-w-2xl grid-cols-1 gap-2.5 border-t border-border pt-6 font-mono text-xs text-ink-muted tabular-nums sm:grid-cols-3">
          <div class="flex items-center gap-2 rounded-lg border border-border bg-surface px-3 py-2.5">
            <MapPin
              class="h-3.5 w-3.5 shrink-0 text-accent"
              aria-hidden="true"
            />
            <span class="truncate">{{ t('landing.hero.proofBranches') }}</span>
          </div>
          <div class="flex items-center gap-2 rounded-lg border border-border bg-surface px-3 py-2.5">
            <Percent
              class="h-3.5 w-3.5 shrink-0 text-accent"
              aria-hidden="true"
            />
            <span class="truncate">{{ t('landing.hero.proofTax') }}</span>
          </div>
          <div class="flex items-center gap-2 rounded-lg border border-border bg-surface px-3 py-2.5">
            <Clock3
              class="h-3.5 w-3.5 shrink-0 text-accent"
              aria-hidden="true"
            />
            <span class="truncate">{{ t('landing.hero.proofTimezone') }}</span>
          </div>
        </div>
      </div>

      <!-- Right Column: Interactive Counter Ticket & Thermal Receipt -->
      <div class="lg:col-span-5">
        <div class="rounded-2xl border border-border-strong bg-surface-muted/60 p-4 sm:p-6">
          <!-- Interactive Ticket Controls -->
          <div class="flex flex-col gap-3 border-b border-border pb-4">
            <div class="flex flex-wrap items-center justify-between gap-2">
              <span class="font-mono text-[11px] font-semibold tracking-wider text-ink-muted">
                {{ t('landing.receipt.cardEyebrow') }}
              </span>
              <div
                role="group"
                :aria-label="t('landing.receipt.paperWidthLabel')"
                class="inline-flex items-center rounded-lg border border-border-strong bg-surface p-0.5"
              >
                <button
                  v-for="width in (['58mm', '80mm'] as const)"
                  :key="width"
                  type="button"
                  :aria-pressed="paperWidth === width"
                  :class="
                    cn(
                      'motion-press min-h-8 rounded-md px-2.5 font-mono text-xs font-semibold cursor-pointer',
                      paperWidth === width
                        ? 'bg-primary text-primary-fg'
                        : 'text-ink-muted hover:text-ink',
                    )
                  "
                  @click="paperWidth = width"
                >
                  {{ t(width === '58mm' ? 'landing.receipt.width58' : 'landing.receipt.width80') }}
                </button>
              </div>
            </div>

            <div
              role="group"
              :aria-label="t('landing.receipt.orderTypeLabel')"
              class="grid grid-cols-2 gap-2"
            >
              <button
                type="button"
                :aria-pressed="orderType === 'DINE_IN'"
                :class="
                  cn(
                    'motion-press min-h-11 rounded-xl border px-3 py-2 text-xs font-semibold cursor-pointer',
                    orderType === 'DINE_IN'
                      ? 'border-accent bg-accent-soft text-accent'
                      : 'border-border-strong bg-surface text-ink-muted hover:text-ink',
                  )
                "
                @click="orderType = 'DINE_IN'"
              >
                {{ t('landing.receipt.dineIn') }}
              </button>
              <button
                type="button"
                :aria-pressed="orderType === 'TAKE_AWAY'"
                :class="
                  cn(
                    'motion-press min-h-11 rounded-xl border px-3 py-2 text-xs font-semibold cursor-pointer',
                    orderType === 'TAKE_AWAY'
                      ? 'border-accent bg-accent-soft text-accent'
                      : 'border-border-strong bg-surface text-ink-muted hover:text-ink',
                  )
                "
                @click="orderType = 'TAKE_AWAY'"
              >
                {{ t('landing.receipt.takeAway') }}
              </button>
            </div>
          </div>

          <!-- Thermal Receipt Paper -->
          <div class="mt-4 flex justify-center">
            <div
              :class="
                cn(
                  'w-full rounded-xl border border-border-strong bg-surface p-4 font-mono tabular-nums',
                  paperWidth === '58mm' ? 'max-w-[276px] text-[11px]' : 'max-w-[380px] text-xs',
                )
              "
            >
              <div class="flex items-start justify-between gap-2 border-b border-dashed border-border-strong pb-3">
                <div class="min-w-0">
                  <div class="flex items-center gap-1.5 font-sans text-xs font-bold text-ink">
                    <Receipt
                      class="h-3.5 w-3.5 shrink-0 text-accent"
                      aria-hidden="true"
                    />
                    <span>{{ t('app.brand') }}</span>
                  </div>
                  <p class="mt-1 truncate text-ink-muted">
                    {{ orderType === 'DINE_IN' ? t('landing.receipt.branchDineIn') : t('landing.receipt.branchTakeAway') }}
                  </p>
                  <p class="mt-0.5 truncate text-ink-subtle">
                    {{ t('landing.receipt.orderNumber') }}
                  </p>
                </div>
                <StatusBadge
                  variant="success"
                  :label="t('landing.receipt.qrisBadge')"
                />
              </div>

              <p class="mt-2.5 text-ink-subtle">
                {{ t('landing.receipt.cashierLine') }}
              </p>

              <!-- Line Items -->
              <ul class="mt-3 space-y-2 border-t border-dashed border-border-strong pt-3">
                <li
                  v-for="item in sampleItems"
                  :key="item.nameKey"
                  class="flex items-start justify-between gap-2"
                >
                  <div class="min-w-0">
                    <p class="truncate font-semibold text-ink">
                      {{ t(item.nameKey) }}
                    </p>
                    <p class="truncate text-ink-subtle">
                      {{ t(item.metaKey) }}
                    </p>
                  </div>
                  <span class="shrink-0 font-semibold text-ink">
                    {{ formatIDR(item.total) }}
                  </span>
                </li>
              </ul>

              <!-- Totals -->
              <div class="mt-3 space-y-1.5 border-t border-dashed border-border-strong pt-3 text-ink-muted">
                <div class="flex items-center justify-between gap-2">
                  <span>{{ t('landing.receipt.subtotal') }}</span>
                  <span>{{ formatIDR(subtotal) }}</span>
                </div>
                <div class="flex items-center justify-between gap-2">
                  <span>
                    {{ orderType === 'DINE_IN' ? t('landing.receipt.serviceCharge') : t('landing.receipt.serviceExempt') }}
                  </span>
                  <span>{{ formatIDR(serviceCharge) }}</span>
                </div>
                <div class="flex items-center justify-between gap-2">
                  <span>{{ t('landing.receipt.pb1Tax') }}</span>
                  <span>{{ formatIDR(pb1Tax) }}</span>
                </div>
              </div>

              <div class="mt-3 flex items-center justify-between gap-2 border-t border-dashed border-border-strong pt-3 text-sm font-bold text-ink">
                <span>{{ t('landing.receipt.grandTotal') }}</span>
                <span>{{ formatIDR(grandTotal) }}</span>
              </div>

              <p class="mt-3 border-t border-dashed border-border-strong pt-2.5 text-center text-[11px] text-ink-subtle">
                {{ t('landing.receipt.footerNote') }}
              </p>
            </div>
          </div>
        </div>
      </div>
    </div>
  </section>
</template>
