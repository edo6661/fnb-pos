<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { useMutation } from '@tanstack/vue-query'
import { Bot, Loader2, RotateCcw, Send, Sparkles } from '@lucide/vue'
import { Button, InlineAlert, StatusBadge } from '@/components/ui'
import { useAuthStore } from '@/stores/authStore'
import { getApiErrorMessage } from '@/lib/errorMapper'
import { aiCopilotApi } from '../api/aiCopilotApi'
import CopilotMessageBubble from '../components/CopilotMessageBubble.vue'
import type { AiChatHistoryItem, CopilotMessage } from '../types/aiCopilot.types'

const { t, locale } = useI18n()
const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const messages = ref<CopilotMessage[]>([])
const promptInput = ref('')
const threadContainer = ref<HTMLElement | null>(null)
const textareaRef = ref<HTMLTextAreaElement | null>(null)
const messageSeq = ref(0)

const activeScopeLabel = computed(() => {
  if (authStore.activeBranchId === 'ALL') {
    return t('aiCopilot.scopeAll')
  }
  const branchName = authStore.activeBranch?.name ?? authStore.activeBranchId
  return t('aiCopilot.scopeBranch', { branch: branchName })
})

// follows the latest answer, so it disappears by itself once the main AI is back
const isBackupMode = computed(
  () => messages.value.findLast((m) => m.role === 'assistant')?.backup === true,
)

const quickPrompts = computed(() => [
  t('aiCopilot.quickPrompts[0]'),
  t('aiCopilot.quickPrompts[1]'),
  t('aiCopilot.quickPrompts[2]'),
  t('aiCopilot.quickPrompts[3]'),
])

function nextId(prefix: string): string {
  messageSeq.value += 1
  return `${prefix}-${Date.now()}-${messageSeq.value}`
}

async function scrollToBottom(): Promise<void> {
  await nextTick()
  if (threadContainer.value) {
    threadContainer.value.scrollTop = threadContainer.value.scrollHeight
  }
}

const chatMutation = useMutation({
  mutationFn: async (payload: { prompt: string; history: AiChatHistoryItem[] }) => {
    const lang = locale.value === 'en' ? 'en' : 'id'
    return aiCopilotApi.chat({
      prompt: payload.prompt,
      language: lang,
      history: payload.history,
    })
  },
  onSuccess: (response) => {
    messages.value.push({
      id: nextId('ai'),
      role: 'assistant',
      content: response.answer,
      createdAt: new Date().toISOString(),
      trace: response.trace,
      sql: response.sql,
      chart: response.chart,
      actionCard: response.actionCard,
      fallback: response.fallback,
      backup: response.backup,
    })
    void scrollToBottom()
  },
  onError: (err) => {
    messages.value.push({
      id: nextId('ai-err'),
      role: 'assistant',
      content: '',
      createdAt: new Date().toISOString(),
      fallback: true,
      errorMessage: getApiErrorMessage(err),
    })
    void scrollToBottom()
  },
})

function autoResizeTextarea(): void {
  const el = textareaRef.value
  if (!el) return
  el.style.height = 'auto'
  el.style.height = `${Math.min(el.scrollHeight, 128)}px`
}

function sendPrompt(rawPrompt?: string): void {
  const text = (rawPrompt ?? promptInput.value).trim()
  if (!text || chatMutation.isPending.value) return

  if (!rawPrompt) {
    promptInput.value = ''
    void nextTick(() => {
      if (textareaRef.value) {
        textareaRef.value.style.height = 'auto'
      }
    })
  }

  const history: AiChatHistoryItem[] = messages.value
    .filter((m) => m.content.trim().length > 0)
    .slice(-6)
    .map((m) => ({ role: m.role, content: m.content.trim() }))

  messages.value.push({
    id: nextId('user'),
    role: 'user',
    content: text,
    createdAt: new Date().toISOString(),
  })
  void scrollToBottom()
  chatMutation.mutate({ prompt: text, history })
}

function handleKeydown(event: KeyboardEvent): void {
  if (event.key === 'Enter' && !event.shiftKey) {
    event.preventDefault()
    sendPrompt()
  }
}

function clearChat(): void {
  if (chatMutation.isPending.value) return
  messages.value = []
}

function handleActionApplied(payload: {
  messageId: string
  resultMessage: string
  referenceId: string | null
}): void {
  const target = messages.value.find((m) => m.id === payload.messageId)
  if (!target) return
  target.actionApplied = true
  target.actionResultMessage = payload.resultMessage
  target.actionReferenceId = payload.referenceId
}

function consumeDeepLinkPrompt(): void {
  const queryPrompt = route.query.prompt
  if (typeof queryPrompt === 'string' && queryPrompt.trim().length > 0) {
    const cleanPrompt = queryPrompt.trim()
    void router.replace({ query: {} })
    sendPrompt(cleanPrompt)
  }
}

onMounted(() => {
  consumeDeepLinkPrompt()
})

watch(
  () => route.query.prompt,
  () => {
    consumeDeepLinkPrompt()
  },
)
</script>

<template>
  <div class="mx-auto flex h-[calc(100dvh-6.25rem)] min-h-[560px] max-w-5xl flex-col gap-2.5">
    <header class="flex items-center justify-between gap-3 rounded-xl border border-border bg-surface px-3.5 py-2.5">
      <div class="flex min-w-0 items-center gap-2.5">
        <div class="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-accent-soft text-accent">
          <Bot class="h-4 w-4" />
        </div>
        <div class="min-w-0">
          <div class="flex flex-wrap items-center gap-2">
            <h1 class="text-base font-bold tracking-tight text-ink">
              {{ t('aiCopilot.title') }}
            </h1>
            <StatusBadge tone="neutral">
              {{ activeScopeLabel }}
            </StatusBadge>
          </div>
          <p class="hidden truncate text-xs text-ink-muted sm:block">
            {{ t('aiCopilot.subtitle') }}
          </p>
        </div>
      </div>

      <Button
        v-if="messages.length > 0"
        variant="outline"
        size="sm"
        class="shrink-0"
        :disabled="chatMutation.isPending.value"
        @click="clearChat"
      >
        <RotateCcw class="h-3.5 w-3.5" />
        <span>{{ t('aiCopilot.clearChat') }}</span>
      </Button>
    </header>

    <InlineAlert
      v-if="isBackupMode"
      variant="warning"
      :title="t('aiCopilot.backup.title')"
      :message="t('aiCopilot.backup.message')"
    />

    <section
      ref="threadContainer"
      class="min-h-[260px] flex-1 space-y-4 overflow-y-auto rounded-xl border border-border bg-surface-muted/25 p-4"
    >
      <div
        v-if="messages.length === 0"
        class="mx-auto flex max-w-xl flex-col items-center justify-center py-12 text-center"
      >
        <div class="mb-3 flex h-12 w-12 items-center justify-center rounded-xl border border-border bg-surface text-accent">
          <Sparkles class="h-6 w-6" />
        </div>
        <h2 class="text-base font-semibold text-ink">
          {{ t('aiCopilot.empty.title') }}
        </h2>
        <p class="mt-1.5 text-xs leading-relaxed text-ink-muted">
          {{ t('aiCopilot.empty.description') }}
        </p>
      </div>

      <CopilotMessageBubble
        v-for="msg in messages"
        :key="msg.id"
        :message="msg"
        @action-applied="handleActionApplied"
      />

      <div
        v-if="chatMutation.isPending.value"
        class="flex justify-start"
      >
        <div class="inline-flex items-center gap-2 rounded-2xl rounded-bl-sm border border-border bg-surface px-4 py-2.5 text-xs text-ink-muted">
          <Loader2 class="h-3.5 w-3.5 animate-spin text-accent" />
          <span>{{ t('aiCopilot.thinking') }}</span>
        </div>
      </div>
    </section>

    <footer class="space-y-2 rounded-xl border border-border bg-surface p-2.5">
      <div
        :class="
          messages.length > 0
            ? 'flex items-center gap-1.5 overflow-x-auto pb-0.5'
            : 'space-y-1.5'
        "
      >
        <p
          v-if="messages.length === 0"
          class="text-[11px] font-semibold uppercase tracking-wide text-ink-subtle"
        >
          {{ t('aiCopilot.quickPromptsLabel') }}
        </p>
        <div
          :class="
            messages.length > 0
              ? 'flex items-center gap-1.5 *:shrink-0 *:whitespace-nowrap'
              : 'flex flex-wrap gap-1.5'
          "
        >
          <button
            v-for="(chip, idx) in quickPrompts"
            :key="idx"
            type="button"
            :disabled="chatMutation.isPending.value"
            class="min-h-[30px] rounded-full border border-border bg-surface-muted/60 px-2.5 py-1 text-left text-xs font-medium text-ink transition-colors hover:border-border-strong hover:bg-surface-muted disabled:cursor-not-allowed disabled:opacity-50"
            @click="sendPrompt(chip)"
          >
            {{ chip }}
          </button>
        </div>
      </div>

      <div class="flex items-end gap-2">
        <textarea
          ref="textareaRef"
          v-model="promptInput"
          rows="1"
          :disabled="chatMutation.isPending.value"
          :placeholder="t('aiCopilot.placeholder')"
          class="min-h-[40px] max-h-32 flex-1 resize-none overflow-y-auto rounded-lg border border-border-strong bg-surface px-3 py-2 text-sm leading-5 text-ink placeholder:text-ink-subtle focus:border-accent focus:outline-none disabled:opacity-60"
          @input="autoResizeTextarea"
          @keydown="handleKeydown"
        />
        <Button
          variant="primary"
          size="md"
          class="min-h-[40px] shrink-0"
          :disabled="!promptInput.trim() || chatMutation.isPending.value"
          @click="sendPrompt()"
        >
          <Loader2
            v-if="chatMutation.isPending.value"
            class="h-4 w-4 animate-spin"
          />
          <Send
            v-else
            class="h-4 w-4"
          />
          <span>{{ t('aiCopilot.send') }}</span>
        </Button>
      </div>

      <p class="text-[11px] leading-none text-ink-subtle">
        {{ t('aiCopilot.inputHint') }}
      </p>
    </footer>
  </div>
</template>
