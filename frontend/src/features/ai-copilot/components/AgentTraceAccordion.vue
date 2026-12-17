<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { Check, ChevronDown, Copy, Terminal } from '@lucide/vue'

const props = defineProps<{
  trace: string[]
  sql: string | null
}>()

const { t } = useI18n()
const isOpen = ref(false)
const copied = ref(false)

async function copySql(): Promise<void> {
  if (!props.sql) return
  try {
    await navigator.clipboard.writeText(props.sql)
    copied.value = true
    window.setTimeout(() => {
      copied.value = false
    }, 1800)
  } catch {
    copied.value = false
  }
}
</script>

<template>
  <div
    v-if="trace.length > 0 || sql"
    class="mt-3 rounded-lg border border-border bg-surface-muted/50"
  >
    <button
      type="button"
      class="flex w-full items-center justify-between gap-2 px-3 py-2 text-left text-xs font-medium text-ink-muted transition-colors hover:text-ink"
      :aria-expanded="isOpen"
      @click="isOpen = !isOpen"
    >
      <span class="inline-flex items-center gap-1.5">
        <Terminal class="h-3.5 w-3.5 text-accent" />
        <span>{{ isOpen ? t('aiCopilot.trace.hide') : t('aiCopilot.trace.show') }}</span>
      </span>
      <ChevronDown
        :class="[
          'h-3.5 w-3.5 transition-transform duration-200',
          isOpen ? 'rotate-180' : '',
        ]"
      />
    </button>

    <Transition name="trace-fade">
      <div
        v-if="isOpen"
        class="space-y-3 border-t border-border px-3 py-3"
      >
        <div
          v-if="trace.length > 0"
          class="space-y-1.5"
        >
          <p class="text-[11px] font-semibold uppercase tracking-wide text-ink-subtle">
            {{ t('aiCopilot.trace.stepsTitle') }}
          </p>
          <ol class="flex flex-wrap items-center gap-1.5 text-xs text-ink-muted">
            <li
              v-for="(step, idx) in trace"
              :key="`${idx}-${step}`"
              class="inline-flex items-center gap-1.5"
            >
              <span class="rounded border border-border bg-surface px-2 py-0.5 font-mono text-[11px] text-ink">
                {{ idx + 1 }}. {{ step }}
              </span>
              <span
                v-if="idx < trace.length - 1"
                class="text-ink-subtle"
              >&rarr;</span>
            </li>
          </ol>
        </div>

        <div
          v-if="sql"
          class="space-y-1.5"
        >
          <div class="flex items-center justify-between gap-2">
            <p class="text-[11px] font-semibold uppercase tracking-wide text-ink-subtle">
              {{ t('aiCopilot.trace.sqlTitle') }}
            </p>
            <button
              type="button"
              class="inline-flex items-center gap-1 rounded border border-border bg-surface px-2 py-0.5 text-[11px] font-medium text-ink-muted transition-colors hover:text-ink"
              @click="copySql"
            >
              <Check
                v-if="copied"
                class="h-3 w-3 text-success-ink"
              />
              <Copy
                v-else
                class="h-3 w-3"
              />
              <span>{{ copied ? t('aiCopilot.trace.copiedSql') : t('aiCopilot.trace.copySql') }}</span>
            </button>
          </div>
          <pre class="overflow-x-auto rounded-md border border-border bg-surface p-2.5 font-mono text-xs leading-relaxed text-ink"><code>{{ sql }}</code></pre>
        </div>
      </div>
    </Transition>
  </div>
</template>

<style scoped>
.trace-fade-enter-active,
.trace-fade-leave-active {
  transition: opacity 180ms cubic-bezier(0.22, 1, 0.36, 1), transform 180ms cubic-bezier(0.22, 1, 0.36, 1);
}
.trace-fade-enter-from,
.trace-fade-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}
</style>
