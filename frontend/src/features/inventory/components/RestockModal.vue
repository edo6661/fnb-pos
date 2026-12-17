<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useMutation, useQueryClient } from '@tanstack/vue-query'
import { toTypedSchema } from '@vee-validate/zod'
import { useForm } from 'vee-validate'
import { z } from 'zod'
import { PackagePlus } from '@lucide/vue'
import { Button, Dialog, InlineAlert } from '@/components/ui'
import { useAuthStore } from '@/stores/authStore'
import { formatIDR } from '@/lib/formatIDR'
import { getApiErrorMessage } from '@/lib/errorMapper'
import { notify } from '@/lib/notify'
import { inventoryApi } from '../api/inventoryApi'
import type { InventoryStockItem } from '../types/inventory.types'

interface Props {
  open: boolean
  stocks: InventoryStockItem[]
  initialProduct?: InventoryStockItem | null
}

const props = withDefaults(defineProps<Props>(), {
  initialProduct: null,
})

const emit = defineEmits<{
  'update:open': [value: boolean]
}>()

const { t } = useI18n()
const authStore = useAuthStore()
const queryClient = useQueryClient()

const submitError = ref('')

const restockSchema = toTypedSchema(
  z.object({
    productId: z.string().min(1, t('inventory.restock.validation.productRequired')),
    qty: z.coerce
      .number()
      .int(t('inventory.restock.validation.qtyInt'))
      .min(1, t('inventory.restock.validation.qtyMin')),
    notes: z.string().max(240).optional(),
  }),
)

const { handleSubmit, defineField, errors, resetForm, setFieldValue, values } = useForm({
  validationSchema: restockSchema,
  initialValues: {
    productId: '',
    qty: 10,
    notes: '',
  },
})

const [productId, productIdAttrs] = defineField('productId')
const [qty, qtyAttrs] = defineField('qty')
const [notes, notesAttrs] = defineField('notes')

const selectedProduct = computed(() =>
  props.stocks.find((item) => item.productId === values.productId) ?? null,
)

const projectedStock = computed(() => {
  if (!selectedProduct.value) return null
  const addQty = Number.isFinite(Number(values.qty)) ? Math.max(0, Math.round(Number(values.qty))) : 0
  return selectedProduct.value.stockQty + addQty
})

watch(
  () => props.open,
  (isOpen) => {
    if (isOpen) {
      submitError.value = ''
      resetForm({
        values: {
          productId: props.initialProduct?.productId ?? props.stocks[0]?.productId ?? '',
          qty: 10,
          notes: '',
        },
      })
    }
  },
)

const restockMutation = useMutation({
  mutationFn: inventoryApi.restock,
  onSuccess: async (mutation) => {
    await queryClient.invalidateQueries({ queryKey: ['inventory'] })
    notify.success(
      t('inventory.restock.successToast', {
        product: mutation.productName,
        qty: mutation.qtyChange,
      }),
    )
    emit('update:open', false)
  },
  onError: (err) => {
    submitError.value = getApiErrorMessage(err)
  },
})

const onSubmit = handleSubmit(async (formValues) => {
  submitError.value = ''
  await restockMutation.mutateAsync({
    productId: formValues.productId,
    qty: Math.round(Number(formValues.qty)),
    notes: formValues.notes?.trim() || undefined,
  })
})

function addPresetQty(preset: number): void {
  setFieldValue('qty', preset)
}
</script>

<template>
  <Dialog
    :open="open"
    :title="t('inventory.restock.title')"
    :description="t('inventory.restock.description')"
    max-width-class="max-w-lg"
    @update:open="emit('update:open', $event)"
  >
    <form
      id="restock-form"
      class="space-y-4"
      @submit.prevent="onSubmit"
    >
      <InlineAlert
        v-if="authStore.isAllBranchesMode"
        variant="warning"
        :message="t('errors.BRANCH_SELECTION_REQUIRED')"
      />

      <InlineAlert
        v-else-if="submitError"
        variant="danger"
        :message="submitError"
      />

      <div>
        <label
          for="restock-product"
          class="mb-1.5 block text-xs font-semibold uppercase tracking-wide text-ink-muted"
        >
          {{ t('inventory.restock.productLabel') }}
        </label>
        <select
          id="restock-product"
          v-model="productId"
          v-bind="productIdAttrs"
          :disabled="Boolean(initialProduct) || restockMutation.isPending.value"
          class="h-10 w-full rounded-lg border border-border-strong bg-surface px-3 text-sm text-ink focus:border-accent focus:outline-none disabled:cursor-not-allowed disabled:opacity-70"
        >
          <option
            v-for="item in stocks"
            :key="item.productId"
            :value="item.productId"
          >
            {{ item.sku }} — {{ item.productName }} ({{ item.stockQty }})
          </option>
        </select>
        <p
          v-if="errors.productId"
          class="mt-1 text-xs text-danger-ink"
        >
          {{ errors.productId }}
        </p>
      </div>

      <div
        v-if="selectedProduct"
        class="grid grid-cols-3 gap-2 rounded-lg border border-border bg-surface-muted p-3 text-xs"
      >
        <div>
          <span class="block text-ink-muted">{{ t('inventory.restock.currentStock') }}</span>
          <span class="mt-0.5 block font-mono text-sm font-semibold tabular-nums text-ink">
            {{ selectedProduct.stockQty }}
          </span>
        </div>
        <div>
          <span class="block text-ink-muted">{{ t('inventory.restock.unitCost') }}</span>
          <span class="mt-0.5 block font-mono text-sm font-semibold tabular-nums text-ink">
            {{ formatIDR(selectedProduct.costPrice) }}
          </span>
        </div>
        <div>
          <span class="block text-ink-muted">{{ t('inventory.restock.projectedStock') }}</span>
          <span class="mt-0.5 block font-mono text-sm font-semibold tabular-nums text-success-ink">
            {{ projectedStock }}
          </span>
        </div>
      </div>

      <div>
        <div class="mb-1.5 flex items-center justify-between gap-2">
          <label
            for="restock-qty"
            class="block text-xs font-semibold uppercase tracking-wide text-ink-muted"
          >
            {{ t('inventory.restock.qtyLabel') }}
          </label>
          <div class="flex items-center gap-1.5">
            <button
              v-for="preset in [10, 25, 50]"
              :key="preset"
              type="button"
              class="rounded-md border border-border bg-surface-muted px-2 py-0.5 font-mono text-xs font-medium tabular-nums text-ink hover:border-border-strong cursor-pointer"
              @click="addPresetQty(preset)"
            >
              +{{ preset }}
            </button>
          </div>
        </div>
        <input
          id="restock-qty"
          v-model.number="qty"
          v-bind="qtyAttrs"
          type="number"
          min="1"
          step="1"
          class="h-10 w-full rounded-lg border border-border-strong bg-surface px-3 font-mono text-sm tabular-nums text-ink focus:border-accent focus:outline-none"
        >
        <p
          v-if="errors.qty"
          class="mt-1 text-xs text-danger-ink"
        >
          {{ errors.qty }}
        </p>
      </div>

      <div>
        <label
          for="restock-notes"
          class="mb-1.5 block text-xs font-semibold uppercase tracking-wide text-ink-muted"
        >
          {{ t('inventory.restock.notesLabel') }}
        </label>
        <input
          id="restock-notes"
          v-model="notes"
          v-bind="notesAttrs"
          type="text"
          :placeholder="t('inventory.restock.notesPlaceholder')"
          class="h-10 w-full rounded-lg border border-border-strong bg-surface px-3 text-sm text-ink placeholder:text-ink-subtle focus:border-accent focus:outline-none"
        >
      </div>
    </form>

    <template #footer>
      <Button
        variant="ghost"
        :disabled="restockMutation.isPending.value"
        @click="emit('update:open', false)"
      >
        {{ t('actions.cancel') }}
      </Button>
      <Button
        type="submit"
        form="restock-form"
        variant="primary"
        :loading="restockMutation.isPending.value"
        :disabled="authStore.isAllBranchesMode || stocks.length === 0"
      >
        <PackagePlus class="h-4 w-4" />
        {{ t('inventory.restock.submit') }}
      </Button>
    </template>
  </Dialog>
</template>
