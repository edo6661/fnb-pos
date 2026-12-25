<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { Check, Copy } from '@lucide/vue'
import { Button, Dialog, StatusBadge } from '@/components/ui'
import { formatJsonPretty } from '@/lib/formatJson'
import { formatWIB } from '@/lib/formatWIB'
import { notify } from '@/lib/notify'
import type { WebhookLogItem } from '../types/webhook.types'

interface Props {
  open: boolean
  log: WebhookLogItem | null
}

const props = defineProps<Props>()

const emit = defineEmits<{
  'update:open': [value: boolean]
}>()

const { t } = useI18n()

const formattedRequest = computed(() => formatJsonPretty(props.log?.requestPayload))
const formattedResponse = computed(() => formatJsonPretty(props.log?.responsePayload))
const copied = ref(false)
let copyResetTimer: ReturnType<typeof setTimeout> | null = null

watch(
  () => [props.open, props.log?.id],
  () => {
    copied.value = false
    if (copyResetTimer) {
      clearTimeout(copyResetTimer)
      copyResetTimer = null
    }
  },
)

async function copyKey(key: string): Promise<void> {
  try {
    if (navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(key)
    } else {
      const textarea = document.createElement('textarea')
      textarea.value = key
      textarea.setAttribute('readonly', '')
      textarea.style.position = 'fixed'
      textarea.style.opacity = '0'
      document.body.appendChild(textarea)
      textarea.select()
      document.execCommand('copy')
      document.body.removeChild(textarea)
    }
    copied.value = true
    if (copyResetTimer) clearTimeout(copyResetTimer)
    copyResetTimer = setTimeout(() => {
      copied.value = false
    }, 2000)
    notify.success(t('webhooks.drawer.copiedKey'))
  } catch {
    // ignore clipboard errors if browser blocks access
  }
}
</script>

<template>
  <Dialog
    :open="open"
    :title="t('webhooks.drawer.title')"
    :description="log ? (log.createdAtWib || formatWIB(log.createdAt, 'datetime')) : undefined"
    max-width-class="max-w-3xl"
    @update:open="emit('update:open', $event)"
  >
    <div
      v-if="log"
      class="space-y-4"
    >
      <div class="grid grid-cols-1 gap-3 rounded-xl border border-border bg-surface-muted p-4 text-xs sm:grid-cols-2">
        <div class="sm:col-span-2">
          <span class="block text-ink-muted">{{ t('webhooks.table.idempotencyKey') }}</span>
          <div class="mt-1 flex items-center gap-2">
            <code class="rounded bg-surface px-2 py-1 font-mono text-xs text-ink">
              {{ log.idempotencyKey }}
            </code>
            <button
              type="button"
              class="inline-flex h-7 items-center gap-1 rounded border border-border bg-surface px-2 text-xs text-ink-muted hover:text-ink cursor-pointer"
              @click="copyKey(log.idempotencyKey)"
            >
              <Check
                v-if="copied"
                class="h-3 w-3 text-success-ink"
              />
              <Copy
                v-else
                class="h-3 w-3"
              />
              {{ copied ? t('webhooks.drawer.copied') : t('webhooks.drawer.copy') }}
            </button>
          </div>
        </div>

        <div>
          <span class="block text-ink-muted">{{ t('webhooks.table.event') }}</span>
          <span class="mt-1 block font-mono font-medium text-ink">{{ log.eventType }}</span>
        </div>

        <div>
          <span class="block text-ink-muted">{{ t('webhooks.table.branch') }}</span>
          <span class="mt-1 block font-medium text-ink">{{ log.branchName || '—' }}</span>
        </div>

        <div>
          <span class="block text-ink-muted">{{ t('webhooks.table.signature') }}</span>
          <div class="mt-1">
            <StatusBadge
              :variant="log.signatureStatus === 'VERIFIED' ? 'success' : 'danger'"
              :label="log.signatureStatus === 'VERIFIED' ? t('status.VERIFIED') : t(`webhooks.signature.${log.signatureStatus}`)"
            />
          </div>
        </div>

        <div>
          <span class="block text-ink-muted">{{ t('webhooks.table.httpStatus') }}</span>
          <div class="mt-1">
            <StatusBadge
              :variant="log.duplicate ? 'neutral' : 'success'"
              :label="
                log.duplicate
                  ? t('webhooks.status.duplicateIgnored', { code: log.httpStatus })
                  : t('webhooks.status.processed', { code: log.httpStatus })
              "
            />
          </div>
        </div>
      </div>

      <div class="grid grid-cols-1 gap-3 md:grid-cols-2">
        <div class="flex flex-col rounded-xl border border-border bg-surface">
          <div class="border-b border-border bg-surface-muted px-3 py-2 text-xs font-semibold uppercase tracking-wide text-ink-muted">
            {{ t('webhooks.drawer.requestPayload') }}
          </div>
          <pre class="max-h-72 overflow-auto p-3 font-mono text-xs leading-relaxed text-ink">{{ formattedRequest }}</pre>
        </div>

        <div class="flex flex-col rounded-xl border border-border bg-surface">
          <div class="border-b border-border bg-surface-muted px-3 py-2 text-xs font-semibold uppercase tracking-wide text-ink-muted">
            {{ t('webhooks.drawer.responsePayload') }}
          </div>
          <pre class="max-h-72 overflow-auto p-3 font-mono text-xs leading-relaxed text-ink">{{ formattedResponse }}</pre>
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
