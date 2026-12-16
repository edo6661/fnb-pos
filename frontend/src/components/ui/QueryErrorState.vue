<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { AlertTriangle, RefreshCw } from '@lucide/vue'
import { getApiErrorMessage } from '@/lib/errorMapper'
import Button from './Button.vue'

interface Props {
  error?: unknown
  title?: string
  message?: string
}

const props = defineProps<Props>()
const emit = defineEmits<{ retry: [] }>()
const { t } = useI18n()

const resolvedMessage = computed(() => {
  if (props.message) return props.message
  if (props.error) return getApiErrorMessage(props.error)
  return t('errors.UNKNOWN')
})
</script>

<template>
  <div
    role="alert"
    class="flex flex-col items-center justify-center rounded-xl border border-danger-border bg-danger-bg/50 px-6 py-8 text-center"
  >
    <AlertTriangle
      class="mb-2.5 h-6 w-6 text-danger-ink"
      aria-hidden="true"
    />
    <p class="text-sm font-semibold text-ink">
      {{ title || t('queryError.title') }}
    </p>
    <p class="mt-1 max-w-md text-xs text-ink-muted">
      {{ resolvedMessage }}
    </p>
    <Button
      variant="outline"
      size="sm"
      class="mt-4"
      @click="emit('retry')"
    >
      <RefreshCw
        class="h-3.5 w-3.5"
        aria-hidden="true"
      />
      <span>{{ t('queryError.retry') }}</span>
    </Button>
  </div>
</template>
