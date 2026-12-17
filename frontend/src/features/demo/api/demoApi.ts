import { apiPost } from '@/lib/apiClient'

export interface DemoResetSummary {
  branches: number
  products: number
  ordersSeeded: number
  shiftsSeeded: number
  timezone: string
  resetAt: string
}

export async function resetDemoData(): Promise<DemoResetSummary> {
  return apiPost<DemoResetSummary>('/demo/reset', {})
}
