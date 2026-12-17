<script setup lang="ts">
import LandingNavbar from '@/features/landing/components/LandingNavbar.vue'
import LandingHero from '@/features/landing/components/LandingHero.vue'
import WorkspacePreviewSection from '@/features/landing/components/WorkspacePreviewSection.vue'
import CounterFlowSection from '@/features/landing/components/CounterFlowSection.vue'
import AiCopilotShowcaseSection from '@/features/landing/components/AiCopilotShowcaseSection.vue'
import RolesComparisonSection from '@/features/landing/components/RolesComparisonSection.vue'
import LandingFaqFooter from '@/features/landing/components/LandingFaqFooter.vue'
</script>

<template>
  <div class="min-h-screen bg-bg text-ink">
    <LandingNavbar />
    <main>
      <LandingHero />
      <WorkspacePreviewSection />
      <CounterFlowSection />
      <AiCopilotShowcaseSection />
      <RolesComparisonSection />
    </main>
    <LandingFaqFooter />
  </div>
</template>
