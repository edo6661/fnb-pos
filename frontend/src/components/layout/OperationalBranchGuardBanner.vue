<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useQueryClient } from '@tanstack/vue-query'
import { AlertTriangle, Building2 } from '@lucide/vue'
import { Button } from '@/components/ui'
import { useAuthStore } from '@/stores/authStore'

const { t } = useI18n()
const authStore = useAuthStore()
const queryClient = useQueryClient()

async function selectBranch(branchId: string): Promise<void> {
  authStore.setActiveBranch(branchId)
  await queryClient.invalidateQueries()
}
</script>

<template>
  <div
    v-if="authStore.isAllBranchesMode"
    role="alert"
    class="mb-6 rounded-xl border border-warning-border bg-warning-bg p-4 text-warning-ink"
  >
    <div class="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
      <div class="flex items-start gap-3">
        <AlertTriangle class="mt-0.5 h-5 w-5 shrink-0" />
        <div>
          <p class="text-sm font-semibold">
            {{ t('nav.branch.guardTitle') }}
          </p>
          <p class="mt-0.5 text-xs opacity-90">
            {{ t('nav.branch.guardDescription') }}
          </p>
        </div>
      </div>

      <div class="flex flex-wrap items-center gap-2 shrink-0">
        <Button
          v-for="branch in authStore.branches"
          :key="branch.id"
          variant="outline"
          size="sm"
          @click="selectBranch(branch.id)"
        >
          <Building2 class="h-3.5 w-3.5" />
          {{ t('nav.branch.switchTo', { name: branch.name }) }}
        </Button>
      </div>
    </div>
  </div>
</template>
