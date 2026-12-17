<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { Moon, Sun } from '@lucide/vue'
import { useThemeStore } from '@/stores/themeStore'

const themeStore = useThemeStore()
const { t } = useI18n()
</script>

<template>
  <button
    type="button"
    class="motion-press inline-flex min-h-11 min-w-11 items-center justify-center gap-1.5 rounded-lg border border-border-strong bg-surface px-2.5 text-xs font-medium text-ink hover:bg-surface-muted cursor-pointer"
    :aria-label="themeStore.isDark ? t('theme.switchToLight') : t('theme.switchToDark')"
    @click="themeStore.toggleTheme()"
  >
    <Sun
      v-if="themeStore.isDark"
      class="h-4 w-4 text-warning-ink"
      aria-hidden="true"
    />
    <Moon
      v-else
      class="h-4 w-4 text-ink-muted"
      aria-hidden="true"
    />
    <span class="hidden sm:inline">{{ themeStore.isDark ? t('theme.dark') : t('theme.light') }}</span>
  </button>
</template>
