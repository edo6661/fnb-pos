<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { Pencil, Plus, Trash2 } from '@lucide/vue'
import {
  Button,
  ConfirmDialog,
  DataTable,
  QueryErrorState,
  StatusBadge,
  type DataTableColumn,
} from '@/components/ui'
import TableFormModal from '../components/TableFormModal.vue'
import { masterApi } from '../api/masterApi'
import { useAuthStore } from '@/stores/authStore'
import { getApiErrorMessage } from '@/lib/errorMapper'
import { notify } from '@/lib/notify'
import type { DiningTable, TablePayload } from '../types/master.types'

const { t } = useI18n()
const authStore = useAuthStore()
const queryClient = useQueryClient()

const formModalOpen = ref(false)
const editingTable = ref<DiningTable | null>(null)
const tableFormRef = ref<InstanceType<typeof TableFormModal> | null>(null)
const archiveTarget = ref<DiningTable | null>(null)
const archiveError = ref<string | null>(null)

const canQueryTables = computed(() => !authStore.isAllBranchesMode)

const tablesQuery = useQuery({
  queryKey: computed(() => ['tables', authStore.activeBranchId]),
  queryFn: () => masterApi.listTables(false),
  enabled: canQueryTables,
})

const columns = computed<DataTableColumn<DiningTable>[]>(() => [
  { key: 'code', label: t('master.tables.columns.code'), mono: true },
  { key: 'name', label: t('master.tables.columns.name') },
  { key: 'capacity', label: t('master.tables.columns.capacity'), align: 'right', mono: true },
  { key: 'status', label: t('master.tables.columns.status'), align: 'center' },
  { key: 'active', label: t('master.tables.columns.active'), align: 'center' },
  { key: 'actions', label: t('master.tables.columns.actions'), align: 'right' },
])

const saveMutation = useMutation({
  mutationFn: async (payload: TablePayload) => {
    if (editingTable.value) {
      return masterApi.updateTable(editingTable.value.id, payload)
    }
    return masterApi.createTable(payload)
  },
  onSuccess: async () => {
    await queryClient.invalidateQueries({ queryKey: ['tables'] })
    notify.success(
      editingTable.value ? t('master.tables.updatedToast') : t('master.tables.createdToast'),
    )
    formModalOpen.value = false
    editingTable.value = null
  },
  onError: (err) => {
    tableFormRef.value?.setServerError(getApiErrorMessage(err))
  },
})

const archiveMutation = useMutation({
  mutationFn: (id: string) => masterApi.deleteTable(id),
  onSuccess: async () => {
    await queryClient.invalidateQueries({ queryKey: ['tables'] })
    notify.success(t('master.tables.archivedToast'))
    archiveTarget.value = null
    archiveError.value = null
  },
  onError: (err) => {
    archiveError.value = getApiErrorMessage(err)
  },
})

function openCreateModal(): void {
  editingTable.value = null
  formModalOpen.value = true
}

function openEditModal(item: DiningTable): void {
  editingTable.value = item
  formModalOpen.value = true
}

function openArchiveConfirm(item: DiningTable): void {
  archiveError.value = null
  archiveTarget.value = item
}
</script>

<template>
  <div class="space-y-6">
    <!-- Page Header -->
    <div class="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
      <div>
        <h1 class="text-2xl font-bold tracking-tight text-ink">
          {{ t('master.tables.title') }}
        </h1>
        <p class="mt-1 text-sm text-ink-muted">
          {{ t('master.tables.subtitle') }}
        </p>
      </div>
      <Button
        variant="primary"
        size="md"
        :disabled="!canQueryTables"
        @click="openCreateModal"
      >
        <Plus class="h-4 w-4" />
        {{ t('master.tables.addBtn') }}
      </Button>
    </div>

    <template v-if="canQueryTables">
      <QueryErrorState
        v-if="tablesQuery.isError.value"
        :message="getApiErrorMessage(tablesQuery.error.value)"
        @retry="tablesQuery.refetch()"
      />

      <DataTable
        v-else
        :columns="columns"
        :rows="tablesQuery.data.value ?? []"
        :loading="tablesQuery.isLoading.value"
        :page-size="15"
        :empty-title="t('master.tables.emptyTitle')"
        :empty-description="t('master.tables.emptyDesc')"
      >
        <template #cell-name="{ row }">
          <span class="font-semibold text-ink">{{ row.name }}</span>
        </template>

        <template #cell-capacity="{ row }">
          {{ t('master.tables.capacityUnit', { count: row.capacity }) }}
        </template>

        <template #cell-status="{ row }">
          <StatusBadge
            :variant="row.status === 'AVAILABLE' ? 'success' : 'danger'"
            :label="t(`status.${row.status}`)"
          />
        </template>

        <template #cell-active="{ row }">
          <StatusBadge
            :variant="row.active ? 'success' : 'neutral'"
            :label="row.active ? t('master.common.active') : t('master.common.inactive')"
          />
        </template>

        <template #cell-actions="{ row }">
          <div class="inline-flex items-center justify-end gap-1.5">
            <Button
              variant="ghost"
              size="sm"
              :aria-label="t('master.common.edit')"
              @click="openEditModal(row)"
            >
              <Pencil class="h-3.5 w-3.5" />
              {{ t('master.common.edit') }}
            </Button>
            <Button
              variant="ghost"
              size="sm"
              :aria-label="t('master.common.archive')"
              @click="openArchiveConfirm(row)"
            >
              <Trash2 class="h-3.5 w-3.5 text-danger-ink" />
            </Button>
          </div>
        </template>
      </DataTable>
    </template>

    <TableFormModal
      ref="tableFormRef"
      v-model:open="formModalOpen"
      :initial-item="editingTable"
      :saving="saveMutation.isPending.value"
      @submit="saveMutation.mutate($event)"
    />

    <ConfirmDialog
      :open="Boolean(archiveTarget)"
      variant="danger"
      :title="t('master.tables.archiveTitle')"
      :description="t('master.tables.archiveDesc', { name: archiveTarget?.name ?? '' })"
      :confirm-label="t('master.common.archive')"
      :loading="archiveMutation.isPending.value"
      :error-message="archiveError"
      @update:open="!$event && (archiveTarget = null)"
      @confirm="archiveTarget && archiveMutation.mutate(archiveTarget.id)"
    />
  </div>
</template>
