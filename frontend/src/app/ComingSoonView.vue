<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { Layers } from '@lucide/vue'
import { Button, StatusBadge } from '@/components/ui'
import { useAuthStore } from '@/stores/authStore'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const moduleTitle = computed(() => {
  const key = typeof route.meta.titleKey === 'string' ? route.meta.titleKey : 'app.brand'
  return t(key)
})
</script>

<template>
  <div class="rounded-2xl border border-border bg-surface p-8 text-center">
    <div class="mx-auto flex h-12 w-12 items-center justify-center rounded-xl bg-surface-muted text-accent">
      <Layers class="h-6 w-6" />
    </div>
    <div class="mt-4 flex justify-center">
      <StatusBadge
        variant="neutral"
        :label="t('nav.comingSoon.badge')"
      />
    </div>
    <h1 class="mt-3 text-xl font-bold text-ink">
      {{ t('nav.comingSoon.title', { module: moduleTitle }) }}
    </h1>
    <p class="mx-auto mt-2 max-w-md text-sm text-ink-muted">
      {{ t('nav.comingSoon.description') }}
    </p>
    <div class="mt-6 flex justify-center">
      <Button
        variant="outline"
        @click="router.push(authStore.getDefaultHomeRoute())"
      >
        {{ t('nav.comingSoon.backToHome') }}
      </Button>
    </div>
  </div>
</template>
