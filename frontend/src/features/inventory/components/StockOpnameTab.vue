<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useMutation, useQueryClient } from '@tanstack/vue-query'
import { CheckCircle2, ClipboardCheck, RotateCcw } from '@lucide/vue'
import { Button, ConfirmDialog, EmptyState, InlineAlert, StatusBadge } from '@/components/ui'
import OperationalBranchGuardBanner from '@/components/layout/OperationalBranchGuardBanner.vue'
import { useAuthStore } from '@/stores/authStore'
import { formatIDR } from '@/lib/formatIDR'
import { getApiErrorMessage } from '@/lib/errorMapper'
import { notify } from '@/lib/notify'
import { cn } from '@/lib/cn'
import { inventoryApi } from '../api/inventoryApi'
import type { InventoryStockItem, StockOpnameResponse } from '../types/inventory.types'

interface Props {
  stocks: InventoryStockItem[]
  loading?: boolean
}

const props = withDefaults(defineProps<Props>(), {
  loading: false,
})

const { t } = useI18n()
const authStore = useAuthStore()
const queryClient = useQueryClient()

const physicalMap = reactive<Record<string, number>>({})
const itemNotesMap = reactive<Record<string, string>>({})
const batchNotes = ref('')
const submitError = ref('')
const confirmOpen = ref(false)
const lastResult = ref<StockOpnameResponse | null>(null)

function syncFromStocks(items: InventoryStockItem[]): void {
  for (const key of Object.keys(physicalMap)) {
    delete physicalMap[key]
  }
  for (const key of Object.keys(itemNotesMap)) {
    delete itemNotesMap[key]
  }
  for (const item of items) {
    physicalMap[item.productId] = item.stockQty
    itemNotesMap[item.productId] = ''
  }
}

watch(
  () => props.stocks,
  (items) => {
    syncFromStocks(items)
  },
  { immediate: true },
)

interface OpnameDraftRow {
  item: InventoryStockItem
  physicalStock: number
  variance: number
  financialVariance: number
}

const draftRows = computed<OpnameDraftRow[]>(() =>
  props.stocks.map((item) => {
    const raw = physicalMap[item.productId]
    const physicalStock =
      typeof raw === 'number' && Number.isFinite(raw) ? Math.max(0, Math.round(raw)) : item.stockQty
    const variance = physicalStock - item.stockQty
    const financialVariance = variance * item.costPrice
    return {
      item,
      physicalStock,
      variance,
      financialVariance,
    }
  }),
)

const changedRows = computed(() => draftRows.value.filter((row) => row.variance !== 0))

const totalUnitVariance = computed(() =>
  changedRows.value.reduce((sum, row) => sum + row.variance, 0),
)

const totalFinancialVariance = computed(() =>
  changedRows.value.reduce((sum, row) => sum + row.financialVariance, 0),
)

const opnameMutation = useMutation({
  mutationFn: inventoryApi.opname,
  onSuccess: async (result) => {
    lastResult.value = result
    batchNotes.value = ''
    confirmOpen.value = false
    await queryClient.invalidateQueries({ queryKey: ['inventory'] })
    await queryClient.invalidateQueries({ queryKey: ['audit-logs'] })
    notify.success(
      t('inventory.opname.successToast', {
        ref: result.referenceId,
        count: result.adjustedItemCount,
      }),
    )
  },
  onError: (err) => {
    confirmOpen.value = false
    submitError.value = getApiErrorMessage(err)
  },
})

function resetAllCounts(): void {
  submitError.value = ''
  lastResult.value = null
  syncFromStocks(props.stocks)
}

function openConfirm(): void {
  submitError.value = ''
  if (changedRows.value.length === 0) {
    submitError.value = t('inventory.opname.noChangesError')
    return
  }
  confirmOpen.value = true
}

async function confirmSubmit(): Promise<void> {
  await opnameMutation.mutateAsync({
    notes: batchNotes.value.trim() || undefined,
    items: changedRows.value.map((row) => ({
      productId: row.item.productId,
      physicalStock: row.physicalStock,
      notes: itemNotesMap[row.item.productId]?.trim() || undefined,
    })),
  })
}

function formatSignedUnit(val: number): string {
  if (val > 0) return `+${val}`
  return String(val)
}
</script>

<template>
  <div class="space-y-4">
    <OperationalBranchGuardBanner v-if="authStore.isAllBranchesMode" />

    <template v-else>
      <!-- Last Opname Success Banner -->
      <div
        v-if="lastResult"
        class="flex flex-col gap-2 rounded-xl border border-success-border bg-success-bg p-4 text-success-ink sm:flex-row sm:items-center sm:justify-between"
      >
        <div class="flex items-start gap-2.5">
          <CheckCircle2 class="mt-0.5 h-5 w-5 shrink-0" />
          <div class="text-sm">
            <p class="font-semibold">
              {{ t('inventory.opname.resultTitle', { ref: lastResult.referenceId }) }}
            </p>
            <p class="mt-0.5 text-xs opacity-90">
              {{
                t('inventory.opname.resultSummary', {
                  count: lastResult.adjustedItemCount,
                  amount: formatIDR(lastResult.totalFinancialVariance),
                })
              }}
            </p>
          </div>
        </div>
        <Button
          variant="ghost"
          size="sm"
          @click="lastResult = null"
        >
          {{ t('actions.close') }}
        </Button>
      </div>

      <InlineAlert
        v-if="submitError"
        variant="danger"
        :message="submitError"
      />

      <!-- Live Opname Summary Bar -->
      <div class="grid grid-cols-1 gap-3 sm:grid-cols-3">
        <div class="rounded-xl border border-border bg-surface p-4">
          <span class="text-xs font-medium text-ink-muted">
            {{ t('inventory.opname.summaryChangedItems') }}
          </span>
          <p class="mt-1 font-mono text-xl font-bold tabular-nums text-ink">
            {{ changedRows.length }} / {{ draftRows.length }}
          </p>
        </div>

        <div class="rounded-xl border border-border bg-surface p-4">
          <span class="text-xs font-medium text-ink-muted">
            {{ t('inventory.opname.summaryUnitVariance') }}
          </span>
          <p
            :class="
              cn(
                'mt-1 font-mono text-xl font-bold tabular-nums',
                totalUnitVariance === 0
                  ? 'text-ink'
                  : totalUnitVariance > 0
                    ? 'text-success-ink'
                    : 'text-danger-ink',
              )
            "
          >
            {{ formatSignedUnit(totalUnitVariance) }}
          </p>
        </div>

        <div class="rounded-xl border border-border bg-surface p-4">
          <span class="text-xs font-medium text-ink-muted">
            {{ t('inventory.opname.summaryFinancialVariance') }}
          </span>
          <p
            :class="
              cn(
                'mt-1 font-mono text-xl font-bold tabular-nums',
                totalFinancialVariance === 0
                  ? 'text-ink'
                  : totalFinancialVariance > 0
                    ? 'text-success-ink'
                    : 'text-danger-ink',
              )
            "
          >
            {{ formatIDR(totalFinancialVariance) }}
          </p>
        </div>
      </div>

      <!-- Opname Input Table -->
      <div class="overflow-hidden rounded-xl border border-border bg-surface">
        <div
          v-if="loading"
          class="px-4 py-10 text-center text-sm text-ink-muted"
        >
          {{ t('table.loading') }}
        </div>

        <div
          v-else-if="draftRows.length === 0"
          class="p-4"
        >
          <EmptyState
            :title="t('inventory.empty.title')"
            :description="t('inventory.empty.description')"
          />
        </div>

        <div
          v-else
          class="overflow-x-auto"
        >
          <table class="w-full border-collapse text-sm">
            <thead>
              <tr class="border-b border-border bg-surface-muted text-xs font-semibold uppercase tracking-wide text-ink-muted">
                <th class="px-4 py-3 text-left">
                  {{ t('inventory.opname.colProduct') }}
                </th>
                <th class="px-4 py-3 text-right">
                  {{ t('inventory.opname.colSystemStock') }}
                </th>
                <th class="px-4 py-3 text-right">
                  {{ t('inventory.opname.colPhysicalStock') }}
                </th>
                <th class="px-4 py-3 text-right">
                  {{ t('inventory.opname.colUnitVariance') }}
                </th>
                <th class="px-4 py-3 text-right">
                  {{ t('inventory.opname.colUnitCost') }}
                </th>
                <th class="px-4 py-3 text-right">
                  {{ t('inventory.opname.colFinancialVariance') }}
                </th>
                <th class="px-4 py-3 text-left">
                  {{ t('inventory.opname.colItemNote') }}
                </th>
              </tr>
            </thead>
            <tbody class="divide-y divide-border">
              <tr
                v-for="row in draftRows"
                :key="row.item.productId"
                :class="row.variance !== 0 ? 'bg-warning-bg/25' : 'hover:bg-surface-muted/50'"
              >
                <td class="px-4 py-3">
                  <div class="font-medium text-ink">
                    {{ row.item.productName }}
                  </div>
                  <div class="font-mono text-xs text-ink-muted">
                    {{ row.item.sku }}
                  </div>
                </td>
                <td class="px-4 py-3 text-right font-mono tabular-nums text-ink">
                  {{ row.item.stockQty }}
                </td>
                <td class="px-4 py-3 text-right">
                  <input
                    v-model.number="physicalMap[row.item.productId]"
                    type="number"
                    min="0"
                    step="1"
                    :aria-label="`${t('inventory.opname.colPhysicalStock')} ${row.item.productName}`"
                    class="h-9 w-24 rounded-lg border border-border-strong bg-surface px-2.5 text-right font-mono text-sm tabular-nums text-ink focus:border-accent focus:outline-none"
                  >
                </td>
                <td class="px-4 py-3 text-right font-mono tabular-nums">
                  <StatusBadge
                    v-if="row.variance !== 0"
                    :variant="row.variance > 0 ? 'success' : 'danger'"
                    :label="formatSignedUnit(row.variance)"
                  />
                  <span
                    v-else
                    class="text-ink-muted"
                  >
                    0
                  </span>
                </td>
                <td class="px-4 py-3 text-right font-mono tabular-nums text-ink-muted">
                  {{ formatIDR(row.item.costPrice) }}
                </td>
                <td
                  :class="
                    cn(
                      'px-4 py-3 text-right font-mono font-semibold tabular-nums',
                      row.financialVariance === 0
                        ? 'text-ink-muted'
                        : row.financialVariance > 0
                          ? 'text-success-ink'
                          : 'text-danger-ink',
                    )
                  "
                >
                  {{ formatIDR(row.financialVariance) }}
                </td>
                <td class="px-4 py-3">
                  <input
                    v-model="itemNotesMap[row.item.productId]"
                    type="text"
                    :placeholder="t('inventory.opname.itemNotePlaceholder')"
                    class="h-9 w-40 rounded-lg border border-border bg-surface px-2.5 text-xs text-ink placeholder:text-ink-subtle focus:border-accent focus:outline-none"
                  >
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>

      <!-- Batch Notes & Submit Footer -->
      <div class="flex flex-col gap-3 rounded-xl border border-border bg-surface p-4 sm:flex-row sm:items-end sm:justify-between">
        <div class="flex-1">
          <label
            for="opname-batch-notes"
            class="mb-1.5 block text-xs font-semibold uppercase tracking-wide text-ink-muted"
          >
            {{ t('inventory.opname.batchNotesLabel') }}
          </label>
          <input
            id="opname-batch-notes"
            v-model="batchNotes"
            type="text"
            :placeholder="t('inventory.opname.batchNotesPlaceholder')"
            class="h-10 w-full rounded-lg border border-border-strong bg-surface px-3 text-sm text-ink placeholder:text-ink-subtle focus:border-accent focus:outline-none"
          >
        </div>

        <div class="flex flex-wrap items-center gap-2 shrink-0">
          <Button
            variant="outline"
            :disabled="opnameMutation.isPending.value"
            @click="resetAllCounts"
          >
            <RotateCcw class="h-4 w-4" />
            {{ t('inventory.opname.resetCounts') }}
          </Button>
          <Button
            variant="primary"
            :disabled="changedRows.length === 0"
            :loading="opnameMutation.isPending.value"
            @click="openConfirm"
          >
            <ClipboardCheck class="h-4 w-4" />
            {{ t('inventory.opname.submitBtn') }}
          </Button>
        </div>
      </div>

      <ConfirmDialog
        :open="confirmOpen"
        :title="t('inventory.opname.confirmTitle')"
        :description="
          t('inventory.opname.confirmDescription', {
            count: changedRows.length,
            amount: formatIDR(totalFinancialVariance),
          })
        "
        :loading="opnameMutation.isPending.value"
        @update:open="confirmOpen = $event"
        @confirm="confirmSubmit"
      />
    </template>
  </div>
</template>
