<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { Banknote, CheckCircle2, Loader2, QrCode, RotateCcw } from '@lucide/vue'
import { Button, Dialog, InlineAlert, StatusBadge } from '@/components/ui'
import { formatIDR } from '@/lib/formatIDR'
import type { Order, OrderType, QrisInitResponse } from '../types/pos.types'

interface Props {
  open: boolean
  orderType: OrderType
  tableLabel?: string | null
  grandTotal: number
  activeOrder: Order | null
  qrisInit: QrisInitResponse | null
  cashLoading?: boolean
  qrisInitLoading?: boolean
  qrisWebhookLoading?: boolean
  errorMessage?: string | null
}

const props = withDefaults(defineProps<Props>(), {
  tableLabel: null,
  cashLoading: false,
  qrisInitLoading: false,
  qrisWebhookLoading: false,
  errorMessage: null,
})

const emit = defineEmits<{
  'update:open': [value: boolean]
  payCash: [amountTendered: number]
  initiateQris: []
  simulateQrisSuccess: []
  cancelQris: []
}>()

const { t } = useI18n()

const method = ref<'CASH' | 'QRIS'>('CASH')
const tenderedInput = ref('')
const localError = ref<string | null>(null)

watch(
  () => props.open,
  (isOpen) => {
    if (isOpen) {
      method.value = props.qrisInit ? 'QRIS' : 'CASH'
      tenderedInput.value = String(props.grandTotal)
      localError.value = null
    }
  },
)

const parsedTendered = computed(() => {
  const digits = tenderedInput.value.replace(/[^\d]/g, '')
  return digits ? Number(digits) : 0
})

const changeAmount = computed(() => parsedTendered.value - props.grandTotal)
const isTenderedSufficient = computed(() => parsedTendered.value >= props.grandTotal)

const quickDenominations = computed(() => [
  { label: t('pos.checkout.exactAmount'), amount: props.grandTotal },
  { label: 'Rp 50.000', amount: 50_000 },
  { label: 'Rp 100.000', amount: 100_000 },
])

function selectMethod(next: 'CASH' | 'QRIS'): void {
  localError.value = null
  method.value = next
  if (next === 'QRIS' && !props.qrisInit && !props.qrisInitLoading) {
    emit('initiateQris')
  }
}

function handleSwitchToCash(): void {
  localError.value = null
  method.value = 'CASH'
  emit('cancelQris')
}

function setDenomination(amount: number): void {
  localError.value = null
  tenderedInput.value = String(amount)
}

function submitCash(): void {
  localError.value = null
  if (!isTenderedSufficient.value) {
    localError.value = t('pos.checkout.insufficientCash', {
      total: formatIDR(props.grandTotal),
    })
    return
  }
  emit('payCash', parsedTendered.value)
}

// deterministic 21x21 QR matrix path for clean vector simulation card
const qrModulesPath = computed(() => {
  const seedStr = props.qrisInit?.qrContent || props.activeOrder?.orderNumber || 'KOPINUSA-QRIS'
  const size = 21
  const cells: string[] = []

  const isFinder = (r: number, c: number): boolean => {
    const inTopLeft = r < 7 && c < 7
    const inTopRight = r < 7 && c >= size - 7
    const inBottomLeft = r >= size - 7 && c < 7
    return inTopLeft || inTopRight || inBottomLeft
  }

  const isFinderBorderOrCenter = (r: number, c: number): boolean => {
    const lr = r < 7 ? r : r >= size - 7 ? r - (size - 7) : -1
    const lc = c < 7 ? c : c >= size - 7 ? c - (size - 7) : -1
    if (lr === -1 || lc === -1) return false
    if (lr === 0 || lr === 6 || lc === 0 || lc === 6) return true
    return lr >= 2 && lr <= 4 && lc >= 2 && lc <= 4
  }

  let hash = 2166136261
  for (let i = 0; i < seedStr.length; i++) {
    hash ^= seedStr.charCodeAt(i)
    hash = Math.imul(hash, 16777619)
  }

  for (let r = 0; r < size; r++) {
    for (let c = 0; c < size; c++) {
      let filled = false
      if (isFinder(r, c)) {
        filled = isFinderBorderOrCenter(r, c)
      } else {
        const bitHash = Math.imul(hash ^ (r * 31 + c * 17), 2246822519) >>> 0
        filled = (bitHash & 1) === 1
      }
      if (filled) {
        cells.push(`M${c},${r}h1v1h-1z`)
      }
    }
  }
  return cells.join('')
})
</script>

<template>
  <Dialog
    :open="open"
    :title="t('pos.checkout.title')"
    :description="t('pos.checkout.subtitle')"
    max-width-class="max-w-lg"
    @update:open="emit('update:open', $event)"
  >
    <div class="space-y-4">
      <!-- Summary Header -->
      <div class="flex items-center justify-between gap-3 rounded-xl border border-border bg-surface-muted/50 px-4 py-3">
        <div class="min-w-0">
          <div class="flex flex-wrap items-center gap-1.5">
            <StatusBadge
              tone="neutral"
              :label="t(`pos.orderType.${orderType}`)"
            />
            <span
              v-if="tableLabel"
              class="text-xs font-medium text-ink-muted"
            >
              · {{ tableLabel }}
            </span>
          </div>
          <p
            v-if="activeOrder"
            class="mt-1 font-mono text-xs text-ink-subtle"
          >
            {{ activeOrder.orderNumber }}
          </p>
        </div>

        <div class="text-right">
          <p class="text-[11px] font-medium text-ink-muted">
            {{ t('pos.cart.grandTotal') }}
          </p>
          <p class="font-mono text-xl font-bold text-ink tabular-nums">
            {{ formatIDR(grandTotal) }}
          </p>
        </div>
      </div>

      <!-- Payment Method Switcher -->
      <div class="grid grid-cols-2 gap-2">
        <button
          type="button"
          :disabled="cashLoading || qrisWebhookLoading"
          class="motion-press flex min-h-11 items-center justify-center gap-2 rounded-xl border px-3 text-sm font-semibold transition-colors cursor-pointer"
          :class="
            method === 'CASH'
              ? 'border-primary bg-primary text-primary-fg'
              : 'border-border bg-surface-muted text-ink-muted hover:text-ink'
          "
          @click="selectMethod('CASH')"
        >
          <Banknote class="h-4 w-4" />
          {{ t('pos.checkout.cashTab') }}
        </button>

        <button
          type="button"
          :disabled="cashLoading || qrisWebhookLoading"
          class="motion-press flex min-h-11 items-center justify-center gap-2 rounded-xl border px-3 text-sm font-semibold transition-colors cursor-pointer"
          :class="
            method === 'QRIS'
              ? 'border-primary bg-primary text-primary-fg'
              : 'border-border bg-surface-muted text-ink-muted hover:text-ink'
          "
          @click="selectMethod('QRIS')"
        >
          <QrCode class="h-4 w-4" />
          {{ t('pos.checkout.qrisTab') }}
        </button>
      </div>

      <InlineAlert
        v-if="localError || errorMessage"
        variant="danger"
        :message="localError || errorMessage || ''"
      />

      <!-- Cash Drawer -->
      <div
        v-if="method === 'CASH'"
        class="space-y-4"
      >
        <div>
          <p class="mb-2 text-xs font-semibold text-ink-muted">
            {{ t('pos.checkout.quickDenominations') }}
          </p>
          <div class="grid grid-cols-3 gap-2">
            <button
              v-for="denom in quickDenominations"
              :key="denom.label"
              type="button"
              class="motion-press flex min-h-11 items-center justify-center rounded-xl border px-2 font-mono text-xs font-semibold tabular-nums transition-colors cursor-pointer"
              :class="
                parsedTendered === denom.amount
                  ? 'border-accent bg-accent-soft text-accent'
                  : 'border-border-strong bg-surface text-ink hover:bg-surface-muted'
              "
              @click="setDenomination(denom.amount)"
            >
              {{ denom.label }}
            </button>
          </div>
        </div>

        <div>
          <label
            for="pos-cash-tendered"
            class="mb-1.5 block text-xs font-semibold text-ink-muted"
          >
            {{ t('pos.checkout.amountTendered') }}
          </label>
          <div class="relative">
            <span class="pointer-events-none absolute top-1/2 left-3.5 -translate-y-1/2 font-mono text-sm font-semibold text-ink-muted">
              Rp
            </span>
            <input
              id="pos-cash-tendered"
              v-model="tenderedInput"
              type="text"
              inputmode="numeric"
              class="h-12 w-full rounded-xl border border-border-strong bg-surface pr-4 pl-10 font-mono text-lg font-bold text-ink tabular-nums focus:border-accent focus:outline-none"
              @input="localError = null"
              @keyup.enter="submitCash"
            >
          </div>
        </div>

        <div
          class="flex items-center justify-between rounded-xl border px-4 py-3"
          :class="
            isTenderedSufficient
              ? 'border-success-border bg-success-bg text-success-ink'
              : 'border-danger-border bg-danger-bg text-danger-ink'
          "
        >
          <span class="text-sm font-semibold">
            {{
              isTenderedSufficient
                ? t('pos.checkout.changeLabel')
                : t('pos.checkout.shortfallLabel')
            }}
          </span>
          <span class="font-mono text-lg font-bold tabular-nums">
            {{ formatIDR(Math.abs(changeAmount)) }}
          </span>
        </div>

        <div class="flex items-center justify-end gap-2 pt-1">
          <Button
            variant="outline"
            :disabled="cashLoading"
            @click="emit('update:open', false)"
          >
            {{ t('actions.cancel') }}
          </Button>
          <Button
            variant="primary"
            :loading="cashLoading"
            @click="submitCash"
          >
            <CheckCircle2 class="h-4 w-4" />
            {{ cashLoading ? t('pos.checkout.processing') : t('pos.checkout.confirmCash') }}
          </Button>
        </div>
      </div>

      <!-- Simulated QRIS Card -->
      <div
        v-else
        class="space-y-4"
      >
        <div
          v-if="qrisInitLoading"
          class="flex flex-col items-center justify-center gap-2 rounded-xl border border-border bg-surface-muted/40 py-10 text-ink-muted"
        >
          <Loader2 class="h-6 w-6 animate-spin text-accent" />
          <p class="text-sm font-medium">
            {{ t('pos.qris.generating') }}
          </p>
        </div>

        <div
          v-else-if="qrisInit"
          class="flex flex-col items-center rounded-xl border border-border-strong bg-surface-muted/30 p-5 text-center"
        >
          <div class="flex items-center gap-2">
            <StatusBadge
              tone="warning"
              :label="t('status.PENDING_PAYMENT')"
            />
            <span class="font-mono text-xs font-semibold text-ink-muted">
              {{ qrisInit.orderNumber }}
            </span>
          </div>

          <div class="mt-4 rounded-xl border border-border-strong p-3 shadow-xs">
            <svg
              viewBox="0 0 21 21"
              class="h-44 w-44"
              role="img"
              :aria-label="t('pos.qris.qrAlt')"
            >
              <rect
                width="21"
                height="21"
                fill="#ffffff"
              />
              <path
                :d="qrModulesPath"
                fill="#141413"
              />
            </svg>
          </div>

          <p class="mt-3 font-mono text-lg font-bold text-ink tabular-nums">
            {{ formatIDR(qrisInit.grandTotal) }}
          </p>
          <p class="mt-1 text-xs text-ink-muted">
            {{ t('pos.qris.scanHint') }}
          </p>
          <p class="mt-2 max-w-full truncate rounded-md bg-surface-muted px-2.5 py-1 font-mono text-[11px] text-ink-subtle">
            idempotencyKey: {{ qrisInit.idempotencyKey }}
          </p>
        </div>

        <div
          v-else
          class="rounded-xl border border-border bg-surface-muted/30 p-6 text-center"
        >
          <p class="text-sm text-ink-muted">
            {{ t('pos.qris.retryHint') }}
          </p>
          <Button
            variant="secondary"
            size="sm"
            class="mt-3"
            @click="emit('initiateQris')"
          >
            {{ t('actions.retry') }}
          </Button>
        </div>

        <div class="flex flex-col-reverse gap-2 sm:flex-row sm:items-center sm:justify-between">
          <Button
            variant="outline"
            :disabled="qrisWebhookLoading || qrisInitLoading"
            @click="handleSwitchToCash"
          >
            <RotateCcw class="h-4 w-4" />
            {{ t('pos.qris.cancelOrSwitch') }}
          </Button>

          <Button
            variant="accent"
            :disabled="!qrisInit || qrisInitLoading"
            :loading="qrisWebhookLoading"
            @click="emit('simulateQrisSuccess')"
          >
            <CheckCircle2 class="h-4 w-4" />
            {{ qrisWebhookLoading ? t('pos.qris.confirming') : t('pos.qris.simulateSuccess') }}
          </Button>
        </div>
      </div>
    </div>
  </Dialog>
</template>
