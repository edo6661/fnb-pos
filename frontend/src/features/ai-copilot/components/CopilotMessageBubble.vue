<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { AlertTriangle, Bot, User } from '@lucide/vue'
import { InlineAlert, StatusBadge } from '@/components/ui'
import AgentTraceAccordion from './AgentTraceAccordion.vue'
import CopilotInlineChart from './CopilotInlineChart.vue'
import CopilotActionCard from './CopilotActionCard.vue'
import type { CopilotMessage } from '../types/aiCopilot.types'

const props = defineProps<{
  message: CopilotMessage
}>()

const emit = defineEmits<{
  actionApplied: [payload: { messageId: string; resultMessage: string; referenceId: string | null }]
}>()

const { t } = useI18n()

const isSqlRetryFallback = computed(() =>
  Boolean(props.message.trace?.some((step) => step.toLowerCase().includes('max retries'))),
)

const fallbackBadgeLabel = computed(() =>
  isSqlRetryFallback.value ? t('aiCopilot.fallback.sqlRetryBadge') : t('aiCopilot.fallback.badge'),
)

const fallbackHintLabel = computed(() =>
  isSqlRetryFallback.value ? t('aiCopilot.fallback.sqlRetryHint') : t('aiCopilot.fallback.hint'),
)

function normalizeIdrCommas(text: string): string {
  return text.replace(/(?:Rp\s+)?(\d{1,3}(?:,\d{3})+)/g, (_match, num: string) => {
    return num.replace(/,/g, '.')
  })
}

const formattedSegments = computed(() => {
  const raw = normalizeIdrCommas(props.message.content ?? '')
  const parts = raw.split(/(\*\*[^*]+\*\*)/g)
  return parts
    .filter((part) => part.length > 0)
    .map((part) => {
      if (part.startsWith('**') && part.endsWith('**') && part.length > 4) {
        return { text: part.slice(2, -2), bold: true }
      }
      return { text: part, bold: false }
    })
})

function onActionApplied(payload: { message: string; referenceId: string | null }): void {
  emit('actionApplied', {
    messageId: props.message.id,
    resultMessage: payload.message,
    referenceId: payload.referenceId,
  })
}
</script>

<template>
  <div
    :class="[
      'flex w-full',
      message.role === 'user' ? 'justify-end' : 'justify-start',
    ]"
  >
    <div
      v-if="message.role === 'user'"
      class="max-w-[85%] rounded-2xl rounded-br-sm bg-primary px-4 py-2.5 text-sm text-primary-fg sm:max-w-[75%]"
    >
      <div class="mb-1 flex items-center justify-end gap-1.5 text-[11px] opacity-75">
        <span>{{ t('aiCopilot.youLabel') }}</span>
        <User class="h-3 w-3" />
      </div>
      <p class="whitespace-pre-wrap leading-relaxed">
        {{ message.content }}
      </p>
    </div>

    <div
      v-else
      class="w-full max-w-[92%] rounded-2xl rounded-bl-sm border border-border bg-surface p-4 sm:max-w-[85%]"
    >
      <div class="mb-2 flex flex-wrap items-center justify-between gap-2">
        <div class="flex items-center gap-2">
          <div class="flex h-6 w-6 items-center justify-center rounded-md bg-accent-soft text-accent">
            <Bot class="h-3.5 w-3.5" />
          </div>
          <span class="text-xs font-semibold text-ink">
            {{ t('aiCopilot.assistantLabel') }}
          </span>
        </div>

        <StatusBadge
          v-if="message.fallback"
          tone="warning"
        >
          <AlertTriangle class="h-3 w-3" />
          <span>{{ fallbackBadgeLabel }}</span>
        </StatusBadge>
        <StatusBadge
          v-else-if="message.backup"
          tone="warning"
        >
          {{ t('aiCopilot.backup.badge') }}
        </StatusBadge>
      </div>

      <InlineAlert
        v-if="message.errorMessage"
        variant="danger"
        class="mb-2"
        :message="message.errorMessage"
      />

      <p
        v-if="message.content"
        class="whitespace-pre-wrap text-sm leading-relaxed text-ink"
      >
        <template
          v-for="(seg, idx) in formattedSegments"
          :key="idx"
        >
          <strong
            v-if="seg.bold"
            class="font-semibold text-ink"
          >{{ seg.text }}</strong>
          <span v-else>{{ seg.text }}</span>
        </template>
      </p>

      <InlineAlert
        v-if="message.fallback"
        variant="warning"
        class="mt-3"
        :message="fallbackHintLabel"
      />

      <CopilotInlineChart
        v-if="message.chart"
        :chart="message.chart"
      />

      <CopilotActionCard
        v-if="message.actionCard"
        :action-card="message.actionCard"
        :applied="message.actionApplied"
        :result-message="message.actionResultMessage"
        :reference-id="message.actionReferenceId"
        @applied="onActionApplied"
      />

      <AgentTraceAccordion
        v-if="(message.trace && message.trace.length > 0) || message.sql"
        :trace="message.trace ?? []"
        :sql="message.sql ?? null"
      />
    </div>
  </div>
</template>
