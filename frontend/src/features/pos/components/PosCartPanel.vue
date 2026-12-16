<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  Armchair,
  BookmarkCheck,
  Minus,
  Plus,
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
  crossSellItems: CrossSellSuggestion[]
  crossSellLoading?: boolean
  holdingOrder?: boolean
  cancellingOrder?: boolean
  disabled?: boolean
}

const props = withDefaults(defineProps<Props>(), {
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
  holdBill: []
  cancelOrder: []
  newOrder: []
}>()

const { t } = useI18n()

const totalItemCount = computed(() =>
  props.items.reduce((sum, item) => sum + item.qty, 0),
)

const pricing = computed(() =>
  calculatePosPricing(props.items, props.orderType, 0),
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
</script>

<template>
  <aside
    class="flex flex-col rounded-2xl border border-border bg-surface"
  >
    <!-- Cart Header -->
    <div class="flex items-center justify-between gap-2 border-b border-border px-4 py-3.5">
      <div class="flex items-center gap-2 min-w-0">
        <h2 class="text-base font-bold text-ink truncate">
          {{ t('pos.cart.title') }}
        </h2>
        <span
          class="rounded-full bg-surface-muted px-2 py-0.5 font-mono text-xs font-medium text-ink-muted tabular-nums"
        >
          {{ t('pos.cart.itemsCount', { count: totalItemCount }) }}
        </span>
      </div>

      <div class="flex items-center gap-1.5">
        <Button
          v-if="activeOrder"
          variant="ghost"
          size="sm"
          @click="emit('newOrder')"
        >
          {{ t('pos.newOrder') }}
        </Button>
        <Button
          v-else-if="items.length > 0"
          variant="ghost"
          size="sm"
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
          class="motion-press flex min-h-11 items-center justify-center gap-2 rounded-xl border px-3 text-sm font-semibold transition-colors"
          :class="[
            orderType === 'DINE_IN'
              ? 'border-primary bg-primary text-primary-fg'
              : 'border-border bg-surface-muted text-ink-muted hover:text-ink',
            activeOrder ? 'cursor-not-allowed opacity-70' : 'cursor-pointer',
          ]"
          @click="emit('update:orderType', 'DINE_IN')"
        >
          <UtensilsCrossed class="h-4 w-4" />
          {{ t('pos.orderType.DINE_IN') }}
        </button>

        <button
          type="button"
          :disabled="Boolean(activeOrder)"
          class="motion-press flex min-h-11 items-center justify-center gap-2 rounded-xl border px-3 text-sm font-semibold transition-colors"
          :class="[
            orderType === 'TAKE_AWAY'
              ? 'border-primary bg-primary text-primary-fg'
              : 'border-border bg-surface-muted text-ink-muted hover:text-ink',
            activeOrder ? 'cursor-not-allowed opacity-70' : 'cursor-pointer',
          ]"
          @click="emit('update:orderType', 'TAKE_AWAY')"
        >
          <ShoppingBag class="h-4 w-4" />
          {{ t('pos.orderType.TAKE_AWAY') }}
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
          <div class="flex items-start justify-between gap-2">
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
              class="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg text-ink-subtle hover:bg-danger-bg hover:text-danger-ink cursor-pointer"
              :aria-label="t('actions.clear')"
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
                class="flex h-9 w-9 items-center justify-center rounded-lg border border-border-strong bg-surface text-ink hover:bg-surface-muted cursor-pointer"
                :aria-label="t('pos.modifierModal.qtyLabel')"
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
                class="flex h-9 w-9 items-center justify-center rounded-lg border border-border-strong bg-surface text-ink hover:bg-surface-muted disabled:opacity-40 cursor-pointer disabled:cursor-not-allowed"
                :aria-label="t('pos.modifierModal.qtyLabel')"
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

    <!-- Totals & Actions -->
    <div class="space-y-3 border-t border-border p-4">
      <div class="space-y-1.5 text-sm">
        <div class="flex items-center justify-between text-ink-muted">
          <span>{{ t('pos.cart.subtotal') }}</span>
          <span class="font-mono tabular-nums">{{ formatIDR(pricing.subtotal) }}</span>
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

        <!-- Stubbed Checkout CTA — wired to Cash/QRIS modal in S08 -->
        <Button
          variant="primary"
          disabled
          :title="t('pos.cart.checkoutSoonHint')"
        >
          {{ t('pos.cart.checkoutStub') }}
        </Button>
      </div>

      <p class="text-center text-[11px] text-ink-subtle">
        {{ t('pos.cart.checkoutSoonHint') }}
      </p>
    </div>
  </aside>
</template>
