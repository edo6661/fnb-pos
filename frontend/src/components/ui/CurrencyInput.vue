<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { cn } from '@/lib/cn'

interface Props {
  modelValue?: number | null
  id?: string
  prefix?: string
  placeholder?: string
  disabled?: boolean
  error?: boolean
  allowNegative?: boolean
  class?: string
  inputClass?: string
}

const props = withDefaults(defineProps<Props>(), {
  modelValue: undefined,
  id: undefined,
  prefix: 'Rp',
  placeholder: '0',
  disabled: false,
  error: false,
  allowNegative: false,
  class: undefined,
  inputClass: undefined,
})

const emit = defineEmits<{
  'update:modelValue': [value: number | undefined]
  'submit-enter': []
  blur: [event: FocusEvent]
}>()

const inputRef = ref<HTMLInputElement | null>(null)
const displayValue = ref('')

function formatNumber(value: number): string {
  return new Intl.NumberFormat('id-ID', {
    maximumFractionDigits: 0,
  }).format(Math.trunc(value))
}

watch(
  () => props.modelValue,
  (next) => {
    if (next === undefined || next === null || Number.isNaN(next)) {
      if (displayValue.value !== '-') {
        displayValue.value = ''
      }
      return
    }
    const formatted = formatNumber(next)
    if (displayValue.value !== formatted) {
      displayValue.value = formatted
    }
  },
  { immediate: true },
)

const hasPrefix = computed(() => Boolean(props.prefix && props.prefix.trim().length > 0))

function countSignificantChars(text: string): number {
  return text.replace(/[^\d-]/g, '').length
}

function handleInput(event: Event): void {
  const el = event.target as HTMLInputElement
  const raw = el.value
  const caretPos = el.selectionStart ?? raw.length
  const sigBeforeCaret = countSignificantChars(raw.slice(0, caretPos))

  const isNeg = props.allowNegative && raw.trimStart().startsWith('-')
  const digits = raw.replace(/[^\d]/g, '')

  if (!digits) {
    displayValue.value = isNeg ? '-' : ''
    emit('update:modelValue', undefined)
    return
  }

  const numeric = Number(digits) * (isNeg ? -1 : 1)
  const formatted = formatNumber(numeric)
  displayValue.value = formatted
  emit('update:modelValue', numeric)

  void nextTick(() => {
    if (!inputRef.value) return
    inputRef.value.value = formatted
    let seen = 0
    let nextPos = formatted.length
    for (let i = 0; i < formatted.length; i += 1) {
      if (/[\d-]/.test(formatted[i] ?? '')) {
        seen += 1
      }
      if (seen >= sigBeforeCaret) {
        nextPos = i + 1
        break
      }
    }
    if (sigBeforeCaret === 0) {
      nextPos = 0
    }
    inputRef.value.setSelectionRange(nextPos, nextPos)
  })
}

function handleBlur(event: FocusEvent): void {
  if (displayValue.value === '-') {
    displayValue.value = ''
    emit('update:modelValue', undefined)
  }
  emit('blur', event)
}
</script>

<template>
  <div :class="cn('relative', props.class)">
    <span
      v-if="hasPrefix"
      class="pointer-events-none absolute inset-y-0 left-3.5 flex items-center font-mono text-sm font-semibold text-ink-muted"
      aria-hidden="true"
    >
      {{ prefix }}
    </span>
    <input
      :id="id"
      ref="inputRef"
      :value="displayValue"
      type="text"
      inputmode="numeric"
      :placeholder="placeholder"
      :disabled="disabled"
      :class="
        cn(
          'h-10 w-full rounded-lg border bg-surface font-mono text-sm font-semibold text-ink tabular-nums placeholder:text-ink-subtle focus:outline-none disabled:cursor-not-allowed disabled:opacity-60',
          error ? 'border-danger-ink focus:border-danger-ink' : 'border-border-strong focus:border-accent',
          hasPrefix ? 'pl-10 pr-3.5' : 'px-3',
          inputClass,
        )
      "
      @input="handleInput"
      @blur="handleBlur"
      @keyup.enter="emit('submit-enter')"
    >
  </div>
</template>
