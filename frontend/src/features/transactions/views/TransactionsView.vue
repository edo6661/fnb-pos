<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useQuery, useQueryClient } from '@tanstack/vue-query'
import { Ban, Printer, RefreshCw, Search, X } from '@lucide/vue'
import {
  Button,
  DataTable,
  QueryErrorState,
  StatusBadge,
  type DataTableColumn,
} from '@/components/ui'
import ThermalReceiptModal from '@/features/pos/components/ThermalReceiptModal.vue'
import type { Order, OrderStatus, PaymentMethod } from '@/features/pos/types/pos.types'
import { useAuthStore } from '@/stores/authStore'
import { formatIDR } from '@/lib/formatIDR'
import { formatWIB, todayWIBDateString } from '@/lib/formatWIB'
import { getApiErrorMessage } from '@/lib/errorMapper'
import { notify } from '@/lib/notify'
import { transactionApi } from '../api/transactionApi'
import type { OrderListFilters, TransactionRow } from '../types/transaction.types'
import VoidOrderModal from '../components/VoidOrderModal.vue'

const { t } = useI18n()
const authStore = useAuthStore()
const queryClient = useQueryClient()

const filters = reactive<OrderListFilters>({
  status: '',
  paymentMethod: '',
  fromDate: '',
  toDate: '',
  search: '',
})

const receiptModalOpen = ref(false)
const selectedReceiptOrder = ref<Order | null>(null)
const voidModalOpen = ref(false)
const selectedVoidOrder = ref<Order | null>(null)

const ordersQuery = useQuery({
  queryKey: computed(() => [
    'orders',
    authStore.activeBranchId,
    filters.status,
    filters.paymentMethod,
    filters.fromDate,
    filters.toDate,
    filters.search,
  ]),
  queryFn: () => transactionApi.listOrders({ ...filters }),
})

const orders = computed<TransactionRow[]>(() =>
  (ordersQuery.data.value ?? []).map((o) => ({ ...o }) as TransactionRow),
)

const branchNameMap = computed(() => {
  const map = new Map<string, string>()
  for (const b of authStore.branches) {
    map.set(b.id, b.name)
  }
  if (authStore.user?.assignedBranch) {
    map.set(authStore.user.assignedBranch.id, authStore.user.assignedBranch.name)
  }
  return map
})

const columns = computed<DataTableColumn<TransactionRow>[]>(() => [
  { key: 'orderNumber', label: t('transactions.table.orderNumber'), mono: true },
  { key: 'createdAt', label: t('transactions.table.createdAt'), mono: true },
  { key: 'branchId', label: t('transactions.table.branch') },
  { key: 'paymentMethod', label: t('transactions.table.payment') },
  { key: 'grandTotal', label: t('transactions.table.total'), align: 'right', mono: true },
  { key: 'status', label: t('transactions.table.status') },
  { key: 'actions', label: t('transactions.table.actions'), align: 'right' },
])

const statusOptions: OrderStatus[] = [
  'PAID',
  'VOIDED',
  'OPEN_BILL',
  'PENDING_PAYMENT',
  'CANCELLED',
]

const paymentOptions: PaymentMethod[] = ['CASH', 'QRIS']

function statusVariant(status: OrderStatus): 'success' | 'warning' | 'danger' | 'neutral' {
  switch (status) {
    case 'PAID':
      return 'success'
    case 'OPEN_BILL':
    case 'PENDING_PAYMENT':
      return 'warning'
    case 'VOIDED':
    case 'CANCELLED':
      return 'danger'
    default:
      return 'neutral'
  }
}

function resolveBranchName(branchId: string): string {
  return branchNameMap.value.get(branchId) ?? 'KopiNusa'
}

function setTodayWibFilter(): void {
  const today = todayWIBDateString()
  filters.fromDate = today
  filters.toDate = today
}

function clearFilters(): void {
  filters.status = ''
  filters.paymentMethod = ''
  filters.fromDate = ''
  filters.toDate = ''
  filters.search = ''
}

function openReceipt(order: TransactionRow): void {
  selectedReceiptOrder.value = order
  receiptModalOpen.value = true
}

function openVoid(order: TransactionRow): void {
  selectedVoidOrder.value = order
  voidModalOpen.value = true
}

function handleVoided(): void {
  notify(t('transactions.notifications.voided'), 'success')
  void queryClient.invalidateQueries({ queryKey: ['orders'] })
  void queryClient.invalidateQueries({ queryKey: ['current-shift'] })
  void queryClient.invalidateQueries({ queryKey: ['shifts'] })
  void queryClient.invalidateQueries({ queryKey: ['pos-menus'] })
}
</script>

<template>
  <div class="space-y-6">
    <!-- Page Header -->
    <div class="flex flex-wrap items-center justify-between gap-4">
      <div>
        <h1 class="text-xl font-bold tracking-tight text-ink">
          {{ t('transactions.title') }}
        </h1>
        <p class="mt-0.5 text-sm text-ink-muted">
          {{ t('transactions.subtitle') }}
        </p>
      </div>

      <Button
        variant="outline"
        size="md"
        :loading="ordersQuery.isFetching.value"
        @click="ordersQuery.refetch()"
      >
        <RefreshCw
          class="h-4 w-4"
          aria-hidden="true"
        />
        <span>{{ t('actions.refresh') }}</span>
      </Button>
    </div>

    <!-- Filter Bar -->
    <div class="rounded-2xl border border-border bg-surface p-4">
      <div class="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-6">
        <div class="relative lg:col-span-2">
          <Search
            class="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-ink-subtle"
            aria-hidden="true"
          />
          <input
            v-model="filters.search"
            type="search"
            :placeholder="t('transactions.filters.searchPlaceholder')"
            class="h-10 w-full rounded-lg border border-border-strong bg-surface pr-3 pl-9 text-sm text-ink placeholder:text-ink-subtle focus:border-accent focus:outline-none"
          >
        </div>

        <select
          v-model="filters.status"
          :aria-label="t('transactions.filters.statusLabel')"
          class="h-10 rounded-lg border border-border-strong bg-surface px-3 text-sm text-ink focus:border-accent focus:outline-none"
        >
          <option value="">
            {{ t('transactions.filters.allStatuses') }}
          </option>
          <option
            v-for="s in statusOptions"
            :key="s"
            :value="s"
          >
            {{ t(`transactions.status.${s}`) }}
          </option>
        </select>

        <select
          v-model="filters.paymentMethod"
          :aria-label="t('transactions.filters.paymentLabel')"
          class="h-10 rounded-lg border border-border-strong bg-surface px-3 text-sm text-ink focus:border-accent focus:outline-none"
        >
          <option value="">
            {{ t('transactions.filters.allPayments') }}
          </option>
          <option
            v-for="p in paymentOptions"
            :key="p"
            :value="p"
          >
            {{ p }}
          </option>
        </select>

        <input
          v-model="filters.fromDate"
          type="date"
          :aria-label="t('transactions.filters.fromDate')"
          class="h-10 rounded-lg border border-border-strong bg-surface px-3 font-mono text-xs text-ink focus:border-accent focus:outline-none"
        >

        <input
          v-model="filters.toDate"
          type="date"
          :aria-label="t('transactions.filters.toDate')"
          class="h-10 rounded-lg border border-border-strong bg-surface px-3 font-mono text-xs text-ink focus:border-accent focus:outline-none"
        >
      </div>

      <div class="mt-3 flex flex-wrap items-center justify-between gap-2 text-xs">
        <div class="flex items-center gap-2">
          <button
            type="button"
            class="rounded-md border border-border bg-surface-muted px-2.5 py-1 font-medium text-ink hover:border-border-strong cursor-pointer"
            @click="setTodayWibFilter"
          >
            {{ t('transactions.filters.todayWib') }}
          </button>
          <button
            type="button"
            class="inline-flex items-center gap-1 rounded-md px-2 py-1 font-medium text-ink-muted hover:text-ink cursor-pointer"
            @click="clearFilters"
          >
            <X
              class="h-3.5 w-3.5"
              aria-hidden="true"
            />
            <span>{{ t('transactions.filters.clear') }}</span>
          </button>
        </div>

        <span class="font-mono text-ink-muted tabular-nums">
          {{ t('transactions.filters.resultCount', { count: orders.length }) }}
        </span>
      </div>
    </div>

    <!-- Orders Table -->
    <QueryErrorState
      v-if="ordersQuery.isError.value"
      :message="getApiErrorMessage(ordersQuery.error.value)"
      @retry="ordersQuery.refetch()"
    />

    <DataTable
      v-else
      :columns="columns"
      :rows="orders"
      :loading="ordersQuery.isLoading.value"
      :empty-title="t('transactions.empty.title')"
      :empty-description="t('transactions.empty.description')"
    >
      <template #cell-orderNumber="{ row }">
        <div class="space-y-0.5">
          <div class="font-mono text-xs font-bold text-ink tabular-nums">
            {{ row.orderNumber }}
          </div>
          <div class="text-[11px] text-ink-muted">
            {{ row.orderType === 'DINE_IN' ? t('pos.orderType.dineIn') : t('pos.orderType.takeAway') }}
          </div>
        </div>
      </template>

      <template #cell-createdAt="{ row }">
        <span class="font-mono text-xs text-ink-muted tabular-nums">
          {{ formatWIB(row.createdAt, 'datetime') }}
        </span>
      </template>

      <template #cell-branchId="{ row }">
        <span class="text-xs font-medium text-ink">
          {{ resolveBranchName(row.branchId) }}
        </span>
      </template>

      <template #cell-paymentMethod="{ row }">
        <span class="font-mono text-xs font-semibold text-ink">
          {{ row.paymentMethod ?? '—' }}
        </span>
      </template>

      <template #cell-grandTotal="{ row }">
        <span class="font-mono font-semibold text-ink tabular-nums">
          {{ formatIDR(row.grandTotal) }}
        </span>
      </template>

      <template #cell-status="{ row }">
        <div class="space-y-1">
          <StatusBadge
            :variant="statusVariant(row.status)"
            :label="t(`transactions.status.${row.status}`)"
          />
          <p
            v-if="row.status === 'VOIDED' && row.voidReason"
            class="max-w-[180px] truncate text-[11px] text-danger"
            :title="row.voidReason"
          >
            {{ row.voidReason }}
          </p>
        </div>
      </template>

      <template #cell-actions="{ row }">
        <div class="inline-flex items-center justify-end gap-1.5">
          <Button
            variant="outline"
            size="sm"
            :title="t('transactions.actions.reprint')"
            @click="openReceipt(row)"
          >
            <Printer
              class="h-3.5 w-3.5"
              aria-hidden="true"
            />
            <span>{{ t('transactions.actions.receipt') }}</span>
          </Button>

          <Button
            v-if="row.status === 'PAID'"
            variant="danger"
            size="sm"
            @click="openVoid(row)"
          >
            <Ban
              class="h-3.5 w-3.5"
              aria-hidden="true"
            />
            <span>{{ t('transactions.actions.void') }}</span>
          </Button>
        </div>
      </template>
    </DataTable>

    <ThermalReceiptModal
      v-model:open="receiptModalOpen"
      :order="selectedReceiptOrder"
      :branch-name="selectedReceiptOrder ? resolveBranchName(selectedReceiptOrder.branchId) : 'KopiNusa'"
    />

    <VoidOrderModal
      v-model:open="voidModalOpen"
      :order="selectedVoidOrder"
      @voided="handleVoided"
    />
  </div>
</template>
