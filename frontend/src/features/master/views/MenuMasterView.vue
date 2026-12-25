<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { Coffee, Pencil, Plus, Search, Trash2 } from '@lucide/vue'
import {
  Button,
  ConfirmDialog,
  DataTable,
  QueryErrorState,
  StatusBadge,
  type DataTableColumn,
} from '@/components/ui'
import MenuFormModal from '../components/MenuFormModal.vue'
import { masterApi } from '../api/masterApi'
import { useAuthStore } from '@/stores/authStore'
import { formatIDR } from '@/lib/formatIDR'
import { getApiErrorMessage } from '@/lib/errorMapper'
import { notify } from '@/lib/notify'
import type { MenuItem, MenuPayload } from '../types/master.types'

const { t } = useI18n()
const authStore = useAuthStore()
const queryClient = useQueryClient()

const selectedCategoryId = ref<string>('ALL')
const searchQuery = ref('')
const formModalOpen = ref(false)
const editingMenu = ref<MenuItem | null>(null)
const menuFormRef = ref<InstanceType<typeof MenuFormModal> | null>(null)
const archiveTarget = ref<MenuItem | null>(null)
const archiveError = ref<string | null>(null)
const brokenImageIds = ref<Set<string>>(new Set())

function markImageBroken(id: string): void {
  const next = new Set(brokenImageIds.value)
  next.add(id)
  brokenImageIds.value = next
}

const categoriesQuery = useQuery({
  queryKey: ['categories'],
  queryFn: () => masterApi.listCategories(false),
})

const menusQuery = useQuery({
  queryKey: computed(() => ['menus', authStore.activeBranchId ?? 'ALL']),
  queryFn: () => masterApi.listMenus(),
})

const categoryNameMap = computed(() => {
  const map = new Map<string, string>()
  for (const cat of categoriesQuery.data.value ?? []) {
    map.set(cat.id, cat.name)
  }
  return map
})

const filteredMenus = computed(() => {
  const q = searchQuery.value.trim().toLowerCase()
  return (menusQuery.data.value ?? []).filter((item) => {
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

const columns = computed<DataTableColumn<MenuItem>[]>(() => [
  { key: 'image', label: t('master.menus.columns.image'), align: 'center', widthClass: 'w-14' },
  { key: 'sku', label: t('master.menus.columns.sku'), mono: true, widthClass: 'whitespace-nowrap' },
  { key: 'name', label: t('master.menus.columns.name') },
  { key: 'categoryId', label: t('master.menus.columns.category') },
  { key: 'sellingPrice', label: t('master.menus.columns.sellingPrice'), align: 'right', mono: true, widthClass: 'whitespace-nowrap' },
  { key: 'costPrice', label: t('master.menus.columns.costPrice'), align: 'right', mono: true, widthClass: 'whitespace-nowrap' },
  { key: 'promoDiscountPercent', label: t('master.menus.columns.margin'), align: 'right', mono: true, widthClass: 'whitespace-nowrap' },
  { key: 'stockQty', label: t('master.menus.columns.stock'), align: 'right', mono: true, widthClass: 'whitespace-nowrap' },
  { key: 'active', label: t('master.menus.columns.status'), align: 'center' },
  { key: 'actions', label: t('master.menus.columns.actions'), align: 'center' },
])

const saveMutation = useMutation({
  mutationFn: async (payload: MenuPayload) => {
    if (editingMenu.value) {
      return masterApi.updateMenu(editingMenu.value.id, payload)
    }
    return masterApi.createMenu(payload)
  },
  onSuccess: async () => {
    await queryClient.invalidateQueries({ queryKey: ['menus'] })
    notify.success(
      editingMenu.value ? t('master.menus.updatedToast') : t('master.menus.createdToast'),
    )
    formModalOpen.value = false
    editingMenu.value = null
  },
  onError: (err) => {
    menuFormRef.value?.setServerError(getApiErrorMessage(err))
  },
})

const archiveMutation = useMutation({
  mutationFn: (id: string) => masterApi.deleteMenu(id),
  onSuccess: async () => {
    await queryClient.invalidateQueries({ queryKey: ['menus'] })
    notify.success(t('master.menus.archivedToast'))
    archiveTarget.value = null
    archiveError.value = null
  },
  onError: (err) => {
    archiveError.value = getApiErrorMessage(err)
  },
})

function openCreateModal(): void {
  editingMenu.value = null
  formModalOpen.value = true
}

function openEditModal(item: MenuItem): void {
  editingMenu.value = item
  formModalOpen.value = true
}

function openArchiveConfirm(item: MenuItem): void {
  archiveError.value = null
  archiveTarget.value = item
}

function calcMarginPercent(item: MenuItem): string {
  if (item.sellingPrice <= 0) return '0%'
  const margin = Math.round(((item.sellingPrice - item.costPrice) / item.sellingPrice) * 100)
  return `${margin}%`
}
</script>

<template>
  <div class="space-y-6">
    <!-- Page Header -->
    <div class="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
      <div>
        <h1 class="text-2xl font-bold tracking-tight text-ink">
          {{ t('master.menus.title') }}
        </h1>
        <p class="mt-1 text-sm text-ink-muted">
          {{ t('master.menus.subtitle') }}
        </p>
      </div>
      <Button
        variant="primary"
        size="md"
        @click="openCreateModal"
      >
        <Plus class="h-4 w-4" />
        {{ t('master.menus.addBtn') }}
      </Button>
    </div>

    <!-- Filters -->
    <div class="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
      <div class="flex flex-wrap items-center gap-2">
        <button
          type="button"
          class="min-h-[36px] rounded-full border px-3.5 text-xs font-semibold transition-colors cursor-pointer"
          :class="
            selectedCategoryId === 'ALL'
              ? 'border-accent bg-accent-soft text-accent'
              : 'border-border bg-surface text-ink-muted hover:text-ink'
          "
          @click="selectedCategoryId = 'ALL'"
        >
          {{ t('master.common.allCategories') }}
        </button>
        <button
          v-for="cat in categoriesQuery.data.value ?? []"
          :key="cat.id"
          type="button"
          class="min-h-[36px] rounded-full border px-3.5 text-xs font-semibold transition-colors cursor-pointer"
          :class="
            selectedCategoryId === cat.id
              ? 'border-accent bg-accent-soft text-accent'
              : 'border-border bg-surface text-ink-muted hover:text-ink'
          "
          @click="selectedCategoryId = cat.id"
        >
          {{ cat.name }}
        </button>
      </div>

      <div class="relative w-full sm:w-64">
        <Search class="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-ink-subtle" />
        <input
          v-model="searchQuery"
          type="search"
          :placeholder="t('master.common.searchPlaceholder')"
          class="h-10 w-full rounded-lg border border-border-strong bg-surface pr-3 pl-9 text-sm text-ink placeholder:text-ink-subtle focus:border-accent focus:outline-none"
        >
      </div>
    </div>

    <!-- Error / Table -->
    <QueryErrorState
      v-if="menusQuery.isError.value"
      :message="getApiErrorMessage(menusQuery.error.value)"
      @retry="menusQuery.refetch()"
    />

    <DataTable
      v-else
      :columns="columns"
      :rows="filteredMenus"
      :loading="menusQuery.isLoading.value"
      :page-size="15"
      :empty-title="t('master.menus.emptyTitle')"
      :empty-description="t('master.menus.emptyDesc')"
    >
      <template #cell-image="{ row }">
        <div class="flex justify-center">
          <img
            v-if="row.imagePath && !brokenImageIds.has(row.id)"
            :src="row.imagePath"
            :alt="row.name"
            class="h-10 w-10 rounded-lg border border-border bg-surface-muted object-cover"
            loading="lazy"
            @error="markImageBroken(row.id)"
          >
          <div
            v-else
            class="flex h-10 w-10 items-center justify-center rounded-lg border border-border bg-surface-muted text-ink-subtle"
          >
            <Coffee class="h-4 w-4" />
          </div>
        </div>
      </template>

      <template #cell-name="{ row }">
        <div class="min-w-[180px]">
          <div class="flex items-center gap-2">
            <span class="font-semibold text-ink">{{ row.name }}</span>
            <StatusBadge
              v-if="row.promoDiscountPercent > 0"
              variant="warning"
              :label="`-${row.promoDiscountPercent}%`"
            />
          </div>
          <p
            v-if="row.modifierGroups.length > 0"
            class="mt-0.5 text-xs text-ink-muted"
          >
            {{ row.modifierGroups.map((g) => g.name).join(', ') }}
          </p>
        </div>
      </template>

      <template #cell-categoryId="{ row }">
        <span class="text-ink-muted">
          {{ categoryNameMap.get(row.categoryId) || '—' }}
        </span>
      </template>

      <template #cell-sellingPrice="{ row }">
        {{ formatIDR(row.sellingPrice) }}
      </template>

      <template #cell-costPrice="{ row }">
        {{ formatIDR(row.costPrice) }}
      </template>

      <template #cell-promoDiscountPercent="{ row }">
        {{ calcMarginPercent(row) }}
      </template>

      <template #cell-stockQty="{ row }">
        <StatusBadge
          v-if="row.stockQty <= 0"
          variant="danger"
          :label="t('status.OUT_OF_STOCK')"
        />
        <span
          v-else
          :class="row.stockQty <= row.lowStockThreshold ? 'font-semibold text-warning-ink' : ''"
        >
          {{ row.stockQty }}
        </span>
      </template>

      <template #cell-active="{ row }">
        <StatusBadge
          :variant="row.active ? 'success' : 'neutral'"
          :label="row.active ? t('master.common.active') : t('master.common.inactive')"
        />
      </template>

      <template #cell-actions="{ row }">
        <div class="inline-flex items-center justify-center gap-1.5">
          <Button
            variant="ghost"
            size="sm"
            :aria-label="t('master.common.edit')"
            :title="t('master.common.edit')"
            @click="openEditModal(row)"
          >
            <Pencil class="h-3.5 w-3.5" />
          </Button>
          <Button
            variant="ghost"
            size="sm"
            :aria-label="t('master.common.archive')"
            :title="t('master.common.archive')"
            @click="openArchiveConfirm(row)"
          >
            <Trash2 class="h-3.5 w-3.5 text-danger-ink" />
          </Button>
        </div>
      </template>
    </DataTable>

    <MenuFormModal
      ref="menuFormRef"
      v-model:open="formModalOpen"
      :categories="categoriesQuery.data.value ?? []"
      :initial-item="editingMenu"
      :saving="saveMutation.isPending.value"
      @submit="saveMutation.mutate($event)"
    />

    <ConfirmDialog
      :open="Boolean(archiveTarget)"
      variant="danger"
      :title="t('master.menus.archiveTitle')"
      :description="t('master.menus.archiveDesc', { name: archiveTarget?.name ?? '' })"
      :confirm-label="t('master.common.archive')"
      :loading="archiveMutation.isPending.value"
      :error-message="archiveError"
      @update:open="!$event && (archiveTarget = null)"
      @confirm="archiveTarget && archiveMutation.mutate(archiveTarget.id)"
    />
  </div>
</template>
