<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { Button, Dialog, StatusBadge } from '@/components/ui'
import { formatWIB } from '@/lib/formatWIB'
import { formatJsonPretty } from '@/lib/formatJson'
import type { AuditEventType, AuditLogItem } from '../types/audit.types'

interface Props {
  open: boolean
  log: AuditLogItem | null
}

const props = defineProps<Props>()

const emit = defineEmits<{
  'update:open': [value: boolean]
}>()

const { t } = useI18n()

function eventVariant(type: AuditEventType): 'danger' | 'warning' | 'neutral' {
  switch (type) {
    case 'VOID_TRANSACTION':
      return 'danger'
    case 'LARGE_DISCOUNT':
    case 'SHIFT_VARIANCE':
    case 'STOCK_OPNAME':
      return 'warning'
    default:
      return 'neutral'
  }
}

const formattedBefore = computed(() => formatJsonPretty(props.log?.beforeState))
const formattedAfter = computed(() => formatJsonPretty(props.log?.afterState))
</script>

<template>
  <Dialog
    :open="open"
    :title="t('audit.drawer.title')"
    :description="log ? formatWIB(log.createdAt, 'datetime') : undefined"
    max-width-class="max-w-3xl"
    @update:open="emit('update:open', $event)"
  >
    <div
      v-if="log"
      class="space-y-4"
    >
      <!-- Metadata Grid -->
      <div class="grid grid-cols-1 gap-3 rounded-xl border border-border bg-surface-muted p-4 text-xs sm:grid-cols-2">
        <div>
          <span class="block text-ink-muted">{{ t('audit.table.eventType') }}</span>
          <div class="mt-1">
            <StatusBadge
              :variant="eventVariant(log.eventType)"
              :label="t(`audit.eventTypes.${log.eventType}`)"
            />
          </div>
        </div>

        <div>
          <span class="block text-ink-muted">{{ t('audit.table.branch') }}</span>
          <span class="mt-1 block font-medium text-ink">{{ log.branchName }}</span>
        </div>

        <div>
          <span class="block text-ink-muted">{{ t('audit.table.actor') }}</span>
          <span class="mt-1 block font-medium text-ink">{{ log.actorName }}</span>
        </div>

        <div>
          <span class="block text-ink-muted">{{ t('audit.table.approver') }}</span>
          <span class="mt-1 block font-medium text-ink">{{ log.approverName || '—' }}</span>
        </div>

        <div>
          <span class="block text-ink-muted">{{ t('audit.table.reference') }}</span>
          <span class="mt-1 block font-mono text-ink">{{ log.referenceId || '—' }}</span>
        </div>

        <div>
          <span class="block text-ink-muted">{{ t('audit.table.reason') }}</span>
          <span class="mt-1 block text-ink">{{ log.reason || '—' }}</span>
        </div>
      </div>

      <!-- Before / After JSON Diff -->
      <div class="grid grid-cols-1 gap-3 md:grid-cols-2">
        <div class="flex flex-col rounded-xl border border-border bg-surface">
          <div class="border-b border-border bg-surface-muted px-3 py-2 text-xs font-semibold uppercase tracking-wide text-ink-muted">
            {{ t('audit.drawer.beforeState') }}
          </div>
          <pre class="max-h-72 overflow-auto p-3 font-mono text-xs leading-relaxed text-ink">{{ formattedBefore }}</pre>
        </div>

        <div class="flex flex-col rounded-xl border border-border bg-surface">
          <div class="border-b border-border bg-surface-muted px-3 py-2 text-xs font-semibold uppercase tracking-wide text-ink-muted">
            {{ t('audit.drawer.afterState') }}
          </div>
          <pre class="max-h-72 overflow-auto p-3 font-mono text-xs leading-relaxed text-ink">{{ formattedAfter }}</pre>
        </div>
      </div>
    </div>

    <template #footer>
      <Button
        variant="primary"
        @click="emit('update:open', false)"
      >
        {{ t('actions.close') }}
      </Button>
    </template>
  </Dialog>
</template>
