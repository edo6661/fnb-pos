<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { Check, Minus, Plus } from '@lucide/vue'
import { Button, Dialog, InlineAlert } from '@/components/ui'
import { formatIDR } from '@/lib/formatIDR'
import type {
  MenuItem,
  ModifierGroup,
  ModifierOption,
} from '@/features/master/types/master.types'
import type { CartModifierSelection } from '../types/pos.types'

interface Props {
  open: boolean
  item: MenuItem | null
}

const props = defineProps<Props>()

const emit = defineEmits<{
  'update:open': [value: boolean]
  confirm: [
    payload: {
      item: MenuItem
      qty: number
      modifiers: CartModifierSelection[]
      notes: string
    },
  ]
}>()

const { t } = useI18n()

const selectedByGroup = ref<Record<string, string[]>>({})
const qty = ref(1)
const notes = ref('')
const validationError = ref('')

const sortedGroups = computed(() => {
  if (!props.item?.modifierGroups) return []
  return props.item.modifierGroups
    .slice()
    .sort((a, b) => a.sortOrder - b.sortOrder)
    .map((group) => ({
      ...group,
      modifiers: group.modifiers
        .filter((m) => m.active && m.id)
        .slice()
        .sort((a, b) => a.sortOrder - b.sortOrder),
    }))
    .filter((group) => group.modifiers.length > 0)
})

watch(
  () => [props.open, props.item] as const,
  ([isOpen, item]) => {
    if (!isOpen || !item) return
    qty.value = 1
    notes.value = ''
    validationError.value = ''

    const initial: Record<string, string[]> = {}
    for (const group of item.modifierGroups ?? []) {
      const groupKey = group.id ?? group.name
      const activeMods = group.modifiers.filter((m) => m.active && m.id)
      const defaults = activeMods.filter((m) => m.isDefault).map((m) => m.id!)
      if (group.selectionType === 'SINGLE') {
        if (defaults.length > 0) {
          initial[groupKey] = [defaults[0]!]
        } else if (group.required && activeMods.length > 0) {
          initial[groupKey] = [activeMods[0]!.id!]
        } else {
          initial[groupKey] = []
        }
      } else {
        initial[groupKey] = defaults
      }
    }
    selectedByGroup.value = initial
  },
  { immediate: true },
)

function groupKey(group: ModifierGroup): string {
  return group.id ?? group.name
}

function isSelected(group: ModifierGroup, modId: string): boolean {
  return (selectedByGroup.value[groupKey(group)] ?? []).includes(modId)
}

function toggleModifier(group: ModifierGroup, mod: ModifierOption): void {
  if (!mod.id) return
  validationError.value = ''
  const key = groupKey(group)
  const current = selectedByGroup.value[key] ?? []

  if (group.selectionType === 'SINGLE') {
    if (current.includes(mod.id) && !group.required) {
      selectedByGroup.value[key] = []
    } else {
      selectedByGroup.value[key] = [mod.id]
    }
    return
  }

  if (current.includes(mod.id)) {
    selectedByGroup.value[key] = current.filter((id) => id !== mod.id)
  } else {
    selectedByGroup.value[key] = [...current, mod.id]
  }
}

const selectedModifiers = computed<CartModifierSelection[]>(() => {
  const result: CartModifierSelection[] = []
  for (const group of sortedGroups.value) {
    const picked = selectedByGroup.value[groupKey(group)] ?? []
    for (const mod of group.modifiers) {
      if (mod.id && picked.includes(mod.id)) {
        result.push({
          id: mod.id,
          groupName: group.name,
          name: mod.name,
          priceDelta: mod.priceDelta,
        })
      }
    }
  }
  return result
})

const unitPrice = computed(() => {
  if (!props.item) return 0
  const modDelta = selectedModifiers.value.reduce((s, m) => s + m.priceDelta, 0)
  return props.item.sellingPrice + modDelta
})

const lineTotal = computed(() => unitPrice.value * qty.value)

function decrementQty(): void {
  if (qty.value > 1) qty.value -= 1
}

function incrementQty(): void {
  if (!props.item) return
  if (qty.value < props.item.stockQty) qty.value += 1
}

function handleConfirm(): void {
  if (!props.item) return

  for (const group of sortedGroups.value) {
    const picked = selectedByGroup.value[groupKey(group)] ?? []
    if (group.required && picked.length === 0) {
      validationError.value = t('pos.modifierModal.requiredError', {
        group: group.name,
      })
      return
    }
  }

  emit('confirm', {
    item: props.item,
    qty: qty.value,
    modifiers: selectedModifiers.value,
    notes: notes.value.trim(),
  })
  emit('update:open', false)
}
</script>

<template>
  <Dialog
    :open="open"
    :title="item?.name ?? t('pos.modifierModal.title')"
    :description="item ? `${item.sku} · ${formatIDR(item.sellingPrice)}` : undefined"
    max-width-class="max-w-lg"
    @update:open="emit('update:open', $event)"
  >
    <div
      v-if="item"
      class="flex flex-col gap-4"
    >
      <InlineAlert
        v-if="validationError"
        variant="danger"
        :message="validationError"
      />

      <!-- Modifier Groups -->
      <div class="max-h-[45vh] space-y-4 overflow-y-auto pr-1">
        <div
          v-for="group in sortedGroups"
          :key="groupKey(group)"
          class="rounded-xl border border-border bg-surface-muted/50 p-3.5"
        >
          <div class="mb-2.5 flex items-center justify-between gap-2">
            <span class="text-sm font-semibold text-ink">{{ group.name }}</span>
            <span class="text-xs text-ink-muted">
              {{
                group.required
                  ? t('pos.modifierModal.required')
                  : t('pos.modifierModal.optional')
              }}
              ·
              {{
                group.selectionType === 'SINGLE'
                  ? t('pos.modifierModal.singleHint')
                  : t('pos.modifierModal.multiHint')
              }}
            </span>
          </div>

          <div class="grid grid-cols-1 gap-2 sm:grid-cols-2">
            <button
              v-for="mod in group.modifiers"
              :key="mod.id"
              type="button"
              :aria-pressed="Boolean(mod.id && isSelected(group, mod.id))"
              class="motion-press flex min-h-11 items-center justify-between gap-2 rounded-lg border px-3 py-2 text-left text-sm transition-colors cursor-pointer"
              :class="
                mod.id && isSelected(group, mod.id)
                  ? 'border-accent bg-accent-soft text-accent font-medium'
                  : 'border-border bg-surface text-ink hover:border-border-strong'
              "
              @click="toggleModifier(group, mod)"
            >
              <span class="flex items-center gap-2 truncate">
                <Check
                  v-if="mod.id && isSelected(group, mod.id)"
                  class="h-4 w-4 shrink-0"
                />
                <span class="truncate">{{ mod.name }}</span>
              </span>
              <span class="shrink-0 font-mono text-xs tabular-nums">
                {{ mod.priceDelta > 0 ? `+${formatIDR(mod.priceDelta)}` : '0' }}
              </span>
            </button>
          </div>
        </div>
      </div>

      <!-- Barista / Kitchen Notes -->
      <div>
        <label class="mb-1.5 block text-xs font-medium text-ink-muted">
          {{ t('pos.modifierModal.notesLabel') }}
        </label>
        <input
          v-model="notes"
          type="text"
          maxlength="255"
          :placeholder="t('pos.modifierModal.notesPlaceholder')"
          class="min-h-11 w-full rounded-lg border border-border-strong bg-surface px-3 text-sm text-ink placeholder:text-ink-subtle focus:border-accent focus:outline-none"
        >
      </div>

      <!-- Qty + Unit Price Row -->
      <div class="flex items-center justify-between gap-4 border-t border-border pt-3">
        <div class="flex items-center gap-2">
          <Button
            variant="outline"
            size="icon"
            :disabled="qty <= 1"
            :aria-label="t('pos.cart.decreaseQty')"
            @click="decrementQty"
          >
            <Minus class="h-4 w-4" />
          </Button>
          <span class="min-w-8 text-center font-mono text-base font-bold tabular-nums">
            {{ qty }}
          </span>
          <Button
            variant="outline"
            size="icon"
            :disabled="qty >= item.stockQty"
            :aria-label="t('pos.cart.increaseQty')"
            @click="incrementQty"
          >
            <Plus class="h-4 w-4" />
          </Button>
        </div>

        <div class="text-right">
          <p class="text-xs text-ink-muted">
            {{ t('pos.modifierModal.unitPrice') }}
          </p>
          <p class="font-mono text-base font-bold text-ink tabular-nums">
            {{ formatIDR(lineTotal) }}
          </p>
        </div>
      </div>

      <div class="flex items-center justify-end gap-2">
        <Button
          variant="ghost"
          @click="emit('update:open', false)"
        >
          {{ t('actions.cancel') }}
        </Button>
        <Button
          variant="primary"
          @click="handleConfirm"
        >
          {{ t('pos.modifierModal.addToCart') }} · {{ formatIDR(lineTotal) }}
        </Button>
      </div>
    </div>
  </Dialog>
</template>
