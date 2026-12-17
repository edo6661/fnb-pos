<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { useForm } from 'vee-validate'
import { toTypedSchema } from '@vee-validate/zod'
import { z } from 'zod'
import axios from 'axios'
import { AlertTriangle, CheckCircle2, Lock } from '@lucide/vue'
import { Button, Dialog, InlineAlert, StatusBadge } from '@/components/ui'
import { formatIDR } from '@/lib/formatIDR'
import { getApiErrorMessage } from '@/lib/errorMapper'
import type { ApiResponse } from '@/lib/apiClient'
import { shiftApi } from '../api/shiftApi'
import type { OccupiedTableBlocker, ShiftSummary } from '../types/shift.types'

interface Props {
  open: boolean
  shift: ShiftSummary | null
}

const props = defineProps<Props>()

const emit = defineEmits<{
  'update:open': [value: boolean]
  closed: [shift: ShiftSummary]
}>()

const { t } = useI18n()
const router = useRouter()

const serverError = ref<string | null>(null)
const blockers = ref<OccupiedTableBlocker[]>([])
const closedSummary = ref<ShiftSummary | null>(null)
const submitting = ref(false)

const schema = computed(() =>
  toTypedSchema(
    z.object({
      actualCash: z
        .number({ invalid_type_error: t('shifts.validation.actualCashRequired') })
        .int(t('shifts.validation.wholeRupiah'))
        .min(0, t('shifts.validation.nonNegative')),
      notes: z.string().max(255).optional().or(z.literal('')),
    }),
  ),
)

const { handleSubmit, defineField, errors, resetForm } = useForm({
  validationSchema: schema,
  initialValues: {
    actualCash: undefined as unknown as number,
    notes: '',
  },
})

const [actualCash, actualCashAttrs] = defineField('actualCash')
const [notes, notesAttrs] = defineField('notes')

watch(
  () => props.open,
  (isOpen) => {
    if (isOpen) {
      serverError.value = null
      blockers.value = []
      closedSummary.value = null
      resetForm({ values: { actualCash: undefined as unknown as number, notes: '' } })
    }
  },
)

const varianceBadge = computed(() => {
  const variance = closedSummary.value?.variance ?? 0
  if (variance === 0) {
    return { variant: 'success' as const, label: t('shifts.variance.exact') }
  }
  if (variance < 0) {
    return { variant: 'danger' as const, label: t('shifts.variance.shortage') }
  }
  return { variant: 'warning' as const, label: t('shifts.variance.overage') }
})

function formatVariance(variance: number | null): string {
  if (variance === null) return '—'
  if (variance === 0) return formatIDR(0)
  return variance > 0 ? `+${formatIDR(variance)}` : `-${formatIDR(Math.abs(variance))}`
}

function goToTables(): void {
  emit('update:open', false)
  void router.push('/tables')
}

const onSubmit = handleSubmit(async (values) => {
  if (!props.shift) return
  submitting.value = true
  serverError.value = null
  blockers.value = []

  try {
    const result = await shiftApi.closeShift(props.shift.id, {
      actualCash: Math.round(values.actualCash),
      notes: values.notes?.trim() || null,
    })
    closedSummary.value = result
    emit('closed', result)
  } catch (err) {
    serverError.value = getApiErrorMessage(err)
    if (axios.isAxiosError(err)) {
      const payload = err.response?.data as Partial<ApiResponse<unknown>> | undefined
      const details = payload?.error?.details as
        | { occupiedTables?: OccupiedTableBlocker[] }
        | undefined
      if (payload?.error?.code === 'OPEN_BILLS_EXIST' && Array.isArray(details?.occupiedTables)) {
        blockers.value = details.occupiedTables
      }
    }
  } finally {
    submitting.value = false
  }
})
</script>

<template>
  <Dialog
    :open="open"
    :title="closedSummary ? t('shifts.closeModal.resultTitle') : t('shifts.closeModal.title')"
    :description="closedSummary ? t('shifts.closeModal.resultDescription') : t('shifts.closeModal.description')"
    max-width-class="max-w-md"
    @update:open="emit('update:open', $event)"
  >
    <!-- Step 2: Reconciliation Result After Close -->
    <div
      v-if="closedSummary"
      class="space-y-4"
    >
      <div class="flex items-center justify-between rounded-xl border border-border bg-surface-muted px-4 py-3">
        <div class="flex items-center gap-2 text-sm font-semibold text-ink">
          <CheckCircle2
            class="h-4 w-4 text-success-ink"
            aria-hidden="true"
          />
          <span>{{ t('shifts.closeModal.reconciliationStatus') }}</span>
        </div>
        <StatusBadge
          :variant="varianceBadge.variant"
          :label="varianceBadge.label"
        />
      </div>

      <dl class="space-y-2 rounded-xl border border-border bg-surface p-4 text-sm">
        <div class="flex items-center justify-between">
          <dt class="text-ink-muted">
            {{ t('shifts.fields.openingCash') }}
          </dt>
          <dd class="font-mono font-medium text-ink tabular-nums">
            {{ formatIDR(closedSummary.openingCash) }}
          </dd>
        </div>
        <div class="flex items-center justify-between">
          <dt class="text-ink-muted">
            {{ t('shifts.fields.paidCashSales') }}
          </dt>
          <dd class="font-mono font-medium text-ink tabular-nums">
            {{ formatIDR(closedSummary.paidCashSales) }}
          </dd>
        </div>
        <div class="flex items-center justify-between">
          <dt class="text-ink-muted">
            {{ t('shifts.fields.qrisSales') }}
          </dt>
          <dd class="font-mono font-medium text-ink tabular-nums">
            {{ formatIDR(closedSummary.qrisSales) }}
          </dd>
        </div>
        <div class="border-t border-border pt-2 flex items-center justify-between">
          <dt class="font-medium text-ink">
            {{ t('shifts.fields.expectedCash') }}
          </dt>
          <dd class="font-mono font-semibold text-ink tabular-nums">
            {{ formatIDR(closedSummary.expectedCash) }}
          </dd>
        </div>
        <div class="flex items-center justify-between">
          <dt class="font-medium text-ink">
            {{ t('shifts.fields.actualCash') }}
          </dt>
          <dd class="font-mono font-semibold text-ink tabular-nums">
            {{ formatIDR(closedSummary.actualCash) }}
          </dd>
        </div>
        <div class="border-t border-border pt-2 flex items-center justify-between">
          <dt class="font-semibold text-ink">
            {{ t('shifts.fields.variance') }}
          </dt>
          <dd
            class="font-mono text-base font-bold tabular-nums"
            :class="
              (closedSummary.variance ?? 0) === 0
                ? 'text-success-ink'
                : (closedSummary.variance ?? 0) < 0
                  ? 'text-danger-ink'
                  : 'text-warning-ink'
            "
          >
            {{ formatVariance(closedSummary.variance) }}
          </dd>
        </div>
      </dl>

      <div class="flex justify-end pt-2">
        <Button
          variant="primary"
          @click="emit('update:open', false)"
        >
          {{ t('actions.close') }}
        </Button>
      </div>
    </div>

    <!-- Step 1: Blind Cash Count Form -->
    <form
      v-else
      class="space-y-4"
      @submit.prevent="onSubmit"
    >
      <div class="rounded-lg border border-border bg-surface-muted px-3.5 py-2.5 text-xs text-ink-muted">
        <div class="flex items-center gap-1.5 font-semibold text-ink">
          <Lock
            class="h-3.5 w-3.5 text-accent"
            aria-hidden="true"
          />
          <span>{{ t('shifts.closeModal.blindHintTitle') }}</span>
        </div>
        <p class="mt-1">
          {{ t('shifts.closeModal.blindHintBody') }}
        </p>
      </div>

      <InlineAlert
        v-if="serverError"
        variant="danger"
        :message="serverError"
      />

      <!-- Occupied Table / Open Bill Blockers -->
      <div
        v-if="blockers.length > 0"
        class="space-y-2 rounded-xl border border-warning-border bg-warning-bg p-3.5 text-xs text-warning-ink"
      >
        <div class="flex items-center gap-1.5 font-semibold">
          <AlertTriangle
            class="h-4 w-4 shrink-0"
            aria-hidden="true"
          />
          <span>{{ t('shifts.closeModal.openBillsTitle', { count: blockers.length }) }}</span>
        </div>
        <ul class="space-y-1 pl-5 list-disc">
          <li
            v-for="b in blockers"
            :key="b.orderId"
            class="font-mono tabular-nums"
          >
            {{ b.tableName }} — {{ b.orderNumber }}
          </li>
        </ul>
        <div class="pt-1">
          <Button
            type="button"
            variant="outline"
            size="sm"
            @click="goToTables"
          >
            {{ t('shifts.closeModal.goToTables') }}
          </Button>
        </div>
      </div>

      <div class="space-y-2">
        <label
          for="actual-cash-input"
          class="block text-sm font-medium text-ink"
        >
          {{ t('shifts.closeModal.actualCashLabel') }}
        </label>
        <div class="relative">
          <span
            class="pointer-events-none absolute inset-y-0 left-3.5 flex items-center font-mono text-sm font-semibold text-ink-muted"
            aria-hidden="true"
          >
            Rp
          </span>
          <input
            id="actual-cash-input"
            v-model.number="actualCash"
            v-bind="actualCashAttrs"
            type="number"
            min="0"
            step="500"
            inputmode="numeric"
            placeholder="0"
            class="h-12 w-full rounded-lg border border-border-strong bg-surface pl-11 pr-3.5 font-mono text-lg font-semibold text-ink tabular-nums placeholder:text-ink-subtle focus:border-accent focus:outline-none"
          >
        </div>
        <p
          v-if="errors.actualCash"
          class="text-xs font-medium text-danger-ink"
        >
          {{ errors.actualCash }}
        </p>
      </div>

      <div class="space-y-1.5">
        <label
          for="close-shift-notes"
          class="block text-sm font-medium text-ink"
        >
          {{ t('shifts.closeModal.notesLabel') }}
        </label>
        <textarea
          id="close-shift-notes"
          v-model="notes"
          v-bind="notesAttrs"
          rows="2"
          :placeholder="t('shifts.closeModal.notesPlaceholder')"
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
          {{ t('shifts.closeModal.submit') }}
        </Button>
      </div>
    </form>
  </Dialog>
</template>
