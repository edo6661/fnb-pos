<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { Languages } from '@lucide/vue'
import { setLocale, type SupportedLocale } from '@/i18n'
import { cn } from '@/lib/cn'

const { locale, t } = useI18n()

const currentLocale = computed<SupportedLocale>(() =>
  locale.value === 'en' ? 'en' : 'id',
)

function selectLocale(next: SupportedLocale): void {
  setLocale(next)
}
</script>

<template>
  <div
    role="group"
    :aria-label="t('locale.label')"
    class="inline-flex min-h-11 items-center rounded-lg border border-border-strong bg-surface p-1"
  >
    <Languages
      class="mx-1.5 hidden h-3.5 w-3.5 shrink-0 text-ink-muted sm:block"
      aria-hidden="true"
    />
    <button
      v-for="code in (['id', 'en'] as const)"
      :key="code"
      type="button"
      :aria-pressed="currentLocale === code"
      :class="
        cn(
          'motion-press min-h-9 min-w-[34px] rounded-md px-2 py-1 text-xs font-semibold uppercase tracking-wide cursor-pointer',
          currentLocale === code
            ? 'bg-primary text-primary-fg'
            : 'text-ink-muted hover:text-ink',
        )
      "
      @click="selectLocale(code)"
    >
      {{ t(`locale.${code}`) }}
    </button>
  </div>
</template>
