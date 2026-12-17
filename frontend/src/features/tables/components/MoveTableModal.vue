<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useMutation, useQueryClient } from '@tanstack/vue-query'
import { ArrowRightLeft, Users } from '@lucide/vue'
import { Button, Dialog, EmptyState, InlineAlert } from '@/components/ui'
import { getApiErrorMessage } from '@/lib/errorMapper'
import { notify } from '@/lib/notify'
import type { DiningTable } from '@/features/master/types/master.types'
import { posApi } from '@/features/pos/api/posApi'

interface Props {
  open: boolean
  sourceTable: DiningTable | null
  availableTables: DiningTable[]
}

const props = defineProps<Props>()

const emit = defineEmits<{
  'update:open': [value: boolean]
  moved: [targetTable: DiningTable]
}>()

const { t } = useI18n()
const queryClient = useQueryClient()

const selectedTargetId = ref<string>('')
const errorMessage = ref('')

watch(
  () => props.open,
  (isOpen) => {
    if (isOpen) {
      selectedTargetId.value = props.availableTables[0]?.id ?? ''
      errorMessage.value = ''
    }
  },
)

const selectedTarget = computed(() =>
  props.availableTables.find((tbl) => tbl.id === selectedTargetId.value) ?? null,
)

const moveMutation = useMutation({
  mutationFn: async () => {
    if (!props.sourceTable?.activeOrderId || !selectedTargetId.value) {
      throw new Error('Missing order or target table')
    }
    return posApi.moveTable(props.sourceTable.activeOrderId, selectedTargetId.value)
  },
  onSuccess: async () => {
    const targetTable = selectedTarget.value
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['tables'] }),
      queryClient.invalidateQueries({ queryKey: ['pos-orders'] }),
    ])
    if (targetTable) {
      notify.success(t('tables.moveModal.success', { targetName: targetTable.name }))
      emit('moved', targetTable)
    }
    emit('update:open', false)
  },
  onError: (err) => {
    errorMessage.value = getApiErrorMessage(err)
  },
})
</script>

<template>
  <Dialog
    :open="open"
    :title="t('tables.moveModal.title')"
    :description="
      sourceTable
        ? t('tables.moveModal.description', {
          fromName: sourceTable.name,
          fromCode: sourceTable.code,
        })
        : undefined
    "
    max-width-class="max-w-md"
    @update:open="emit('update:open', $event)"
  >
    <div class="space-y-4">
      <InlineAlert
        v-if="errorMessage"
        variant="danger"
        :message="errorMessage"
      />

      <EmptyState
        v-if="availableTables.length === 0"
        :title="t('tables.moveModal.noAvailable')"
      />

      <div
        v-else
        class="space-y-2"
      >
        <p class="text-xs font-medium text-ink-muted">
          {{ t('tables.moveModal.targetLabel') }}
        </p>
        <div class="grid max-h-60 grid-cols-2 gap-2 overflow-y-auto pr-1">
          <button
            v-for="tbl in availableTables"
            :key="tbl.id"
            type="button"
            class="motion-press flex min-h-14 flex-col items-start justify-center rounded-xl border px-3 py-2 text-left transition-colors cursor-pointer"
            :class="
              selectedTargetId === tbl.id
                ? 'border-accent bg-accent-soft text-accent'
                : 'border-border bg-surface text-ink hover:border-border-strong'
            "
            @click="selectedTargetId = tbl.id"
          >
            <span class="font-mono text-[11px] opacity-80">{{ tbl.code }}</span>
            <span class="text-sm font-bold">{{ tbl.name }}</span>
            <span class="mt-0.5 inline-flex items-center gap-1 text-[11px] opacity-80">
              <Users class="h-3 w-3" />
              {{ t('tables.capacity', { count: tbl.capacity }) }}
            </span>
          </button>
        </div>
      </div>

      <div class="flex items-center justify-end gap-2 pt-2">
        <Button
          variant="ghost"
          @click="emit('update:open', false)"
        >
          {{ t('actions.cancel') }}
        </Button>
        <Button
          variant="primary"
          :disabled="!selectedTargetId || availableTables.length === 0"
          :loading="moveMutation.isPending.value"
          @click="moveMutation.mutate()"
        >
          <ArrowRightLeft class="h-4 w-4" />
          {{
            moveMutation.isPending.value
              ? t('tables.moveModal.moving')
              : t('tables.moveModal.confirm')
          }}
        </Button>
      </div>
    </div>
  </Dialog>
</template>
