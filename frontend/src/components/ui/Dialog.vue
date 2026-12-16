<script setup lang="ts">
import {
  DialogClose,
  DialogContent,
  DialogDescription,
  DialogOverlay,
  DialogPortal,
  DialogRoot,
  DialogTitle,
} from 'reka-ui'
import { X } from '@lucide/vue'
import { useI18n } from 'vue-i18n'
import { cn } from '@/lib/cn'

interface Props {
  open: boolean
  title: string
  description?: string
  maxWidthClass?: string
  showClose?: boolean
}

withDefaults(defineProps<Props>(), {
  maxWidthClass: 'max-w-md',
  showClose: true,
})

const emit = defineEmits<{
  'update:open': [value: boolean]
}>()

const { t } = useI18n()
</script>

<template>
  <DialogRoot
    :open="open"
    @update:open="emit('update:open', $event)"
  >
    <DialogPortal>
      <DialogOverlay
        class="pos-fade-enter-active fixed inset-0 z-40 bg-black/55"
      />
      <DialogContent
        :class="
          cn(
            'pos-dialog-enter-active fixed top-1/2 left-1/2 z-50 w-[calc(100%-2rem)] -translate-x-1/2 -translate-y-1/2 rounded-xl border border-border-strong bg-surface p-6 text-ink shadow-lg focus:outline-none',
            maxWidthClass,
          )
        "
      >
        <div class="flex items-start justify-between gap-4">
          <div class="min-w-0 flex-1">
            <DialogTitle class="text-base font-semibold leading-snug text-ink">
              {{ title }}
            </DialogTitle>
            <DialogDescription
              v-if="description"
              class="mt-1 text-sm text-ink-muted"
            >
              {{ description }}
            </DialogDescription>
          </div>
          <DialogClose
            v-if="showClose"
            class="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg text-ink-muted hover:bg-surface-muted hover:text-ink cursor-pointer"
            :aria-label="t('actions.close')"
          >
            <X class="h-4 w-4" />
          </DialogClose>
        </div>

        <div class="mt-4">
          <slot />
        </div>

        <div
          v-if="$slots.footer"
          class="mt-6 flex items-center justify-end gap-2.5"
        >
          <slot name="footer" />
        </div>
      </DialogContent>
    </DialogPortal>
  </DialogRoot>
</template>
