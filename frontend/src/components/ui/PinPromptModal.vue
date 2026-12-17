<script setup lang="ts">
import { nextTick, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { KeyRound } from '@lucide/vue'
import Dialog from './Dialog.vue'
import Button from './Button.vue'
import InlineAlert from './InlineAlert.vue'

interface Props {
  open: boolean
  title?: string
  description?: string
  loading?: boolean
  errorMessage?: string | null
}

const props = withDefaults(defineProps<Props>(), {
  loading: false,
  errorMessage: null,
})

const emit = defineEmits<{
  'update:open': [value: boolean]
  submit: [pin: string]
}>()

const { t } = useI18n()
const pin = ref('')
const localError = ref<string | null>(null)
const pinInputRef = ref<HTMLInputElement | null>(null)

watch(
  () => props.open,
  async (isOpen) => {
    if (isOpen) {
      pin.value = ''
      localError.value = null
      await nextTick()
      pinInputRef.value?.focus()
    }
  },
)

function appendDigit(digit: string): void {
  if (pin.value.length < 4) {
    pin.value += digit
    localError.value = null
  }
}

function handleBackspace(): void {
  pin.value = pin.value.slice(0, -1)
  localError.value = null
}

function handleSubmit(): void {
  if (!/^\d{4}$/.test(pin.value)) {
    localError.value = t('pinModal.invalidLength')
    return
  }
  emit('submit', pin.value)
}

const keypadDigits = ['1', '2', '3', '4', '5', '6', '7', '8', '9']
</script>

<template>
  <Dialog
    :open="open"
    :title="title || t('pinModal.title')"
    :description="description || t('pinModal.description')"
    max-width-class="max-w-xs"
    @update:open="emit('update:open', $event)"
  >
    <div class="space-y-4">
      <div class="flex items-center justify-between rounded-lg border border-border bg-surface-muted px-3 py-2 text-xs text-ink-muted">
        <span class="inline-flex items-center gap-1.5 font-medium">
          <KeyRound
            class="h-3.5 w-3.5 text-accent"
            aria-hidden="true"
          />
          <span>{{ t('pinModal.pinLabel') }}</span>
        </span>
        <span class="font-mono font-semibold text-ink tabular-nums">{{ t('pinModal.hint') }}</span>
      </div>

      <InlineAlert
        v-if="localError || errorMessage"
        variant="danger"
        :message="localError || errorMessage || ''"
      />

      <input
        ref="pinInputRef"
        v-model="pin"
        type="password"
        inputmode="numeric"
        maxlength="4"
        autocomplete="one-time-code"
        :placeholder="t('pinModal.pinPlaceholder')"
        class="h-12 w-full rounded-lg border border-border-strong bg-surface px-4 text-center font-mono text-2xl tracking-[0.5em] text-ink tabular-nums focus:border-accent focus:outline-none"
        @keyup.enter="handleSubmit"
      >

      <div class="grid grid-cols-3 gap-2">
        <Button
          v-for="digit in keypadDigits"
          :key="digit"
          variant="outline"
          size="md"
          class="font-mono text-base font-semibold tabular-nums"
          @click="appendDigit(digit)"
        >
          {{ digit }}
        </Button>
        <Button
          variant="ghost"
          size="md"
          class="text-xs"
          @click="pin = ''"
        >
          {{ t('actions.clear') }}
        </Button>
        <Button
          variant="outline"
          size="md"
          class="font-mono text-base font-semibold tabular-nums"
          @click="appendDigit('0')"
        >
          0
        </Button>
        <Button
          variant="ghost"
          size="md"
          class="font-mono text-sm"
          @click="handleBackspace"
        >
          ⌫
        </Button>
      </div>
    </div>

    <template #footer>
      <Button
        variant="outline"
        size="md"
        :disabled="loading"
        @click="emit('update:open', false)"
      >
        {{ t('actions.cancel') }}
      </Button>
      <Button
        variant="primary"
        size="md"
        :loading="loading"
        @click="handleSubmit"
      >
        {{ t('pinModal.submit') }}
      </Button>
    </template>
  </Dialog>
</template>
