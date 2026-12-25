<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import axios from 'axios'
import { AlertTriangle, ChevronUp, Clock, QrCode, ReceiptText, ShoppingBag, X } from '@lucide/vue'
import {
  DialogClose,
  DialogContent,
  DialogDescription,
  DialogOverlay,
  DialogPortal,
  DialogRoot,
  DialogTitle,
} from 'reka-ui'
import {
  Button,
  ConfirmDialog,
  Dialog,
  PinPromptModal,
  QueryErrorState,
} from '@/components/ui'
import { getApiErrorMessage } from '@/lib/errorMapper'
import { formatIDR } from '@/lib/formatIDR'
import { notify } from '@/lib/notify'
import { useAuthStore } from '@/stores/authStore'
import { masterApi } from '@/features/master/api/masterApi'
import type { DiningTable, MenuItem } from '@/features/master/types/master.types'
import { shiftApi } from '@/features/shifts/api/shiftApi'
import TableMapGrid from '@/features/tables/components/TableMapGrid.vue'
import { posApi } from '../api/posApi'
import CheckoutModal from '../components/CheckoutModal.vue'
import ModifierModal from '../components/ModifierModal.vue'
import PosCartPanel from '../components/PosCartPanel.vue'
import PosMenuGrid from '../components/PosMenuGrid.vue'
import ThermalReceiptModal from '../components/ThermalReceiptModal.vue'
import { calculatePosPricing } from '../utils/pricing'
import type {
  CartLineItem,
  CartModifierSelection,
  CrossSellSuggestion,
  Order,
  OrderType,
  QrisInitResponse,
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

const discountPercent = ref(0)
const supervisorPin = ref<string | null>(null)
const pendingDiscountPercent = ref<number | null>(null)
const pinModalOpen = ref(false)
const pinError = ref<string | null>(null)
const pinLoading = ref(false)

const checkoutModalOpen = ref(false)
const checkoutError = ref<string | null>(null)
const qrisInit = ref<QrisInitResponse | null>(null)

const receiptModalOpen = ref(false)
const completedOrder = ref<Order | null>(null)
const completedTableName = ref<string | null>(null)

const modifierModalOpen = ref(false)
const pendingMenuItem = ref<MenuItem | null>(null)
const tablePickerOpen = ref(false)
const cancelConfirmOpen = ref(false)
const mobileCartOpen = ref(false)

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
  queryKey: computed(() => ['pos-orders', authStore.activeBranchId, 'UNPAID']),
  // a pending QRIS take away has no table, so this list is the only way back to it
  queryFn: async () => {
    const [openBills, pendingQris] = await Promise.all([
      posApi.listOrders('OPEN_BILL'),
      posApi.listOrders('PENDING_PAYMENT'),
    ])
    return [...openBills, ...pendingQris]
  },
  enabled: computed(() => !authStore.isAllBranchesMode),
})

const currentShiftQuery = useQuery({
  queryKey: computed(() => ['shifts', 'current', authStore.activeBranchId]),
  queryFn: () => shiftApi.getCurrentShift(),
  enabled: computed(() => !authStore.isAllBranchesMode),
})

const showShiftMissingBanner = computed(
  () =>
    shiftMissingBanner.value ||
    (!authStore.isAllBranchesMode &&
      currentShiftQuery.isSuccess.value &&
      currentShiftQuery.data.value === null),
)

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
  discountPercent.value = 0
  supervisorPin.value = null
  pendingDiscountPercent.value = null
  qrisInit.value = null
  checkoutError.value = null
  mobileCartOpen.value = false
  if (route.query.orderId || route.query.tableId) {
    void router.replace({ name: 'pos' })
  }
}

function loadOpenBillIntoCart(order: Order): void {
  const menuById = new Map((menusQuery.data.value ?? []).map((m) => [m.id, m]))
  activeOrder.value = order
  orderType.value = order.orderType
  selectedTableId.value = order.tableId
  cartItems.value = order.items.map((item) => ({
    lineKey: item.id,
    productId: item.productId,
    productName: item.productName,
    sku: menuById.get(item.productId)?.sku ?? '',
    imagePath: menuById.get(item.productId)?.imagePath ?? null,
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

function extractErrorCode(err: unknown): string | undefined {
  if (!axios.isAxiosError(err)) return undefined
  return (err.response?.data as { error?: { code?: string } } | undefined)?.error?.code
}

function isShiftNotOpenError(err: unknown): boolean {
  const code = extractErrorCode(err)
  return code === 'NO_OPEN_SHIFT' || code === 'SHIFT_NOT_OPEN'
}

function isPinError(err: unknown): boolean {
  const code = extractErrorCode(err)
  return code === 'INVALID_SUPERVISOR_PIN' || code === 'SUPERVISOR_PIN_REQUIRED'
}

const checkoutGrandTotal = computed(() => {
  if (activeOrder.value) return activeOrder.value.grandTotal
  return calculatePosPricing(cartItems.value, orderType.value, discountPercent.value).grandTotal
})

const mobileCartItemCount = computed(() =>
  cartItems.value.reduce((sum, item) => sum + item.qty, 0),
)

const showMobileCartBar = computed(
  () =>
    !isOperationalDisabled.value &&
    (cartItems.value.length > 0 || activeOrder.value !== null),
)

const currentBranchName = computed(() => {
  const branch = authStore.branches.find((b) => b.id === authStore.activeBranchId)
  return branch?.name ?? 'KopiNusa'
})

function handleApplyDiscount(targetPercent: number): void {
  const clamped = Math.max(0, Math.min(100, Math.round(targetPercent)))
  if (clamped <= 15) {
    discountPercent.value = clamped
    supervisorPin.value = null
    pendingDiscountPercent.value = null
    return
  }
  if (supervisorPin.value) {
    discountPercent.value = clamped
    return
  }
  pendingDiscountPercent.value = clamped
  pinError.value = null
  mobileCartOpen.value = false
  pinModalOpen.value = true
}

async function handlePinSubmit(pin: string): Promise<void> {
  if (pinLoading.value) return
  pinLoading.value = true
  pinError.value = null
  try {
    await posApi.verifySupervisorPin(pin)
    supervisorPin.value = pin
    if (pendingDiscountPercent.value !== null) {
      discountPercent.value = pendingDiscountPercent.value
      pendingDiscountPercent.value = null
    }
    pinModalOpen.value = false
  } catch (err) {
    pinError.value = getApiErrorMessage(err)
  } finally {
    pinLoading.value = false
  }
}

function buildCreateOrderItems() {
  return cartItems.value.map((i) => ({
    productId: i.productId,
    qty: i.qty,
    modifierIds: i.modifiers.map((m) => m.id),
    notes: i.notes || null,
  }))
}

async function handleOrderSettled(paidOrder: Order): Promise<void> {
  shiftMissingBanner.value = false
  completedOrder.value = paidOrder
  completedTableName.value = selectedTable.value?.name ?? null
  checkoutModalOpen.value = false
  receiptModalOpen.value = true
  resetToNewOrder()
  notify.success(t('pos.checkout.paidToast', { orderNumber: paidOrder.orderNumber }))
  await Promise.all([
    queryClient.invalidateQueries({ queryKey: ['tables'] }),
    queryClient.invalidateQueries({ queryKey: ['pos-orders'] }),
    queryClient.invalidateQueries({ queryKey: ['menus'] }),
  ])
}

const holdBillMutation = useMutation({
  mutationFn: () =>
    posApi.createOrder({
      orderType: orderType.value,
      tableId: orderType.value === 'DINE_IN' ? selectedTableId.value : null,
      discountPercent: discountPercent.value,
      supervisorPin: discountPercent.value > 15 ? supervisorPin.value : null,
      paymentMethod: null,
      items: buildCreateOrderItems(),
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
    } else if (isPinError(err)) {
      supervisorPin.value = null
      pendingDiscountPercent.value = discountPercent.value
      pinError.value = getApiErrorMessage(err)
      pinModalOpen.value = true
    }
    notify.error(getApiErrorMessage(err))
  },
})

const cashCheckoutMutation = useMutation({
  mutationFn: async (amountTendered: number) => {
    if (activeOrder.value) {
      return posApi.checkoutCash(activeOrder.value.id, amountTendered)
    }
    return posApi.createOrder({
      orderType: orderType.value,
      tableId: orderType.value === 'DINE_IN' ? selectedTableId.value : null,
      discountPercent: discountPercent.value,
      supervisorPin: discountPercent.value > 15 ? supervisorPin.value : null,
      paymentMethod: 'CASH',
      amountTendered,
      items: buildCreateOrderItems(),
    })
  },
  onSuccess: handleOrderSettled,
  onError: (err) => {
    const message = getApiErrorMessage(err)
    checkoutError.value = message
    if (isShiftNotOpenError(err)) {
      shiftMissingBanner.value = true
    } else if (isPinError(err)) {
      supervisorPin.value = null
      pendingDiscountPercent.value = discountPercent.value
      pinError.value = message
      checkoutModalOpen.value = false
      pinModalOpen.value = true
    }
  },
})

const qrisInitMutation = useMutation({
  mutationFn: async () => {
    let targetOrder = activeOrder.value
    if (!targetOrder) {
      targetOrder = await posApi.createOrder({
        orderType: orderType.value,
        tableId: orderType.value === 'DINE_IN' ? selectedTableId.value : null,
        discountPercent: discountPercent.value,
        supervisorPin: discountPercent.value > 15 ? supervisorPin.value : null,
        paymentMethod: 'QRIS',
        items: buildCreateOrderItems(),
      })
      activeOrder.value = targetOrder
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['tables'] }),
        queryClient.invalidateQueries({ queryKey: ['pos-orders'] }),
      ])
    }
    return posApi.initiateQris(targetOrder.id)
  },
  onSuccess: (result) => {
    checkoutError.value = null
    qrisInit.value = result
  },
  onError: (err) => {
    const message = getApiErrorMessage(err)
    checkoutError.value = message
    if (isShiftNotOpenError(err)) {
      shiftMissingBanner.value = true
    } else if (isPinError(err)) {
      supervisorPin.value = null
      pendingDiscountPercent.value = discountPercent.value
      pinError.value = message
      checkoutModalOpen.value = false
      pinModalOpen.value = true
    }
  },
})

const qrisWebhookMutation = useMutation({
  mutationFn: async () => {
    if (!qrisInit.value) throw new Error('QRIS session not initialized')
    await posApi.simulateQrisWebhook({
      orderId: qrisInit.value.orderId,
      idempotencyKey: qrisInit.value.idempotencyKey,
      eventType: 'PAYMENT_SUCCESS',
      amount: qrisInit.value.grandTotal,
    })
    return posApi.getOrder(qrisInit.value.orderId)
  },
  onSuccess: handleOrderSettled,
  onError: (err) => {
    checkoutError.value = getApiErrorMessage(err)
  },
})

function openCheckoutModal(): void {
  checkoutError.value = null
  qrisInit.value = null
  mobileCartOpen.value = false
  checkoutModalOpen.value = true
}

function openTablePicker(): void {
  mobileCartOpen.value = false
  tablePickerOpen.value = true
}

function openCancelConfirm(): void {
  mobileCartOpen.value = false
  cancelConfirmOpen.value = true
}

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
    <!-- No Open Shift Banner -->
    <div
      v-if="showShiftMissingBanner"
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
          class="motion-press inline-flex min-h-11 shrink-0 items-center gap-1.5 rounded-lg border px-3 text-xs font-medium transition-colors cursor-pointer"
          :class="
            activeOrder?.id === bill.id
              ? 'border-accent bg-accent-soft text-accent'
              : 'border-border bg-surface text-ink hover:border-border-strong'
          "
          @click="loadOpenBillIntoCart(bill)"
        >
          <QrCode
            v-if="bill.status === 'PENDING_PAYMENT'"
            class="h-3.5 w-3.5"
            :aria-label="t('status.PENDING_PAYMENT')"
          />
          <ReceiptText
            v-else
            class="h-3.5 w-3.5"
          />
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
        <div
          class="lg:col-span-7 xl:col-span-8"
          :class="showMobileCartBar ? 'pb-24 lg:pb-0' : ''"
        >
          <PosMenuGrid
            :categories="categoriesQuery.data.value ?? []"
            :menus="menusQuery.data.value ?? []"
            :loading="menusQuery.isLoading.value"
            @select="handleMenuSelect"
          />
        </div>

        <div class="hidden lg:block lg:col-span-5 xl:col-span-4 lg:sticky lg:top-6">
          <PosCartPanel
            :order-type="orderType"
            :selected-table="selectedTable"
            :active-order="activeOrder"
            :items="cartItems"
            :discount-percent="discountPercent"
            :discount-pin-approved="Boolean(supervisorPin)"
            :cross-sell-items="crossSellQuery.data.value ?? []"
            :cross-sell-loading="crossSellQuery.isFetching.value"
            :holding-order="holdBillMutation.isPending.value"
            :cancelling-order="cancelOrderMutation.isPending.value"
            :disabled="isOperationalDisabled"
            @update:order-type="handleUpdateOrderType"
            @open-table-picker="openTablePicker"
            @increment-qty="incrementCartQty"
            @decrement-qty="decrementCartQty"
            @remove-item="removeCartItem"
            @clear-cart="clearCart"
            @add-cross-sell="handleAddCrossSell"
            @apply-discount="handleApplyDiscount"
            @hold-bill="holdBillMutation.mutate()"
            @cancel-order="openCancelConfirm"
            @checkout="openCheckoutModal"
            @new-order="resetToNewOrder"
          />
        </div>
      </div>

      <!-- Mobile Sticky Bottom Cart Bar (< lg) -->
      <div
        v-if="showMobileCartBar"
        class="fixed inset-x-3 bottom-3 z-30 lg:hidden"
      >
        <button
          type="button"
          class="motion-press flex min-h-14 w-full items-center justify-between gap-3 rounded-xl border border-border-strong bg-surface px-4 py-2.5 text-left text-ink shadow-lg transition-transform cursor-pointer"
          @click="mobileCartOpen = true"
        >
          <div class="flex min-w-0 items-center gap-3">
            <span class="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-accent-soft text-accent">
              <ShoppingBag class="h-4.5 w-4.5" />
            </span>
            <div class="min-w-0">
              <p class="text-xs font-medium text-ink-muted">
                {{ t('pos.cart.itemsCount', { count: mobileCartItemCount }) }}
                <template v-if="selectedTable">
                  · {{ selectedTable.code }}
                </template>
              </p>
              <p class="font-mono text-base font-bold tabular-nums text-ink">
                {{ formatIDR(checkoutGrandTotal) }}
              </p>
            </div>
          </div>

          <span class="inline-flex min-h-11 shrink-0 items-center gap-1.5 rounded-lg bg-accent px-3.5 text-sm font-semibold text-accent-fg">
            <span>{{ t('pos.cart.viewOrder') }}</span>
            <ChevronUp class="h-4 w-4" />
          </span>
        </button>
      </div>

      <!-- Mobile Cart Bottom Drawer (< lg) -->
      <DialogRoot v-model:open="mobileCartOpen">
        <DialogPortal>
          <DialogOverlay class="pos-fade-enter-active fixed inset-0 z-40 bg-black/55 lg:hidden" />
          <DialogContent
            class="fixed inset-x-0 bottom-0 z-50 flex max-h-[90dvh] flex-col rounded-t-2xl border-t border-border-strong bg-surface text-ink shadow-2xl focus:outline-none lg:hidden"
          >
            <div class="flex items-center justify-between border-b border-border px-4 py-3">
              <div>
                <DialogTitle class="text-base font-semibold text-ink">
                  {{ t('pos.cart.title') }}
                </DialogTitle>
                <DialogDescription class="sr-only">
                  {{ t('pos.subtitle') }}
                </DialogDescription>
              </div>
              <DialogClose
                class="flex h-11 w-11 items-center justify-center rounded-lg text-ink-muted hover:bg-surface-muted hover:text-ink cursor-pointer"
                :aria-label="t('actions.close')"
              >
                <X class="h-4 w-4" />
              </DialogClose>
            </div>

            <div class="flex-1 overflow-y-auto p-3">
              <PosCartPanel
                :order-type="orderType"
                :selected-table="selectedTable"
                :active-order="activeOrder"
                :items="cartItems"
                :discount-percent="discountPercent"
                :discount-pin-approved="Boolean(supervisorPin)"
                :cross-sell-items="crossSellQuery.data.value ?? []"
                :cross-sell-loading="crossSellQuery.isFetching.value"
                :holding-order="holdBillMutation.isPending.value"
                :cancelling-order="cancelOrderMutation.isPending.value"
                :disabled="isOperationalDisabled"
                @update:order-type="handleUpdateOrderType"
                @open-table-picker="openTablePicker"
                @increment-qty="incrementCartQty"
                @decrement-qty="decrementCartQty"
                @remove-item="removeCartItem"
                @clear-cart="clearCart"
                @add-cross-sell="handleAddCrossSell"
                @apply-discount="handleApplyDiscount"
                @hold-bill="holdBillMutation.mutate()"
                @cancel-order="openCancelConfirm"
                @checkout="openCheckoutModal"
                @new-order="resetToNewOrder"
              />
            </div>
          </DialogContent>
        </DialogPortal>
      </DialogRoot>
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
      <p class="mb-3 text-xs text-ink-muted">
        {{ t('pos.tableFlowHint') }}
      </p>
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

    <!-- Supervisor PIN Modal (>15% Discount) -->
    <PinPromptModal
      v-model:open="pinModalOpen"
      :title="t('pos.discount.pinTitle')"
      :description="t('pos.discount.pinDesc', { percent: pendingDiscountPercent ?? discountPercent })"
      :loading="pinLoading"
      :error-message="pinError"
      @submit="handlePinSubmit"
    />

    <!-- Cash & QRIS Checkout Modal -->
    <CheckoutModal
      v-model:open="checkoutModalOpen"
      :order-type="orderType"
      :table-label="selectedTable ? `${selectedTable.name} (${selectedTable.code})` : null"
      :grand-total="checkoutGrandTotal"
      :active-order="activeOrder"
      :qris-init="qrisInit"
      :cash-loading="cashCheckoutMutation.isPending.value"
      :qris-init-loading="qrisInitMutation.isPending.value"
      :qris-webhook-loading="qrisWebhookMutation.isPending.value"
      :error-message="checkoutError"
      @pay-cash="cashCheckoutMutation.mutate($event)"
      @initiate-qris="qrisInitMutation.mutate()"
      @simulate-qris-success="qrisWebhookMutation.mutate()"
      @cancel-qris="qrisInit = null"
    />

    <!-- 58mm/80mm Thermal Receipt Preview -->
    <ThermalReceiptModal
      v-model:open="receiptModalOpen"
      :order="completedOrder"
      :branch-name="currentBranchName"
      :table-name="completedTableName"
      :cashier-name="authStore.user?.fullName ?? null"
    />
  </div>
</template>
