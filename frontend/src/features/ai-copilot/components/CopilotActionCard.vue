<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { CheckCircle2, PackagePlus, Sparkles, Tag } from '@lucide/vue'
import { Button, InlineAlert, StatusBadge } from '@/components/ui'
import { useAuthStore } from '@/stores/authStore'
import { notify } from '@/lib/notify'
import { getApiErrorMessage } from '@/lib/errorMapper'
import { aiCopilotApi } from '../api/aiCopilotApi'
import type { AiActionCardPayload } from '../types/aiCopilot.types'

const props = defineProps<{
  actionCard: AiActionCardPayload
  applied?: boolean
  resultMessage?: string | null
  referenceId?: string | null
}>()

const emit = defineEmits<{
  applied: [payload: { message: string; referenceId: string | null }]
}>()

const { t } = useI18n()
const authStore = useAuthStore()

const isSubmitting = ref(false)
const errorText = ref<string | null>(null)

const isApplied = computed(() => Boolean(props.applied))

const needsSpecificBranch = computed(() => {
  if (props.actionCard.type !== 'DRAFT_RESTOCK') return false
  const payloadBranch = props.actionCard.payload?.branchId
  return !payloadBranch && authStore.activeBranchId === 'ALL'
})

function readString(key: string): string | undefined {
  const val = props.actionCard.payload?.[key]
  return typeof val === 'string' && val.trim().length > 0 ? val.trim() : undefined
}

function readNumber(key: string, fallback: number): number {
  const val = props.actionCard.payload?.[key]
  if (typeof val === 'number' && Number.isFinite(val)) return Math.round(val)
  if (typeof val === 'string') {
    const parsed = Number(val)
    if (Number.isFinite(parsed)) return Math.round(parsed)
  }
  return fallback
}

async function applyAction(): Promise<void> {
  if (isApplied.value || isSubmitting.value) return
  errorText.value = null

  const productId = readString('productId')
  if (!productId) {
    errorText.value = t('aiCopilot.action.invalidPayload')
    return
  }

  if (needsSpecificBranch.value) {
    errorText.value = t('aiCopilot.action.branchRequired')
    return
  }

  isSubmitting.value = true
  try {
    if (props.actionCard.type === 'DRAFT_RESTOCK') {
      const branchId = readString('branchId') ?? (authStore.activeBranchId !== 'ALL' ? authStore.activeBranchId : null)
      const qty = Math.max(1, Math.min(1000, readNumber('qty', 20)))
      const notes = readString('notes') ?? props.actionCard.description
      const res = await aiCopilotApi.draftRestock({
        actionKey: props.actionCard.actionKey,
        branchId,
        productId,
        qty,
        notes,
      })
      notify.success(res.message)
      emit('applied', { message: res.message, referenceId: res.referenceId })
    } else {
      const discountPercent = Math.max(1, Math.min(50, readNumber('discountPercent', 15)))
      const reason = readString('reason') ?? props.actionCard.description
      const res = await aiCopilotApi.promoDiscount({
        actionKey: props.actionCard.actionKey,
        productId,
        discountPercent,
        reason,
      })
      notify.success(res.message)
      emit('applied', { message: res.message, referenceId: res.referenceId })
    }
  } catch (err) {
    errorText.value = getApiErrorMessage(err)
  } finally {
    isSubmitting.value = false
  }
}
</script>

<template>
  <div class="mt-3 rounded-lg border border-border bg-surface-muted/45 p-3.5">
    <div class="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
      <div class="space-y-1">
        <div class="flex flex-wrap items-center gap-2">
          <StatusBadge :tone="isApplied ? 'success' : 'warning'">
            <CheckCircle2
              v-if="isApplied"
              class="h-3 w-3"
            />
            <Sparkles
              v-else
              class="h-3 w-3"
            />
            <span>{{ isApplied ? t('aiCopilot.action.appliedBadge') : t('aiCopilot.action.badge') }}</span>
          </StatusBadge>
          <span
            v-if="isApplied && referenceId"
            class="font-mono text-[11px] text-ink-muted"
          >
            {{ t('aiCopilot.action.reference', { id: referenceId }) }}
          </span>
        </div>
        <p class="text-sm font-semibold text-ink">
          {{ actionCard.label }}
        </p>
        <p class="text-xs leading-relaxed text-ink-muted">
          {{ resultMessage || actionCard.description }}
        </p>
      </div>

      <Button
        :variant="isApplied ? 'outline' : 'accent'"
        size="sm"
        class="shrink-0"
        :disabled="isApplied || isSubmitting"
        @click="applyAction"
      >
        <CheckCircle2
          v-if="isApplied"
          class="h-4 w-4 text-success-ink"
        />
        <PackagePlus
          v-else-if="actionCard.type === 'DRAFT_RESTOCK'"
          class="h-4 w-4"
        />
        <Tag
          v-else
          class="h-4 w-4"
        />
        <span>
          {{
            isApplied
              ? t('aiCopilot.action.appliedBadge')
              : isSubmitting
                ? t('aiCopilot.action.applying')
                : actionCard.label
          }}
        </span>
      </Button>
    </div>

    <InlineAlert
      v-if="errorText"
      variant="danger"
      class="mt-2.5"
      :message="errorText"
    />
  </div>
</template>
