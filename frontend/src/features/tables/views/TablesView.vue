<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { useQuery } from '@tanstack/vue-query'
import { RefreshCw } from '@lucide/vue'
import OperationalBranchGuardBanner from '@/components/layout/OperationalBranchGuardBanner.vue'
import { Button, QueryErrorState, StatusBadge } from '@/components/ui'
import { useAuthStore } from '@/stores/authStore'
import { masterApi } from '@/features/master/api/masterApi'
import type { DiningTable, TableStatus } from '@/features/master/types/master.types'
import TableMapGrid from '../components/TableMapGrid.vue'
import MoveTableModal from '../components/MoveTableModal.vue'

const { t } = useI18n()
const router = useRouter()
const authStore = useAuthStore()

const statusFilter = ref<'ALL' | TableStatus>('ALL')
const moveModalOpen = ref(false)
const moveSourceTable = ref<DiningTable | null>(null)

const tablesQuery = useQuery({
  queryKey: computed(() => ['tables', authStore.activeBranchId, 'active-only']),
  queryFn: () => masterApi.listTables(true),
  enabled: computed(() => !authStore.isAllBranchesMode),
})

const allTables = computed(() => tablesQuery.data.value ?? [])
const availableTables = computed(() =>
  allTables.value.filter((tbl) => tbl.active && tbl.status === 'AVAILABLE'),
)
const occupiedTables = computed(() =>
  allTables.value.filter((tbl) => tbl.active && tbl.status === 'OCCUPIED'),
)

const filteredTables = computed(() => {
  if (statusFilter.value === 'ALL') return allTables.value
  return allTables.value.filter((tbl) => tbl.status === statusFilter.value)
})

function handleSelectAvailable(table: DiningTable): void {
  void router.push({ name: 'pos', query: { tableId: table.id } })
}

function handleResumeOccupied(table: DiningTable): void {
  if (table.activeOrderId) {
    void router.push({ name: 'pos', query: { orderId: table.activeOrderId } })
    return
  }
  void router.push({ name: 'pos' })
}

function handleMoveOccupied(table: DiningTable): void {
  moveSourceTable.value = table
  moveModalOpen.value = true
}
</script>

<template>
  <div class="space-y-6">
    <OperationalBranchGuardBanner />

    <div class="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
      <div>
        <h1 class="text-2xl font-bold tracking-tight text-ink">
          {{ t('tables.title') }}
        </h1>
        <p class="mt-1 text-sm text-ink-muted">
          {{ t('tables.subtitle') }}
        </p>
      </div>

      <div class="flex flex-wrap items-center gap-2">
        <StatusBadge
          tone="neutral"
          :label="t('tables.summary.total', { count: allTables.length })"
        />
        <StatusBadge
          tone="success"
          :label="t('tables.summary.available', { count: availableTables.length })"
        />
        <StatusBadge
          tone="danger"
          :label="t('tables.summary.occupied', { count: occupiedTables.length })"
        />
        <Button
          variant="outline"
          size="sm"
          :disabled="authStore.isAllBranchesMode"
          :loading="tablesQuery.isFetching.value"
          @click="tablesQuery.refetch()"
        >
          <RefreshCw class="h-3.5 w-3.5" />
          {{ t('queryError.retry') }}
        </Button>
      </div>
    </div>

    <template v-if="!authStore.isAllBranchesMode">
      <!-- Filter Tabs -->
      <div class="flex items-center gap-2">
        <button
          v-for="tab in (['ALL', 'AVAILABLE', 'OCCUPIED'] as const)"
          :key="tab"
          type="button"
          class="motion-press min-h-11 rounded-xl border px-4 text-sm font-medium transition-colors cursor-pointer"
          :class="
            statusFilter === tab
              ? 'border-accent bg-accent-soft text-accent'
              : 'border-border bg-surface text-ink-muted hover:text-ink'
          "
          @click="statusFilter = tab"
        >
          {{ t(`tables.filter.${tab}`) }}
        </button>
      </div>

      <QueryErrorState
        v-if="tablesQuery.isError.value"
        :error="tablesQuery.error.value"
        @retry="tablesQuery.refetch()"
      />

      <TableMapGrid
        v-else
        :tables="filteredTables"
        :loading="tablesQuery.isLoading.value"
        @select-available="handleSelectAvailable"
        @resume-occupied="handleResumeOccupied"
        @move-occupied="handleMoveOccupied"
      />
    </template>

    <MoveTableModal
      v-model:open="moveModalOpen"
      :source-table="moveSourceTable"
      :available-tables="availableTables"
    />
  </div>
</template>
