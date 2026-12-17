<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { AlertTriangle, Bot, Boxes, CheckCircle2 } from '@lucide/vue'
import { Button, StatusBadge } from '@/components/ui'
import { formatIDR } from '@/lib/formatIDR'
import type { AnomalySignal } from '../types/dashboard.types'

const props = defineProps<{
  anomaly: AnomalySignal
}>()

const { t } = useI18n()
const router = useRouter()

const hasStockAlert = computed(
  () => props.anomaly.lowStockCount > 0 || props.anomaly.outOfStockCount > 0,
)

const isAlertActive = computed(
  () => props.anomaly.hasAnomaly || props.anomaly.voidAnomalyDetected || hasStockAlert.value,
)

const isHighSeverity = computed(
  () => props.anomaly.severity === 'HIGH' || props.anomaly.voidAnomalyDetected,
)

function investigateWithAi(): void {
  const prompt = props.anomaly.suggestedAiPrompt?.trim() || t('dashboard.anomaly.defaultAiPrompt')
  void router.push({
    path: '/ai-copilot',
    query: { prompt },
  })
}

function goToInventory(): void {
  void router.push('/inventory')
}
</script>

<template>
  <section
    v-if="isAlertActive"
    :class="[
      'rounded-xl border p-4 sm:p-5',
      isHighSeverity
        ? 'border-danger-border bg-danger-bg/40'
        : 'border-warning-border bg-warning-bg/40',
    ]"
  >
    <div class="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
      <div class="flex items-start gap-3">
        <div
          :class="[
            'mt-0.5 flex h-9 w-9 shrink-0 items-center justify-center rounded-lg border',
            isHighSeverity
              ? 'border-danger-border bg-danger-bg text-danger-ink'
              : 'border-warning-border bg-warning-bg text-warning-ink',
          ]"
        >
          <AlertTriangle class="h-4.5 w-4.5" />
        </div>
        <div class="space-y-1.5">
          <div class="flex flex-wrap items-center gap-2">
            <StatusBadge :tone="isHighSeverity ? 'danger' : 'warning'">
              {{
                isHighSeverity
                  ? t('dashboard.anomaly.badgeHigh')
                  : t('dashboard.anomaly.badgeWarning')
              }}
            </StatusBadge>
            <h2
              v-if="anomaly.voidAnomalyDetected"
              class="text-sm font-semibold text-ink"
            >
              {{ t('dashboard.anomaly.voidTitle') }}
            </h2>
          </div>

          <p
            v-if="anomaly.voidAnomalyDetected"
            class="text-xs leading-relaxed text-ink-muted tabular-nums"
          >
            {{
              t('dashboard.anomaly.voidDescription', {
                nightCount: anomaly.nightShiftVoidCount,
                totalCount: anomaly.totalVoidCount7d,
                amount: formatIDR(anomaly.voidedAmount7d),
                branch: anomaly.topVoidBranchName || '—',
              })
            }}
          </p>

          <p
            v-if="hasStockAlert"
            class="text-xs font-medium text-ink-muted tabular-nums"
          >
            {{
              t('dashboard.anomaly.stockSummary', {
                lowCount: anomaly.lowStockCount,
                outCount: anomaly.outOfStockCount,
              })
            }}
          </p>
        </div>
      </div>

      <div class="flex flex-wrap items-center gap-2.5 lg:shrink-0">
        <Button
          v-if="hasStockAlert"
          variant="outline"
          size="sm"
          @click="goToInventory"
        >
          <Boxes class="h-4 w-4" />
          <span>{{ t('dashboard.anomaly.checkInventory') }}</span>
        </Button>

        <Button
          variant="accent"
          size="sm"
          @click="investigateWithAi"
        >
          <Bot class="h-4 w-4" />
          <span>{{ t('dashboard.anomaly.investigateAi') }}</span>
        </Button>
      </div>
    </div>
  </section>

  <section
    v-else
    class="flex flex-col gap-3 rounded-xl border border-success-border bg-success-bg/30 p-4 sm:flex-row sm:items-center sm:justify-between"
  >
    <div class="flex items-center gap-3">
      <div class="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg border border-success-border bg-success-bg text-success-ink">
        <CheckCircle2 class="h-4 w-4" />
      </div>
      <div>
        <div class="flex items-center gap-2">
          <StatusBadge tone="success">
            {{ t('dashboard.anomaly.badgeHealthy') }}
          </StatusBadge>
          <span class="text-sm font-semibold text-ink">{{ t('dashboard.anomaly.healthyTitle') }}</span>
        </div>
        <p class="mt-0.5 text-xs text-ink-muted">
          {{ t('dashboard.anomaly.healthyDescription') }}
        </p>
      </div>
    </div>

    <Button
      variant="outline"
      size="sm"
      @click="investigateWithAi"
    >
      <Bot class="h-4 w-4" />
      <span>{{ t('dashboard.anomaly.investigateAi') }}</span>
    </Button>
  </section>
</template>
