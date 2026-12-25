<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ArrowRight, Maximize2, Monitor } from '@lucide/vue'
import { Dialog } from '@/components/ui'
import { useAuthStore } from '@/stores/authStore'
import { useThemeStore } from '@/stores/themeStore'

type PreviewTabKey = 'pos' | 'dashboard' | 'transactions' | 'copilot'

interface PreviewTabItem {
  key: PreviewTabKey
  imageBase: string
}

const previewTabs: PreviewTabItem[] = [
  { key: 'pos', imageBase: '/images/screenshots/pos-counter' },
  { key: 'dashboard', imageBase: '/images/screenshots/owner-dashboard' },
  { key: 'transactions', imageBase: '/images/screenshots/transactions-receipt' },
  { key: 'copilot', imageBase: '/images/screenshots/ai-copilot' },
]

const { t, locale } = useI18n()
const authStore = useAuthStore()
const themeStore = useThemeStore()

const activeTabKey = ref<PreviewTabKey>('pos')
const lightboxOpen = ref(false)

const activeLocaleSuffix = computed(() => (locale.value === 'en' ? 'en' : 'id'))

const activeTab = computed(() => {
  return previewTabs.find((tab) => tab.key === activeTabKey.value) ?? previewTabs[0]
})

const activeImageSrc = computed(() => {
  return `${activeTab.value.imageBase}-${activeLocaleSuffix.value}-${themeStore.mode}.webp`
})

const ctaTarget = computed(() =>
  authStore.isAuthenticated ? authStore.getDefaultHomeRoute() : '/login',
)

const ctaLabel = computed(() =>
  authStore.isAuthenticated
    ? t('landing.workspacePreview.ctaWorkspace')
    : t('landing.workspacePreview.ctaTry'),
)
</script>

<template>
  <section
    id="workspace-preview"
    class="scroll-mt-16 border-b border-border bg-surface py-14 sm:py-20"
  >
    <div class="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
      <!-- Section Header -->
      <div class="max-w-2xl">
        <p class="font-mono text-xs font-semibold tracking-wider text-accent uppercase">
          {{ t('landing.workspacePreview.eyebrow') }}
        </p>
        <h2 class="mt-2.5 text-2xl font-bold tracking-tight text-balance text-ink sm:text-3xl">
          {{ t('landing.workspacePreview.title') }}
        </h2>
        <p class="mt-3 text-sm leading-relaxed text-ink-muted sm:text-base">
          {{ t('landing.workspacePreview.subtitle') }}
        </p>
      </div>

      <!-- Terminal Tab Switcher -->
      <div
        role="tablist"
        :aria-label="t('landing.workspacePreview.eyebrow')"
        class="mt-8 grid grid-cols-1 gap-2 sm:grid-cols-2 lg:grid-cols-4"
      >
        <button
          v-for="tab in previewTabs"
          :key="tab.key"
          role="tab"
          type="button"
          :aria-selected="activeTabKey === tab.key"
          class="motion-press flex min-h-12 cursor-pointer items-center justify-between gap-3 rounded-xl border px-4 py-3 text-left transition-colors"
          :class="
            activeTabKey === tab.key
              ? 'border-accent bg-accent-soft text-ink'
              : 'border-border bg-bg text-ink-muted hover:border-border-strong hover:text-ink'
          "
          @click="activeTabKey = tab.key"
        >
          <span class="truncate text-sm font-semibold">
            {{ t(`landing.workspacePreview.tabs.${tab.key}.tabLabel`) }}
          </span>
          <span
            class="shrink-0 rounded-md border px-1.5 py-0.5 font-mono text-[10px] font-semibold tracking-wide uppercase"
            :class="
              activeTabKey === tab.key
                ? 'border-accent/30 bg-surface text-accent'
                : 'border-border-strong bg-surface-muted text-ink-subtle'
            "
          >
            {{ t(`landing.workspacePreview.tabs.${tab.key}.role`) }}
          </span>
        </button>
      </div>

      <!-- Active Screen Frame -->
      <div class="mt-4 overflow-hidden rounded-2xl border border-border-strong bg-surface">
        <!-- Monospace Top Bar -->
        <div class="flex flex-wrap items-center justify-between gap-3 border-b border-border bg-surface-muted/70 px-4 py-3">
          <div class="flex min-w-0 items-center gap-2.5">
            <span class="flex h-7 w-7 shrink-0 items-center justify-center rounded-lg border border-border-strong bg-surface text-ink-muted">
              <Monitor
                class="h-3.5 w-3.5"
                aria-hidden="true"
              />
            </span>
            <span class="truncate font-mono text-xs font-semibold text-ink">
              {{ t(`landing.workspacePreview.tabs.${activeTab.key}.route`) }}
            </span>
            <span class="hidden rounded-md border border-border-strong bg-surface px-2 py-0.5 font-mono text-[11px] font-medium text-ink-muted sm:inline-flex">
              {{ t('landing.workspacePreview.roleLabel') }}: {{ t(`landing.workspacePreview.tabs.${activeTab.key}.role`) }}
            </span>
          </div>

          <button
            type="button"
            class="motion-press inline-flex min-h-9 cursor-pointer items-center gap-1.5 rounded-lg border border-border-strong bg-surface px-3 py-1.5 text-xs font-semibold text-ink hover:bg-surface-muted"
            @click="lightboxOpen = true"
          >
            <Maximize2
              class="h-3.5 w-3.5 text-ink-muted"
              aria-hidden="true"
            />
            <span>{{ t('landing.workspacePreview.expandButton') }}</span>
          </button>
        </div>

        <!-- Light/Dark-Aware Inner Bezel -->
        <div class="bg-surface-muted/60 p-2 sm:p-3">
          <button
            type="button"
            class="group relative block w-full cursor-zoom-in overflow-hidden rounded-xl border border-border bg-surface text-left focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-accent"
            :aria-label="`${t('landing.workspacePreview.expandButton')}: ${t(`landing.workspacePreview.tabs.${activeTab.key}.title`)}`"
            @click="lightboxOpen = true"
          >
            <Transition
              name="preview-fade"
              mode="out-in"
            >
              <img
                :key="`${activeTab.key}-${activeLocaleSuffix}-${themeStore.mode}`"
                :src="activeImageSrc"
                :alt="t(`landing.workspacePreview.tabs.${activeTab.key}.alt`)"
                loading="lazy"
                decoding="async"
                class="aspect-[16/10] w-full object-cover object-top"
              >
            </Transition>
            <span class="pointer-events-none absolute right-3 bottom-3 hidden items-center gap-1.5 rounded-lg border border-border-strong bg-surface/95 px-2.5 py-1 font-mono text-[11px] font-medium text-ink opacity-0 transition-opacity group-hover:opacity-100 sm:inline-flex">
              <Maximize2
                class="h-3 w-3 text-accent"
                aria-hidden="true"
              />
              {{ t('landing.workspacePreview.zoomHint') }}
            </span>
          </button>
        </div>

        <!-- Bottom Caption & CTA Bar -->
        <div class="flex flex-col gap-3 border-t border-border bg-surface px-4 py-4 sm:flex-row sm:items-center sm:justify-between sm:px-5">
          <div class="min-w-0">
            <h3 class="text-sm font-bold tracking-tight text-ink">
              {{ t(`landing.workspacePreview.tabs.${activeTab.key}.title`) }}
            </h3>
            <p class="mt-0.5 text-xs leading-relaxed text-ink-muted sm:text-sm">
              {{ t(`landing.workspacePreview.tabs.${activeTab.key}.caption`) }}
            </p>
          </div>

          <RouterLink
            :to="ctaTarget"
            class="motion-press inline-flex min-h-11 shrink-0 items-center justify-center gap-2 rounded-lg bg-primary px-4 text-xs font-semibold text-primary-fg hover:bg-primary-hover"
          >
            <span>{{ ctaLabel }}</span>
            <ArrowRight
              class="h-3.5 w-3.5"
              aria-hidden="true"
            />
          </RouterLink>
        </div>
      </div>
    </div>

    <!-- Lightbox / Zoom Dialog -->
    <Dialog
      :open="lightboxOpen"
      :title="t(`landing.workspacePreview.tabs.${activeTab.key}.title`)"
      :description="t(`landing.workspacePreview.tabs.${activeTab.key}.caption`)"
      max-width-class="max-w-5xl"
      @update:open="lightboxOpen = $event"
    >
      <div class="overflow-hidden rounded-xl border border-border bg-surface-muted/60 p-2">
        <img
          :src="activeImageSrc"
          :alt="t(`landing.workspacePreview.tabs.${activeTab.key}.alt`)"
          loading="lazy"
          decoding="async"
          class="max-h-[72vh] w-full rounded-lg border border-border bg-surface object-contain"
        >
      </div>
    </Dialog>
  </section>
</template>

<style scoped>
.preview-fade-enter-active,
.preview-fade-leave-active {
  transition: opacity var(--pos-duration-base) var(--pos-ease-out);
}

.preview-fade-enter-from,
.preview-fade-leave-to {
  opacity: 0;
}
</style>
