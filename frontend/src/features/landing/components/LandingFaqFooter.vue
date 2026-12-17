<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  AccordionContent,
  AccordionHeader,
  AccordionItem,
  AccordionRoot,
  AccordionTrigger,
} from 'reka-ui'
import { ArrowRight, ChevronDown, Coffee, ExternalLink, Mail, MessageCircle } from '@lucide/vue'
import { useAuthStore } from '@/stores/authStore'

const { t } = useI18n()
const authStore = useAuthStore()

const currentYear = new Date().getFullYear()
const faqKeys = ['demo', 'math', 'sql', 'reset'] as const

const ctaTarget = computed(() =>
  authStore.isAuthenticated ? authStore.getDefaultHomeRoute() : '/login',
)

const ctaLabel = computed(() =>
  authStore.isAuthenticated ? t('landing.hero.ctaWorkspace') : t('landing.hero.ctaPrimary'),
)

const internalLinks = [
  { to: '/login', labelKey: 'landing.footer.links.login' },
  { to: '/pos', labelKey: 'landing.footer.links.pos' },
  { to: '/dashboard', labelKey: 'landing.footer.links.dashboard' },
  { to: '/ai-copilot', labelKey: 'landing.footer.links.aiCopilot' },
] as const

const contactLinks = [
  {
    href: 'mailto:muhammadridho5654@gmail.com',
    labelKey: 'landing.footer.contact.email',
    icon: 'mail',
  },
  {
    href: 'https://www.linkedin.com/in/muhammad-ridho-81890720a/',
    labelKey: 'landing.footer.contact.linkedin',
    icon: 'external',
  },
  {
    href: 'https://wa.me/6289649762100',
    labelKey: 'landing.footer.contact.whatsapp',
    icon: 'whatsapp',
  },
] as const
</script>

<template>
  <!-- FAQ Section -->
  <section
    id="faq"
    class="scroll-mt-16 border-b border-border bg-surface-muted/35 py-14 sm:py-20"
  >
    <div class="mx-auto grid max-w-7xl grid-cols-1 gap-10 px-4 sm:px-6 lg:grid-cols-12 lg:gap-12 lg:px-8">
      <div class="lg:col-span-5">
        <p class="font-mono text-xs font-semibold tracking-wider text-accent uppercase">
          {{ t('landing.faq.eyebrow') }}
        </p>
        <h2 class="mt-2.5 text-2xl font-bold tracking-tight text-balance text-ink sm:text-3xl">
          {{ t('landing.faq.title') }}
        </h2>
        <p class="mt-3 text-sm leading-relaxed text-ink-muted sm:text-base">
          {{ t('landing.faq.subtitle') }}
        </p>
      </div>

      <div class="lg:col-span-7">
        <AccordionRoot
          type="single"
          collapsible
          default-value="demo"
          class="divide-y divide-border overflow-hidden rounded-2xl border border-border-strong bg-surface"
        >
          <AccordionItem
            v-for="key in faqKeys"
            :key="key"
            :value="key"
          >
            <AccordionHeader class="flex">
              <AccordionTrigger class="group flex min-h-13 w-full items-center justify-between gap-4 px-5 py-4 text-left text-sm font-semibold text-ink transition-colors duration-150 hover:bg-surface-muted/50 sm:text-base">
                <span>{{ t(`landing.faq.items.${key}.question`) }}</span>
                <ChevronDown
                  class="h-4 w-4 shrink-0 text-ink-muted transition-transform duration-150 group-data-[state=open]:rotate-180 group-data-[state=open]:text-accent"
                  aria-hidden="true"
                />
              </AccordionTrigger>
            </AccordionHeader>
            <AccordionContent class="border-t border-border/70 bg-bg/50 px-5 py-4 text-sm leading-relaxed text-ink-muted">
              {{ t(`landing.faq.items.${key}.answer`) }}
            </AccordionContent>
          </AccordionItem>
        </AccordionRoot>
      </div>
    </div>
  </section>

  <!-- Pre-Footer Demo Quick-Start CTA Band -->
  <section class="border-b border-border bg-bg py-12 sm:py-16">
    <div class="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
      <div class="rounded-2xl border border-border-strong bg-surface p-6 sm:p-8 lg:flex lg:items-center lg:justify-between lg:gap-8">
        <div class="max-w-2xl">
          <p class="font-mono text-xs font-semibold tracking-wider text-accent uppercase">
            {{ t('landing.preFooter.eyebrow') }}
          </p>
          <h2 class="mt-2 text-xl font-bold tracking-tight text-balance text-ink sm:text-2xl">
            {{ t('landing.preFooter.title') }}
          </h2>
          <p class="mt-2 text-sm leading-relaxed text-ink-muted tabular-nums">
            {{ t('landing.preFooter.subtitle') }}
          </p>
        </div>

        <div class="mt-6 flex flex-wrap items-center gap-3 lg:mt-0 lg:shrink-0">
          <RouterLink
            :to="ctaTarget"
            class="motion-press inline-flex min-h-11 items-center gap-2 rounded-xl bg-accent px-5 py-2.5 text-sm font-semibold text-accent-fg transition-colors duration-150 hover:bg-accent/90"
          >
            <span>{{ ctaLabel }}</span>
            <ArrowRight
              class="h-4 w-4"
              aria-hidden="true"
            />
          </RouterLink>
          <a
            href="/swagger-ui.html"
            target="_blank"
            rel="noopener noreferrer"
            class="motion-press inline-flex min-h-11 items-center gap-2 rounded-xl border border-border-strong bg-bg px-4 py-2.5 font-mono text-xs font-semibold text-ink transition-colors duration-150 hover:border-ink/40 hover:bg-surface-muted"
          >
            <span>{{ t('landing.footer.links.swagger') }}</span>
            <ExternalLink
              class="h-3.5 w-3.5"
              aria-hidden="true"
            />
          </a>
        </div>
      </div>
    </div>
  </section>

  <!-- Compact Bistro Footer -->
  <footer class="bg-bg py-10">
    <div class="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
      <div class="flex flex-col justify-between gap-8 border-b border-border pb-8 md:flex-row md:items-start">
        <div>
          <RouterLink
            to="/"
            class="inline-flex items-center gap-2.5 text-ink"
          >
            <span class="flex h-8 w-8 items-center justify-center rounded-lg bg-accent text-accent-fg">
              <Coffee
                class="h-4 w-4"
                aria-hidden="true"
              />
            </span>
            <span class="text-sm font-bold tracking-tight">KopiNusa</span>
            <span class="rounded-md border border-border bg-surface-muted px-1.5 py-0.5 font-mono text-[10px] font-semibold text-ink-muted">
              {{ t('landing.nav.badge') }}
            </span>
          </RouterLink>
          <p class="mt-2.5 max-w-md text-xs leading-relaxed text-ink-muted">
            {{ t('landing.footer.tagline') }}
          </p>
        </div>

        <div class="flex flex-col gap-4 md:items-end">
          <!-- Quick Links -->
          <nav
            :aria-label="t('landing.footer.linksLabel')"
            class="flex flex-wrap items-center gap-x-5 gap-y-2 text-xs font-medium text-ink-muted"
          >
            <RouterLink
              v-for="item in internalLinks"
              :key="item.to"
              :to="item.to"
              class="transition-colors duration-150 hover:text-ink"
            >
              {{ t(item.labelKey) }}
            </RouterLink>
            <a
              href="/swagger-ui.html"
              target="_blank"
              rel="noopener noreferrer"
              class="inline-flex items-center gap-1 font-mono text-xs transition-colors duration-150 hover:text-ink"
            >
              <span>{{ t('landing.footer.links.swagger') }}</span>
              <ExternalLink
                class="h-3 w-3"
                aria-hidden="true"
              />
            </a>
          </nav>

          <!-- Portfolio Contact Links -->
          <nav
            :aria-label="t('landing.footer.contactLabel')"
            class="flex flex-wrap items-center gap-x-4 gap-y-2 text-xs text-ink-subtle"
          >
            <a
              v-for="contact in contactLinks"
              :key="contact.href"
              :href="contact.href"
              target="_blank"
              rel="noopener noreferrer"
              class="inline-flex items-center gap-1.5 transition-colors duration-150 hover:text-ink"
            >
              <Mail
                v-if="contact.icon === 'mail'"
                class="h-3.5 w-3.5"
                aria-hidden="true"
              />
              <MessageCircle
                v-else-if="contact.icon === 'whatsapp'"
                class="h-3.5 w-3.5"
                aria-hidden="true"
              />
              <ExternalLink
                v-else
                class="h-3 w-3"
                aria-hidden="true"
              />
              <span>{{ t(contact.labelKey) }}</span>
            </a>
          </nav>
        </div>
      </div>

      <div class="mt-6 flex flex-col justify-between gap-2 text-xs text-ink-subtle sm:flex-row sm:items-center">
        <p>{{ t('landing.footer.copyright', { year: currentYear }) }}</p>
        <p class="font-mono text-[11px]">
          {{ t('landing.footer.techStackProof') }}
        </p>
      </div>
    </div>
  </footer>
</template>
