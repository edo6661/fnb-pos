<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { Inbox } from '@lucide/vue'

interface Props {
  title?: string
  description?: string
}

defineProps<Props>()
const { t } = useI18n()
</script>

<template>
  <div class="flex flex-col items-center justify-center rounded-xl border border-dashed border-border-strong bg-surface px-6 py-10 text-center">
    <div class="mb-3 flex h-11 w-11 items-center justify-center rounded-full bg-surface-muted text-ink-muted">
      <slot name="icon">
        <Inbox
          class="h-5 w-5"
          aria-hidden="true"
        />
      </slot>
    </div>
    <p class="text-sm font-semibold text-ink">
      {{ title || t('empty.defaultTitle') }}
    </p>
    <p class="mt-1 max-w-sm text-xs text-ink-muted">
      {{ description || t('empty.defaultDescription') }}
    </p>
    <div
      v-if="$slots.action"
      class="mt-4"
    >
      <slot name="action" />
    </div>
  </div>
</template>
