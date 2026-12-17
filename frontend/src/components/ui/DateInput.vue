<script setup lang="ts">
import { ref } from 'vue'
import { X } from '@lucide/vue'
import { cn } from '@/lib/cn'

interface Props {
  modelValue?: string | null
  id?: string
  min?: string
  max?: string
  disabled?: boolean
  clearable?: boolean
  ariaLabel?: string
  class?: string
  inputClass?: string
}

const props = withDefaults(defineProps<Props>(), {
  modelValue: '',
  id: undefined,
  min: undefined,
  max: undefined,
  disabled: false,
  clearable: true,
  ariaLabel: undefined,
  class: undefined,
  inputClass: undefined,
})

const emit = defineEmits<{
  'update:modelValue': [value: string]
  change: [value: string]
}>()

const inputRef = ref<HTMLInputElement | null>(null)

function openPicker(): void {
  if (props.disabled || !inputRef.value) return
  inputRef.value.focus()
  try {
    inputRef.value.showPicker?.()
  } catch {
    // showPicker may throw in non-supporting browsers or restricted contexts
  }
}

function handleInput(event: Event): void {
  const value = (event.target as HTMLInputElement).value
  emit('update:modelValue', value)
  emit('change', value)
}

function clearValue(): void {
  if (props.disabled) return
  emit('update:modelValue', '')
  emit('change', '')
}
</script>

<template>
  <div
    :class="
      cn(
        'flex h-10 items-center gap-1 rounded-lg border border-border-strong bg-surface px-3 text-sm text-ink transition-colors focus-within:border-accent',
        disabled ? 'cursor-not-allowed opacity-60' : 'cursor-pointer',
        props.class,
      )
    "
    @click="openPicker"
  >
    <input
      :id="id"
      ref="inputRef"
      :value="modelValue ?? ''"
      type="date"
      :min="min"
      :max="max"
      :disabled="disabled"
      :aria-label="ariaLabel"
      :class="
        cn(
          'min-w-0 flex-1 bg-transparent font-mono text-xs text-ink tabular-nums focus:outline-none cursor-pointer disabled:cursor-not-allowed',
          inputClass,
        )
      "
      @input="handleInput"
    >
    <button
      v-if="clearable && modelValue && !disabled"
      type="button"
      class="flex h-6 w-6 shrink-0 items-center justify-center rounded text-ink-subtle hover:bg-surface-muted hover:text-ink cursor-pointer"
      aria-label="Clear date"
      @click.stop="clearValue"
    >
      <X class="h-3.5 w-3.5" />
    </button>
  </div>
</template>
