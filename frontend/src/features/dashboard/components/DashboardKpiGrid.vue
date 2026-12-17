<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { Percent, ReceiptText, TrendingUp, Wallet } from '@lucide/vue'
import { formatIDR } from '@/lib/formatIDR'
import type { DashboardKpiMetrics } from '../types/dashboard.types'

defineProps<{
  kpis: DashboardKpiMetrics
}>()

const { t } = useI18n()
</script>

<template>
  <section class="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
    <!-- Total Revenue -->
    <article class="rounded-xl border border-border bg-surface p-4">
      <div class="flex items-center justify-between gap-2">
        <span class="text-xs font-medium text-ink-muted">
          {{ t('dashboard.kpis.totalRevenue') }}
        </span>
        <span class="flex h-8 w-8 items-center justify-center rounded-lg bg-surface-muted text-ink-muted">
          <Wallet class="h-4 w-4" />
        </span>
      </div>
      <p class="mt-2 font-mono text-2xl font-bold tracking-tight text-ink tabular-nums">
        {{ formatIDR(kpis.totalRevenue) }}
      </p>
      <p class="mt-1.5 text-xs leading-relaxed text-ink-muted tabular-nums">
        {{
          t('dashboard.kpis.revenueFormula', {
            netSales: formatIDR(kpis.netSales),
            charges: formatIDR(kpis.totalServiceCharge + kpis.totalTaxAmount),
          })
        }}
      </p>
    </article>

    <!-- Gross Profit -->
    <article class="rounded-xl border border-border bg-surface p-4">
      <div class="flex items-center justify-between gap-2">
        <span class="text-xs font-medium text-ink-muted">
          {{ t('dashboard.kpis.grossProfit') }}
        </span>
        <span class="flex h-8 w-8 items-center justify-center rounded-lg bg-success-bg text-success-ink">
          <TrendingUp class="h-4 w-4" />
        </span>
      </div>
      <p class="mt-2 font-mono text-2xl font-bold tracking-tight text-success-ink tabular-nums">
        {{ formatIDR(kpis.grossProfit) }}
      </p>
      <p class="mt-1.5 text-xs leading-relaxed text-ink-muted tabular-nums">
        {{
          t('dashboard.kpis.grossProfitFormula', {
            revenue: formatIDR(kpis.totalRevenue),
            hpp: formatIDR(kpis.totalHpp),
          })
        }}
      </p>
    </article>

    <!-- Gross Margin -->
    <article class="rounded-xl border border-border bg-surface p-4">
      <div class="flex items-center justify-between gap-2">
        <span class="text-xs font-medium text-ink-muted">
          {{ t('dashboard.kpis.grossMargin') }}
        </span>
        <span class="flex h-8 w-8 items-center justify-center rounded-lg bg-accent-soft text-accent">
          <Percent class="h-4 w-4" />
        </span>
      </div>
      <p class="mt-2 font-mono text-2xl font-bold tracking-tight text-ink tabular-nums">
        {{ kpis.grossMarginPercent.toFixed(1) }}%
      </p>
      <p class="mt-1.5 text-xs leading-relaxed text-ink-muted tabular-nums">
        {{ t('dashboard.kpis.grossMarginFormula') }}
      </p>
    </article>

    <!-- Total Transactions -->
    <article class="rounded-xl border border-border bg-surface p-4">
      <div class="flex items-center justify-between gap-2">
        <span class="text-xs font-medium text-ink-muted">
          {{ t('dashboard.kpis.totalTransactions') }}
        </span>
        <span class="flex h-8 w-8 items-center justify-center rounded-lg bg-surface-muted text-ink-muted">
          <ReceiptText class="h-4 w-4" />
        </span>
      </div>
      <p class="mt-2 font-mono text-2xl font-bold tracking-tight text-ink tabular-nums">
        {{ kpis.totalTransactions.toLocaleString('id-ID') }}
      </p>
      <p class="mt-1.5 text-xs leading-relaxed text-ink-muted tabular-nums">
        {{ t('dashboard.kpis.aovFormula', { aov: formatIDR(kpis.averageOrderValue) }) }}
      </p>
    </article>
  </section>
</template>
