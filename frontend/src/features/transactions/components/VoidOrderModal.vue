<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useForm } from 'vee-validate'
import { toTypedSchema } from '@vee-validate/zod'
import { z } from 'zod'
import { AlertTriangle } from '@lucide/vue'
import { Button, Dialog, InlineAlert, PinPromptModal } from '@/components/ui'
import { formatIDR } from '@/lib/formatIDR'
import { getApiErrorMessage } from '@/lib/errorMapper'
import type { Order } from '@/features/pos/types/pos.types'
import { transactionApi } from '../api/transactionApi'

interface Props {
  open: boolean
  order: Order | null
}

const props = defineProps<Props>()

const emit = defineEmits<{
  'update:open': [value: boolean]
  voided: [order: Order]
}>()

const { t } = useI18n()

const pinModalOpen = ref(false)
const pendingReason = ref('')
const pinLoading = ref(false)
const pinError = ref<string | null>(null)

const schema = computed(() =>
  toTypedSchema(
    z.object({
      voidReason: z
        .string()
        .trim()
        .min(3, t('transactions.voidModal.reasonRequired'))
        .max(255, t('transactions.voidModal.reasonTooLong')),
    }),
  ),
)

const { handleSubmit, defineField, errors, resetForm, setFieldValue } = useForm({
  validationSchema: schema,
  initialValues: {
    voidReason: '',
  },
})

const [voidReason, voidReasonAttrs] = defineField('voidReason')

const quickReasons = computed(() => [
  t('transactions.voidModal.presets.wrongInput'),
  t('transactions.voidModal.presets.customerCancelled'),
  t('transactions.voidModal.presets.duplicateOrder'),
])

watch(
  () => props.open,
  (isOpen) => {
    if (isOpen) {
      pendingReason.value = ''
      pinModalOpen.value = false
      pinError.value = null
      resetForm({ values: { voidReason: '' } })
    }
  },
)

const onReasonSubmit = handleSubmit((values) => {
  pendingReason.value = values.voidReason.trim()
  pinError.value = null
  pinModalOpen.value = true
})

async function handlePinSubmit(pin: string): Promise<void> {
  if (!props.order) return
  pinLoading.value = true
  pinError.value = null
  try {
    const voided = await transactionApi.voidOrder(props.order.id, {
      supervisorPin: pin,
      voidReason: pendingReason.value,
    })
    pinModalOpen.value = false
    emit('voided', voided)
    emit('update:open', false)
  } catch (err) {
    pinError.value = getApiErrorMessage(err)
  } finally {
    pinLoading.value = false
  }
}
</script>

<template>
  <Dialog
    :open="open && !pinModalOpen"
    :title="t('transactions.voidModal.title')"
    :description="t('transactions.voidModal.description')"
    max-width-class="max-w-md"
    @update:open="emit('update:open', $event)"
  >
    <form
      v-if="order"
      class="space-y-4"
      @submit.prevent="onReasonSubmit"
    >
      <div class="rounded-xl border border-border bg-surface-muted p-3.5 text-sm space-y-1.5">
        <div class="flex items-center justify-between">
          <span class="text-ink-muted">{{ t('transactions.table.orderNumber') }}</span>
          <span class="font-mono font-bold text-ink tabular-nums">{{ order.orderNumber }}</span>
        </div>
        <div class="flex items-center justify-between">
          <span class="text-ink-muted">{{ t('transactions.table.total') }}</span>
          <span class="font-mono font-bold text-ink tabular-nums">{{ formatIDR(order.grandTotal) }}</span>
        </div>
        <div class="flex items-center justify-between">
          <span class="text-ink-muted">{{ t('transactions.table.payment') }}</span>
          <span class="font-mono font-semibold text-ink">{{ order.paymentMethod ?? '—' }}</span>
        </div>
      </div>

      <InlineAlert
        variant="warning"
        :message="t('transactions.voidModal.impactWarning')"
      >
        <template #icon>
          <AlertTriangle
            class="h-4 w-4 shrink-0"
            aria-hidden="true"
          />
        </template>
      </InlineAlert>

      <div class="space-y-2">
        <label
          for="void-reason-input"
          class="block text-sm font-medium text-ink"
        >
          {{ t('transactions.voidModal.reasonLabel') }}
        </label>
        <textarea
          id="void-reason-input"
          v-model="voidReason"
          v-bind="voidReasonAttrs"
          rows="3"
          :placeholder="t('transactions.voidModal.reasonPlaceholder')"
          class="w-full rounded-lg border border-border-strong bg-surface px-3 py-2 text-sm text-ink placeholder:text-ink-subtle focus:border-accent focus:outline-none"
        />
        <p
          v-if="errors.voidReason"
          class="text-xs font-medium text-danger-ink"
        >
          {{ errors.voidReason }}
        </p>

        <div class="flex flex-wrap gap-1.5 pt-1">
          <button
            v-for="preset in quickReasons"
            :key="preset"
            type="button"
            class="rounded-md border border-border bg-surface-muted px-2.5 py-1 text-xs font-medium text-ink-muted transition-colors hover:border-border-strong hover:text-ink cursor-pointer"
            @click="setFieldValue('voidReason', preset)"
          >
            {{ preset }}
          </button>
        </div>
      </div>

      <div class="flex items-center justify-end gap-2 border-t border-border pt-4">
        <Button
          type="button"
          variant="ghost"
          @click="emit('update:open', false)"
        >
          {{ t('actions.cancel') }}
        </Button>
        <Button
          type="submit"
          variant="danger"
        >
          {{ t('transactions.voidModal.continueToPin') }}
        </Button>
      </div>
    </form>
  </Dialog>

  <PinPromptModal
    v-model:open="pinModalOpen"
    :title="t('transactions.voidModal.pinTitle')"
    :description="t('transactions.voidModal.pinDescription')"
    :loading="pinLoading"
    :error-message="pinError"
    @submit="handlePinSubmit"
  />
</template>
