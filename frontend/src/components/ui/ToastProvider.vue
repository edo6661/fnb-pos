<script setup lang="ts">
import { X, CheckCircle2, AlertCircle, AlertTriangle, Info } from '@lucide/vue'
import { dismissToast, toastState, type ToastVariant } from '@/lib/notify'
import { cn } from '@/lib/cn'

const variantClass: Record<ToastVariant, string> = {
  info: 'bg-surface text-ink border-border-strong',
  success: 'bg-success-bg text-success-ink border-success-border',
  warning: 'bg-warning-bg text-warning-ink border-warning-border',
  danger: 'bg-danger-bg text-danger-ink border-danger-border',
}

function getIcon(variant: ToastVariant) {
  switch (variant) {
    case 'success':
      return CheckCircle2
    case 'warning':
      return AlertTriangle
    case 'danger':
      return AlertCircle
    default:
      return Info
  }
}
</script>

<template>
  <Teleport to="body">
    <div
      aria-live="polite"
      class="no-print pointer-events-none fixed right-4 bottom-4 z-50 flex w-full max-w-sm flex-col gap-2"
    >
      <TransitionGroup name="pos-fade">
        <div
          v-for="item in toastState.items"
          :key="item.id"
          :class="
            cn(
              'pointer-events-auto flex items-start gap-2.5 rounded-xl border px-4 py-3 text-sm shadow-sm',
              variantClass[item.variant],
            )
          "
        >
          <component
            :is="getIcon(item.variant)"
            class="mt-0.5 h-4 w-4 shrink-0"
            aria-hidden="true"
          />
          <p class="flex-1 text-sm leading-snug">
            {{ item.message }}
          </p>
          <button
            type="button"
            class="rounded p-0.5 opacity-70 hover:opacity-100 cursor-pointer"
            aria-label="Close notification"
            @click="dismissToast(item.id)"
          >
            <X class="h-4 w-4" />
          </button>
        </div>
      </TransitionGroup>
    </div>
  </Teleport>
</template>
