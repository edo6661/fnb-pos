<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import LandingNavbar from '@/features/landing/components/LandingNavbar.vue'
import LandingHero from '@/features/landing/components/LandingHero.vue'

const { t } = useI18n()

const sectionAnchors = [
  { id: 'counter-flow', titleKey: 'landing.placeholders.counterFlowTitle' },
  { id: 'ai-copilot', titleKey: 'landing.placeholders.aiCopilotTitle' },
  { id: 'roles', titleKey: 'landing.placeholders.rolesTitle' },
  { id: 'faq', titleKey: 'landing.placeholders.faqTitle' },
] as const
</script>

<template>
  <div class="min-h-screen bg-bg text-ink">
    <LandingNavbar />
    <main>
      <LandingHero />

      <!-- Anchor Mount Points for S25 Core Sections -->
      <div class="mx-auto max-w-7xl divide-y divide-border px-4 sm:px-6 lg:px-8">
        <section
          v-for="section in sectionAnchors"
          :id="section.id"
          :key="section.id"
          class="py-10"
        >
          <div class="rounded-2xl border border-dashed border-border-strong bg-surface-muted/40 px-6 py-8">
            <h2 class="text-lg font-bold tracking-tight text-ink">
              {{ t(section.titleKey) }}
            </h2>
            <p class="mt-1 text-sm text-ink-muted">
              {{ t('landing.placeholders.comingNext') }}
            </p>
          </div>
        </section>
      </div>
    </main>
  </div>
</template>
