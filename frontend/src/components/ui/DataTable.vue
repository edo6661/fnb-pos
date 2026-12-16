<script setup lang="ts" generic="T extends Record<string, unknown>">
import { useI18n } from 'vue-i18n'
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
}

const props = withDefaults(defineProps<Props>(), {
  loading: false,
})

const { t } = useI18n()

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
            v-for="(row, rowIndex) in rows"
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
  </div>
</template>
