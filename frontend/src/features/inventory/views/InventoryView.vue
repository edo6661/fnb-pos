<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useQuery } from '@tanstack/vue-query'
import {
  AlertTriangle,
  Boxes,
  ClipboardCheck,
  History,
  PackagePlus,
  RefreshCw,
  Search,
  X,
} from '@lucide/vue'
import {
  Button,
  DataTable,
  QueryErrorState,
  StatusBadge,
  type DataTableColumn,
} from '@/components/ui'
import OperationalBranchGuardBanner from '@/components/layout/OperationalBranchGuardBanner.vue'
import { useAuthStore } from '@/stores/authStore'
import { formatIDR } from '@/lib/formatIDR'
import { formatWIB, todayWIBDateString } from '@/lib/formatWIB'
import { cn } from '@/lib/cn'
import { inventoryApi } from '../api/inventoryApi'
import type {
  InventoryStockItem,
  InventoryStockRow,
  StockMutationFilters,
  StockMutationRow,
  StockMutationType,
} from '../types/inventory.types'
import RestockModal from '../components/RestockModal.vue'
import StockOpnameTab from '../components/StockOpnameTab.vue'

const { t } = useI18n()
const authStore = useAuthStore()

type InventoryTab = 'stocks' | 'mutations' | 'opname'
const activeTab = ref<InventoryTab>('stocks')

const stockSearch = ref('')
const lowStockOnly = ref(false)

const mutationFilters = reactive<StockMutationFilters>({
  type: '',
  fromDate: '',
  toDate: '',
})

const restockModalOpen = ref(false)
const selectedRestockItem = ref<InventoryStockItem | null>(null)

const stocksQuery = useQuery({
  queryKey: computed(() => [
    'inventory',
    'stocks',
    authStore.activeBranchId,
    lowStockOnly.value,
    stockSearch.value,
  ]),
  queryFn: () =>
    inventoryApi.listStocks({
      lowStockOnly: lowStockOnly.value,
      search: stockSearch.value,
    }),
})

const mutationsQuery = useQuery({
  queryKey: computed(() => [
    'inventory',
    'mutations',
    authStore.activeBranchId,
    mutationFilters.type,
    mutationFilters.fromDate,
    mutationFilters.toDate,
  ]),
  queryFn: () => inventoryApi.listMutations({ ...mutationFilters }),
  enabled: computed(() => activeTab.value === 'mutations'),
})

const stocks = computed<InventoryStockRow[]>(() =>
  (stocksQuery.data.value ?? []).map((item) => ({ ...item }) as InventoryStockRow),
)

const mutations = computed<StockMutationRow[]>(() =>
  (mutationsQuery.data.value ?? []).map((item) => ({ ...item }) as StockMutationRow),
)

const lowStockCount = computed(
  () => (stocksQuery.data.value ?? []).filter((item) => item.lowStock && item.stockQty > 0).length,
)

const outOfStockCount = computed(
  () => (stocksQuery.data.value ?? []).filter((item) => item.stockQty <= 0).length,
)

const stockColumns = computed<DataTableColumn<InventoryStockRow>[]>(() => {
  const cols: DataTableColumn<InventoryStockRow>[] = []
  if (authStore.isAllBranchesMode) {
    cols.push({ key: 'branchName', label: t('inventory.stocks.colBranch') })
  }
  cols.push(
    { key: 'sku', label: t('inventory.stocks.colSku'), mono: true },
    { key: 'productName', label: t('inventory.stocks.colProduct') },
    { key: 'categoryName', label: t('inventory.stocks.colCategory') },
    { key: 'costPrice', label: t('inventory.stocks.colCostPrice'), align: 'right', mono: true },
    { key: 'stockQty', label: t('inventory.stocks.colStockQty'), align: 'right', mono: true },
    { key: 'status', label: t('inventory.stocks.colStatus') },
    { key: 'actions', label: t('inventory.stocks.colActions'), align: 'right' },
  )
  return cols
})

const mutationColumns = computed<DataTableColumn<StockMutationRow>[]>(() => {
  const cols: DataTableColumn<StockMutationRow>[] = [
    { key: 'createdAt', label: t('inventory.mutations.colTime'), mono: true },
  ]
  if (authStore.isAllBranchesMode) {
    cols.push({ key: 'branchName', label: t('inventory.mutations.colBranch') })
  }
  cols.push(
    { key: 'productName', label: t('inventory.mutations.colProduct') },
    { key: 'type', label: t('inventory.mutations.colType') },
    { key: 'qtyChange', label: t('inventory.mutations.colQtyChange'), align: 'right', mono: true },
    { key: 'stockAfter', label: t('inventory.mutations.colStockRange'), align: 'right', mono: true },
    { key: 'referenceId', label: t('inventory.mutations.colReference'), mono: true },
    { key: 'actorName', label: t('inventory.mutations.colActor') },
  )
  return cols
})

const mutationTypes: StockMutationType[] = [
  'INITIAL',
  'STOCK_IN',
  'SALE',
  'VOID_RETURN',
  'OPNAME_ADJUSTMENT',
]

function stockStatusVariant(row: InventoryStockRow): 'danger' | 'warning' | 'success' {
  if (row.stockQty <= 0) return 'danger'
  if (row.lowStock) return 'warning'
  return 'success'
}

function stockStatusLabel(row: InventoryStockRow): string {
  if (row.stockQty <= 0) return t('status.OUT_OF_STOCK')
  if (row.lowStock) return t('inventory.stocks.statusLow')
  return t('inventory.stocks.statusNormal')
}

function mutationVariant(type: StockMutationType): 'success' | 'warning' | 'danger' | 'neutral' {
  switch (type) {
    case 'STOCK_IN':
    case 'VOID_RETURN':
      return 'success'
    case 'SALE':
      return 'neutral'
    case 'OPNAME_ADJUSTMENT':
      return 'warning'
    default:
      return 'neutral'
  }
}

function openRestockModal(item: InventoryStockItem | null = null): void {
  selectedRestockItem.value = item
  restockModalOpen.value = true
}

function setTodayWibMutations(): void {
  const today = todayWIBDateString()
  mutationFilters.fromDate = today
  mutationFilters.toDate = today
}

function clearMutationFilters(): void {
  mutationFilters.type = ''
  mutationFilters.fromDate = ''
  mutationFilters.toDate = ''
}

function refreshActiveTab(): void {
  if (activeTab.value === 'mutations') {
    void mutationsQuery.refetch()
  } else {
    void stocksQuery.refetch()
  }
}
</script>

<template>
  <div class="space-y-6">
    <!-- Header -->
    <div class="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
      <div>
        <h1 class="text-2xl font-bold tracking-tight text-ink">
          {{ t('inventory.title') }}
        </h1>
        <p class="mt-1 text-sm text-ink-muted">
          {{ t('inventory.subtitle') }}
        </p>
      </div>

      <div class="flex flex-wrap items-center gap-2">
        <Button
          variant="outline"
          size="sm"
          :loading="stocksQuery.isFetching.value || mutationsQuery.isFetching.value"
          @click="refreshActiveTab"
        >
          <RefreshCw class="h-4 w-4" />
          {{ t('actions.refresh') }}
        </Button>

        <Button
          variant="primary"
          size="sm"
          :disabled="authStore.isAllBranchesMode || stocks.length === 0"
          @click="openRestockModal(null)"
        >
          <PackagePlus class="h-4 w-4" />
          {{ t('inventory.actions.restock') }}
        </Button>
      </div>
    </div>

    <!-- Branch Guard Banner when ALL is active on Stocks/Restock -->
    <OperationalBranchGuardBanner
      v-if="authStore.isAllBranchesMode && activeTab !== 'opname'"
    />

    <!-- KPI Strip -->
    <div class="grid grid-cols-1 gap-3 sm:grid-cols-3">
      <div class="rounded-xl border border-border bg-surface p-4">
        <span class="text-xs font-medium text-ink-muted">
          {{ t('inventory.kpi.totalSkus') }}
        </span>
        <p class="mt-1 font-mono text-2xl font-bold tabular-nums text-ink">
          {{ stocks.length }}
        </p>
      </div>
      <div class="rounded-xl border border-border bg-surface p-4">
        <span class="flex items-center gap-1.5 text-xs font-medium text-warning-ink">
          <AlertTriangle class="h-3.5 w-3.5" />
          {{ t('inventory.kpi.lowStock') }}
        </span>
        <p class="mt-1 font-mono text-2xl font-bold tabular-nums text-warning-ink">
          {{ lowStockCount }}
        </p>
      </div>
      <div class="rounded-xl border border-border bg-surface p-4">
        <span class="text-xs font-medium text-danger-ink">
          {{ t('inventory.kpi.outOfStock') }}
        </span>
        <p class="mt-1 font-mono text-2xl font-bold tabular-nums text-danger-ink">
          {{ outOfStockCount }}
        </p>
      </div>
    </div>

    <!-- Tabs -->
    <div
      class="flex flex-wrap gap-1.5 border-b border-border pb-3"
      role="tablist"
    >
      <button
        type="button"
        role="tab"
        :aria-selected="activeTab === 'stocks'"
        :class="
          cn(
            'inline-flex h-10 items-center gap-2 rounded-lg px-4 text-sm font-semibold transition-colors cursor-pointer',
            activeTab === 'stocks'
              ? 'bg-primary text-primary-fg'
              : 'bg-surface text-ink-muted hover:bg-surface-muted hover:text-ink',
          )
        "
        @click="activeTab = 'stocks'"
      >
        <Boxes class="h-4 w-4" />
        {{ t('inventory.tabs.stocks') }}
      </button>

      <button
        type="button"
        role="tab"
        :aria-selected="activeTab === 'mutations'"
        :class="
          cn(
            'inline-flex h-10 items-center gap-2 rounded-lg px-4 text-sm font-semibold transition-colors cursor-pointer',
            activeTab === 'mutations'
              ? 'bg-primary text-primary-fg'
              : 'bg-surface text-ink-muted hover:bg-surface-muted hover:text-ink',
          )
        "
        @click="activeTab = 'mutations'"
      >
        <History class="h-4 w-4" />
        {{ t('inventory.tabs.mutations') }}
      </button>

      <button
        type="button"
        role="tab"
        :aria-selected="activeTab === 'opname'"
        :class="
          cn(
            'inline-flex h-10 items-center gap-2 rounded-lg px-4 text-sm font-semibold transition-colors cursor-pointer',
            activeTab === 'opname'
              ? 'bg-primary text-primary-fg'
              : 'bg-surface text-ink-muted hover:bg-surface-muted hover:text-ink',
          )
        "
        @click="activeTab = 'opname'"
      >
        <ClipboardCheck class="h-4 w-4" />
        {{ t('inventory.tabs.opname') }}
      </button>
    </div>

    <!-- TAB 1: Current Stock -->
    <section
      v-if="activeTab === 'stocks'"
      class="space-y-4"
    >
      <div class="flex flex-col gap-3 rounded-xl border border-border bg-surface p-4 sm:flex-row sm:items-center sm:justify-between">
        <div class="relative flex-1 max-w-md">
          <Search class="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-ink-subtle" />
          <input
            v-model="stockSearch"
            type="search"
            :placeholder="t('inventory.stocks.searchPlaceholder')"
            class="h-10 w-full rounded-lg border border-border-strong bg-surface pr-3 pl-9 text-sm text-ink placeholder:text-ink-subtle focus:border-accent focus:outline-none"
          >
        </div>

        <label class="inline-flex items-center gap-2 text-sm font-medium text-ink cursor-pointer">
          <input
            v-model="lowStockOnly"
            type="checkbox"
            class="h-4 w-4 rounded border-border-strong accent-accent"
          >
          {{ t('inventory.stocks.lowStockFilter') }}
        </label>
      </div>

      <QueryErrorState
        v-if="stocksQuery.isError.value"
        :error="stocksQuery.error.value"
        @retry="stocksQuery.refetch()"
      />

      <DataTable
        v-else
        :columns="stockColumns"
        :rows="stocks"
        :loading="stocksQuery.isLoading.value"
        :row-key="(row) => `${row.branchId}-${row.productId}`"
        :empty-title="t('inventory.empty.title')"
        :empty-description="t('inventory.empty.description')"
      >
        <template #cell-costPrice="{ row }">
          {{ formatIDR(row.costPrice) }}
        </template>

        <template #cell-stockQty="{ row }">
          <span class="font-semibold">{{ row.stockQty }}</span>
          <span class="ml-1 text-xs text-ink-muted">/ {{ row.lowStockThreshold }}</span>
        </template>

        <template #cell-status="{ row }">
          <StatusBadge
            :variant="stockStatusVariant(row)"
            :label="stockStatusLabel(row)"
          />
        </template>

        <template #cell-actions="{ row }">
          <Button
            variant="outline"
            size="sm"
            :disabled="authStore.isAllBranchesMode"
            @click="openRestockModal(row)"
          >
            <PackagePlus class="h-3.5 w-3.5" />
            {{ t('inventory.actions.restockShort') }}
          </Button>
        </template>
      </DataTable>
    </section>

    <!-- TAB 2: Stock Mutation Ledger -->
    <section
      v-else-if="activeTab === 'mutations'"
      class="space-y-4"
    >
      <div class="rounded-xl border border-border bg-surface p-4">
        <div class="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <div>
            <label class="mb-1 block text-xs font-medium text-ink-muted">
              {{ t('inventory.mutations.filterType') }}
            </label>
            <select
              v-model="mutationFilters.type"
              class="h-10 w-full rounded-lg border border-border-strong bg-surface px-3 text-sm text-ink focus:border-accent focus:outline-none"
            >
              <option value="">
                {{ t('inventory.mutations.allTypes') }}
              </option>
              <option
                v-for="type in mutationTypes"
                :key="type"
                :value="type"
              >
                {{ t(`inventory.mutationTypes.${type}`) }}
              </option>
            </select>
          </div>

          <div>
            <label class="mb-1 block text-xs font-medium text-ink-muted">
              {{ t('inventory.mutations.fromDate') }}
            </label>
            <input
              v-model="mutationFilters.fromDate"
              type="date"
              class="h-10 w-full rounded-lg border border-border-strong bg-surface px-3 text-sm text-ink focus:border-accent focus:outline-none"
            >
          </div>

          <div>
            <label class="mb-1 block text-xs font-medium text-ink-muted">
              {{ t('inventory.mutations.toDate') }}
            </label>
            <input
              v-model="mutationFilters.toDate"
              type="date"
              class="h-10 w-full rounded-lg border border-border-strong bg-surface px-3 text-sm text-ink focus:border-accent focus:outline-none"
            >
          </div>

          <div class="flex items-end gap-2">
            <Button
              variant="outline"
              size="sm"
              class="h-10"
              @click="setTodayWibMutations"
            >
              {{ t('inventory.mutations.todayWib') }}
            </Button>
            <Button
              variant="ghost"
              size="sm"
              class="h-10"
              @click="clearMutationFilters"
            >
              <X class="h-4 w-4" />
              {{ t('actions.clear') }}
            </Button>
          </div>
        </div>
      </div>

      <QueryErrorState
        v-if="mutationsQuery.isError.value"
        :error="mutationsQuery.error.value"
        @retry="mutationsQuery.refetch()"
      />

      <DataTable
        v-else
        :columns="mutationColumns"
        :rows="mutations"
        :loading="mutationsQuery.isLoading.value"
        :empty-title="t('inventory.mutations.emptyTitle')"
        :empty-description="t('inventory.mutations.emptyDescription')"
      >
        <template #cell-createdAt="{ row }">
          <span class="text-xs">{{ formatWIB(row.createdAt, 'shortDateTime') }}</span>
        </template>

        <template #cell-productName="{ row }">
          <div class="font-medium text-ink">
            {{ row.productName }}
          </div>
          <div class="font-mono text-xs text-ink-muted">
            {{ row.sku }}
          </div>
        </template>

        <template #cell-type="{ row }">
          <StatusBadge
            :variant="mutationVariant(row.type)"
            :label="t(`inventory.mutationTypes.${row.type}`)"
          />
        </template>

        <template #cell-qtyChange="{ row }">
          <span
            :class="
              cn(
                'font-semibold',
                row.qtyChange > 0
                  ? 'text-success-ink'
                  : row.qtyChange < 0
                    ? 'text-danger-ink'
                    : 'text-ink-muted',
              )
            "
          >
            {{ row.qtyChange > 0 ? `+${row.qtyChange}` : row.qtyChange }}
          </span>
        </template>

        <template #cell-stockAfter="{ row }">
          <span class="text-xs text-ink-muted">{{ row.stockBefore }} →</span>
          <span class="ml-1 font-semibold text-ink">{{ row.stockAfter }}</span>
        </template>

        <template #cell-referenceId="{ row }">
          <span class="text-xs text-ink-muted">{{ row.referenceId || '—' }}</span>
        </template>
      </DataTable>
    </section>

    <!-- TAB 3: Stock Opname -->
    <section v-else>
      <StockOpnameTab
        :stocks="stocksQuery.data.value ?? []"
        :loading="stocksQuery.isLoading.value"
      />
    </section>

    <RestockModal
      :open="restockModalOpen"
      :stocks="stocksQuery.data.value ?? []"
      :initial-product="selectedRestockItem"
      @update:open="restockModalOpen = $event"
    />
  </div>
</template>
