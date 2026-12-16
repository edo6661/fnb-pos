import { computed, watchEffect } from 'vue'
import { defineStore } from 'pinia'
import { usePreferredDark, useStorage } from '@vueuse/core'

export type ThemeMode = 'light' | 'dark'

const THEME_STORAGE_KEY = 'kopinusa:theme'

export const useThemeStore = defineStore('theme', () => {
  const prefersDark = usePreferredDark()
  const storedMode = useStorage<ThemeMode | ''>(THEME_STORAGE_KEY, '')

  const mode = computed<ThemeMode>(() => {
    if (storedMode.value === 'light' || storedMode.value === 'dark') {
      return storedMode.value
    }
    return prefersDark.value ? 'dark' : 'light'
  })

  const isDark = computed(() => mode.value === 'dark')

  watchEffect(() => {
    if (typeof document === 'undefined') return
    document.documentElement.classList.toggle('dark', isDark.value)
  })

  function setTheme(next: ThemeMode): void {
    storedMode.value = next
  }

  function toggleTheme(): void {
    setTheme(isDark.value ? 'light' : 'dark')
  }

  return {
    mode,
    isDark,
    setTheme,
    toggleTheme,
  }
})
