<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  Armchair,
  BookmarkCheck,
  ChevronDown,
  ChevronUp,
  Coffee,
  CreditCard,
  Minus,
  Percent,
  Plus,
  ShieldCheck,
  ShoppingBag,
  Sparkles,
  Trash2,
  UtensilsCrossed,
  XCircle,
} from '@lucide/vue'
import { Button, EmptyState, StatusBadge } from '@/components/ui'
import { formatIDR } from '@/lib/formatIDR'
import type { DiningTable } from '@/features/master/types/master.types'
import type {
  CartLineItem,
  CrossSellSuggestion,
  Order,
  OrderType,
} from '../types/pos.types'
import { calculatePosPricing } from '../utils/pricing'

interface Props {
  orderType: OrderType
  selectedTable: DiningTable | null
  activeOrder: Order | null
  items: CartLineItem[]
  discountPercent: number
  discountPinApproved?: boolean
  crossSellItems: CrossSellSuggestion[]
  crossSellLoading?: boolean
  holdingOrder?: boolean
  cancellingOrder?: boolean
  disabled?: boolean
}

const props = withDefaults(defineProps<Props>(), {
  discountPinApproved: false,
  crossSellLoading: false,
  holdingOrder: false,
  cancellingOrder: false,
  disabled: false,
})

const emit = defineEmits<{
  'update:orderType': [value: OrderType]
  openTablePicker: []
  incrementQty: [lineKey: string]
  decrementQty: [lineKey: string]
  removeItem: [lineKey: string]
  clearCart: []
  addCrossSell: [item: CrossSellSuggestion]
  applyDiscount: [percent: number]
  holdBill: []
  cancelOrder: []
  checkout: []
  newOrder: []
}>()

const { t } = useI18n()
const discountMode = ref<'percent' | 'amount'>('percent')
const customDiscountInput = ref('')

const totalItemCount = computed(() =>
  props.items.reduce((sum, item) => sum + item.qty, 0),
)

const effectiveDiscountPercent = computed(() =>
  props.activeOrder ? props.activeOrder.discountPercent : props.discountPercent,
)

const pricing = computed(() =>
  calculatePosPricing(props.items, props.orderType, effectiveDiscountPercent.value),
)

const canHoldBill = computed(() => {
  if (props.disabled || props.items.length === 0 || props.activeOrder !== null) {
    return false
  }
  if (props.orderType === 'DINE_IN' && !props.selectedTable) {
    return false
  }
  return true
})

const canCheckout = computed(() => {
  if (props.disabled || props.items.length === 0) {
    return false
  }
  if (props.orderType === 'DINE_IN' && !props.selectedTable) {
    return false
  }
  return true
})

const discountExpanded = ref(false)

function applyCustomDiscount(): void {
  const raw = Number(customDiscountInput.value.replace(/[^\d]/g, ''))
  if (Number.isNaN(raw) || raw < 0) return

  let targetPercent = 0
  if (discountMode.value === 'percent') {
    targetPercent = Math.min(100, Math.round(raw))
  } else if (pricing.value.subtotal > 0) {
    targetPercent = Math.min(100, Math.round((raw / pricing.value.subtotal) * 100))
  }
  emit('applyDiscount', targetPercent)
  customDiscountInput.value = ''
}
</script>

<template>
  <aside
    class="flex flex-col rounded-2xl border border-border bg-surface"
  >
    <!-- Cart Header -->
    <div class="flex items-center justify-between gap-2 border-b border-border px-3.5 py-3.5">
      <div class="flex min-w-0 items-center gap-2">
        <h2 class="truncate text-sm font-bold text-ink sm:text-base">
          {{ t('pos.cart.title') }}
        </h2>
        <span
          class="shrink-0 whitespace-nowrap rounded-full bg-surface-muted px-2 py-0.5 font-mono text-xs font-medium text-ink-muted tabular-nums"
        >
          {{ t('pos.cart.itemsCount', { count: totalItemCount }) }}
        </span>
      </div>

      <div class="flex shrink-0 items-center gap-1">
        <Button
          v-if="activeOrder"
          variant="ghost"
          size="sm"
          class="whitespace-nowrap px-2.5"
          @click="emit('newOrder')"
        >
          {{ t('pos.newOrder') }}
        </Button>
        <Button
          v-else-if="items.length > 0"
          variant="ghost"
          size="sm"
          class="whitespace-nowrap px-2.5"
          @click="emit('clearCart')"
        >
          {{ t('pos.cart.clearCart') }}
        </Button>
      </div>
    </div>

    <!-- Active Open Bill Badge -->
    <div
      v-if="activeOrder"
      class="flex items-center justify-between gap-2 border-b border-border bg-warning-bg/60 px-4 py-2.5"
    >
      <div class="min-w-0">
        <p class="text-xs font-medium text-warning-ink">
          {{ t('pos.activeOpenBill') }}
        </p>
        <p class="font-mono text-sm font-bold text-ink truncate">
          {{ activeOrder.orderNumber }}
        </p>
      </div>
      <StatusBadge
        tone="warning"
        :label="t(`status.${activeOrder.status}`)"
      />
    </div>

    <!-- Order Type + Table Selector -->
    <div class="space-y-2.5 border-b border-border p-4">
      <div class="grid grid-cols-2 gap-2">
        <button
          type="button"
          :disabled="Boolean(activeOrder)"
          class="motion-press flex min-h-11 items-center justify-center gap-1.5 whitespace-nowrap rounded-xl border px-2.5 text-xs font-semibold transition-colors sm:text-sm"
          :class="[
            orderType === 'DINE_IN'
              ? 'border-primary bg-primary text-primary-fg'
              : 'border-border bg-surface-muted text-ink-muted hover:text-ink',
            activeOrder ? 'cursor-not-allowed opacity-70' : 'cursor-pointer',
          ]"
          @click="emit('update:orderType', 'DINE_IN')"
        >
          <UtensilsCrossed class="h-4 w-4 shrink-0" />
          <span>{{ t('pos.orderType.DINE_IN') }}</span>
        </button>

        <button
          type="button"
          :disabled="Boolean(activeOrder)"
          class="motion-press flex min-h-11 items-center justify-center gap-1.5 whitespace-nowrap rounded-xl border px-2.5 text-xs font-semibold transition-colors sm:text-sm"
          :class="[
            orderType === 'TAKE_AWAY'
              ? 'border-primary bg-primary text-primary-fg'
              : 'border-border bg-surface-muted text-ink-muted hover:text-ink',
            activeOrder ? 'cursor-not-allowed opacity-70' : 'cursor-pointer',
          ]"
          @click="emit('update:orderType', 'TAKE_AWAY')"
        >
          <ShoppingBag class="h-4 w-4 shrink-0" />
          <span>{{ t('pos.orderType.TAKE_AWAY') }}</span>
        </button>
      </div>

      <!-- Table Selector (Dine-In only) -->
      <button
        v-if="orderType === 'DINE_IN'"
        type="button"
        :disabled="Boolean(activeOrder)"
        class="motion-press flex min-h-11 w-full items-center justify-between gap-2 rounded-xl border px-3.5 text-sm transition-colors"
        :class="[
          selectedTable
            ? 'border-border-strong bg-surface text-ink'
            : 'border-warning-border bg-warning-bg text-warning-ink',
          activeOrder ? 'cursor-not-allowed opacity-85' : 'cursor-pointer hover:bg-surface-muted',
        ]"
        @click="emit('openTablePicker')"
      >
        <span class="flex items-center gap-2 truncate">
          <Armchair class="h-4 w-4 shrink-0" />
          <span
            v-if="selectedTable"
            class="font-medium truncate"
          >
            {{ selectedTable.name }} ({{ selectedTable.code }})
          </span>
          <span
            v-else
            class="font-medium"
          >
            {{ t('pos.noTableSelected') }}
          </span>
        </span>
        <span
          v-if="!activeOrder"
          class="shrink-0 text-xs font-semibold underline underline-offset-2"
        >
          {{ selectedTable ? t('pos.changeTable') : t('pos.selectTable') }}
        </span>
      </button>

      <p
        v-if="orderType === 'DINE_IN'"
        class="text-[11px] leading-snug text-ink-muted"
      >
        {{ t('pos.tableFlowHint') }}
      </p>
    </div>

    <!-- Cart Line Items -->
    <div class="flex-1 overflow-y-auto p-4 max-h-[38vh] lg:max-h-[42vh]">
      <EmptyState
        v-if="items.length === 0"
        :title="t('pos.cart.emptyTitle')"
        :description="t('pos.cart.emptyDesc')"
      />

      <TransitionGroup
        v-else
        name="pos-cart-item"
        tag="ul"
        class="space-y-2.5"
      >
        <li
          v-for="item in items"
          :key="item.lineKey"
          class="rounded-xl border border-border bg-surface-muted/40 p-3"
        >
          <div class="flex items-start justify-between gap-2.5">
            <img
              v-if="item.imagePath"
              :src="item.imagePath"
              :alt="item.productName"
              class="h-10 w-10 shrink-0 rounded-lg border border-border object-cover"
            >
            <div
              v-else
              class="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg border border-border bg-surface text-ink-subtle"
              aria-hidden="true"
            >
              <Coffee class="h-4 w-4" />
            </div>

            <div class="min-w-0 flex-1">
              <p class="text-sm font-semibold text-ink leading-snug">
                {{ item.productName }}
              </p>
              <p
                v-if="item.modifiers.length > 0"
                class="mt-0.5 text-xs text-ink-muted"
              >
                {{ item.modifiers.map((m) => m.name).join(', ') }}
              </p>
              <p
                v-if="item.notes"
                class="mt-0.5 text-xs italic text-ink-subtle"
              >
                {{ t('pos.cart.notePrefix', { note: item.notes }) }}
              </p>
            </div>

            <button
              v-if="!activeOrder"
              type="button"
              class="flex h-11 w-11 shrink-0 items-center justify-center rounded-lg text-ink-subtle hover:bg-danger-bg hover:text-danger-ink cursor-pointer"
              :aria-label="t('pos.cart.removeItem')"
              @click="emit('removeItem', item.lineKey)"
            >
              <Trash2 class="h-4 w-4" />
            </button>
          </div>

          <div class="mt-2.5 flex items-center justify-between gap-2">
            <div
              v-if="!activeOrder"
              class="flex items-center gap-1.5"
            >
              <button
                type="button"
                class="flex h-11 w-11 items-center justify-center rounded-lg border border-border-strong bg-surface text-ink hover:bg-surface-muted cursor-pointer"
                :aria-label="t('pos.cart.decreaseQty')"
                @click="emit('decrementQty', item.lineKey)"
              >
                <Minus class="h-3.5 w-3.5" />
              </button>
              <span class="min-w-7 text-center font-mono text-sm font-bold tabular-nums">
                {{ item.qty }}
              </span>
              <button
                type="button"
                :disabled="item.qty >= item.stockQty"
                class="flex h-11 w-11 items-center justify-center rounded-lg border border-border-strong bg-surface text-ink hover:bg-surface-muted disabled:opacity-40 cursor-pointer disabled:cursor-not-allowed"
                :aria-label="t('pos.cart.increaseQty')"
                @click="emit('incrementQty', item.lineKey)"
              >
                <Plus class="h-3.5 w-3.5" />
              </button>
            </div>
            <span
              v-else
              class="font-mono text-xs font-semibold text-ink-muted tabular-nums"
            >
              {{ item.qty }} × {{ formatIDR(item.unitSellingPrice + item.modifiersTotal) }}
            </span>

            <span class="font-mono text-sm font-bold text-ink tabular-nums">
              {{ formatIDR((item.unitSellingPrice + item.modifiersTotal) * item.qty) }}
            </span>
          </div>
        </li>
      </TransitionGroup>
    </div>

    <!-- Frequently Bought Together (Cross-Sell Strip) -->
    <div
      v-if="!activeOrder && items.length > 0 && (crossSellLoading || crossSellItems.length > 0)"
      class="border-t border-border bg-surface-muted/40 px-4 py-3"
    >
      <div class="mb-2 flex items-center gap-1.5 text-xs font-semibold text-ink-muted">
        <Sparkles class="h-3.5 w-3.5 text-accent" />
        <span>{{ t('pos.crossSell.title') }}</span>
      </div>

      <div
        v-if="crossSellLoading"
        class="flex gap-2"
      >
        <div class="h-12 flex-1 animate-pulse rounded-lg bg-surface-muted" />
        <div class="h-12 flex-1 animate-pulse rounded-lg bg-surface-muted" />
      </div>

      <div
        v-else
        class="flex gap-2 overflow-x-auto pb-0.5"
      >
        <div
          v-for="cs in crossSellItems"
          :key="cs.productId"
          class="flex min-w-44 shrink-0 items-center justify-between gap-2 rounded-lg border border-border bg-surface px-2.5 py-2"
        >
          <div class="min-w-0">
            <p class="truncate text-xs font-semibold text-ink">
              {{ cs.name }}
            </p>
            <p class="font-mono text-[11px] text-ink-muted tabular-nums">
              {{ formatIDR(cs.sellingPrice) }}
            </p>
          </div>
          <Button
            variant="secondary"
            size="sm"
            :disabled="cs.stockQty <= 0"
            @click="emit('addCrossSell', cs)"
          >
            {{ t('pos.crossSell.add') }}
          </Button>
        </div>
      </div>
    </div>

    <!-- Manual Discount Control (collapsed behind toggle pill until clicked, new orders only) -->
    <div
      v-if="!activeOrder && items.length > 0"
      class="border-t border-border bg-surface-muted/30 px-4 py-2.5"
    >
      <button
        type="button"
        class="flex min-h-11 w-full items-center justify-between gap-2 rounded-lg px-1 text-left cursor-pointer"
        :aria-expanded="discountExpanded || discountPercent > 0"
        @click="discountExpanded = !discountExpanded"
      >
        <span class="inline-flex items-center gap-1.5 text-xs font-semibold text-ink-muted">
          <Percent class="h-3.5 w-3.5 text-accent" />
          {{ t('pos.discount.label') }}
          <span
            v-if="discountPercent > 0"
            class="rounded-full bg-accent-soft px-2 py-0.5 font-mono text-[11px] font-semibold text-accent tabular-nums"
          >
            -{{ discountPercent }}%
          </span>
        </span>
        <span class="inline-flex items-center gap-1.5">
          <span
            v-if="discountPercent > 15 && discountPinApproved"
            class="inline-flex items-center gap-1 rounded-full bg-success-bg px-2 py-0.5 text-[11px] font-medium text-success-ink"
          >
            <ShieldCheck class="h-3 w-3" />
            {{ t('pos.discount.pinApproved') }}
          </span>
          <ChevronUp
            v-if="discountExpanded || discountPercent > 0"
            class="h-4 w-4 text-ink-muted"
          />
          <ChevronDown
            v-else
            class="h-4 w-4 text-ink-muted"
          />
        </span>
      </button>

      <div
        v-if="discountExpanded || discountPercent > 0"
        class="mt-2 space-y-2 pb-1"
      >
        <p
          v-if="!(discountPercent > 15 && discountPinApproved)"
          class="text-xs text-ink-subtle"
        >
          {{ t('pos.discount.pinThresholdHint') }}
        </p>

        <div class="flex flex-wrap gap-1.5">
          <button
            v-for="pct in [0, 5, 10, 15, 20]"
            :key="pct"
            type="button"
            class="motion-press min-h-11 rounded-lg border px-3 font-mono text-xs font-semibold tabular-nums transition-colors cursor-pointer"
            :class="
              discountPercent === pct
                ? 'border-primary bg-primary text-primary-fg'
                : 'border-border bg-surface text-ink-muted hover:border-border-strong hover:text-ink'
            "
            @click="emit('applyDiscount', pct)"
          >
            {{ pct === 0 ? t('pos.discount.none') : `${pct}%` }}
          </button>
        </div>

        <form
          class="flex items-center gap-1.5"
          @submit.prevent="applyCustomDiscount"
        >
          <div class="inline-flex min-h-11 items-center rounded-lg border border-border bg-surface p-0.5 text-xs">
            <button
              type="button"
              class="min-h-9 min-w-9 rounded-md px-2 py-1 font-semibold transition-colors cursor-pointer"
              :class="discountMode === 'percent' ? 'bg-primary text-primary-fg' : 'text-ink-muted'"
              @click="discountMode = 'percent'"
            >
              %
            </button>
            <button
              type="button"
              class="min-h-9 min-w-9 rounded-md px-2 py-1 font-semibold transition-colors cursor-pointer"
              :class="discountMode === 'amount' ? 'bg-primary text-primary-fg' : 'text-ink-muted'"
              @click="discountMode = 'amount'"
            >
              IDR
            </button>
          </div>

          <input
            v-model="customDiscountInput"
            type="text"
            inputmode="numeric"
            :placeholder="
              discountMode === 'percent'
                ? t('pos.discount.percentPlaceholder')
                : t('pos.discount.amountPlaceholder')
            "
            class="min-h-11 min-w-0 flex-1 rounded-lg border border-border-strong bg-surface px-2.5 font-mono text-xs text-ink tabular-nums focus:border-accent focus:outline-none"
          >
          <Button
            type="submit"
            variant="secondary"
            size="md"
            :disabled="!customDiscountInput.trim()"
          >
            {{ t('pos.discount.apply') }}
          </Button>
        </form>
      </div>
    </div>

    <!-- Totals & Actions -->
    <div class="space-y-3 border-t border-border p-4">
      <div class="space-y-1.5 text-sm">
        <div class="flex items-center justify-between text-ink-muted">
          <span>{{ t('pos.cart.subtotal') }}</span>
          <span class="font-mono tabular-nums">{{ formatIDR(pricing.subtotal) }}</span>
        </div>
        <div
          v-if="pricing.discountPercent > 0"
          class="flex items-center justify-between text-accent"
        >
          <span>{{ t('pos.cart.discount', { percent: pricing.discountPercent }) }}</span>
          <span class="font-mono tabular-nums">-{{ formatIDR(pricing.discountAmount) }}</span>
        </div>
        <div
          v-if="orderType === 'DINE_IN'"
          class="flex items-center justify-between text-ink-muted"
        >
          <span>{{ t('pos.cart.serviceCharge') }}</span>
          <span class="font-mono tabular-nums">{{ formatIDR(pricing.serviceCharge) }}</span>
        </div>
        <div class="flex items-center justify-between text-ink-muted">
          <span>{{ t('pos.cart.pb1Tax') }}</span>
          <span class="font-mono tabular-nums">{{ formatIDR(pricing.taxAmount) }}</span>
        </div>
        <div class="flex items-center justify-between border-t border-dashed border-border-strong pt-2 text-base font-bold text-ink">
          <span>{{ t('pos.cart.grandTotal') }}</span>
          <span class="font-mono tabular-nums">{{ formatIDR(pricing.grandTotal) }}</span>
        </div>
      </div>

      <div class="grid grid-cols-1 gap-2 sm:grid-cols-2">
        <Button
          v-if="activeOrder"
          variant="danger"
          :loading="cancellingOrder"
          :disabled="disabled"
          @click="emit('cancelOrder')"
        >
          <XCircle class="h-4 w-4" />
          {{ cancellingOrder ? t('pos.cart.cancelling') : t('pos.cart.cancelOrder') }}
        </Button>

        <Button
          v-else
          variant="outline"
          :loading="holdingOrder"
          :disabled="!canHoldBill"
          @click="emit('holdBill')"
        >
          <BookmarkCheck class="h-4 w-4" />
          {{ holdingOrder ? t('pos.cart.holding') : t('pos.cart.holdBill') }}
        </Button>

        <Button
          variant="primary"
          :disabled="!canCheckout"
          @click="emit('checkout')"
        >
          <CreditCard class="h-4 w-4" />
          {{ t('pos.cart.checkoutCta') }}
        </Button>
      </div>
    </div>
  </aside>
</template>
