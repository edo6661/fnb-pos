<script setup lang="ts" generic="T extends Record<string, unknown>">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { ChevronLeft, ChevronRight } from '@lucide/vue'
import Button from './Button.vue'
import EmptyState from './EmptyState.vue'
import { cn } from '@/lib/cn'

export interface DataTableColumn<Row = Record<string, unknown>> {
  key: keyof Row & string
  label: string
  align?: 'left' | 'right' | 'center'
  mono?: boolean
  widthClass?: string
}

interface Props {
  columns: DataTableColumn<T>[]
  rows: T[]
  rowKey?: (row: T, index: number) => string | number
  loading?: boolean
  emptyTitle?: string
  emptyDescription?: string
  pageSize?: number
}

const props = withDefaults(defineProps<Props>(), {
  loading: false,
  pageSize: 0,
})

const { t } = useI18n()

const currentPage = ref(1)

const isPaginated = computed(() => props.pageSize > 0 && props.rows.length > props.pageSize)
const totalPages = computed(() =>
  props.pageSize > 0 ? Math.max(1, Math.ceil(props.rows.length / props.pageSize)) : 1,
)

watch(
  () => [props.rows.length, props.pageSize],
  () => {
    currentPage.value = 1
  },
)

const visibleRows = computed(() => {
  if (props.pageSize <= 0) return props.rows
  const start = (currentPage.value - 1) * props.pageSize
  return props.rows.slice(start, start + props.pageSize)
})

const rangeStart = computed(() =>
  props.rows.length === 0 ? 0 : (currentPage.value - 1) * props.pageSize + 1,
)
const rangeEnd = computed(() =>
  props.pageSize > 0
    ? Math.min(props.rows.length, currentPage.value * props.pageSize)
    : props.rows.length,
)

function resolveRowKey(row: T, index: number): string | number {
  if (props.rowKey) return props.rowKey(row, index)
  if ('id' in row && (typeof row.id === 'string' || typeof row.id === 'number')) {
    return row.id
  }
  return index
}

function alignClass(align?: 'left' | 'right' | 'center'): string {
  if (align === 'right') return 'text-right'
  if (align === 'center') return 'text-center'
  return 'text-left'
}
</script>

<template>
  <div class="overflow-hidden rounded-xl border border-border bg-surface">
    <div
      v-if="loading"
      class="px-4 py-10 text-center text-sm text-ink-muted"
    >
      {{ t('table.loading') }}
    </div>

    <div
      v-else-if="rows.length === 0"
      class="p-4"
    >
      <EmptyState
        :title="emptyTitle || t('table.noData')"
        :description="emptyDescription"
      />
    </div>

    <div
      v-else
      class="overflow-x-auto"
    >
      <table class="w-full border-collapse text-sm">
        <thead>
          <tr class="border-b border-border bg-surface-muted text-xs font-semibold uppercase tracking-wide text-ink-muted">
            <th
              v-for="col in columns"
              :key="col.key"
              scope="col"
              :class="cn('px-4 py-3', alignClass(col.align), col.widthClass)"
            >
              {{ col.label }}
            </th>
          </tr>
        </thead>
        <tbody class="divide-y divide-border">
          <tr
            v-for="(row, rowIndex) in visibleRows"
            :key="resolveRowKey(row, rowIndex)"
            class="hover:bg-surface-muted/50"
          >
            <td
              v-for="col in columns"
              :key="col.key"
              :class="
                cn(
                  'px-4 py-3 text-ink',
                  alignClass(col.align),
                  col.mono ? 'font-mono tabular-nums' : '',
                  col.widthClass,
                )
              "
            >
              <slot
                :name="`cell-${col.key}`"
                :row="row"
                :value="row[col.key]"
              >
                {{ row[col.key] }}
              </slot>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <div
      v-if="!loading && isPaginated"
      class="flex flex-col gap-3 border-t border-border px-4 py-3 text-xs sm:flex-row sm:items-center sm:justify-between"
    >
      <span class="font-mono text-ink-muted tabular-nums">
        {{
          t('table.paginationSummary', {
            from: rangeStart,
            to: rangeEnd,
            total: rows.length,
            page: currentPage,
            totalPages,
          })
        }}
      </span>

      <div class="flex items-center gap-2">
        <Button
          variant="outline"
          size="sm"
          :disabled="currentPage <= 1"
          @click="currentPage = Math.max(1, currentPage - 1)"
        >
          <ChevronLeft class="h-4 w-4" />
          {{ t('table.prev') }}
        </Button>
        <Button
          variant="outline"
          size="sm"
          :disabled="currentPage >= totalPages"
          @click="currentPage = Math.min(totalPages, currentPage + 1)"
        >
          {{ t('table.next') }}
          <ChevronRight class="h-4 w-4" />
        </Button>
      </div>
    </div>
  </div>
</template>
