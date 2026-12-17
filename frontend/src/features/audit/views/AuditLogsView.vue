<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useQuery } from '@tanstack/vue-query'
import { Eye, X } from '@lucide/vue'
import {
  Button,
  DataTable,
  DateInput,
  QueryErrorState,
  StatusBadge,
  type DataTableColumn,
} from '@/components/ui'
import { useAuthStore } from '@/stores/authStore'
import { formatWIB, todayWIBDateString } from '@/lib/formatWIB'
import { auditApi } from '../api/auditApi'
import type { AuditEventType, AuditLogFilters, AuditLogItem, AuditLogRow } from '../types/audit.types'
import AuditDiffDrawer from '../components/AuditDiffDrawer.vue'

const { t } = useI18n()
const authStore = useAuthStore()

const filters = reactive<AuditLogFilters>({
  eventType: '',
  fromDate: '',
  toDate: '',
})

const diffDrawerOpen = ref(false)
const selectedLog = ref<AuditLogItem | null>(null)

const auditQuery = useQuery({
  queryKey: computed(() => [
    'audit-logs',
    authStore.activeBranchId,
    filters.eventType,
    filters.fromDate,
    filters.toDate,
  ]),
  queryFn: () => auditApi.listAuditLogs({ ...filters }),
})

const rows = computed<AuditLogRow[]>(() =>
  (auditQuery.data.value ?? []).map((item) => ({ ...item }) as AuditLogRow),
)

const columns = computed<DataTableColumn<AuditLogRow>[]>(() => {
  const cols: DataTableColumn<AuditLogRow>[] = [
    { key: 'createdAt', label: t('audit.table.time'), mono: true },
    { key: 'eventType', label: t('audit.table.eventType') },
  ]
  if (authStore.isAllBranchesMode) {
    cols.push({ key: 'branchName', label: t('audit.table.branch') })
  }
  cols.push(
    { key: 'actorName', label: t('audit.table.actor') },
    { key: 'approverName', label: t('audit.table.approver') },
    { key: 'referenceId', label: t('audit.table.reference'), mono: true },
    { key: 'reason', label: t('audit.table.reason') },
    { key: 'actions', label: t('audit.table.actions'), align: 'right' },
  )
  return cols
})

const eventTypes: AuditEventType[] = [
  'VOID_TRANSACTION',
  'LARGE_DISCOUNT',
  'SHIFT_VARIANCE',
  'STOCK_OPNAME',
]

function eventVariant(type: AuditEventType): 'danger' | 'warning' | 'neutral' {
  switch (type) {
    case 'VOID_TRANSACTION':
      return 'danger'
    case 'LARGE_DISCOUNT':
    case 'SHIFT_VARIANCE':
    case 'STOCK_OPNAME':
      return 'warning'
    default:
      return 'neutral'
  }
}

function openDiff(log: AuditLogItem): void {
  selectedLog.value = log
  diffDrawerOpen.value = true
}

function setTodayWib(): void {
  const today = todayWIBDateString()
  filters.fromDate = today
  filters.toDate = today
}

function clearFilters(): void {
  filters.eventType = ''
  filters.fromDate = ''
  filters.toDate = ''
}
</script>

<template>
  <div class="space-y-6">
    <!-- Header -->
    <div class="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
      <div>
        <h1 class="text-2xl font-bold tracking-tight text-ink">
          {{ t('audit.title') }}
        </h1>
        <p class="mt-1 text-sm text-ink-muted">
          {{ t('audit.subtitle') }}
        </p>
      </div>
    </div>

    <!-- Filters -->
    <div class="rounded-xl border border-border bg-surface p-4">
      <div class="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <div>
          <label class="mb-1 block text-xs font-medium text-ink-muted">
            {{ t('audit.filters.eventType') }}
          </label>
          <select
            v-model="filters.eventType"
            class="h-10 w-full rounded-lg border border-border-strong bg-surface px-3 text-sm text-ink focus:border-accent focus:outline-none"
          >
            <option value="">
              {{ t('audit.filters.allEvents') }}
            </option>
            <option
              v-for="type in eventTypes"
              :key="type"
              :value="type"
            >
              {{ t(`audit.eventTypes.${type}`) }}
            </option>
          </select>
        </div>

        <div>
          <label class="mb-1 block text-xs font-medium text-ink-muted">
            {{ t('audit.filters.fromDate') }}
          </label>
          <DateInput v-model="filters.fromDate" />
        </div>

        <div>
          <label class="mb-1 block text-xs font-medium text-ink-muted">
            {{ t('audit.filters.toDate') }}
          </label>
          <DateInput v-model="filters.toDate" />
        </div>

        <div class="flex items-end gap-2">
          <Button
            variant="outline"
            size="sm"
            class="h-10"
            @click="setTodayWib"
          >
            {{ t('audit.filters.todayWib') }}
          </Button>
          <Button
            variant="ghost"
            size="sm"
            class="h-10"
            @click="clearFilters"
          >
            <X class="h-4 w-4" />
            {{ t('actions.clear') }}
          </Button>
        </div>
      </div>
    </div>

    <QueryErrorState
      v-if="auditQuery.isError.value"
      :error="auditQuery.error.value"
      @retry="auditQuery.refetch()"
    />

    <DataTable
      v-else
      :columns="columns"
      :rows="rows"
      :loading="auditQuery.isLoading.value"
      :page-size="15"
      :empty-title="t('audit.empty.title')"
      :empty-description="t('audit.empty.description')"
    >
      <template #cell-createdAt="{ row }">
        <span class="text-xs">{{ formatWIB(row.createdAt, 'shortDateTime') }}</span>
      </template>

      <template #cell-eventType="{ row }">
        <StatusBadge
          :variant="eventVariant(row.eventType)"
          :label="t(`audit.eventTypes.${row.eventType}`)"
        />
      </template>

      <template #cell-approverName="{ row }">
        <span>{{ row.approverName || '—' }}</span>
      </template>

      <template #cell-referenceId="{ row }">
        <span class="text-xs text-ink-muted">{{ row.referenceId || '—' }}</span>
      </template>

      <template #cell-reason="{ row }">
        <span class="line-clamp-2 max-w-xs text-xs text-ink-muted">
          {{ row.reason || '—' }}
        </span>
      </template>

      <template #cell-actions="{ row }">
        <Button
          variant="outline"
          size="sm"
          @click="openDiff(row)"
        >
          <Eye class="h-3.5 w-3.5" />
          {{ t('audit.actions.inspectDiff') }}
        </Button>
      </template>
    </DataTable>

    <AuditDiffDrawer
      :open="diffDrawerOpen"
      :log="selectedLog"
      @update:open="diffDrawerOpen = $event"
    />
  </div>
</template>
