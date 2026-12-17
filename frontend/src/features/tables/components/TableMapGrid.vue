<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  ArrowRightLeft,
  CheckCircle2,
  Users,
  UtensilsCrossed,
} from '@lucide/vue'
import { Button, EmptyState, StatusBadge } from '@/components/ui'
import type { DiningTable } from '@/features/master/types/master.types'

interface Props {
  tables: DiningTable[]
  loading?: boolean
  pickerMode?: boolean
  selectedTableId?: string | null
}

const props = withDefaults(defineProps<Props>(), {
  loading: false,
  pickerMode: false,
  selectedTableId: null,
})

const emit = defineEmits<{
  selectAvailable: [table: DiningTable]
  resumeOccupied: [table: DiningTable]
  moveOccupied: [table: DiningTable]
}>()

const { t } = useI18n()

const sortedTables = computed(() =>
  props.tables
    .filter((tbl) => tbl.active)
    .slice()
    .sort((a, b) => a.code.localeCompare(b.code, undefined, { numeric: true })),
)

function handleCardClick(table: DiningTable): void {
  if (table.status === 'AVAILABLE') {
    emit('selectAvailable', table)
    return
  }
  if (!props.pickerMode) {
    emit('resumeOccupied', table)
  }
}
</script>

<template>
  <div
    v-if="loading"
    class="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-4"
  >
    <div
      v-for="n in 8"
      :key="n"
      class="h-36 animate-pulse rounded-xl border border-border bg-surface-muted"
    />
  </div>

  <EmptyState
    v-else-if="sortedTables.length === 0"
    :title="t('tables.emptyTitle')"
    :description="t('tables.emptyDesc')"
  />

  <div
    v-else
    class="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-4"
  >
    <div
      v-for="table in sortedTables"
      :key="table.id"
      class="flex flex-col justify-between rounded-xl border p-4 transition-colors"
      :class="[
        table.status === 'AVAILABLE'
          ? selectedTableId === table.id
            ? 'border-accent bg-accent-soft/60'
            : 'border-success-border bg-surface hover:border-border-strong'
          : 'border-danger-border bg-danger-bg/35',
      ]"
    >
      <div class="flex flex-col gap-1.5 sm:flex-row sm:items-start sm:justify-between">
        <div class="min-w-0">
          <span class="font-mono text-xs font-semibold uppercase tracking-wider text-ink-subtle">
            {{ table.code }}
          </span>
          <h3 class="mt-0.5 text-base font-bold text-ink">
            {{ table.name }}
          </h3>
        </div>

        <StatusBadge
          class="self-start"
          :tone="table.status === 'AVAILABLE' ? 'success' : 'danger'"
          :label="t(`status.${table.status}`)"
        />
      </div>

      <div class="mt-3 flex items-center gap-1.5 text-xs text-ink-muted">
        <Users class="h-3.5 w-3.5 shrink-0" />
        <span class="tabular-nums">{{ t('tables.capacity', { count: table.capacity }) }}</span>
      </div>

      <div class="mt-4 flex flex-wrap items-center gap-2">
        <Button
          v-if="table.status === 'AVAILABLE'"
          variant="outline"
          size="sm"
          class="w-full"
          @click="handleCardClick(table)"
        >
          <CheckCircle2 class="h-3.5 w-3.5 text-success-ink" />
          {{ t('tables.newDineIn') }}
        </Button>

        <template v-else-if="!pickerMode">
          <Button
            variant="primary"
            size="sm"
            class="flex-1"
            @click="emit('resumeOccupied', table)"
          >
            <UtensilsCrossed class="h-3.5 w-3.5" />
            {{ t('tables.resumeOrder') }}
          </Button>
          <Button
            variant="outline"
            size="sm"
            :title="t('tables.moveTable')"
            :aria-label="t('tables.moveTable')"
            @click="emit('moveOccupied', table)"
          >
            <ArrowRightLeft class="h-3.5 w-3.5" />
          </Button>
        </template>
      </div>
    </div>
  </div>
</template>
