<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { use } from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { BarChart, LineChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TooltipComponent } from 'echarts/components'
import VChart from 'vue-echarts'
import { useThemeStore } from '@/stores/themeStore'
import { formatCompactIDR, readChartThemeTokens } from '@/features/dashboard/utils/chartTheme'
import type { AiChartPayload } from '../types/aiCopilot.types'

use([CanvasRenderer, BarChart, LineChart, GridComponent, TooltipComponent, LegendComponent])

const props = defineProps<{
  chart: AiChartPayload
}>()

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

const chartOption = computed(() => {
  void themeTick.value
  const tokens = readChartThemeTokens()
  const palette = [tokens.accent, tokens.primary, tokens.success, tokens.warning]
  const isLine = props.chart.type === 'line'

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
    },
    legend: {
      show: props.chart.series.length > 1,
      top: 0,
      right: 0,
      textStyle: {
        color: tokens.inkMuted,
        fontFamily: tokens.fontSans,
        fontSize: 11,
      },
    },
    grid: {
      top: props.chart.series.length > 1 ? 32 : 16,
      right: 14,
      bottom: 24,
      left: 12,
      containLabel: true,
    },
    xAxis: {
      type: 'category',
      data: props.chart.labels,
      axisLine: { lineStyle: { color: tokens.border } },
      axisTick: { show: false },
      axisLabel: {
        color: tokens.inkMuted,
        fontFamily: tokens.fontSans,
        fontSize: 11,
        interval: 0,
        rotate: props.chart.labels.length > 6 ? 18 : 0,
      },
    },
    yAxis: {
      type: 'value',
      splitLine: { lineStyle: { color: tokens.border, type: 'dashed' } },
      axisLabel: {
        color: tokens.inkMuted,
        fontFamily: tokens.fontMono,
        fontSize: 11,
        formatter: (value: number) => (Math.abs(value) >= 1000 ? formatCompactIDR(value) : String(value)),
      },
    },
    series: props.chart.series.map((s, idx) => {
      const color = palette[idx % palette.length]
      return {
        name: s.name,
        type: isLine ? 'line' : 'bar',
        smooth: isLine ? 0.25 : undefined,
        barMaxWidth: 36,
        data: s.data,
        itemStyle: {
          color,
          borderRadius: isLine ? 0 : [4, 4, 0, 0],
        },
        lineStyle: isLine ? { width: 2.5, color } : undefined,
      }
    }),
  }
})
</script>

<template>
  <div class="mt-3 rounded-lg border border-border bg-surface-muted/35 p-3">
    <p class="mb-2 text-xs font-semibold text-ink">
      {{ chart.title }}
    </p>
    <div class="h-56 w-full">
      <VChart
        :option="chartOption"
        autoresize
        class="h-full w-full"
      />
    </div>
  </div>
</template>
