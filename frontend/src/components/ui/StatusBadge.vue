<script setup lang="ts">
import { cn } from '@/lib/cn'

export type StatusBadgeVariant = 'success' | 'warning' | 'danger' | 'neutral' | 'accent'

interface Props {
  variant?: StatusBadgeVariant
  label: string
  dot?: boolean
  class?: string
}

const props = withDefaults(defineProps<Props>(), {
  variant: 'neutral',
  dot: true,
})

const variantMap: Record<StatusBadgeVariant, string> = {
  success: 'bg-success-bg text-success-ink border-success-border',
  warning: 'bg-warning-bg text-warning-ink border-warning-border',
  danger: 'bg-danger-bg text-danger-ink border-danger-border',
  neutral: 'bg-neutral-bg text-neutral-ink border-neutral-border',
  accent: 'bg-accent-soft text-accent border-accent/30',
}

const dotMap: Record<StatusBadgeVariant, string> = {
  success: 'bg-success-ink',
  warning: 'bg-warning-ink',
  danger: 'bg-danger-ink',
  neutral: 'bg-neutral-ink',
  accent: 'bg-accent',
}
</script>

<template>
  <span
    :class="
      cn(
        'inline-flex items-center gap-1.5 rounded-md border px-2 py-0.5 text-xs font-medium leading-tight whitespace-nowrap',
        variantMap[variant],
        props.class,
      )
    "
  >
    <span
      v-if="dot"
      :class="cn('h-1.5 w-1.5 rounded-full shrink-0', dotMap[variant])"
      aria-hidden="true"
    />
    <span>{{ label }}</span>
  </span>
</template>
