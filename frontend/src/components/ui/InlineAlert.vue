<script setup lang="ts">
import { computed } from 'vue'
import { AlertCircle, CheckCircle2, Info, AlertTriangle } from '@lucide/vue'
import { cn } from '@/lib/cn'

export type AlertVariant = 'info' | 'success' | 'warning' | 'danger'

interface Props {
  variant?: AlertVariant
  tone?: AlertVariant
  title?: string
  message: string
  class?: string
}

const props = defineProps<Props>()

const resolvedVariant = computed<AlertVariant>(() => props.variant ?? props.tone ?? 'info')

const variantStyles: Record<AlertVariant, string> = {
  info: 'bg-surface-muted text-ink border-border-strong',
  success: 'bg-success-bg text-success-ink border-success-border',
  warning: 'bg-warning-bg text-warning-ink border-warning-border',
  danger: 'bg-danger-bg text-danger-ink border-danger-border',
}

const iconComponent = computed(() => {
  switch (resolvedVariant.value) {
    case 'success':
      return CheckCircle2
    case 'warning':
      return AlertTriangle
    case 'danger':
      return AlertCircle
    default:
      return Info
  }
})
</script>

<template>
  <div
    role="alert"
    :class="cn('flex items-start gap-2.5 rounded-lg border px-3.5 py-2.5 text-sm', variantStyles[resolvedVariant], props.class)"
  >
    <component
      :is="iconComponent"
      class="mt-0.5 h-4 w-4 shrink-0"
      aria-hidden="true"
    />
    <div class="min-w-0 flex-1">
      <p
        v-if="title"
        class="font-semibold leading-snug"
      >
        {{ title }}
      </p>
      <p class="leading-snug">
        {{ message }}
      </p>
    </div>
  </div>
</template>
