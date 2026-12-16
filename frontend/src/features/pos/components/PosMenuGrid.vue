<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  Coffee,
  Cookie,
  CupSoda,
  LayoutGrid,
  Search,
  SlidersHorizontal,
  UtensilsCrossed,
  X,
} from '@lucide/vue'
import { EmptyState, StatusBadge } from '@/components/ui'
import { formatIDR } from '@/lib/formatIDR'
import type { Category, MenuItem } from '@/features/master/types/master.types'

interface Props {
  categories: Category[]
  menus: MenuItem[]
  loading?: boolean
}

const props = withDefaults(defineProps<Props>(), {
  loading: false,
})

const emit = defineEmits<{
  select: [item: MenuItem]
}>()

const { t } = useI18n()
const selectedCategoryId = ref<string>('ALL')
const searchQuery = ref('')

const activeCategories = computed(() =>
  props.categories
    .filter((c) => c.active)
    .slice()
    .sort((a, b) => a.sortOrder - b.sortOrder),
)

const filteredMenus = computed(() => {
  const q = searchQuery.value.trim().toLowerCase()
  return props.menus.filter((item) => {
    if (!item.active) return false
    if (selectedCategoryId.value !== 'ALL' && item.categoryId !== selectedCategoryId.value) {
      return false
    }
    if (!q) return true
    return (
      item.name.toLowerCase().includes(q) ||
      item.sku.toLowerCase().includes(q)
    )
  })
})

function categoryIcon(slug: string) {
  const s = slug.toLowerCase()
  if (s.includes('coffee') || s.includes('kopi') || s.includes('espresso')) return Coffee
  if (s.includes('non') || s.includes('tea') || s.includes('drink') || s.includes('minum')) return CupSoda
  if (s.includes('pastry') || s.includes('snack') || s.includes('cake')) return Cookie
  return UtensilsCrossed
}
</script>

<template>
  <div class="flex flex-col gap-4">
    <!-- Search + Category Filter Strip -->
    <div class="flex flex-col gap-3">
      <div class="relative">
        <Search
          class="pointer-events-none absolute top-1/2 left-3.5 h-4 w-4 -translate-y-1/2 text-ink-subtle"
        />
        <input
          v-model="searchQuery"
          type="text"
          :placeholder="t('pos.searchPlaceholder')"
          class="min-h-11 w-full rounded-xl border border-border-strong bg-surface pr-10 pl-10 text-sm text-ink placeholder:text-ink-subtle focus:border-accent focus:outline-none"
        >
        <button
          v-if="searchQuery"
          type="button"
          class="absolute top-1/2 right-2 flex h-8 w-8 -translate-y-1/2 items-center justify-center rounded-lg text-ink-muted hover:bg-surface-muted hover:text-ink cursor-pointer"
          :aria-label="t('actions.clear')"
          @click="searchQuery = ''"
        >
          <X class="h-4 w-4" />
        </button>
      </div>

      <div
        class="flex items-center gap-2 overflow-x-auto pb-1"
        role="tablist"
        :aria-label="t('pos.allCategories')"
      >
        <button
          type="button"
          role="tab"
          :aria-selected="selectedCategoryId === 'ALL'"
          class="motion-press inline-flex min-h-11 shrink-0 items-center gap-2 rounded-xl border px-3.5 text-sm font-medium transition-colors cursor-pointer"
          :class="
            selectedCategoryId === 'ALL'
              ? 'border-accent bg-accent-soft text-accent'
              : 'border-border bg-surface text-ink-muted hover:border-border-strong hover:text-ink'
          "
          @click="selectedCategoryId = 'ALL'"
        >
          <LayoutGrid class="h-4 w-4" />
          {{ t('pos.allCategories') }}
        </button>

        <button
          v-for="cat in activeCategories"
          :key="cat.id"
          type="button"
          role="tab"
          :aria-selected="selectedCategoryId === cat.id"
          class="motion-press inline-flex min-h-11 shrink-0 items-center gap-2 rounded-xl border px-3.5 text-sm font-medium transition-colors cursor-pointer"
          :class="
            selectedCategoryId === cat.id
              ? 'border-accent bg-accent-soft text-accent'
              : 'border-border bg-surface text-ink-muted hover:border-border-strong hover:text-ink'
          "
          @click="selectedCategoryId = cat.id"
        >
          <component
            :is="categoryIcon(cat.slug)"
            class="h-4 w-4"
          />
          {{ cat.name }}
        </button>
      </div>
    </div>

    <!-- Loading Skeleton -->
    <div
      v-if="loading"
      class="grid grid-cols-2 gap-3 sm:grid-cols-3 xl:grid-cols-4"
    >
      <div
        v-for="n in 8"
        :key="n"
        class="h-56 animate-pulse rounded-xl border border-border bg-surface-muted"
      />
    </div>

    <!-- Empty State -->
    <EmptyState
      v-else-if="filteredMenus.length === 0"
      :title="t('pos.emptyMenuTitle')"
      :description="t('pos.emptyMenuDesc')"
    />

    <!-- Menu Grid -->
    <div
      v-else
      class="grid grid-cols-2 gap-3 sm:grid-cols-3 xl:grid-cols-4"
    >
      <button
        v-for="item in filteredMenus"
        :key="item.id"
        type="button"
        :disabled="item.stockQty <= 0"
        class="group relative flex min-h-44 flex-col overflow-hidden rounded-xl border bg-surface text-left transition-colors focus-visible:outline-2 focus-visible:outline-accent"
        :class="
          item.stockQty <= 0
            ? 'cursor-not-allowed border-border opacity-70'
            : 'cursor-pointer border-border hover:border-border-strong active:scale-[0.98]'
        "
        @click="emit('select', item)"
      >
        <!-- Image Frame -->
        <div class="relative aspect-[4/3] w-full overflow-hidden bg-surface-muted">
          <img
            v-if="item.imagePath"
            :src="item.imagePath"
            :alt="item.name"
            loading="lazy"
            class="h-full w-full object-cover transition-transform duration-200 ease-out"
            :class="
              item.stockQty <= 0
                ? 'grayscale opacity-60'
                : 'group-hover:scale-[1.02]'
            "
          >
          <div
            v-else
            class="flex h-full w-full items-center justify-center text-ink-subtle"
          >
            <Coffee class="h-8 w-8 opacity-50" />
          </div>

          <!-- Top Badges -->
          <div class="absolute top-2 left-2 right-2 flex items-start justify-between gap-1.5">
            <StatusBadge
              v-if="item.stockQty <= 0"
              tone="danger"
              :label="t('pos.outOfStock')"
            />
            <StatusBadge
              v-else-if="item.stockQty <= item.lowStockThreshold"
              tone="warning"
              :label="t('pos.stockLeft', { qty: item.stockQty })"
            />
            <span v-else />

            <span
              v-if="item.promoDiscountPercent > 0"
              class="rounded-md border border-accent bg-accent px-1.5 py-0.5 font-mono text-[11px] font-semibold text-accent-fg tabular-nums"
            >
              {{ t('pos.promoBadge', { percent: item.promoDiscountPercent }) }}
            </span>
          </div>
        </div>

        <!-- Card Body -->
        <div class="flex flex-1 flex-col justify-between gap-2 p-3">
          <div>
            <div class="flex items-center justify-between gap-1">
              <span class="font-mono text-[11px] uppercase tracking-wider text-ink-subtle">
                {{ item.sku }}
              </span>
              <span
                v-if="item.modifierGroups && item.modifierGroups.length > 0"
                class="inline-flex items-center gap-1 text-[11px] font-medium text-ink-muted"
                :title="t('pos.hasModifiers')"
              >
                <SlidersHorizontal class="h-3 w-3" />
              </span>
            </div>
            <h3 class="mt-0.5 line-clamp-2 text-sm font-semibold leading-snug text-ink">
              {{ item.name }}
            </h3>
          </div>

          <div class="flex items-baseline justify-between gap-2 pt-1">
            <span class="font-mono text-sm font-bold text-ink tabular-nums">
              {{ formatIDR(item.sellingPrice) }}
            </span>
            <span
              v-if="item.stockQty > item.lowStockThreshold"
              class="text-[11px] text-ink-subtle tabular-nums"
            >
              {{ t('pos.stockLeft', { qty: item.stockQty }) }}
            </span>
          </div>
        </div>
      </button>
    </div>
  </div>
</template>
