<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ArrowRight, CheckCircle2, Database, ShieldCheck, Terminal } from '@lucide/vue'
import { cn } from '@/lib/cn'

type SampleKey = 'revenue' | 'voids' | 'lowStock'

const { t } = useI18n()

const sampleKeys: readonly SampleKey[] = ['revenue', 'voids', 'lowStock']
const activeSample = ref<SampleKey>('revenue')
</script>

<template>
  <section
    id="ai-copilot"
    class="scroll-mt-16 border-b border-border bg-surface-muted/35 py-14 sm:py-20"
  >
    <div class="mx-auto grid max-w-7xl grid-cols-1 items-start gap-10 px-4 sm:px-6 lg:grid-cols-12 lg:gap-12 lg:px-8">
      <!-- Left Column: Guardrail Explanation & Sample Prompt Chips -->
      <div class="lg:col-span-5">
        <p class="font-mono text-xs font-semibold tracking-wider text-accent uppercase">
          {{ t('landing.aiCopilot.eyebrow') }}
        </p>
        <h2 class="mt-2.5 text-2xl font-bold tracking-tight text-balance text-ink sm:text-3xl">
          {{ t('landing.aiCopilot.title') }}
        </h2>
        <p class="mt-3 text-sm leading-relaxed text-ink-muted sm:text-base">
          {{ t('landing.aiCopilot.subtitle') }}
        </p>

        <!-- Guardrail Badges -->
        <div class="mt-6 flex flex-wrap gap-2">
          <span class="inline-flex items-center gap-1.5 rounded-lg border border-border bg-surface px-2.5 py-1.5 font-mono text-xs font-medium text-ink">
            <ShieldCheck
              class="h-3.5 w-3.5 text-success-ink"
              aria-hidden="true"
            />
            {{ t('landing.aiCopilot.guardrails.readOnly') }}
          </span>
          <span class="inline-flex items-center gap-1.5 rounded-lg border border-border bg-surface px-2.5 py-1.5 font-mono text-xs font-medium text-ink">
            <Database
              class="h-3.5 w-3.5 text-accent"
              aria-hidden="true"
            />
            {{ t('landing.aiCopilot.guardrails.branchScoped') }}
          </span>
          <span class="inline-flex items-center gap-1.5 rounded-lg border border-border bg-surface px-2.5 py-1.5 font-mono text-xs font-medium text-ink">
            <Terminal
              class="h-3.5 w-3.5 text-ink-muted"
              aria-hidden="true"
            />
            {{ t('landing.aiCopilot.guardrails.wibTimezone') }}
          </span>
        </div>

        <!-- Clickable Sample Prompt Chips -->
        <div class="mt-8">
          <p class="text-xs font-semibold tracking-wider text-ink-subtle uppercase">
            {{ t('landing.aiCopilot.promptsLabel') }}
          </p>
          <div
            class="mt-3 flex flex-col gap-2"
            role="tablist"
            :aria-label="t('landing.aiCopilot.promptsLabel')"
          >
            <button
              v-for="key in sampleKeys"
              :key="key"
              type="button"
              role="tab"
              :aria-selected="activeSample === key"
              :class="cn(
                'motion-press flex min-h-11 w-full items-center justify-between gap-3 rounded-xl border px-4 py-2.5 text-left text-sm font-medium transition-colors duration-150',
                activeSample === key
                  ? 'border-accent/50 bg-accent-soft text-ink'
                  : 'border-border bg-surface text-ink-muted hover:border-border-strong hover:text-ink',
              )"
              @click="activeSample = key"
            >
              <span class="font-semibold">{{ t(`landing.aiCopilot.samples.${key}.chip`) }}</span>
              <ArrowRight
                :class="cn(
                  'h-4 w-4 shrink-0 transition-transform duration-150',
                  activeSample === key ? 'translate-x-0.5 text-accent' : 'text-ink-subtle',
                )"
                aria-hidden="true"
              />
            </button>
          </div>
        </div>
      </div>

      <!-- Right Column: Interactive SQL Terminal & Ledger Preview -->
      <div class="lg:col-span-7">
        <div class="overflow-hidden rounded-2xl border border-border-strong bg-surface">
          <!-- Top Bar: Active Question & Branch Scope -->
          <div class="border-b border-border bg-surface-muted/60 px-5 py-4">
            <div class="flex flex-wrap items-center justify-between gap-2">
              <span class="font-mono text-[11px] font-semibold tracking-wider text-ink-subtle uppercase">
                {{ t(`landing.aiCopilot.samples.${activeSample}.branch`) }}
              </span>
              <!-- Execution Trace Pills -->
              <div class="flex flex-wrap items-center gap-1.5 font-mono text-[11px]">
                <span class="rounded-md border border-border bg-surface px-2 py-0.5 text-ink-muted">
                  {{ t('landing.aiCopilot.trace.router') }}
                </span>
                <span
                  class="text-ink-subtle"
                  aria-hidden="true"
                >-></span>
                <span class="rounded-md border border-border bg-surface px-2 py-0.5 text-ink-muted">
                  {{ t('landing.aiCopilot.trace.sql') }}
                </span>
                <span
                  class="text-ink-subtle"
                  aria-hidden="true"
                >-></span>
                <span class="inline-flex items-center gap-1 rounded-md border border-success-border bg-success-bg px-2 py-0.5 font-semibold text-success-ink">
                  <CheckCircle2
                    class="h-3 w-3"
                    aria-hidden="true"
                  />
                  {{ t('landing.aiCopilot.trace.verified') }}
                </span>
              </div>
            </div>

            <p class="mt-3 text-sm font-semibold text-ink sm:text-base">
              "{{ t(`landing.aiCopilot.samples.${activeSample}.question`) }}"
            </p>
          </div>

          <!-- Formatted SQL Snippet -->
          <div class="border-b border-border px-5 py-4">
            <div class="flex items-center justify-between">
              <span class="font-mono text-[11px] font-semibold tracking-wider text-ink-subtle uppercase">
                {{ t('landing.aiCopilot.sqlLabel') }}
              </span>
              <span class="font-mono text-[11px] text-accent">
                PostgreSQL 19 · READ ONLY
              </span>
            </div>
            <pre class="mt-2.5 overflow-x-auto rounded-xl border border-border bg-bg p-3.5 font-mono text-xs leading-relaxed text-ink"><code>{{ t(`landing.aiCopilot.samples.${activeSample}.sql`) }}</code></pre>
          </div>

          <!-- Owner Insight Summary & Tabular-Nums Metrics -->
          <div class="px-5 py-4">
            <div class="flex items-center justify-between">
              <span class="font-mono text-[11px] font-semibold tracking-wider text-ink-subtle uppercase">
                {{ t('landing.aiCopilot.insightLabel') }}
              </span>
            </div>

            <h3 class="mt-2 text-sm font-bold text-ink">
              {{ t(`landing.aiCopilot.samples.${activeSample}.insightTitle`) }}
            </h3>
            <p class="mt-1.5 text-sm leading-relaxed text-ink-muted">
              {{ t(`landing.aiCopilot.samples.${activeSample}.insightBody`) }}
            </p>

            <div class="mt-4 grid grid-cols-2 gap-3 border-t border-dashed border-border-strong pt-4 font-mono tabular-nums">
              <div class="rounded-xl border border-border bg-bg px-3.5 py-2.5">
                <p class="text-[11px] text-ink-subtle">
                  {{ t(`landing.aiCopilot.samples.${activeSample}.metric1Label`) }}
                </p>
                <p class="mt-1 text-base font-bold text-ink sm:text-lg">
                  {{ t(`landing.aiCopilot.samples.${activeSample}.metric1Value`) }}
                </p>
              </div>
              <div class="rounded-xl border border-border bg-bg px-3.5 py-2.5">
                <p class="text-[11px] text-ink-subtle">
                  {{ t(`landing.aiCopilot.samples.${activeSample}.metric2Label`) }}
                </p>
                <p class="mt-1 text-base font-bold text-accent sm:text-lg">
                  {{ t(`landing.aiCopilot.samples.${activeSample}.metric2Value`) }}
                </p>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </section>
</template>
