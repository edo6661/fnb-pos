<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import Dialog from './Dialog.vue'
import Button from './Button.vue'
import InlineAlert from './InlineAlert.vue'

interface Props {
  open: boolean
  title?: string
  description?: string
  confirmLabel?: string
  cancelLabel?: string
  variant?: 'primary' | 'danger'
  loading?: boolean
  errorMessage?: string | null
}

withDefaults(defineProps<Props>(), {
  variant: 'primary',
  loading: false,
  errorMessage: null,
})

const emit = defineEmits<{
  'update:open': [value: boolean]
  confirm: []
}>()

const { t } = useI18n()
</script>

<template>
  <Dialog
    :open="open"
    :title="title || t('confirmDialog.defaultTitle')"
    :description="description || t('confirmDialog.defaultDescription')"
    max-width-class="max-w-sm"
    @update:open="emit('update:open', $event)"
  >
    <InlineAlert
      v-if="errorMessage"
      variant="danger"
      :message="errorMessage"
    />
    <slot />

    <template #footer>
      <Button
        variant="outline"
        size="md"
        :disabled="loading"
        @click="emit('update:open', false)"
      >
        {{ cancelLabel || t('actions.cancel') }}
      </Button>
      <Button
        :variant="variant === 'danger' ? 'danger' : 'primary'"
        size="md"
        :loading="loading"
        @click="emit('confirm')"
      >
        {{ confirmLabel || t('actions.confirm') }}
      </Button>
    </template>
  </Dialog>
</template>
