<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useQueryClient } from '@tanstack/vue-query'
import { RotateCcw } from '@lucide/vue'
import { ConfirmDialog } from '@/components/ui'
import { resetDemoData } from '../api/demoApi'
import { notify } from '@/lib/notify'
import { getApiErrorMessage } from '@/lib/errorMapper'

const { t } = useI18n()
const queryClient = useQueryClient()

const dialogOpen = ref(false)
const resetting = ref(false)

async function handleConfirmReset(): Promise<void> {
  if (resetting.value) return
  resetting.value = true
  try {
    await resetDemoData()
    await queryClient.invalidateQueries()
    dialogOpen.value = false
    notify.success(t('demo.resetSuccess'))
  } catch (err) {
    notify.error(getApiErrorMessage(err))
  } finally {
    resetting.value = false
  }
}
</script>

<template>
  <button
    type="button"
    class="inline-flex min-h-11 min-w-11 items-center justify-center gap-1.5 rounded-lg border border-border bg-surface px-2.5 text-xs font-medium text-ink-muted transition-colors hover:border-border-strong hover:bg-surface-muted hover:text-ink cursor-pointer"
    :title="t('demo.resetTooltip')"
    :aria-label="t('demo.resetButton')"
    @click="dialogOpen = true"
  >
    <RotateCcw class="h-4 w-4" />
    <span class="hidden sm:inline">{{ t('demo.resetButton') }}</span>
  </button>

  <ConfirmDialog
    :open="dialogOpen"
    :title="t('demo.resetConfirmTitle')"
    :message="t('demo.resetConfirmMessage')"
    :confirm-label="t('demo.resetConfirmAction')"
    :loading="resetting"
    tone="danger"
    @close="dialogOpen = false"
    @confirm="handleConfirmReset"
  />
</template>
