<script setup lang="ts">
import { onMounted } from 'vue'
import { ToastProvider } from '@/components/ui'
import { useThemeStore } from '@/stores/themeStore'

// initialize theme store early so .dark stays reactive across all routes
useThemeStore()

onMounted(() => {
  document.documentElement.lang = localStorage.getItem('kopinusa:locale') || 'id'
})
</script>

<template>
  <RouterView />
  <ToastProvider />
</template>
