<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useQuery, useQueryClient } from '@tanstack/vue-query'
import { Clock, Lock, PlusCircle } from '@lucide/vue'
import {
  Button,
  DataTable,
  EmptyState,
  QueryErrorState,
  StatusBadge,
  type DataTableColumn,
} from '@/components/ui'
import { useAuthStore } from '@/stores/authStore'
import { formatIDR } from '@/lib/formatIDR'
import { formatWIB } from '@/lib/formatWIB'
import { getApiErrorMessage } from '@/lib/errorMapper'
import { notify } from '@/lib/notify'
import { shiftApi } from '../api/shiftApi'
import type { ShiftSummary } from '../types/shift.types'
import OpenShiftModal from '../components/OpenShiftModal.vue'
import CloseShiftModal from '../components/CloseShiftModal.vue'

const { t } = useI18n()
const authStore = useAuthStore()
const queryClient = useQueryClient()

const openModalVisible = ref(false)
const closeModalVisible = ref(false)

const canQueryShifts = computed(() => !authStore.isAllBranchesMode)

const currentShiftQuery = useQuery({
  queryKey: computed(() => ['current-shift', authStore.activeBranchId]),
  queryFn: () => shiftApi.getCurrentShift(),
  enabled: canQueryShifts,
})

const shiftsQuery = useQuery({
  queryKey: computed(() => ['shifts', authStore.activeBranchId]),
  queryFn: () => shiftApi.listShifts(),
  enabled: canQueryShifts,
})

const currentShift = computed(() => currentShiftQuery.data.value ?? null)
const shifts = computed(() => shiftsQuery.data.value ?? [])

// a cashier counts the drawer first and only then sees what the system expected
const isBlindCount = computed(() => authStore.user?.role === 'CASHIER')

const columns = computed<DataTableColumn<ShiftSummary>[]>(() => [
  { key: 'openedAt', label: t('shifts.table.openedAt'), mono: true, widthClass: 'whitespace-nowrap' },
  { key: 'branchName', label: t('shifts.table.branch') },
  { key: 'cashierName', label: t('shifts.table.cashier') },
  { key: 'openingCash', label: t('shifts.table.openingCash'), align: 'right', mono: true, widthClass: 'whitespace-nowrap' },
  { key: 'expectedCash', label: t('shifts.table.expectedCash'), align: 'right', mono: true, widthClass: 'whitespace-nowrap' },
  { key: 'actualCash', label: t('shifts.table.actualCash'), align: 'right', mono: true, widthClass: 'whitespace-nowrap' },
  { key: 'variance', label: t('shifts.table.variance'), align: 'right', mono: true, widthClass: 'whitespace-nowrap' },
  { key: 'status', label: t('shifts.table.status') },
])

function formatVariance(variance: number | null): string {
  if (variance === null) return '—'
  if (variance === 0) return formatIDR(0)
  return variance > 0 ? `+${formatIDR(variance)}` : `-${formatIDR(Math.abs(variance))}`
}

function varianceBadgeMeta(variance: number | null) {
  if (variance === null) return null
  if (variance === 0) {
    return { variant: 'success' as const, label: t('shifts.variance.exact') }
  }
  if (variance < 0) {
    return { variant: 'danger' as const, label: t('shifts.variance.shortage') }
  }
  return { variant: 'warning' as const, label: t('shifts.variance.overage') }
}

function handleShiftOpened(): void {
  notify(t('shifts.notifications.opened'), 'success')
  void queryClient.invalidateQueries({ queryKey: ['current-shift'] })
  void queryClient.invalidateQueries({ queryKey: ['shifts'] })
}

function handleShiftClosed(): void {
  notify(t('shifts.notifications.closed'), 'success')
  void queryClient.invalidateQueries({ queryKey: ['current-shift'] })
  void queryClient.invalidateQueries({ queryKey: ['shifts'] })
}
</script>

<template>
  <div class="space-y-6">
    <!-- Page Header -->
    <div class="flex flex-wrap items-center justify-between gap-4">
      <div>
        <h1 class="text-xl font-bold tracking-tight text-ink">
          {{ t('shifts.title') }}
        </h1>
        <p class="mt-0.5 text-sm text-ink-muted">
          {{ t('shifts.subtitle') }}
        </p>
      </div>

      <div class="flex items-center gap-2">
        <Button
          v-if="!authStore.isAllBranchesMode && !currentShift && !currentShiftQuery.isLoading.value"
          variant="primary"
          size="md"
          @click="openModalVisible = true"
        >
          <PlusCircle
            class="h-4 w-4"
            aria-hidden="true"
          />
          <span>{{ t('shifts.actions.openShift') }}</span>
        </Button>

        <Button
          v-else-if="currentShift"
          variant="danger"
          size="md"
          @click="closeModalVisible = true"
        >
          <Lock
            class="h-4 w-4"
            aria-hidden="true"
          />
          <span>{{ t('shifts.actions.closeShift') }}</span>
        </Button>
      </div>
    </div>

    <!-- Active Shift Section -->
    <QueryErrorState
      v-if="currentShiftQuery.isError.value"
      :message="getApiErrorMessage(currentShiftQuery.error.value)"
      @retry="currentShiftQuery.refetch()"
    />

    <div
      v-else-if="currentShift"
      class="rounded-2xl border border-border bg-surface p-5"
    >
      <div class="flex flex-wrap items-start justify-between gap-4 border-b border-border pb-4">
        <div class="space-y-1">
          <div class="flex items-center gap-2.5">
            <StatusBadge
              variant="success"
              :label="t('shifts.status.OPEN')"
            />
            <span class="text-sm font-semibold text-ink">
              {{ currentShift.branchName }}
            </span>
          </div>
          <p class="text-xs text-ink-muted">
            {{ t('shifts.activeCard.cashierLabel') }}:
            <span class="font-medium text-ink">{{ currentShift.cashierName }}</span>
            ·
            <span class="font-mono tabular-nums">{{ formatWIB(currentShift.openedAt, 'datetime') }}</span>
          </p>
        </div>
      </div>

      <div class="mt-4 grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-5">
        <div class="rounded-xl border border-border bg-surface-muted/60 p-3.5">
          <p class="text-xs font-medium text-ink-muted">
            {{ t('shifts.fields.openingCash') }}
          </p>
          <p class="mt-1 font-mono text-base font-bold text-ink tabular-nums">
            {{ formatIDR(currentShift.openingCash) }}
          </p>
        </div>

        <div
          v-if="!isBlindCount"
          class="rounded-xl border border-border bg-surface-muted/60 p-3.5"
        >
          <p class="text-xs font-medium text-ink-muted">
            {{ t('shifts.fields.paidCashSales') }}
          </p>
          <p class="mt-1 font-mono text-base font-bold text-ink tabular-nums">
            {{ formatIDR(currentShift.paidCashSales) }}
          </p>
        </div>

        <div class="rounded-xl border border-border bg-surface-muted/60 p-3.5">
          <p class="text-xs font-medium text-ink-muted">
            {{ t('shifts.fields.qrisSales') }}
          </p>
          <p class="mt-1 font-mono text-base font-bold text-ink tabular-nums">
            {{ formatIDR(currentShift.qrisSales) }}
          </p>
        </div>

        <div class="rounded-xl border border-border bg-surface-muted/60 p-3.5">
          <p class="text-xs font-medium text-ink-muted">
            {{ t('shifts.fields.voidedCashSales') }}
          </p>
          <p class="mt-1 font-mono text-base font-bold text-danger-ink tabular-nums">
            {{ formatIDR(currentShift.voidedCashSales) }}
          </p>
        </div>

        <div
          v-if="!isBlindCount"
          class="rounded-xl border border-border-strong bg-surface-muted p-3.5 col-span-2 sm:col-span-1"
        >
          <p class="text-xs font-medium text-ink-muted">
            {{ t('shifts.fields.expectedCash') }}
          </p>
          <p class="mt-1 font-mono text-base font-bold text-ink tabular-nums">
            {{ formatIDR(currentShift.expectedCash) }}
          </p>
        </div>

        <div
          v-if="isBlindCount"
          class="col-span-2 rounded-xl border border-border-strong bg-surface-muted p-3.5"
        >
          <p class="text-xs font-medium text-ink-muted">
            {{ t('shifts.fields.expectedCash') }}
          </p>
          <p class="mt-1 text-sm font-medium text-ink">
            {{ t('shifts.activeCard.blindHint') }}
          </p>
        </div>
      </div>
    </div>

    <div
      v-else-if="!authStore.isAllBranchesMode && !currentShiftQuery.isLoading.value"
      class="rounded-2xl border border-border bg-surface p-6"
    >
      <EmptyState
        :title="t('shifts.emptyActive.title')"
        :description="t('shifts.emptyActive.description')"
      >
        <template #icon>
          <Clock
            class="h-6 w-6 text-accent"
            aria-hidden="true"
          />
        </template>
        <template #action>
          <Button
            variant="primary"
            size="md"
            @click="openModalVisible = true"
          >
            <PlusCircle
              class="h-4 w-4"
              aria-hidden="true"
            />
            <span>{{ t('shifts.actions.openShift') }}</span>
          </Button>
        </template>
      </EmptyState>
    </div>

    <!-- Shift History Table -->
    <section class="space-y-3">
      <h2 class="text-base font-bold text-ink">
        {{ t('shifts.historyTitle') }}
      </h2>

      <QueryErrorState
        v-if="shiftsQuery.isError.value"
        :message="getApiErrorMessage(shiftsQuery.error.value)"
        @retry="shiftsQuery.refetch()"
      />

      <DataTable
        v-else
        :columns="columns"
        :rows="shifts"
        :loading="!authStore.isAllBranchesMode && shiftsQuery.isLoading.value"
        :page-size="15"
        :empty-title="t('shifts.emptyHistory.title')"
        :empty-description="t('shifts.emptyHistory.description')"
      >
        <template #cell-openedAt="{ row }">
          <div class="space-y-0.5">
            <div class="font-mono text-xs text-ink tabular-nums">
              {{ formatWIB(row.openedAt, 'datetime') }}
            </div>
            <div
              v-if="row.closedAt"
              class="font-mono text-[11px] text-ink-muted tabular-nums"
            >
              → {{ formatWIB(row.closedAt, 'time') }}
            </div>
          </div>
        </template>

        <template #cell-openingCash="{ row }">
          {{ formatIDR(row.openingCash) }}
        </template>

        <template #cell-expectedCash="{ row }">
          {{ isBlindCount && row.status === 'OPEN' ? '—' : formatIDR(row.expectedCash) }}
        </template>

        <template #cell-actualCash="{ row }">
          {{ row.actualCash !== null ? formatIDR(row.actualCash) : '—' }}
        </template>

        <template #cell-variance="{ row }">
          <div
            v-if="row.variance !== null"
            class="inline-flex items-center justify-end gap-2"
          >
            <span
              class="font-mono font-semibold tabular-nums"
              :class="
                row.variance === 0
                  ? 'text-success-ink'
                  : row.variance < 0
                    ? 'text-danger-ink'
                    : 'text-warning-ink'
              "
            >
              {{ formatVariance(row.variance) }}
            </span>
            <StatusBadge
              v-if="varianceBadgeMeta(row.variance)"
              :variant="varianceBadgeMeta(row.variance)!.variant"
              :label="varianceBadgeMeta(row.variance)!.label"
            />
          </div>
          <span
            v-else
            class="text-ink-subtle"
          >—</span>
        </template>

        <template #cell-status="{ row }">
          <StatusBadge
            :variant="row.status === 'OPEN' ? 'success' : 'neutral'"
            :label="t(`shifts.status.${row.status}`)"
          />
        </template>
      </DataTable>
    </section>

    <OpenShiftModal
      v-model:open="openModalVisible"
      @opened="handleShiftOpened"
    />

    <CloseShiftModal
      v-model:open="closeModalVisible"
      :shift="currentShift"
      @closed="handleShiftClosed"
    />
  </div>
</template>
