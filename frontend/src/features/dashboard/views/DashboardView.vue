<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useQuery } from '@tanstack/vue-query'
import { Download, FileSpreadsheet, FileText, RefreshCw } from '@lucide/vue'
import { Button, QueryErrorState, StatusBadge } from '@/components/ui'
import { useAuthStore } from '@/stores/authStore'
import { getApiErrorMessage } from '@/lib/errorMapper'
import { notify } from '@/lib/notify'
import { dashboardApi } from '../api/dashboardApi'
import type { DashboardFilters } from '../types/dashboard.types'
import DashboardKpiGrid from '../components/DashboardKpiGrid.vue'
import AnomalyAlertCard from '../components/AnomalyAlertCard.vue'
import RevenueProfitTrendChart from '../components/RevenueProfitTrendChart.vue'
import BranchAndMenuCharts from '../components/BranchAndMenuCharts.vue'

const { t } = useI18n()
const authStore = useAuthStore()

const selectedDays = ref<number>(30)
const draftFromDate = ref('')
const draftToDate = ref('')
const appliedFromDate = ref('')
const appliedToDate = ref('')
const exportingFormat = ref<'excel' | 'pdf' | null>(null)

const activeFilters = computed<DashboardFilters>(() => {
  if (appliedFromDate.value && appliedToDate.value) {
    return {
      fromDate: appliedFromDate.value,
      toDate: appliedToDate.value,
    }
  }
  return { days: selectedDays.value }
})

const summaryQuery = useQuery({
  queryKey: computed(() => [
    'dashboard-summary',
    authStore.activeBranchId,
    activeFilters.value.days ?? null,
    activeFilters.value.fromDate ?? null,
    activeFilters.value.toDate ?? null,
  ]),
  queryFn: () => dashboardApi.getSummary(activeFilters.value),
})

const summary = computed(() => summaryQuery.data.value ?? null)

const branchBadgeLabel = computed(() => {
  if (!summary.value) return ''
  if (summary.value.period.branchId === null || authStore.isAllBranchesMode) {
    return t('dashboard.allBranches')
  }
  return summary.value.period.branchName
})

function selectDaysPreset(days: number): void {
  selectedDays.value = days
  draftFromDate.value = ''
  draftToDate.value = ''
  appliedFromDate.value = ''
  appliedToDate.value = ''
}

function applyCustomRange(): void {
  if (!draftFromDate.value || !draftToDate.value) return
  appliedFromDate.value = draftFromDate.value
  appliedToDate.value = draftToDate.value
}

function resetFilters(): void {
  selectDaysPreset(30)
}

async function handleExport(format: 'excel' | 'pdf'): Promise<void> {
  if (exportingFormat.value) return
  exportingFormat.value = format
  try {
    await dashboardApi.downloadReport(format, activeFilters.value)
    notify.success(
      format === 'excel'
        ? t('dashboard.export.successExcel')
        : t('dashboard.export.successPdf'),
    )
  } catch (err) {
    notify.error(getApiErrorMessage(err))
  } finally {
    exportingFormat.value = null
  }
}
</script>

<template>
  <div class="space-y-6">
    <!-- Header & Export Actions -->
    <header class="flex flex-col gap-4 lg:flex-row lg:items-start lg:justify-between">
      <div class="space-y-1">
        <div class="flex flex-wrap items-center gap-2">
          <h1 class="text-xl font-bold tracking-tight text-ink sm:text-2xl">
            {{ t('dashboard.title') }}
          </h1>
          <StatusBadge tone="neutral">
            {{ t('dashboard.timezoneBadge') }}
          </StatusBadge>
          <StatusBadge
            v-if="branchBadgeLabel"
            tone="accent"
          >
            {{ branchBadgeLabel }}
          </StatusBadge>
        </div>
        <p class="text-sm text-ink-muted">
          {{ t('dashboard.subtitle') }}
        </p>
      </div>

      <div class="flex flex-wrap items-center gap-2">
        <Button
          variant="outline"
          size="sm"
          :disabled="summaryQuery.isFetching.value"
          @click="summaryQuery.refetch()"
        >
          <RefreshCw
            :class="['h-4 w-4', summaryQuery.isFetching.value ? 'animate-spin' : '']"
          />
          <span>{{ t('dashboard.filters.refresh') }}</span>
        </Button>

        <Button
          variant="outline"
          size="sm"
          :disabled="exportingFormat !== null || summaryQuery.isPending.value"
          @click="handleExport('excel')"
        >
          <FileSpreadsheet class="h-4 w-4" />
          <span>
            {{
              exportingFormat === 'excel'
                ? t('dashboard.export.exporting')
                : t('dashboard.export.excel')
            }}
          </span>
        </Button>

        <Button
          variant="primary"
          size="sm"
          :disabled="exportingFormat !== null || summaryQuery.isPending.value"
          @click="handleExport('pdf')"
        >
          <FileText
            v-if="exportingFormat !== 'pdf'"
            class="h-4 w-4"
          />
          <Download
            v-else
            class="h-4 w-4 animate-pulse"
          />
          <span>
            {{
              exportingFormat === 'pdf'
                ? t('dashboard.export.exporting')
                : t('dashboard.export.pdf')
            }}
          </span>
        </Button>
      </div>
    </header>

    <!-- Period Filter Bar -->
    <section class="flex flex-wrap items-end justify-between gap-3 rounded-xl border border-border bg-surface p-3.5">
      <div class="flex flex-wrap items-center gap-1.5">
        <button
          v-for="preset in [7, 14, 30]"
          :key="preset"
          type="button"
          :class="[
            'h-9 rounded-lg border px-3 text-xs font-semibold transition-colors',
            !appliedFromDate && selectedDays === preset
              ? 'border-primary bg-primary text-primary-fg'
              : 'border-border bg-surface text-ink-muted hover:bg-surface-muted hover:text-ink',
          ]"
          @click="selectDaysPreset(preset)"
        >
          {{ t(`dashboard.filters.days${preset}`) }}
        </button>
      </div>

      <div class="flex flex-wrap items-end gap-2">
        <label class="flex flex-col gap-1 text-[11px] font-medium text-ink-muted">
          <span>{{ t('dashboard.filters.fromDate') }}</span>
          <input
            v-model="draftFromDate"
            type="date"
            class="h-9 rounded-lg border border-border-strong bg-surface px-2.5 font-mono text-xs text-ink focus:border-accent focus:outline-none"
          >
        </label>

        <label class="flex flex-col gap-1 text-[11px] font-medium text-ink-muted">
          <span>{{ t('dashboard.filters.toDate') }}</span>
          <input
            v-model="draftToDate"
            type="date"
            class="h-9 rounded-lg border border-border-strong bg-surface px-2.5 font-mono text-xs text-ink focus:border-accent focus:outline-none"
          >
        </label>

        <Button
          variant="outline"
          size="sm"
          :disabled="!draftFromDate || !draftToDate"
          @click="applyCustomRange"
        >
          {{ t('dashboard.filters.applyRange') }}
        </Button>

        <Button
          v-if="appliedFromDate || appliedToDate"
          variant="ghost"
          size="sm"
          @click="resetFilters"
        >
          {{ t('dashboard.filters.reset') }}
        </Button>
      </div>
    </section>

    <!-- Error State -->
    <QueryErrorState
      v-if="summaryQuery.isError.value"
      :message="getApiErrorMessage(summaryQuery.error.value)"
      @retry="summaryQuery.refetch()"
    />

    <!-- Loading Skeleton -->
    <div
      v-else-if="summaryQuery.isPending.value"
      class="space-y-4"
    >
      <div class="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <div
          v-for="idx in 4"
          :key="idx"
          class="h-28 animate-pulse rounded-xl border border-border bg-surface-muted/60"
        />
      </div>
      <div class="h-24 animate-pulse rounded-xl border border-border bg-surface-muted/60" />
      <div class="h-80 animate-pulse rounded-xl border border-border bg-surface-muted/60" />
    </div>

    <!-- Dashboard Content -->
    <template v-else-if="summary">
      <DashboardKpiGrid :kpis="summary.kpis" />

      <AnomalyAlertCard :anomaly="summary.anomalySignal" />

      <RevenueProfitTrendChart
        :daily-trend="summary.dailyTrend"
        :from-date="summary.period.fromDate"
        :to-date="summary.period.toDate"
      />

      <BranchAndMenuCharts
        :branch-breakdown="summary.branchBreakdown"
        :top-items="summary.topItems"
        :slow-items="summary.slowItems"
      />
    </template>
  </div>
</template>
