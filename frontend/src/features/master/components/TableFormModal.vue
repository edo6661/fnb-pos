<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useForm } from 'vee-validate'
import { toTypedSchema } from '@vee-validate/zod'
import { z } from 'zod'
import { Button, Dialog, InlineAlert } from '@/components/ui'
import type { DiningTable, TablePayload } from '../types/master.types'

interface Props {
  open: boolean
  initialItem: DiningTable | null
  saving?: boolean
}

const props = withDefaults(defineProps<Props>(), {
  saving: false,
})

const emit = defineEmits<{
  'update:open': [value: boolean]
  submit: [payload: TablePayload]
}>()

const { t } = useI18n()
const formError = ref<string | null>(null)
const isEdit = computed(() => Boolean(props.initialItem))

const tableSchema = computed(() =>
  toTypedSchema(
    z.object({
      code: z.string().trim().min(1, t('master.tables.validation.codeRequired')).max(32),
      name: z.string().trim().min(1, t('master.tables.validation.nameRequired')).max(64),
      capacity: z.coerce.number().int().min(1, t('master.tables.validation.capacityMin')),
      active: z.boolean(),
    }),
  ),
)

const { handleSubmit, defineField, errors, resetForm } = useForm({
  validationSchema: tableSchema,
  initialValues: {
    code: '',
    name: '',
    capacity: 4,
    active: true,
  },
})

const [code, codeAttrs] = defineField('code')
const [name, nameAttrs] = defineField('name')
const [capacity, capacityAttrs] = defineField('capacity')
const [active, activeAttrs] = defineField('active')

watch(
  () => props.open,
  (opened) => {
    if (!opened) return
    formError.value = null
    if (props.initialItem) {
      resetForm({
        values: {
          code: props.initialItem.code,
          name: props.initialItem.name,
          capacity: props.initialItem.capacity,
          active: props.initialItem.active,
        },
      })
    } else {
      resetForm({
        values: {
          code: '',
          name: '',
          capacity: 4,
          active: true,
        },
      })
    }
  },
)

const onSubmit = handleSubmit((values) => {
  formError.value = null
  emit('submit', {
    code: values.code.trim(),
    name: values.name.trim(),
    capacity: Math.round(values.capacity),
    active: values.active,
  })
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
    :title="isEdit ? t('master.tables.editTitle') : t('master.tables.createTitle')"
    max-width-class="max-w-md"
    @update:open="emit('update:open', $event)"
  >
    <form
      id="table-master-form"
      class="space-y-4"
      novalidate
      @submit.prevent="onSubmit"
    >
      <InlineAlert
        v-if="formError"
        variant="danger"
        :message="formError"
      />

      <div>
        <label
          for="table-code"
          class="block text-sm font-medium text-ink"
        >
          {{ t('master.tables.form.code') }}
        </label>
        <input
          id="table-code"
          v-model="code"
          v-bind="codeAttrs"
          type="text"
          :placeholder="t('master.tables.form.codePlaceholder')"
          class="mt-1 h-10 w-full rounded-lg border border-border-strong bg-surface px-3 font-mono text-sm text-ink focus:border-accent focus:outline-none"
        >
        <p
          v-if="errors.code"
          class="mt-1 text-xs text-danger-ink"
        >
          {{ errors.code }}
        </p>
      </div>

      <div>
        <label
          for="table-name"
          class="block text-sm font-medium text-ink"
        >
          {{ t('master.tables.form.name') }}
        </label>
        <input
          id="table-name"
          v-model="name"
          v-bind="nameAttrs"
          type="text"
          :placeholder="t('master.tables.form.namePlaceholder')"
          class="mt-1 h-10 w-full rounded-lg border border-border-strong bg-surface px-3 text-sm text-ink focus:border-accent focus:outline-none"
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
          for="table-capacity"
          class="block text-sm font-medium text-ink"
        >
          {{ t('master.tables.form.capacity') }}
        </label>
        <input
          id="table-capacity"
          v-model.number="capacity"
          v-bind="capacityAttrs"
          type="number"
          min="1"
          class="mt-1 h-10 w-full rounded-lg border border-border-strong bg-surface px-3 font-mono text-sm text-ink tabular-nums focus:border-accent focus:outline-none"
        >
        <p
          v-if="errors.capacity"
          class="mt-1 text-xs text-danger-ink"
        >
          {{ errors.capacity }}
        </p>
      </div>

      <label class="flex items-center gap-2.5 text-sm font-medium text-ink cursor-pointer">
        <input
          v-model="active"
          v-bind="activeAttrs"
          type="checkbox"
          class="h-4 w-4 rounded border-border-strong accent-accent"
        >
        <span>{{ t('master.tables.form.active') }}</span>
      </label>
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
        form="table-master-form"
        variant="primary"
        :loading="saving"
      >
        {{ t('actions.save') }}
      </Button>
    </template>
  </Dialog>
</template>
