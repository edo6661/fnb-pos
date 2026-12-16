<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useForm } from 'vee-validate'
import { toTypedSchema } from '@vee-validate/zod'
import { z } from 'zod'
import { Plus, Trash2 } from '@lucide/vue'
import { Button, Dialog, InlineAlert } from '@/components/ui'
import { getApiErrorMessage } from '@/lib/errorMapper'
import type {
  Category,
  MenuItem,
  MenuPayload,
  ModifierGroup,
} from '../types/master.types'

interface Props {
  open: boolean
  categories: Category[]
  initialItem: MenuItem | null
  saving?: boolean
}

const props = withDefaults(defineProps<Props>(), {
  saving: false,
})

const emit = defineEmits<{
  'update:open': [value: boolean]
  submit: [payload: MenuPayload]
}>()

const { t } = useI18n()
const formError = ref<string | null>(null)
const modifierGroups = ref<ModifierGroup[]>([])

const isEdit = computed(() => Boolean(props.initialItem))

const menuSchema = computed(() =>
  toTypedSchema(
    z.object({
      categoryId: z.string().min(1, t('master.menus.validation.categoryRequired')),
      sku: z.string().trim().min(1, t('master.menus.validation.skuRequired')).max(64),
      slug: z.string().trim().min(1, t('master.menus.validation.slugRequired')).max(120),
      name: z.string().trim().min(1, t('master.menus.validation.nameRequired')).max(150),
      description: z.string().optional(),
      sellingPrice: z.coerce.number().int().min(0, t('master.menus.validation.priceMin')),
      costPrice: z.coerce.number().int().min(0, t('master.menus.validation.priceMin')),
      lowStockThreshold: z.coerce.number().int().min(0, t('master.menus.validation.priceMin')),
      promoDiscountPercent: z.coerce
        .number()
        .int()
        .min(0, t('master.menus.validation.promoRange'))
        .max(100, t('master.menus.validation.promoRange')),
      active: z.boolean(),
    }),
  ),
)

const { handleSubmit, defineField, errors, resetForm, setFieldValue } = useForm({
  validationSchema: menuSchema,
  initialValues: {
    categoryId: '',
    sku: '',
    slug: '',
    name: '',
    description: '',
    sellingPrice: 0,
    costPrice: 0,
    lowStockThreshold: 5,
    promoDiscountPercent: 0,
    active: true,
  },
})

const [categoryId, categoryIdAttrs] = defineField('categoryId')
const [sku, skuAttrs] = defineField('sku')
const [slug, slugAttrs] = defineField('slug')
const [name, nameAttrs] = defineField('name')
const [description, descriptionAttrs] = defineField('description')
const [sellingPrice, sellingPriceAttrs] = defineField('sellingPrice')
const [costPrice, costPriceAttrs] = defineField('costPrice')
const [lowStockThreshold, lowStockThresholdAttrs] = defineField('lowStockThreshold')
const [promoDiscountPercent, promoDiscountPercentAttrs] = defineField('promoDiscountPercent')
const [active, activeAttrs] = defineField('active')

function toSlug(input: string): string {
  return input
    .toLowerCase()
    .trim()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/(^-|-$)/g, '')
}

watch(
  () => props.open,
  (opened) => {
    if (!opened) return
    formError.value = null
    if (props.initialItem) {
      resetForm({
        values: {
          categoryId: props.initialItem.categoryId,
          sku: props.initialItem.sku,
          slug: props.initialItem.slug,
          name: props.initialItem.name,
          description: props.initialItem.description ?? '',
          sellingPrice: props.initialItem.sellingPrice,
          costPrice: props.initialItem.costPrice,
          lowStockThreshold: props.initialItem.lowStockThreshold,
          promoDiscountPercent: props.initialItem.promoDiscountPercent,
          active: props.initialItem.active,
        },
      })
      modifierGroups.value = props.initialItem.modifierGroups.map((g) => ({
        ...g,
        modifiers: g.modifiers.map((m) => ({ ...m })),
      }))
    } else {
      resetForm({
        values: {
          categoryId: props.categories[0]?.id ?? '',
          sku: '',
          slug: '',
          name: '',
          description: '',
          sellingPrice: 25000,
          costPrice: 10000,
          lowStockThreshold: 5,
          promoDiscountPercent: 0,
          active: true,
        },
      })
      modifierGroups.value = []
    }
  },
)

function handleNameInput(): void {
  if (!isEdit.value && name.value) {
    setFieldValue('slug', toSlug(name.value))
  }
}

function addModifierGroup(): void {
  modifierGroups.value.push({
    name: '',
    selectionType: 'SINGLE',
    required: false,
    sortOrder: modifierGroups.value.length + 1,
    modifiers: [
      {
        name: '',
        priceDelta: 0,
        isDefault: true,
        active: true,
        sortOrder: 1,
      },
    ],
  })
}

function removeModifierGroup(index: number): void {
  modifierGroups.value.splice(index, 1)
}

function addModifierOption(groupIndex: number): void {
  const group = modifierGroups.value[groupIndex]
  if (!group) return
  group.modifiers.push({
    name: '',
    priceDelta: 0,
    isDefault: false,
    active: true,
    sortOrder: group.modifiers.length + 1,
  })
}

function removeModifierOption(groupIndex: number, optionIndex: number): void {
  const group = modifierGroups.value[groupIndex]
  if (!group) return
  group.modifiers.splice(optionIndex, 1)
}

function validateModifierGroups(): string | null {
  for (const group of modifierGroups.value) {
    if (!group.name.trim()) {
      return t('master.menus.validation.groupNameRequired')
    }
    for (const option of group.modifiers) {
      if (!option.name.trim()) {
        return t('master.menus.validation.optionNameRequired')
      }
    }
  }
  return null
}

const onSubmit = handleSubmit(async (values) => {
  formError.value = null
  const modErr = validateModifierGroups()
  if (modErr) {
    formError.value = modErr
    return
  }

  try {
    const payload: MenuPayload = {
      categoryId: values.categoryId,
      sku: values.sku.trim(),
      slug: values.slug.trim(),
      name: values.name.trim(),
      description: values.description?.trim() ? values.description.trim() : null,
      sellingPrice: Math.round(values.sellingPrice),
      costPrice: Math.round(values.costPrice),
      lowStockThreshold: Math.round(values.lowStockThreshold),
      imagePath: props.initialItem?.imagePath ?? null,
      promoDiscountPercent: Math.round(values.promoDiscountPercent),
      active: values.active,
      modifierGroups: modifierGroups.value.map((g, gIdx) => ({
        name: g.name.trim(),
        selectionType: g.selectionType,
        required: g.required,
        sortOrder: gIdx + 1,
        modifiers: g.modifiers.map((m, mIdx) => ({
          name: m.name.trim(),
          priceDelta: Math.round(Number(m.priceDelta) || 0),
          isDefault: m.isDefault,
          active: m.active,
          sortOrder: mIdx + 1,
        })),
      })),
    }
    emit('submit', payload)
  } catch (err) {
    formError.value = getApiErrorMessage(err)
  }
})

defineExpose({
  setServerError(message: string) {
    formError.value = message
  },
})
</script>

<template>
  <Dialog
    :open="open"
    :title="isEdit ? t('master.menus.editTitle') : t('master.menus.createTitle')"
    max-width-class="max-w-2xl"
    @update:open="emit('update:open', $event)"
  >
    <form
      id="menu-master-form"
      class="max-h-[70vh] space-y-4 overflow-y-auto pr-1"
      novalidate
      @submit.prevent="onSubmit"
    >
      <InlineAlert
        v-if="formError"
        variant="danger"
        :message="formError"
      />

      <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
        <div>
          <label
            for="menu-category"
            class="block text-sm font-medium text-ink"
          >
            {{ t('master.menus.form.category') }}
          </label>
          <select
            id="menu-category"
            v-model="categoryId"
            v-bind="categoryIdAttrs"
            class="mt-1 h-10 w-full rounded-lg border border-border-strong bg-surface px-3 text-sm text-ink focus:border-accent focus:outline-none"
          >
            <option
              value=""
              disabled
            >
              {{ t('master.menus.form.categoryPlaceholder') }}
            </option>
            <option
              v-for="cat in categories"
              :key="cat.id"
              :value="cat.id"
            >
              {{ cat.name }}
            </option>
          </select>
          <p
            v-if="errors.categoryId"
            class="mt-1 text-xs text-danger-ink"
          >
            {{ errors.categoryId }}
          </p>
        </div>

        <div>
          <label
            for="menu-sku"
            class="block text-sm font-medium text-ink"
          >
            {{ t('master.menus.form.sku') }}
          </label>
          <input
            id="menu-sku"
            v-model="sku"
            v-bind="skuAttrs"
            type="text"
            :placeholder="t('master.menus.form.skuPlaceholder')"
            class="mt-1 h-10 w-full rounded-lg border border-border-strong bg-surface px-3 font-mono text-sm text-ink focus:border-accent focus:outline-none"
          >
          <p
            v-if="errors.sku"
            class="mt-1 text-xs text-danger-ink"
          >
            {{ errors.sku }}
          </p>
        </div>
      </div>

      <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
        <div>
          <label
            for="menu-name"
            class="block text-sm font-medium text-ink"
          >
            {{ t('master.menus.form.name') }}
          </label>
          <input
            id="menu-name"
            v-model="name"
            v-bind="nameAttrs"
            type="text"
            :placeholder="t('master.menus.form.namePlaceholder')"
            class="mt-1 h-10 w-full rounded-lg border border-border-strong bg-surface px-3 text-sm text-ink focus:border-accent focus:outline-none"
            @input="handleNameInput"
          >
          <p
            v-if="errors.name"
            class="mt-1 text-xs text-danger-ink"
          >
            {{ errors.name }}
          </p>
        </div>

        <div>
          <label
            for="menu-slug"
            class="block text-sm font-medium text-ink"
          >
            {{ t('master.menus.form.slug') }}
          </label>
          <input
            id="menu-slug"
            v-model="slug"
            v-bind="slugAttrs"
            type="text"
            :placeholder="t('master.menus.form.slugPlaceholder')"
            class="mt-1 h-10 w-full rounded-lg border border-border-strong bg-surface px-3 font-mono text-sm text-ink focus:border-accent focus:outline-none"
          >
          <p
            v-if="errors.slug"
            class="mt-1 text-xs text-danger-ink"
          >
            {{ errors.slug }}
          </p>
        </div>
      </div>

      <div>
        <label
          for="menu-description"
          class="block text-sm font-medium text-ink"
        >
          {{ t('master.menus.form.description') }}
        </label>
        <input
          id="menu-description"
          v-model="description"
          v-bind="descriptionAttrs"
          type="text"
          :placeholder="t('master.menus.form.descriptionPlaceholder')"
          class="mt-1 h-10 w-full rounded-lg border border-border-strong bg-surface px-3 text-sm text-ink focus:border-accent focus:outline-none"
        >
      </div>

      <div class="grid grid-cols-2 gap-4 sm:grid-cols-4">
        <div>
          <label
            for="menu-selling-price"
            class="block text-xs font-medium text-ink"
          >
            {{ t('master.menus.form.sellingPrice') }}
          </label>
          <input
            id="menu-selling-price"
            v-model.number="sellingPrice"
            v-bind="sellingPriceAttrs"
            type="number"
            min="0"
            step="500"
            class="mt-1 h-10 w-full rounded-lg border border-border-strong bg-surface px-3 font-mono text-sm text-ink tabular-nums focus:border-accent focus:outline-none"
          >
          <p
            v-if="errors.sellingPrice"
            class="mt-1 text-xs text-danger-ink"
          >
            {{ errors.sellingPrice }}
          </p>
        </div>

        <div>
          <label
            for="menu-cost-price"
            class="block text-xs font-medium text-ink"
          >
            {{ t('master.menus.form.costPrice') }}
          </label>
          <input
            id="menu-cost-price"
            v-model.number="costPrice"
            v-bind="costPriceAttrs"
            type="number"
            min="0"
            step="500"
            class="mt-1 h-10 w-full rounded-lg border border-border-strong bg-surface px-3 font-mono text-sm text-ink tabular-nums focus:border-accent focus:outline-none"
          >
          <p
            v-if="errors.costPrice"
            class="mt-1 text-xs text-danger-ink"
          >
            {{ errors.costPrice }}
          </p>
        </div>

        <div>
          <label
            for="menu-threshold"
            class="block text-xs font-medium text-ink"
          >
            {{ t('master.menus.form.lowStockThreshold') }}
          </label>
          <input
            id="menu-threshold"
            v-model.number="lowStockThreshold"
            v-bind="lowStockThresholdAttrs"
            type="number"
            min="0"
            class="mt-1 h-10 w-full rounded-lg border border-border-strong bg-surface px-3 font-mono text-sm text-ink tabular-nums focus:border-accent focus:outline-none"
          >
        </div>

        <div>
          <label
            for="menu-promo"
            class="block text-xs font-medium text-ink"
          >
            {{ t('master.menus.form.promoDiscountPercent') }}
          </label>
          <input
            id="menu-promo"
            v-model.number="promoDiscountPercent"
            v-bind="promoDiscountPercentAttrs"
            type="number"
            min="0"
            max="100"
            class="mt-1 h-10 w-full rounded-lg border border-border-strong bg-surface px-3 font-mono text-sm text-ink tabular-nums focus:border-accent focus:outline-none"
          >
          <p
            v-if="errors.promoDiscountPercent"
            class="mt-1 text-xs text-danger-ink"
          >
            {{ errors.promoDiscountPercent }}
          </p>
        </div>
      </div>

      <label class="flex items-center gap-2.5 text-sm font-medium text-ink cursor-pointer">
        <input
          v-model="active"
          v-bind="activeAttrs"
          type="checkbox"
          class="h-4 w-4 rounded border-border-strong accent-accent"
        >
        <span>{{ t('master.menus.form.active') }}</span>
      </label>

      <!-- Modifier Groups Builder -->
      <div class="rounded-xl border border-border bg-surface-muted/40 p-4">
        <div class="flex items-center justify-between gap-2">
          <p class="text-sm font-semibold text-ink">
            {{ t('master.menus.form.modifierGroupsTitle') }}
          </p>
          <Button
            type="button"
            variant="outline"
            size="sm"
            @click="addModifierGroup"
          >
            <Plus class="h-3.5 w-3.5" />
            {{ t('master.menus.form.addGroup') }}
          </Button>
        </div>

        <div
          v-if="modifierGroups.length > 0"
          class="mt-3 space-y-3"
        >
          <div
            v-for="(group, gIdx) in modifierGroups"
            :key="gIdx"
            class="rounded-lg border border-border bg-surface p-3 space-y-3"
          >
            <div class="flex flex-wrap items-center gap-2">
              <input
                v-model="group.name"
                type="text"
                :placeholder="t('master.menus.form.groupNamePlaceholder')"
                class="h-9 min-w-[160px] flex-1 rounded-lg border border-border-strong bg-surface px-3 text-sm text-ink focus:border-accent focus:outline-none"
              >
              <select
                v-model="group.selectionType"
                class="h-9 rounded-lg border border-border-strong bg-surface px-2.5 text-xs font-medium text-ink focus:border-accent focus:outline-none"
              >
                <option value="SINGLE">
                  {{ t('master.menus.form.single') }}
                </option>
                <option value="MULTIPLE">
                  {{ t('master.menus.form.multiple') }}
                </option>
              </select>
              <label class="flex items-center gap-1.5 text-xs text-ink cursor-pointer">
                <input
                  v-model="group.required"
                  type="checkbox"
                  class="h-3.5 w-3.5 accent-accent"
                >
                <span>{{ t('master.menus.form.required') }}</span>
              </label>
              <button
                type="button"
                class="flex h-8 w-8 items-center justify-center rounded-md text-ink-muted hover:bg-danger-bg hover:text-danger-ink cursor-pointer"
                :title="t('master.menus.form.removeGroup')"
                @click="removeModifierGroup(gIdx)"
              >
                <Trash2 class="h-4 w-4" />
              </button>
            </div>

            <div class="space-y-2 pl-2 border-l-2 border-border">
              <div
                v-for="(opt, mIdx) in group.modifiers"
                :key="mIdx"
                class="flex flex-wrap items-center gap-2"
              >
                <input
                  v-model="opt.name"
                  type="text"
                  :placeholder="t('master.menus.form.optionName')"
                  class="h-8 min-w-[140px] flex-1 rounded-md border border-border-strong bg-surface px-2.5 text-xs text-ink focus:border-accent focus:outline-none"
                >
                <input
                  v-model.number="opt.priceDelta"
                  type="number"
                  step="500"
                  :placeholder="t('master.menus.form.optionPriceDelta')"
                  class="h-8 w-28 rounded-md border border-border-strong bg-surface px-2.5 font-mono text-xs text-ink tabular-nums focus:border-accent focus:outline-none"
                >
                <label class="flex items-center gap-1 text-xs text-ink-muted cursor-pointer">
                  <input
                    v-model="opt.isDefault"
                    type="checkbox"
                    class="h-3.5 w-3.5 accent-accent"
                  >
                  <span>{{ t('master.menus.form.optionDefault') }}</span>
                </label>
                <button
                  type="button"
                  class="flex h-7 w-7 items-center justify-center rounded text-ink-muted hover:bg-danger-bg hover:text-danger-ink cursor-pointer"
                  @click="removeModifierOption(gIdx, mIdx)"
                >
                  <Trash2 class="h-3.5 w-3.5" />
                </button>
              </div>

              <Button
                type="button"
                variant="ghost"
                size="sm"
                @click="addModifierOption(gIdx)"
              >
                <Plus class="h-3.5 w-3.5" />
                {{ t('master.menus.form.addOption') }}
              </Button>
            </div>
          </div>
        </div>
      </div>
    </form>

    <template #footer>
      <Button
        variant="outline"
        :disabled="saving"
        @click="emit('update:open', false)"
      >
        {{ t('actions.cancel') }}
      </Button>
      <Button
        type="submit"
        form="menu-master-form"
        variant="primary"
        :loading="saving"
      >
        {{ t('actions.save') }}
      </Button>
    </template>
  </Dialog>
</template>
