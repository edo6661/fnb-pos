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
    class="motion-press inline-flex h-9 items-center gap-1.5 rounded-lg border border-border-strong bg-surface px-2.5 text-xs font-medium text-ink hover:bg-surface-muted cursor-pointer"
    :aria-label="themeStore.isDark ? t('theme.switchToLight') : t('theme.switchToDark')"
    @click="themeStore.toggleTheme()"
  >
    <Sun
      v-if="themeStore.isDark"
      class="h-3.5 w-3.5 text-warning-ink"
      aria-hidden="true"
    />
    <Moon
      v-else
      class="h-3.5 w-3.5 text-ink-muted"
      aria-hidden="true"
    />
    <span>{{ themeStore.isDark ? t('theme.dark') : t('theme.light') }}</span>
  </button>
</template>
