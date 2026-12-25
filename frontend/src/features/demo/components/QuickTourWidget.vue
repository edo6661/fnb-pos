<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import {
  ArrowRight,
  CheckCircle2,
  ChevronDown,
  Circle,
  Sparkles,
  X,
} from '@lucide/vue'
import { useAuthStore } from '@/stores/authStore'

const STORAGE_DONE_KEY = 'kopinusa:quick-tour-done'

interface Props {
  open: boolean
  avoidBottomBar?: boolean
}

defineProps<Props>()

const emit = defineEmits<{
  'update:open': [value: boolean]
  dismiss: []
  switchRole: [route: string]
}>()

const { t } = useI18n()
const router = useRouter()
const authStore = useAuthStore()

const completedSteps = ref<string[]>(loadCompleted())

function loadCompleted(): string[] {
  if (typeof window === 'undefined') return []
  try {
    const raw = localStorage.getItem(STORAGE_DONE_KEY)
    return raw ? (JSON.parse(raw) as string[]) : []
  } catch {
    return []
  }
}

function toggleStepDone(id: string): void {
  const exists = completedSteps.value.includes(id)
  const next = exists
    ? completedSteps.value.filter((item) => item !== id)
    : [...completedSteps.value, id]
  completedSteps.value = next
  if (typeof window !== 'undefined') {
    localStorage.setItem(STORAGE_DONE_KEY, JSON.stringify(next))
  }
}

interface TourStep {
  id: string
  titleKey: string
  descKey: string
  route: string
  ownerOnly: boolean
}

const steps: TourStep[] = [
  {
    id: 'dinein-qris',
    titleKey: 'demo.tour.steps.dineInQris.title',
    descKey: 'demo.tour.steps.dineInQris.desc',
    route: '/pos',
    ownerOnly: false,
  },
  {
    id: 'void-pin',
    titleKey: 'demo.tour.steps.voidPin.title',
    descKey: 'demo.tour.steps.voidPin.desc',
    route: '/transactions',
    ownerOnly: false,
  },
  {
    id: 'ai-anomaly',
    titleKey: 'demo.tour.steps.aiAnomaly.title',
    descKey: 'demo.tour.steps.aiAnomaly.desc',
    route: '/dashboard',
    ownerOnly: true,
  },
  {
    id: 'webhook-logs',
    titleKey: 'demo.tour.steps.webhookLogs.title',
    descKey: 'demo.tour.steps.webhookLogs.desc',
    route: '/webhooks',
    ownerOnly: true,
  },
]

const completedCount = computed(() => completedSteps.value.length)

async function goToStep(step: TourStep): Promise<void> {
  if (!completedSteps.value.includes(step.id)) {
    toggleStepDone(step.id)
  }
  if (step.ownerOnly && !authStore.isOwner) {
    // /login sends signed-in users back home, so the shell has to log out first
    emit('switchRole', step.route)
    return
  }
  await router.push(step.route)
}
</script>

<template>
  <div
    v-if="open"
    class="fixed right-4 z-40 print:hidden sm:right-6"
    :class="avoidBottomBar ? 'bottom-20 lg:bottom-6' : 'bottom-4 sm:bottom-6'"
  >
    <!-- Expanded Quick Tour Card -->
    <div class="w-[calc(100vw-2rem)] max-w-sm overflow-hidden rounded-2xl border border-border-strong bg-surface shadow-xl">
      <div class="flex items-center justify-between border-b border-border bg-surface-muted/70 px-4 py-3">
        <div class="flex items-center gap-2">
          <Sparkles class="h-4 w-4 text-accent" />
          <div>
            <p class="text-sm font-bold text-ink">
              {{ t('demo.tour.pillTitle') }}
            </p>
            <p class="text-xs text-ink-muted">
              {{ t('demo.tour.subtitle', { done: completedCount, total: 4 }) }}
            </p>
          </div>
        </div>
        <div class="flex items-center gap-1">
          <button
            type="button"
            class="flex h-11 w-11 items-center justify-center rounded-lg text-ink-muted hover:bg-surface hover:text-ink cursor-pointer"
            :aria-label="t('demo.tour.collapse')"
            @click="emit('update:open', false)"
          >
            <ChevronDown class="h-4 w-4" />
          </button>
          <button
            type="button"
            class="flex h-11 w-11 items-center justify-center rounded-lg text-ink-muted hover:bg-surface hover:text-ink cursor-pointer"
            :aria-label="t('actions.close')"
            @click="emit('update:open', false)"
          >
            <X class="h-4 w-4" />
          </button>
        </div>
      </div>

      <ul class="divide-y divide-border p-2">
        <li
          v-for="step in steps"
          :key="step.id"
          class="flex items-start gap-2.5 rounded-xl p-2.5 transition-colors hover:bg-surface-muted/60"
        >
          <button
            type="button"
            class="mt-0.5 shrink-0 text-ink-muted hover:text-accent cursor-pointer"
            :aria-label="t('demo.tour.toggleStep')"
            @click="toggleStepDone(step.id)"
          >
            <CheckCircle2
              v-if="completedSteps.includes(step.id)"
              class="h-4.5 w-4.5 text-success-ink"
            />
            <Circle
              v-else
              class="h-4.5 w-4.5"
            />
          </button>

          <button
            type="button"
            class="min-w-0 flex-1 text-left cursor-pointer"
            @click="goToStep(step)"
          >
            <div class="flex items-center justify-between gap-2">
              <span
                class="text-xs font-semibold"
                :class="completedSteps.includes(step.id) ? 'text-ink-muted line-through' : 'text-ink'"
              >
                {{ t(step.titleKey) }}
              </span>
              <ArrowRight class="h-3.5 w-3.5 shrink-0 text-accent" />
            </div>
            <p class="mt-0.5 text-[11px] leading-snug text-ink-muted">
              {{ t(step.descKey) }}
            </p>
            <p
              v-if="step.ownerOnly && !authStore.isOwner"
              class="mt-1 text-[10px] font-medium text-warning-ink"
            >
              {{ t('demo.tour.ownerHint') }}
            </p>
          </button>
        </li>
      </ul>

      <div class="flex items-center justify-end border-t border-border bg-surface-muted/40 px-3 py-2">
        <button
          type="button"
          class="min-h-9 rounded-md px-2.5 text-xs font-medium text-ink-muted hover:bg-surface hover:text-ink cursor-pointer"
          @click="emit('dismiss')"
        >
          {{ t('demo.tour.dismiss') }}
        </button>
      </div>
    </div>
  </div>
</template>
