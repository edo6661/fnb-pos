<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useQuery } from '@tanstack/vue-query'
import { ChevronLeft, ChevronRight, Code2, RefreshCw, X } from '@lucide/vue'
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
import { webhookApi } from '../api/webhookApi'
import type {
  WebhookLogFilters,
  WebhookLogItem,
  WebhookLogRow,
} from '../types/webhook.types'
import WebhookPayloadDrawer from '../components/WebhookPayloadDrawer.vue'

const { t } = useI18n()
const authStore = useAuthStore()

const filters = reactive<WebhookLogFilters>({
  signatureStatus: '',
  duplicate: '',
  fromDate: '',
  toDate: '',
  page: 0,
  size: 20,
})

const payloadDrawerOpen = ref(false)
const selectedLog = ref<WebhookLogItem | null>(null)

const webhookQuery = useQuery({
  queryKey: computed(() => [
    'webhook-logs',
    authStore.activeBranchId,
    filters.signatureStatus,
    filters.duplicate,
    filters.fromDate,
    filters.toDate,
    filters.page,
    filters.size,
  ]),
  queryFn: () => webhookApi.listWebhookLogs({ ...filters }),
})

const rows = computed<WebhookLogRow[]>(() =>
  (webhookQuery.data.value?.content ?? []).map((item) => ({ ...item }) as WebhookLogRow),
)

const totalPages = computed(() => webhookQuery.data.value?.totalPages ?? 0)
const totalElements = computed(() => webhookQuery.data.value?.totalElements ?? 0)
const currentPage = computed(() => webhookQuery.data.value?.page ?? 0)

const columns = computed<DataTableColumn<WebhookLogRow>[]>(() => {
  const cols: DataTableColumn<WebhookLogRow>[] = [
    { key: 'createdAtWib', label: t('webhooks.table.time'), mono: true },
  ]
  if (authStore.isAllBranchesMode) {
    cols.push({ key: 'branchName', label: t('webhooks.table.branch') })
  }
  cols.push(
    { key: 'eventType', label: t('webhooks.table.event'), mono: true },
    { key: 'idempotencyKey', label: t('webhooks.table.idempotencyKey'), mono: true },
    { key: 'signatureStatus', label: t('webhooks.table.signature') },
    { key: 'httpStatus', label: t('webhooks.table.httpStatus') },
    { key: 'actions', label: t('webhooks.table.actions'), align: 'right' },
  )
  return cols
})

function openPayload(log: WebhookLogItem): void {
  selectedLog.value = log
  payloadDrawerOpen.value = true
}

function setTodayWib(): void {
  const today = todayWIBDateString()
  filters.fromDate = today
  filters.toDate = today
  filters.page = 0
}

function clearFilters(): void {
  filters.signatureStatus = ''
  filters.duplicate = ''
  filters.fromDate = ''
  filters.toDate = ''
  filters.page = 0
}

function goToPage(nextPage: number): void {
  if (nextPage < 0 || nextPage >= totalPages.value) return
  filters.page = nextPage
}

function truncateUuid(id: string): string {
  if (id.length <= 14) return id
  return `${id.slice(0, 8)}...${id.slice(-4)}`
}
</script>

<template>
  <div class="space-y-6">
    <!-- Header -->
    <div class="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
      <div>
        <h1 class="text-2xl font-bold tracking-tight text-ink">
          {{ t('webhooks.title') }}
        </h1>
        <p class="mt-1 text-sm text-ink-muted">
          {{ t('webhooks.subtitle') }}
        </p>
      </div>

      <Button
        variant="outline"
        size="sm"
        :loading="webhookQuery.isFetching.value"
        @click="webhookQuery.refetch()"
      >
        <RefreshCw class="h-4 w-4" />
        {{ t('actions.refresh') }}
      </Button>
    </div>

    <!-- Filters -->
    <div class="rounded-xl border border-border bg-surface p-4">
      <div class="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-5">
        <div>
          <label class="mb-1 block text-xs font-medium text-ink-muted">
            {{ t('webhooks.filters.signature') }}
          </label>
          <select
            v-model="filters.signatureStatus"
            class="h-10 w-full rounded-lg border border-border-strong bg-surface px-3 text-sm text-ink focus:border-accent focus:outline-none"
            @change="filters.page = 0"
          >
            <option value="">
              {{ t('webhooks.filters.allSignatures') }}
            </option>
            <option value="VERIFIED">
              {{ t('status.VERIFIED') }}
            </option>
            <option value="INVALID">
              {{ t('webhooks.signature.INVALID') }}
            </option>
            <option value="MISSING">
              {{ t('webhooks.signature.MISSING') }}
            </option>
          </select>
        </div>

        <div>
          <label class="mb-1 block text-xs font-medium text-ink-muted">
            {{ t('webhooks.filters.idempotency') }}
          </label>
          <select
            v-model="filters.duplicate"
            class="h-10 w-full rounded-lg border border-border-strong bg-surface px-3 text-sm text-ink focus:border-accent focus:outline-none"
            @change="filters.page = 0"
          >
            <option value="">
              {{ t('webhooks.filters.allRequests') }}
            </option>
            <option value="false">
              {{ t('webhooks.filters.uniqueOnly') }}
            </option>
            <option value="true">
              {{ t('webhooks.filters.duplicatesOnly') }}
            </option>
          </select>
        </div>

        <div>
          <label class="mb-1 block text-xs font-medium text-ink-muted">
            {{ t('webhooks.filters.fromDate') }}
          </label>
          <DateInput
            v-model="filters.fromDate"
            @change="filters.page = 0"
          />
        </div>

        <div>
          <label class="mb-1 block text-xs font-medium text-ink-muted">
            {{ t('webhooks.filters.toDate') }}
          </label>
          <DateInput
            v-model="filters.toDate"
            @change="filters.page = 0"
          />
        </div>

        <div class="flex items-end gap-2">
          <Button
            variant="outline"
            size="sm"
            class="h-10"
            @click="setTodayWib"
          >
            {{ t('webhooks.filters.todayWib') }}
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
      v-if="webhookQuery.isError.value"
      :error="webhookQuery.error.value"
      @retry="webhookQuery.refetch()"
    />

    <template v-else>
      <DataTable
        :columns="columns"
        :rows="rows"
        :loading="webhookQuery.isLoading.value"
        :empty-title="t('webhooks.empty.title')"
        :empty-description="t('webhooks.empty.description')"
      >
        <template #cell-createdAtWib="{ row }">
          <span class="text-xs">
            {{ row.createdAtWib || formatWIB(row.createdAt, 'shortDateTime') }}
          </span>
        </template>

        <template #cell-idempotencyKey="{ row }">
          <span
            :title="row.idempotencyKey"
            class="rounded bg-surface-muted px-2 py-0.5 text-xs text-ink"
          >
            {{ truncateUuid(row.idempotencyKey) }}
          </span>
        </template>

        <template #cell-signatureStatus="{ row }">
          <StatusBadge
            :variant="row.signatureStatus === 'VERIFIED' ? 'success' : 'danger'"
            :label="row.signatureStatus === 'VERIFIED' ? t('status.VERIFIED') : t(`webhooks.signature.${row.signatureStatus}`)"
          />
        </template>

        <template #cell-httpStatus="{ row }">
          <StatusBadge
            :variant="row.httpStatus >= 400 ? 'danger' : row.duplicate ? 'neutral' : 'success'"
            :label="
              row.httpStatus >= 400
                ? t('webhooks.status.rejected', { code: row.httpStatus })
                : row.duplicate
                  ? t('webhooks.status.duplicateIgnored', { code: row.httpStatus })
                  : t('webhooks.status.processed', { code: row.httpStatus })
            "
          />
        </template>

        <template #cell-actions="{ row }">
          <Button
            variant="outline"
            size="sm"
            @click="openPayload(row)"
          >
            <Code2 class="h-3.5 w-3.5" />
            {{ t('webhooks.actions.inspectPayload') }}
          </Button>
        </template>
      </DataTable>

      <!-- Pagination -->
      <div
        v-if="totalElements > 0"
        class="flex flex-col gap-3 rounded-xl border border-border bg-surface px-4 py-3 text-sm sm:flex-row sm:items-center sm:justify-between"
      >
        <span class="text-xs text-ink-muted tabular-nums">
          {{
            t('webhooks.pagination.summary', {
              page: currentPage + 1,
              totalPages: Math.max(1, totalPages),
              total: totalElements,
            })
          }}
        </span>

        <div class="flex items-center gap-2">
          <Button
            variant="outline"
            size="sm"
            :disabled="currentPage <= 0"
            @click="goToPage(currentPage - 1)"
          >
            <ChevronLeft class="h-4 w-4" />
            {{ t('webhooks.pagination.prev') }}
          </Button>
          <Button
            variant="outline"
            size="sm"
            :disabled="currentPage + 1 >= totalPages"
            @click="goToPage(currentPage + 1)"
          >
            {{ t('webhooks.pagination.next') }}
            <ChevronRight class="h-4 w-4" />
          </Button>
        </div>
      </div>
    </template>

    <WebhookPayloadDrawer
      :open="payloadDrawerOpen"
      :log="selectedLog"
      @update:open="payloadDrawerOpen = $event"
    />
  </div>
</template>
