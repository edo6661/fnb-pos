<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { use } from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { LineChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TooltipComponent } from 'echarts/components'
import VChart from 'vue-echarts'
import { useThemeStore } from '@/stores/themeStore'
import { formatIDR } from '@/lib/formatIDR'
import type { DailyProfitPoint } from '../types/dashboard.types'
import { formatCompactIDR, readChartThemeTokens } from '../utils/chartTheme'

use([CanvasRenderer, LineChart, GridComponent, TooltipComponent, LegendComponent])

const props = defineProps<{
  dailyTrend: DailyProfitPoint[]
  fromDate: string
  toDate: string
}>()

const { t, locale } = useI18n()
const themeStore = useThemeStore()
const themeTick = ref(0)

// wait for .dark class toggle on <html> before reading computed css vars
watch(
  () => themeStore.isDark,
  () => {
    themeTick.value += 1
  },
  { flush: 'post' },
)

const hasData = computed(() =>
  props.dailyTrend.some((point) => point.revenue > 0 || point.grossProfit > 0),
)

const chartOption = computed(() => {
  void themeTick.value
  void locale.value
  const tokens = readChartThemeTokens()

  const dates = props.dailyTrend.map((d) => d.date.slice(5))
  const revenues = props.dailyTrend.map((d) => d.revenue)
  const profits = props.dailyTrend.map((d) => d.grossProfit)

  return {
    backgroundColor: 'transparent',
    tooltip: {
      trigger: 'axis',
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
        const point = props.dailyTrend[idx]
        if (!point) return ''
        return [
          `<div style="font-family:${tokens.fontMono};font-weight:600;margin-bottom:4px;">${point.date}</div>`,
          `<div>${t('dashboard.charts.revenueSeries')}: <strong style="font-family:${tokens.fontMono};">${formatIDR(point.revenue)}</strong></div>`,
          `<div>${t('dashboard.charts.hppSeries')}: <strong style="font-family:${tokens.fontMono};">${formatIDR(point.hpp)}</strong></div>`,
          `<div>${t('dashboard.charts.grossProfitSeries')}: <strong style="font-family:${tokens.fontMono};color:${tokens.success};">${formatIDR(point.grossProfit)}</strong></div>`,
          `<div style="color:${tokens.inkMuted};margin-top:2px;">${t('dashboard.charts.transactionsLabel')}: ${point.transactions}</div>`,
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
      boundaryGap: false,
      data: dates,
      axisLine: { lineStyle: { color: tokens.border } },
      axisTick: { show: false },
      axisLabel: {
        color: tokens.inkMuted,
        fontFamily: tokens.fontMono,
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
        type: 'line',
        smooth: 0.25,
        symbol: 'circle',
        symbolSize: 5,
        itemStyle: { color: tokens.primary },
        lineStyle: { width: 2.2, color: tokens.primary },
        data: revenues,
      },
      {
        name: t('dashboard.charts.grossProfitSeries'),
        type: 'line',
        smooth: 0.25,
        symbol: 'circle',
        symbolSize: 5,
        itemStyle: { color: tokens.accent },
        lineStyle: { width: 2.2, color: tokens.accent },
        data: profits,
      },
    ],
  }
})
</script>

<template>
  <article class="rounded-xl border border-border bg-surface p-5">
    <div class="mb-4 flex flex-col gap-1 sm:flex-row sm:items-center sm:justify-between">
      <div>
        <h2 class="text-base font-semibold text-ink">
          {{ t('dashboard.charts.trendTitle') }}
        </h2>
        <p class="text-xs text-ink-muted tabular-nums">
          {{ t('dashboard.charts.trendSubtitle', { from: fromDate, to: toDate }) }}
        </p>
      </div>
    </div>

    <div
      v-if="hasData"
      class="h-72 w-full"
    >
      <VChart
        :option="chartOption"
        autoresize
        class="h-full w-full"
      />
    </div>
    <div
      v-else
      class="flex h-72 items-center justify-center rounded-lg border border-dashed border-border bg-surface-muted/40 text-sm text-ink-muted"
    >
      {{ t('dashboard.charts.noChartData') }}
    </div>
  </article>
</template>
