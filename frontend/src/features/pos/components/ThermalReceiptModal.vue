<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { Printer, Receipt } from '@lucide/vue'
import {
  DialogClose,
  DialogContent,
  DialogOverlay,
  DialogPortal,
  DialogRoot,
  DialogTitle,
} from 'reka-ui'
import { Button } from '@/components/ui'
import { formatIDR } from '@/lib/formatIDR'
import { formatWIB } from '@/lib/formatWIB'
import type { Order } from '../types/pos.types'

interface Props {
  open: boolean
  order: Order | null
  branchName?: string
  tableName?: string | null
  cashierName?: string | null
}

const props = withDefaults(defineProps<Props>(), {
  branchName: 'KopiNusa',
  tableName: null,
  cashierName: null,
})

const emit = defineEmits<{
  'update:open': [value: boolean]
}>()

const { t } = useI18n()
const paperWidth = ref<'80mm' | '58mm'>('80mm')

const timestampLabel = computed(() => {
  if (!props.order) return '—'
  return formatWIB(props.order.paidAt ?? props.order.createdAt, 'datetime')
})

function handlePrint(): void {
  const prevTitle = document.title
  if (props.order?.orderNumber) {
    document.title = `Struk-${props.order.orderNumber}`
  }
  const restore = (): void => {
    document.title = prevTitle
    window.removeEventListener('afterprint', restore)
  }
  window.addEventListener('afterprint', restore)
  try {
    window.print()
  } finally {
    setTimeout(restore, 1500)
  }
}
</script>

<template>
  <DialogRoot
    :open="open"
    @update:open="emit('update:open', $event)"
  >
    <DialogPortal>
      <DialogOverlay
        class="no-print pos-fade-enter-active fixed inset-0 z-40 bg-black/55"
      />
      <DialogContent
        class="thermal-receipt-dialog pos-dialog-enter-active fixed top-1/2 left-1/2 z-50 w-[calc(100%-2rem)] max-w-md -translate-x-1/2 -translate-y-1/2 rounded-2xl border border-border-strong bg-surface p-5 text-ink shadow-lg focus:outline-none print:static print:inset-auto print:top-auto print:left-auto print:translate-x-0 print:translate-y-0 print:transform-none print:w-full print:max-w-none print:p-0 print:m-0 print:border-0 print:shadow-none print:bg-white print:text-black"
      >
        <!-- Modal Header (Hidden on Print) -->
        <div class="no-print flex items-center justify-between gap-3 border-b border-border pb-3">
          <div class="flex items-center gap-2">
            <Receipt class="h-4 w-4 text-accent" />
            <DialogTitle class="text-base font-bold text-ink">
              {{ t('pos.receipt.title') }}
            </DialogTitle>
          </div>

          <div class="flex items-center gap-1 rounded-lg border border-border bg-surface-muted p-0.5 text-xs">
            <button
              type="button"
              class="rounded-md px-2 py-1 font-mono font-semibold transition-colors cursor-pointer"
              :class="paperWidth === '58mm' ? 'bg-primary text-primary-fg' : 'text-ink-muted'"
              @click="paperWidth = '58mm'"
            >
              58mm
            </button>
            <button
              type="button"
              class="rounded-md px-2 py-1 font-mono font-semibold transition-colors cursor-pointer"
              :class="paperWidth === '80mm' ? 'bg-primary text-primary-fg' : 'text-ink-muted'"
              @click="paperWidth = '80mm'"
            >
              80mm
            </button>
          </div>
        </div>

        <!-- Thermal Paper Preview -->
        <div
          v-if="order"
          class="mt-4 max-h-[65vh] overflow-y-auto print:mt-0 print:max-h-none print:overflow-visible"
        >
          <div
            class="thermal-receipt-paper mx-auto rounded-lg border border-dashed border-border-strong bg-bg/60 p-4 font-mono text-xs leading-relaxed text-ink"
            :style="{
              '--receipt-width': paperWidth,
              maxWidth: paperWidth === '58mm' ? '260px' : '340px',
            }"
          >
            <!-- Store Header -->
            <div class="text-center">
              <p class="text-sm font-bold tracking-wider uppercase">
                KopiNusa
              </p>
              <p class="text-[11px] text-ink-muted">
                {{ branchName }}
              </p>
            </div>

            <div class="my-2.5 border-t border-dashed border-border-strong" />

            <!-- Order Metadata -->
            <div class="space-y-0.5 text-[11px]">
              <div class="flex justify-between gap-2">
                <span class="text-ink-muted">{{ t('pos.receipt.orderNo') }}</span>
                <span class="font-bold">{{ order.orderNumber }}</span>
              </div>
              <div class="flex justify-between gap-2">
                <span class="text-ink-muted">{{ t('pos.receipt.date') }}</span>
                <span class="tabular-nums">{{ timestampLabel }}</span>
              </div>
              <div class="flex justify-between gap-2">
                <span class="text-ink-muted">{{ t('pos.receipt.type') }}</span>
                <span>
                  {{ t(`pos.orderType.${order.orderType}`) }}
                  <template v-if="tableName"> · {{ tableName }}</template>
                </span>
              </div>
              <div
                v-if="cashierName"
                class="flex justify-between gap-2"
              >
                <span class="text-ink-muted">{{ t('pos.receipt.cashier') }}</span>
                <span>{{ cashierName }}</span>
              </div>
            </div>

            <div class="my-2.5 border-t border-dashed border-border-strong" />

            <!-- Itemized Lines -->
            <div class="space-y-2">
              <div
                v-for="item in order.items"
                :key="item.id"
              >
                <div class="flex justify-between gap-2 font-semibold">
                  <span class="min-w-0 flex-1">{{ item.productName }}</span>
                  <span class="shrink-0 tabular-nums">{{ formatIDR(item.lineTotal) }}</span>
                </div>
                <div class="flex justify-between text-[11px] text-ink-muted tabular-nums">
                  <span>
                    {{ item.qty }} × {{ formatIDR(item.unitSellingPrice + item.modifiersTotal) }}
                  </span>
                </div>
                <p
                  v-for="mod in item.modifiers"
                  :key="mod.id"
                  class="pl-2 text-[11px] text-ink-muted"
                >
                  + {{ mod.modifierName }}
                  <span
                    v-if="mod.priceDelta > 0"
                    class="tabular-nums"
                  >
                    ({{ formatIDR(mod.priceDelta) }})
                  </span>
                </p>
                <p
                  v-if="item.notes"
                  class="pl-2 text-[11px] italic text-ink-subtle"
                >
                  * {{ item.notes }}
                </p>
              </div>
            </div>

            <div class="my-2.5 border-t border-dashed border-border-strong" />

            <!-- Pricing Breakdown -->
            <div class="space-y-1 text-[11px]">
              <div class="flex justify-between">
                <span class="text-ink-muted">{{ t('pos.cart.subtotal') }}</span>
                <span class="tabular-nums">{{ formatIDR(order.subtotal) }}</span>
              </div>
              <div
                v-if="order.discountAmount > 0"
                class="flex justify-between"
              >
                <span class="text-ink-muted">
                  {{ t('pos.cart.discount', { percent: order.discountPercent }) }}
                </span>
                <span class="tabular-nums">-{{ formatIDR(order.discountAmount) }}</span>
              </div>
              <div
                v-if="order.serviceCharge > 0"
                class="flex justify-between"
              >
                <span class="text-ink-muted">{{ t('pos.cart.serviceCharge') }}</span>
                <span class="tabular-nums">{{ formatIDR(order.serviceCharge) }}</span>
              </div>
              <div class="flex justify-between">
                <span class="text-ink-muted">{{ t('pos.cart.pb1Tax') }}</span>
                <span class="tabular-nums">{{ formatIDR(order.taxAmount) }}</span>
              </div>
              <div class="mt-1 flex justify-between border-t border-dashed border-border-strong pt-1.5 text-sm font-bold">
                <span>{{ t('pos.cart.grandTotal') }}</span>
                <span class="tabular-nums">{{ formatIDR(order.grandTotal) }}</span>
              </div>
            </div>

            <div class="my-2.5 border-t border-dashed border-border-strong" />

            <!-- Payment Summary -->
            <div class="space-y-0.5 text-[11px]">
              <div class="flex justify-between">
                <span class="text-ink-muted">{{ t('pos.receipt.paymentMethod') }}</span>
                <span class="font-bold">{{ order.paymentMethod ?? '—' }}</span>
              </div>
              <template v-if="order.paymentMethod === 'CASH'">
                <div class="flex justify-between">
                  <span class="text-ink-muted">{{ t('pos.receipt.paid') }}</span>
                  <span class="tabular-nums">{{ formatIDR(order.amountTendered ?? 0) }}</span>
                </div>
                <div class="flex justify-between font-bold">
                  <span class="text-ink-muted">{{ t('pos.receipt.change') }}</span>
                  <span class="tabular-nums">{{ formatIDR(order.changeAmount ?? 0) }}</span>
                </div>
              </template>
            </div>

            <div class="my-3 border-t border-dashed border-border-strong" />

            <p class="text-center text-[11px] text-ink-muted">
              {{ t('pos.receipt.thankYou') }}
            </p>
          </div>
        </div>

        <!-- Modal Footer (Hidden on Print) -->
        <div class="no-print mt-4 flex items-center justify-end gap-2">
          <DialogClose as-child>
            <Button variant="outline">
              {{ t('actions.close') }}
            </Button>
          </DialogClose>
          <Button
            variant="primary"
            @click="handlePrint"
          >
            <Printer class="h-4 w-4" />
            {{ t('pos.receipt.print') }}
          </Button>
        </div>
      </DialogContent>
    </DialogPortal>
  </DialogRoot>
</template>
