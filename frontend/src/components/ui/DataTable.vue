<script setup lang="ts" generic="T extends Record<string, unknown>">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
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
  maxHeightClass?: string
  syncUrlPage?: boolean
  pageQueryKey?: string
}

const props = withDefaults(defineProps<Props>(), {
  loading: false,
  pageSize: 0,
  maxHeightClass: 'max-h-[58vh]',
  syncUrlPage: true,
  pageQueryKey: 'page',
})

const { t } = useI18n()
const route = useRoute()
const router = useRouter()

function parseQueryPage(val: unknown): number {
  const raw = Array.isArray(val) ? val[0] : val
  const parsed = Number.parseInt(typeof raw === 'string' ? raw : '', 10)
  return Number.isFinite(parsed) && parsed >= 1 ? parsed : 1
}

const isUrlSyncEnabled = computed(() => props.syncUrlPage && props.pageSize > 0)

const currentPage = ref(
  props.syncUrlPage && props.pageSize > 0 ? parseQueryPage(route.query[props.pageQueryKey]) : 1,
)

const isPaginated = computed(() => props.pageSize > 0 && props.rows.length > props.pageSize)
const totalPages = computed(() =>
  props.pageSize > 0 ? Math.max(1, Math.ceil(props.rows.length / props.pageSize)) : 1,
)

function syncPageToUrl(page: number) {
  if (!isUrlSyncEnabled.value) return
  const key = props.pageQueryKey
  const nextVal = page > 1 ? String(page) : undefined
  const rawCurrent = route.query[key]
  const currentVal = Array.isArray(rawCurrent) ? rawCurrent[0] : rawCurrent
  if ((currentVal ?? undefined) === nextVal) return
  void router.replace({
    query: {
      ...route.query,
      [key]: nextVal,
    },
  })
}

function setPage(page: number) {
  const clamped = Math.max(1, Math.min(totalPages.value, page))
  currentPage.value = clamped
  syncPageToUrl(clamped)
}

watch(
  () => route.query[props.pageQueryKey],
  (raw) => {
    if (!isUrlSyncEnabled.value) return
    const parsed = parseQueryPage(raw)
    if (parsed !== currentPage.value) {
      currentPage.value = parsed
    }
  },
)

// clamp only after loading finishes so ?page=N survives initial [] -> rows hydration
watch(
  () => [props.loading, totalPages.value] as const,
  ([loading, maxPages]) => {
    if (loading || props.pageSize <= 0) return
    if (currentPage.value > maxPages) {
      setPage(maxPages)
    }
  },
  { immediate: true },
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
      :class="cn('overflow-auto', maxHeightClass)"
    >
      <table class="w-full border-collapse text-sm">
        <thead class="sticky top-0 z-10 bg-surface-muted">
          <tr class="text-xs font-semibold uppercase tracking-wide text-ink-muted">
            <th
              v-for="col in columns"
              :key="col.key"
              scope="col"
              :class="cn('border-b border-border bg-surface-muted px-4 py-3', alignClass(col.align), col.widthClass)"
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
          @click="setPage(currentPage - 1)"
        >
          <ChevronLeft class="h-4 w-4" />
          {{ t('table.prev') }}
        </Button>
        <Button
          variant="outline"
          size="sm"
          :disabled="currentPage >= totalPages"
          @click="setPage(currentPage + 1)"
        >
          {{ t('table.next') }}
          <ChevronRight class="h-4 w-4" />
        </Button>
      </div>
    </div>
  </div>
</template>
