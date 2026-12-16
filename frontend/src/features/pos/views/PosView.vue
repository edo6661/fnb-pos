<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import axios from 'axios'
import { AlertTriangle, Clock, ReceiptText } from '@lucide/vue'
import OperationalBranchGuardBanner from '@/components/layout/OperationalBranchGuardBanner.vue'
import {
  Button,
  ConfirmDialog,
  Dialog,
  QueryErrorState,
} from '@/components/ui'
import { getApiErrorMessage } from '@/lib/errorMapper'
import { formatIDR } from '@/lib/formatIDR'
import { notify } from '@/lib/notify'
import { useAuthStore } from '@/stores/authStore'
import { masterApi } from '@/features/master/api/masterApi'
import type { DiningTable, MenuItem } from '@/features/master/types/master.types'
import TableMapGrid from '@/features/tables/components/TableMapGrid.vue'
import { posApi } from '../api/posApi'
import ModifierModal from '../components/ModifierModal.vue'
import PosCartPanel from '../components/PosCartPanel.vue'
import PosMenuGrid from '../components/PosMenuGrid.vue'
import type {
  CartLineItem,
  CartModifierSelection,
  CrossSellSuggestion,
  Order,
  OrderType,
} from '../types/pos.types'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const queryClient = useQueryClient()

const orderType = ref<OrderType>('DINE_IN')
const selectedTableId = ref<string | null>(null)
const activeOrder = ref<Order | null>(null)
const cartItems = ref<CartLineItem[]>([])
const shiftMissingBanner = ref(false)

const modifierModalOpen = ref(false)
const pendingMenuItem = ref<MenuItem | null>(null)
const tablePickerOpen = ref(false)
const cancelConfirmOpen = ref(false)

const isOperationalDisabled = computed(() => authStore.isAllBranchesMode)

const categoriesQuery = useQuery({
  queryKey: computed(() => ['categories', 'active']),
  queryFn: () => masterApi.listCategories(true),
})

const menusQuery = useQuery({
  queryKey: computed(() => ['menus', authStore.activeBranchId, 'pos']),
  queryFn: () => masterApi.listMenus({ activeOnly: true }),
  enabled: computed(() => !authStore.isAllBranchesMode),
})

const tablesQuery = useQuery({
  queryKey: computed(() => ['tables', authStore.activeBranchId, 'active-only']),
  queryFn: () => masterApi.listTables(true),
  enabled: computed(() => !authStore.isAllBranchesMode),
})

const openBillsQuery = useQuery({
  queryKey: computed(() => ['pos-orders', authStore.activeBranchId, 'OPEN_BILL']),
  queryFn: () => posApi.listOrders('OPEN_BILL'),
  enabled: computed(() => !authStore.isAllBranchesMode),
})

const cartProductIds = computed(() => {
  const unique = new Set(cartItems.value.map((i) => i.productId))
  return Array.from(unique)
})

const crossSellQuery = useQuery({
  queryKey: computed(() => [
    'pos-cross-sell',
    authStore.activeBranchId,
    cartProductIds.value.slice().sort().join(','),
  ]),
  queryFn: () => posApi.getCrossSell(cartProductIds.value),
  enabled: computed(
    () =>
      !authStore.isAllBranchesMode &&
      activeOrder.value === null &&
      cartProductIds.value.length > 0,
  ),
})

const selectedTable = computed<DiningTable | null>(() => {
  const targetId = activeOrder.value?.tableId ?? selectedTableId.value
  if (!targetId) return null
  return (tablesQuery.data.value ?? []).find((tbl) => tbl.id === targetId) ?? null
})

function buildLineKey(
  productId: string,
  modifiers: CartModifierSelection[],
  notes: string,
): string {
  const modIds = modifiers
    .map((m) => m.id)
    .slice()
    .sort()
    .join(',')
  return `${productId}::${modIds}::${notes}`
}

function addItemToCart(
  item: MenuItem,
  qty: number,
  modifiers: CartModifierSelection[],
  notes: string,
): void {
  if (activeOrder.value) {
    resetToNewOrder()
  }
  const lineKey = buildLineKey(item.id, modifiers, notes)
  const existing = cartItems.value.find((line) => line.lineKey === lineKey)
  if (existing) {
    if (existing.qty + qty > item.stockQty) {
      notify.warning(t('pos.messages.stockLimitReached', { qty: item.stockQty }))
      return
    }
    existing.qty += qty
    return
  }

  if (qty > item.stockQty) {
    notify.warning(t('pos.messages.stockLimitReached', { qty: item.stockQty }))
    return
  }

  const modifiersTotal = modifiers.reduce((s, m) => s + m.priceDelta, 0)
  cartItems.value.push({
    lineKey,
    productId: item.id,
    productName: item.name,
    sku: item.sku,
    imagePath: item.imagePath,
    unitSellingPrice: item.sellingPrice,
    modifiersTotal,
    qty,
    stockQty: item.stockQty,
    notes,
    modifiers,
  })
}

function handleMenuSelect(item: MenuItem): void {
  if (item.stockQty <= 0) return
  const hasActiveModifiers = (item.modifierGroups ?? []).some((g) =>
    g.modifiers.some((m) => m.active && m.id),
  )
  if (hasActiveModifiers) {
    pendingMenuItem.value = item
    modifierModalOpen.value = true
    return
  }
  addItemToCart(item, 1, [], '')
}

function handleModifierConfirm(payload: {
  item: MenuItem
  qty: number
  modifiers: CartModifierSelection[]
  notes: string
}): void {
  addItemToCart(payload.item, payload.qty, payload.modifiers, payload.notes)
}

function handleAddCrossSell(cs: CrossSellSuggestion): void {
  const fullMenu = (menusQuery.data.value ?? []).find((m) => m.id === cs.productId)
  if (fullMenu) {
    handleMenuSelect(fullMenu)
    return
  }
  addItemToCart(
    {
      id: cs.productId,
      categoryId: '',
      sku: cs.sku,
      slug: '',
      name: cs.name,
      description: null,
      sellingPrice: cs.sellingPrice,
      costPrice: 0,
      lowStockThreshold: 0,
      imagePath: cs.imagePath,
      promoDiscountPercent: 0,
      stockQty: cs.stockQty,
      active: true,
      modifierGroups: [],
    },
    1,
    [],
    '',
  )
  notify.success(t('pos.crossSell.addedToast', { name: cs.name }))
}

function incrementCartQty(lineKey: string): void {
  const line = cartItems.value.find((i) => i.lineKey === lineKey)
  if (!line) return
  if (line.qty >= line.stockQty) {
    notify.warning(t('pos.messages.stockLimitReached', { qty: line.stockQty }))
    return
  }
  line.qty += 1
}

function decrementCartQty(lineKey: string): void {
  const idx = cartItems.value.findIndex((i) => i.lineKey === lineKey)
  if (idx === -1) return
  const line = cartItems.value[idx]!
  if (line.qty <= 1) {
    cartItems.value.splice(idx, 1)
  } else {
    line.qty -= 1
  }
}

function removeCartItem(lineKey: string): void {
  cartItems.value = cartItems.value.filter((i) => i.lineKey !== lineKey)
}

function clearCart(): void {
  cartItems.value = []
}

function resetToNewOrder(): void {
  activeOrder.value = null
  cartItems.value = []
  selectedTableId.value = null
  if (route.query.orderId || route.query.tableId) {
    void router.replace({ name: 'pos' })
  }
}

function loadOpenBillIntoCart(order: Order): void {
  activeOrder.value = order
  orderType.value = order.orderType
  selectedTableId.value = order.tableId
  cartItems.value = order.items.map((item) => ({
    lineKey: item.id,
    productId: item.productId,
    productName: item.productName,
    sku: '',
    imagePath: null,
    unitSellingPrice: item.unitSellingPrice,
    modifiersTotal: item.modifiersTotal,
    qty: item.qty,
    stockQty: item.qty,
    notes: item.notes ?? '',
    modifiers: item.modifiers.map((m) => ({
      id: m.modifierId,
      groupName: m.groupName,
      name: m.modifierName,
      priceDelta: m.priceDelta,
    })),
  }))
}

function isShiftNotOpenError(err: unknown): boolean {
  if (!axios.isAxiosError(err)) return false
  const code = (err.response?.data as { error?: { code?: string } } | undefined)?.error?.code
  return code === 'NO_OPEN_SHIFT' || code === 'SHIFT_NOT_OPEN'
}

const holdBillMutation = useMutation({
  mutationFn: () =>
    posApi.createOrder({
      orderType: orderType.value,
      tableId: orderType.value === 'DINE_IN' ? selectedTableId.value : null,
      discountPercent: 0,
      paymentMethod: null,
      items: cartItems.value.map((i) => ({
        productId: i.productId,
        qty: i.qty,
        modifierIds: i.modifiers.map((m) => m.id),
        notes: i.notes || null,
      })),
    }),
  onSuccess: async (created) => {
    shiftMissingBanner.value = false
    notify.success(t('pos.messages.holdSuccess', { orderNumber: created.orderNumber }))
    resetToNewOrder()
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['tables'] }),
      queryClient.invalidateQueries({ queryKey: ['pos-orders'] }),
    ])
  },
  onError: (err) => {
    if (isShiftNotOpenError(err)) {
      shiftMissingBanner.value = true
    }
    notify.error(getApiErrorMessage(err))
  },
})

const cancelOrderMutation = useMutation({
  mutationFn: async () => {
    if (!activeOrder.value) throw new Error('No active order')
    return posApi.cancelOrder(activeOrder.value.id)
  },
  onSuccess: async (cancelled) => {
    cancelConfirmOpen.value = false
    notify.success(t('pos.messages.cancelSuccess', { orderNumber: cancelled.orderNumber }))
    resetToNewOrder()
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['tables'] }),
      queryClient.invalidateQueries({ queryKey: ['pos-orders'] }),
    ])
  },
  onError: (err) => {
    cancelConfirmOpen.value = false
    notify.error(getApiErrorMessage(err))
  },
})

function handleUpdateOrderType(nextType: OrderType): void {
  orderType.value = nextType
  if (nextType === 'TAKE_AWAY') {
    selectedTableId.value = null
  }
}

function handleTablePicked(table: DiningTable): void {
  selectedTableId.value = table.id
  orderType.value = 'DINE_IN'
  tablePickerOpen.value = false
}

// sync route query (?tableId=... or ?orderId=...)
watch(
  () => [route.query.tableId, route.query.orderId, authStore.activeBranchId] as const,
  async ([tableId, orderId]) => {
    if (authStore.isAllBranchesMode) return
    if (typeof orderId === 'string' && orderId) {
      try {
        const order = await posApi.getOrder(orderId)
        loadOpenBillIntoCart(order)
      } catch (err) {
        notify.error(getApiErrorMessage(err))
      }
      return
    }
    if (typeof tableId === 'string' && tableId) {
      activeOrder.value = null
      orderType.value = 'DINE_IN'
      selectedTableId.value = tableId
    }
  },
  { immediate: true },
)

watch(
  () => authStore.activeBranchId,
  () => {
    shiftMissingBanner.value = false
    resetToNewOrder()
  },
)
</script>

<template>
  <div class="space-y-5">
    <OperationalBranchGuardBanner />

    <!-- No Open Shift Banner -->
    <div
      v-if="shiftMissingBanner"
      role="alert"
      class="rounded-xl border border-warning-border bg-warning-bg p-4 text-warning-ink"
    >
      <div class="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div class="flex items-start gap-3">
          <AlertTriangle class="mt-0.5 h-5 w-5 shrink-0" />
          <div>
            <p class="text-sm font-semibold">
              {{ t('pos.shiftBannerTitle') }}
            </p>
            <p class="mt-0.5 text-xs opacity-90">
              {{ t('pos.shiftBannerDesc') }}
            </p>
          </div>
        </div>
        <Button
          variant="outline"
          size="sm"
          @click="router.push({ name: 'shifts' })"
        >
          <Clock class="h-3.5 w-3.5" />
          {{ t('pos.goToShifts') }}
        </Button>
      </div>
    </div>

    <!-- Header + Active Open Bills Strip -->
    <div class="flex flex-col gap-3 lg:flex-row lg:items-center lg:justify-between">
      <div>
        <h1 class="text-2xl font-bold tracking-tight text-ink">
          {{ t('pos.title') }}
        </h1>
        <p class="mt-0.5 text-sm text-ink-muted">
          {{ t('pos.subtitle') }}
        </p>
      </div>

      <div
        v-if="!isOperationalDisabled && (openBillsQuery.data.value?.length ?? 0) > 0"
        class="flex items-center gap-2 overflow-x-auto pb-1"
      >
        <span class="shrink-0 text-xs font-semibold text-ink-muted">
          {{ t('pos.openBillsTab', { count: openBillsQuery.data.value?.length ?? 0 }) }}:
        </span>
        <button
          v-for="bill in openBillsQuery.data.value"
          :key="bill.id"
          type="button"
          class="motion-press inline-flex min-h-9 shrink-0 items-center gap-1.5 rounded-lg border px-2.5 text-xs font-medium transition-colors cursor-pointer"
          :class="
            activeOrder?.id === bill.id
              ? 'border-accent bg-accent-soft text-accent'
              : 'border-border bg-surface text-ink hover:border-border-strong'
          "
          @click="loadOpenBillIntoCart(bill)"
        >
          <ReceiptText class="h-3.5 w-3.5" />
          <span class="font-mono">{{ bill.orderNumber }}</span>
          <span class="font-mono font-bold tabular-nums">
            · {{ formatIDR(bill.grandTotal) }}
          </span>
        </button>
      </div>
    </div>

    <template v-if="!isOperationalDisabled">
      <QueryErrorState
        v-if="menusQuery.isError.value"
        :error="menusQuery.error.value"
        @retry="menusQuery.refetch()"
      />

      <div
        v-else
        class="grid grid-cols-1 gap-6 lg:grid-cols-12 lg:items-start"
      >
        <div class="lg:col-span-7 xl:col-span-8">
          <PosMenuGrid
            :categories="categoriesQuery.data.value ?? []"
            :menus="menusQuery.data.value ?? []"
            :loading="menusQuery.isLoading.value"
            @select="handleMenuSelect"
          />
        </div>

        <div class="lg:col-span-5 xl:col-span-4 lg:sticky lg:top-6">
          <PosCartPanel
            :order-type="orderType"
            :selected-table="selectedTable"
            :active-order="activeOrder"
            :items="cartItems"
            :cross-sell-items="crossSellQuery.data.value ?? []"
            :cross-sell-loading="crossSellQuery.isFetching.value"
            :holding-order="holdBillMutation.isPending.value"
            :cancelling-order="cancelOrderMutation.isPending.value"
            :disabled="isOperationalDisabled"
            @update:order-type="handleUpdateOrderType"
            @open-table-picker="tablePickerOpen = true"
            @increment-qty="incrementCartQty"
            @decrement-qty="decrementCartQty"
            @remove-item="removeCartItem"
            @clear-cart="clearCart"
            @add-cross-sell="handleAddCrossSell"
            @hold-bill="holdBillMutation.mutate()"
            @cancel-order="cancelConfirmOpen = true"
            @new-order="resetToNewOrder"
          />
        </div>
      </div>
    </template>

    <!-- Modifier Selection Modal -->
    <ModifierModal
      v-model:open="modifierModalOpen"
      :item="pendingMenuItem"
      @confirm="handleModifierConfirm"
    />

    <!-- Dine-In Table Picker Modal -->
    <Dialog
      v-model:open="tablePickerOpen"
      :title="t('pos.tablePickerTitle')"
      :description="t('pos.tablePickerDesc')"
      max-width-class="max-w-3xl"
    >
      <TableMapGrid
        :tables="tablesQuery.data.value ?? []"
        :loading="tablesQuery.isLoading.value"
        :picker-mode="true"
        :selected-table-id="selectedTableId"
        @select-available="handleTablePicked"
      />
    </Dialog>

    <!-- Cancel Open Bill Confirm Dialog -->
    <ConfirmDialog
      v-model:open="cancelConfirmOpen"
      :title="t('pos.confirmCancel.title')"
      :description="
        t('pos.confirmCancel.description', {
          orderNumber: activeOrder?.orderNumber ?? '',
        })
      "
      :confirm-label="t('pos.cart.cancelOrder')"
      confirm-variant="danger"
      :loading="cancelOrderMutation.isPending.value"
      @confirm="cancelOrderMutation.mutate()"
    />
  </div>
</template>
