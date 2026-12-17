<script setup lang="ts">
import { useI18n } from 'vue-i18n'

const { t } = useI18n()

const ticketKeys = ['t01', 't02', 't03', 't04'] as const
</script>

<template>
  <section
    id="counter-flow"
    class="scroll-mt-16 border-b border-border bg-bg py-14 sm:py-20"
  >
    <div class="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
      <!-- Section Header -->
      <div class="max-w-2xl">
        <p class="font-mono text-xs font-semibold tracking-wider text-accent uppercase">
          {{ t('landing.counterFlow.eyebrow') }}
        </p>
        <h2 class="mt-2.5 text-2xl font-bold tracking-tight text-balance text-ink sm:text-3xl">
          {{ t('landing.counterFlow.title') }}
        </h2>
        <p class="mt-3 text-sm leading-relaxed text-ink-muted sm:text-base">
          {{ t('landing.counterFlow.subtitle') }}
        </p>
      </div>

      <!-- 4 Numbered Operational Order Tickets -->
      <div class="mt-10 grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <article
          v-for="key in ticketKeys"
          :key="key"
          class="flex flex-col justify-between rounded-2xl border border-border bg-surface p-5 transition-colors duration-150 hover:border-border-strong"
        >
          <div>
            <!-- Ticket Header: Vermilion Index Badge + Tag -->
            <div class="flex items-center justify-between gap-2">
              <span class="inline-flex items-center justify-center rounded-lg border border-accent/25 bg-accent-soft px-2.5 py-1 font-mono text-xs font-bold tracking-wider text-accent tabular-nums">
                {{ t(`landing.counterFlow.tickets.${key}.index`) }}
              </span>
              <span class="font-mono text-[11px] font-medium tracking-wider text-ink-subtle uppercase">
                {{ t(`landing.counterFlow.tickets.${key}.tag`) }}
              </span>
            </div>

            <h3 class="mt-4 text-base font-bold tracking-tight text-ink">
              {{ t(`landing.counterFlow.tickets.${key}.title`) }}
            </h3>
            <p class="mt-2 text-sm leading-relaxed text-ink-muted">
              {{ t(`landing.counterFlow.tickets.${key}.description`) }}
            </p>
          </div>

          <!-- Dashed Ticket Footer -->
          <div class="mt-5 flex items-center justify-between gap-2 border-t border-dashed border-border-strong pt-3.5 font-mono text-xs tabular-nums">
            <span class="text-ink-subtle">
              {{ t(`landing.counterFlow.tickets.${key}.metricLabel`) }}
            </span>
            <span class="font-semibold text-ink">
              {{ t(`landing.counterFlow.tickets.${key}.metricValue`) }}
            </span>
          </div>
        </article>
      </div>
    </div>
  </section>
</template>
