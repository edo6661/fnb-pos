<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { Button } from '@/components/ui'

const { t } = useI18n()
const router = useRouter()
</script>

<template>
  <main class="flex min-h-dvh flex-col items-center justify-center gap-3 bg-bg px-4 text-center text-ink">
    <p class="font-mono text-sm font-semibold text-accent tabular-nums">
      404
    </p>
    <h1 class="text-2xl font-bold tracking-tight">
      {{ t('app.notFound.title') }}
    </h1>
    <p class="max-w-sm text-sm text-ink-muted">
      {{ t('app.notFound.description') }}
    </p>
    <Button
      class="mt-3"
      variant="primary"
      @click="router.push('/')"
    >
      {{ t('app.notFound.action') }}
    </Button>
  </main>
</template>
