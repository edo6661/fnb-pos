<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { use } from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { BarChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TooltipComponent } from 'echarts/components'
import VChart from 'vue-echarts'
import { useThemeStore } from '@/stores/themeStore'
import { formatIDR } from '@/lib/formatIDR'
import type { BranchBreakdown, MenuPerformance } from '../types/dashboard.types'
import { formatCompactIDR, readChartThemeTokens } from '../utils/chartTheme'

use([CanvasRenderer, BarChart, GridComponent, TooltipComponent, LegendComponent])

const props = defineProps<{
  branchBreakdown: BranchBreakdown[]
  topItems: MenuPerformance[]
  slowItems: MenuPerformance[]
}>()

const { t, locale } = useI18n()
const themeStore = useThemeStore()
const themeTick = ref(0)
const activeMenuTab = ref<'top' | 'slow'>('top')

watch(
  () => themeStore.isDark,
  () => {
    themeTick.value += 1
  },
  { flush: 'post' },
)

const displayedMenuItems = computed(() =>
  activeMenuTab.value === 'top' ? props.topItems : props.slowItems,
)

const branchChartOption = computed(() => {
  void themeTick.value
  void locale.value
  const tokens = readChartThemeTokens()

  const names = props.branchBreakdown.map((b) => b.branchName)
  const revenues = props.branchBreakdown.map((b) => b.revenue)
  const profits = props.branchBreakdown.map((b) => b.grossProfit)

  return {
    backgroundColor: 'transparent',
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      backgroundColor: tokens.surface,
      borderColor: tokens.border,
      borderWidth: 1,
      textStyle: {
        color: tokens.ink,
        fontFamily: tokens.fontSans,
        fontSize: 12,
      },
      formatter: (params: Array<{ dataIndex: number }>) => {
        const idx = params[0]?.dataIndex ?? 0
        const branch = props.branchBreakdown[idx]
        if (!branch) return ''
        return [
          `<div style="font-weight:600;margin-bottom:4px;">${branch.branchName}</div>`,
          `<div>${t('dashboard.charts.revenueSeries')}: <strong style="font-family:${tokens.fontMono};">${formatIDR(branch.revenue)}</strong></div>`,
          `<div>${t('dashboard.charts.grossProfitSeries')}: <strong style="font-family:${tokens.fontMono};color:${tokens.success};">${formatIDR(branch.grossProfit)}</strong></div>`,
          `<div>${t('dashboard.charts.marginLabel')}: <strong style="font-family:${tokens.fontMono};">${branch.grossMarginPercent.toFixed(1)}%</strong></div>`,
          `<div style="color:${tokens.inkMuted};margin-top:2px;">${t('dashboard.charts.transactionsLabel')}: ${branch.transactions}</div>`,
        ].join('')
      },
    },
    legend: {
      top: 0,
      right: 0,
      textStyle: {
        color: tokens.inkMuted,
        fontFamily: tokens.fontSans,
        fontSize: 12,
      },
      data: [t('dashboard.charts.revenueSeries'), t('dashboard.charts.grossProfitSeries')],
    },
    grid: {
      top: 38,
      right: 16,
      bottom: 24,
      left: 56,
    },
    xAxis: {
      type: 'category',
      data: names,
      axisLine: { lineStyle: { color: tokens.border } },
      axisTick: { show: false },
      axisLabel: {
        color: tokens.inkMuted,
        fontFamily: tokens.fontSans,
        fontSize: 11,
      },
    },
    yAxis: {
      type: 'value',
      splitLine: { lineStyle: { color: tokens.border, type: 'dashed' } },
      axisLabel: {
        color: tokens.inkMuted,
        fontFamily: tokens.fontMono,
        fontSize: 11,
        formatter: (value: number) => formatCompactIDR(value),
      },
    },
    series: [
      {
        name: t('dashboard.charts.revenueSeries'),
        type: 'bar',
        barMaxWidth: 28,
        itemStyle: { color: tokens.primary, borderRadius: [4, 4, 0, 0] },
        data: revenues,
      },
      {
        name: t('dashboard.charts.grossProfitSeries'),
        type: 'bar',
        barMaxWidth: 28,
        itemStyle: { color: tokens.accent, borderRadius: [4, 4, 0, 0] },
        data: profits,
      },
    ],
  }
})

const menuChartOption = computed(() => {
  void themeTick.value
  void locale.value
  const tokens = readChartThemeTokens()
  const items = [...displayedMenuItems.value].slice(0, 6).reverse()

  return {
    backgroundColor: 'transparent',
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      backgroundColor: tokens.surface,
      borderColor: tokens.border,
      borderWidth: 1,
      textStyle: {
        color: tokens.ink,
        fontFamily: tokens.fontSans,
        fontSize: 12,
      },
      formatter: (params: Array<{ dataIndex: number }>) => {
        const idx = params[0]?.dataIndex ?? 0
        const item = items[idx]
        if (!item) return ''
        return [
          `<div style="font-weight:600;margin-bottom:4px;">${item.productName}</div>`,
          `<div>${t('dashboard.charts.revenueSeries')}: <strong style="font-family:${tokens.fontMono};">${formatIDR(item.revenue)}</strong></div>`,
          `<div>${t('dashboard.charts.grossProfitSeries')}: <strong style="font-family:${tokens.fontMono};color:${tokens.success};">${formatIDR(item.grossProfit)}</strong></div>`,
          `<div>${t('dashboard.charts.marginLabel')}: <strong style="font-family:${tokens.fontMono};">${item.marginPercent.toFixed(1)}%</strong> (${t('dashboard.charts.qtySold', { qty: item.qtySold })})</div>`,
        ].join('')
      },
    },
    grid: {
      top: 10,
      right: 20,
      bottom: 20,
      left: 120,
    },
    xAxis: {
      type: 'value',
      splitLine: { lineStyle: { color: tokens.border, type: 'dashed' } },
      axisLabel: {
        color: tokens.inkMuted,
        fontFamily: tokens.fontMono,
        fontSize: 11,
        formatter: (value: number) => formatCompactIDR(value),
      },
    },
    yAxis: {
      type: 'category',
      data: items.map((i) => i.productName),
      axisLine: { lineStyle: { color: tokens.border } },
      axisTick: { show: false },
      axisLabel: {
        color: tokens.ink,
        fontFamily: tokens.fontSans,
        fontSize: 11,
        width: 110,
        overflow: 'truncate',
      },
    },
    series: [
      {
        name: t('dashboard.charts.grossProfitSeries'),
        type: 'bar',
        barMaxWidth: 18,
        itemStyle: {
          color: activeMenuTab.value === 'top' ? tokens.accent : tokens.inkMuted,
          borderRadius: [0, 4, 4, 0],
        },
        data: items.map((i) => i.grossProfit),
      },
    ],
  }
})
</script>

<template>
  <section class="grid gap-5 lg:grid-cols-2">
    <!-- Branch Comparison -->
    <article class="rounded-xl border border-border bg-surface p-5">
      <div class="mb-4">
        <h2 class="text-base font-semibold text-ink">
          {{ t('dashboard.charts.branchTitle') }}
        </h2>
        <p class="text-xs text-ink-muted">
          {{ t('dashboard.charts.branchSubtitle') }}
        </p>
      </div>

      <div
        v-if="branchBreakdown.length > 0"
        class="h-64 w-full"
      >
        <VChart
          :option="branchChartOption"
          autoresize
          class="h-full w-full"
        />
      </div>
      <div
        v-else
        class="flex h-64 items-center justify-center rounded-lg border border-dashed border-border bg-surface-muted/40 text-sm text-ink-muted"
      >
        {{ t('dashboard.charts.noChartData') }}
      </div>
    </article>

    <!-- Top & Slow Menu Performance -->
    <article class="rounded-xl border border-border bg-surface p-5">
      <div class="mb-4 flex flex-wrap items-center justify-between gap-2">
        <div>
          <h2 class="text-base font-semibold text-ink">
            {{ t('dashboard.charts.menuTitle') }}
          </h2>
          <p class="text-xs text-ink-muted">
            {{ t('dashboard.charts.menuSubtitle') }}
          </p>
        </div>

        <div class="inline-flex rounded-lg border border-border bg-surface-muted p-0.5">
          <button
            type="button"
            :class="[
              'rounded-md px-2.5 py-1 text-xs font-medium transition-colors',
              activeMenuTab === 'top'
                ? 'bg-surface text-ink shadow-xs'
                : 'text-ink-muted hover:text-ink',
            ]"
            @click="activeMenuTab = 'top'"
          >
            {{ t('dashboard.charts.topItemsTab') }}
          </button>
          <button
            type="button"
            :class="[
              'rounded-md px-2.5 py-1 text-xs font-medium transition-colors',
              activeMenuTab === 'slow'
                ? 'bg-surface text-ink shadow-xs'
                : 'text-ink-muted hover:text-ink',
            ]"
            @click="activeMenuTab = 'slow'"
          >
            {{ t('dashboard.charts.slowItemsTab') }}
          </button>
        </div>
      </div>

      <div
        v-if="displayedMenuItems.length > 0"
        class="space-y-4"
      >
        <div class="h-52 w-full">
          <VChart
            :option="menuChartOption"
            autoresize
            class="h-full w-full"
          />
        </div>

        <ul class="divide-y divide-border border-t border-border pt-2">
          <li
            v-for="item in displayedMenuItems.slice(0, 5)"
            :key="item.productId"
            class="flex items-center justify-between gap-3 py-2 text-xs"
          >
            <div class="min-w-0">
              <p class="truncate font-medium text-ink">
                {{ item.productName }}
              </p>
              <p class="font-mono text-[11px] text-ink-muted tabular-nums">
                {{ item.sku }} · {{ t('dashboard.charts.qtySold', { qty: item.qtySold }) }}
              </p>
            </div>
            <div class="shrink-0 text-right font-mono tabular-nums">
              <p class="font-semibold text-ink">
                {{ formatIDR(item.grossProfit) }}
              </p>
              <p class="text-[11px] text-success-ink">
                {{ item.marginPercent.toFixed(1) }}%
              </p>
            </div>
          </li>
        </ul>
      </div>
      <div
        v-else
        class="flex h-64 items-center justify-center rounded-lg border border-dashed border-border bg-surface-muted/40 text-sm text-ink-muted"
      >
        {{ t('dashboard.charts.noChartData') }}
      </div>
    </article>
  </section>
</template>
