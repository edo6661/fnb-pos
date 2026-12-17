<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useForm } from 'vee-validate'
import { toTypedSchema } from '@vee-validate/zod'
import { z } from 'zod'
import { Wallet } from '@lucide/vue'
import { Button, Dialog, InlineAlert } from '@/components/ui'
import { formatIDR } from '@/lib/formatIDR'
import { getApiErrorMessage } from '@/lib/errorMapper'
import { shiftApi } from '../api/shiftApi'
import type { ShiftSummary } from '../types/shift.types'

interface Props {
  open: boolean
}

const props = defineProps<Props>()

const emit = defineEmits<{
  'update:open': [value: boolean]
  opened: [shift: ShiftSummary]
}>()

const { t } = useI18n()
const serverError = ref<string | null>(null)
const submitting = ref(false)

const schema = computed(() =>
  toTypedSchema(
    z.object({
      openingCash: z
        .number({ invalid_type_error: t('shifts.validation.openingCashRequired') })
        .int(t('shifts.validation.wholeRupiah'))
        .min(0, t('shifts.validation.nonNegative')),
      notes: z.string().max(255).optional().or(z.literal('')),
    }),
  ),
)

const { handleSubmit, defineField, errors, resetForm, setFieldValue } = useForm({
  validationSchema: schema,
  initialValues: {
    openingCash: 500000,
    notes: '',
  },
})

const [openingCash, openingCashAttrs] = defineField('openingCash')
const [notes, notesAttrs] = defineField('notes')

const presets = [0, 300000, 500000, 1000000]

watch(
  () => props.open,
  (isOpen) => {
    if (isOpen) {
      serverError.value = null
      resetForm({ values: { openingCash: 500000, notes: '' } })
    }
  },
)

const onSubmit = handleSubmit(async (values) => {
  submitting.value = true
  serverError.value = null
  try {
    const created = await shiftApi.openShift({
      openingCash: Math.round(values.openingCash),
      notes: values.notes?.trim() || null,
    })
    emit('opened', created)
    emit('update:open', false)
  } catch (err) {
    serverError.value = getApiErrorMessage(err)
  } finally {
    submitting.value = false
  }
})
</script>

<template>
  <Dialog
    :open="open"
    :title="t('shifts.openModal.title')"
    :description="t('shifts.openModal.description')"
    max-width-class="max-w-md"
    @update:open="emit('update:open', $event)"
  >
    <form
      class="space-y-4"
      @submit.prevent="onSubmit"
    >
      <InlineAlert
        v-if="serverError"
        variant="danger"
        :message="serverError"
      />

      <div class="space-y-2">
        <label
          for="opening-cash-input"
          class="flex items-center gap-1.5 text-sm font-medium text-ink"
        >
          <Wallet
            class="h-4 w-4 text-accent"
            aria-hidden="true"
          />
          <span>{{ t('shifts.openModal.openingCashLabel') }}</span>
        </label>

        <input
          id="opening-cash-input"
          v-model.number="openingCash"
          v-bind="openingCashAttrs"
          type="number"
          min="0"
          step="1000"
          inputmode="numeric"
          class="h-12 w-full rounded-lg border border-border-strong bg-surface px-3.5 font-mono text-lg font-semibold text-ink tabular-nums focus:border-accent focus:outline-none"
        >
        <p
          v-if="errors.openingCash"
          class="text-xs font-medium text-danger-ink"
        >
          {{ errors.openingCash }}
        </p>

        <div class="grid grid-cols-2 gap-2 pt-1 sm:grid-cols-4">
          <button
            v-for="amount in presets"
            :key="amount"
            type="button"
            class="min-h-11 rounded-lg border border-border bg-surface-muted px-2.5 py-2 font-mono text-xs font-semibold text-ink tabular-nums transition-colors hover:border-border-strong hover:bg-surface cursor-pointer"
            :class="openingCash === amount ? 'border-accent bg-accent-soft text-accent' : ''"
            @click="setFieldValue('openingCash', amount)"
          >
            {{ formatIDR(amount) }}
          </button>
        </div>
      </div>

      <div class="space-y-1.5">
        <label
          for="open-shift-notes"
          class="block text-sm font-medium text-ink"
        >
          {{ t('shifts.openModal.notesLabel') }}
        </label>
        <textarea
          id="open-shift-notes"
          v-model="notes"
          v-bind="notesAttrs"
          rows="2"
          :placeholder="t('shifts.openModal.notesPlaceholder')"
          class="w-full rounded-lg border border-border-strong bg-surface px-3 py-2 text-sm text-ink placeholder:text-ink-subtle focus:border-accent focus:outline-none"
        />
      </div>

      <div class="flex items-center justify-end gap-2 border-t border-border pt-4">
        <Button
          type="button"
          variant="ghost"
          :disabled="submitting"
          @click="emit('update:open', false)"
        >
          {{ t('actions.cancel') }}
        </Button>
        <Button
          type="submit"
          variant="primary"
          :loading="submitting"
        >
          {{ t('shifts.openModal.submit') }}
        </Button>
      </div>
    </form>
  </Dialog>
</template>
