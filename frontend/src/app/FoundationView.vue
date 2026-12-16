<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  Button,
  ConfirmDialog,
  DataTable,
  InlineAlert,
  LanguageSwitcher,
  PinPromptModal,
  StatusBadge,
  ThemeToggle,
} from '@/components/ui'
import type { DataTableColumn } from '@/components/ui/DataTable.vue'
import { formatIDR } from '@/lib/formatIDR'
import { formatWIB } from '@/lib/formatWIB'
import { notify } from '@/lib/notify'

interface SampleRow extends Record<string, unknown> {
  id: string
  item: string
  status: 'PAID' | 'OPEN_BILL' | 'VOIDED'
  amount: number
}

const { t } = useI18n()

const pinOpen = ref(false)
const confirmOpen = ref(false)

const columns: DataTableColumn<SampleRow>[] = [
  { key: 'id', label: 'ID', mono: true },
  { key: 'item', label: 'Menu' },
  { key: 'status', label: 'Status' },
  { key: 'amount', label: 'Total', align: 'right', mono: true },
]

const rows: SampleRow[] = [
  { id: 'ORD-001', item: 'Kopi Susu Gula Aren', status: 'PAID', amount: 25000 },
  { id: 'ORD-002', item: 'Butter Croissant', status: 'OPEN_BILL', amount: 32000 },
  { id: 'ORD-003', item: 'Matcha Latte', status: 'VOIDED', amount: 38000 },
]

function onPinSubmit(pin: string): void {
  pinOpen.value = false
  notify(t('demo.pinSuccess', { pin }), 'success')
}

function onConfirm(): void {
  confirmOpen.value = false
  notify(t('demo.confirmSuccess'), 'success')
}
</script>

<template>
  <div class="min-h-screen bg-bg text-ink">
    <header class="border-b border-border bg-surface">
      <div class="mx-auto flex max-w-5xl items-center justify-between px-6 py-4">
        <div class="flex items-center gap-3">
          <div class="flex h-9 w-9 items-center justify-center rounded-lg bg-accent font-mono text-sm font-bold text-accent-fg">
            KN
          </div>
          <div>
            <p class="text-sm font-bold tracking-tight text-ink">
              {{ t('app.brand') }}
            </p>
            <p class="text-xs text-ink-muted">
              {{ t('app.tagline') }}
            </p>
          </div>
        </div>

        <div class="flex items-center gap-2.5">
          <LanguageSwitcher />
          <ThemeToggle />
        </div>
      </div>
    </header>

    <main class="mx-auto max-w-5xl space-y-6 px-6 py-8">
      <section class="rounded-xl border border-border bg-surface p-6">
        <h1 class="text-xl font-bold tracking-tight text-ink">
          {{ t('app.foundationTitle') }}
        </h1>
        <p class="mt-1 text-sm text-ink-muted">
          {{ t('app.foundationSubtitle') }}
        </p>

        <div class="mt-5 grid gap-4 sm:grid-cols-2">
          <div class="rounded-lg border border-border bg-surface-muted p-4">
            <p class="text-xs font-medium text-ink-muted">
              {{ t('demo.samplePriceLabel') }}
            </p>
            <p class="mt-1 font-mono text-lg font-semibold text-ink tabular-nums">
              {{ formatIDR(125000) }}
            </p>
          </div>
          <div class="rounded-lg border border-border bg-surface-muted p-4">
            <p class="text-xs font-medium text-ink-muted">
              {{ t('demo.sampleTimeLabel') }}
            </p>
            <p class="mt-1 font-mono text-lg font-semibold text-ink tabular-nums">
              {{ formatWIB(new Date(), 'datetime') }}
            </p>
          </div>
        </div>

        <div class="mt-5 flex flex-wrap gap-2.5">
          <Button
            variant="primary"
            @click="notify(t('demo.testToastMsg'), 'info')"
          >
            {{ t('demo.testToastBtn') }}
          </Button>
          <Button
            variant="accent"
            @click="pinOpen = true"
          >
            {{ t('demo.testPinBtn') }}
          </Button>
          <Button
            variant="outline"
            @click="confirmOpen = true"
          >
            {{ t('demo.testConfirmBtn') }}
          </Button>
        </div>
      </section>

      <InlineAlert
        variant="info"
        :message="t('pinModal.hint')"
      />

      <DataTable
        :columns="columns"
        :rows="rows"
      >
        <template #cell-status="{ value }">
          <StatusBadge
            :variant="value === 'PAID' ? 'success' : value === 'OPEN_BILL' ? 'warning' : 'danger'"
            :label="t(`status.${String(value)}`)"
          />
        </template>
        <template #cell-amount="{ value }">
          {{ formatIDR(Number(value)) }}
        </template>
      </DataTable>
    </main>

    <PinPromptModal
      v-model:open="pinOpen"
      @submit="onPinSubmit"
    />

    <ConfirmDialog
      v-model:open="confirmOpen"
      @confirm="onConfirm"
    />
  </div>
</template>
