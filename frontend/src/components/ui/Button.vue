<script setup lang="ts">
import { computed } from 'vue'
import { cva, type VariantProps } from 'class-variance-authority'
import { Loader2 } from '@lucide/vue'
import { cn } from '@/lib/cn'

const buttonVariants = cva(
  'motion-press inline-flex items-center justify-center gap-2 rounded-lg font-medium whitespace-nowrap select-none cursor-pointer disabled:pointer-events-none disabled:opacity-50 border',
  {
    variants: {
      variant: {
        primary: 'bg-primary text-primary-fg border-primary hover:bg-primary-hover',
        accent: 'bg-accent text-accent-fg border-accent hover:opacity-90',
        secondary: 'bg-surface-muted text-ink border-border hover:border-border-strong',
        outline: 'bg-surface text-ink border-border-strong hover:bg-surface-muted',
        ghost: 'bg-transparent text-ink border-transparent hover:bg-surface-muted',
        danger: 'bg-danger-bg text-danger-ink border-danger-border hover:opacity-90',
      },
      size: {
        sm: 'h-9 px-3 text-xs',
        md: 'min-h-11 px-4 text-sm',
        lg: 'min-h-12 px-5 text-base',
        icon: 'h-11 w-11 p-0',
      },
    },
    defaultVariants: {
      variant: 'primary',
      size: 'md',
    },
  },
)

type ButtonVariants = VariantProps<typeof buttonVariants>

interface Props {
  variant?: ButtonVariants['variant']
  size?: ButtonVariants['size']
  type?: 'button' | 'submit' | 'reset'
  disabled?: boolean
  loading?: boolean
  class?: string
}

const props = withDefaults(defineProps<Props>(), {
  type: 'button',
  disabled: false,
  loading: false,
})

const classes = computed(() =>
  cn(buttonVariants({ variant: props.variant, size: props.size }), props.class),
)
</script>

<template>
  <button
    :type="type"
    :disabled="disabled || loading"
    :class="classes"
  >
    <Loader2
      v-if="loading"
      class="h-4 w-4 animate-spin"
      aria-hidden="true"
    />
    <slot />
  </button>
</template>
