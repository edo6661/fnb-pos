import { apiClient, type ApiResponse } from '@/lib/apiClient'
import type { PagedWebhookLogs, WebhookLogFilters } from '../types/webhook.types'

export const webhookApi = {
  async listWebhookLogs(filters: WebhookLogFilters = {}): Promise<PagedWebhookLogs> {
    const params: Record<string, string | number | boolean> = {
      page: filters.page ?? 0,
      size: filters.size ?? 20,
    }
    if (filters.signatureStatus) params.signatureStatus = filters.signatureStatus
    if (filters.duplicate === 'true') params.duplicate = true
    if (filters.duplicate === 'false') params.duplicate = false
    if (filters.fromDate) params.fromDate = filters.fromDate
    if (filters.toDate) params.toDate = filters.toDate

    const response = await apiClient.get<ApiResponse<PagedWebhookLogs>>('/webhook-logs', {
      params,
    })
    return (
      response.data.data ?? {
        content: [],
        page: 0,
        size: filters.size ?? 20,
        totalElements: 0,
        totalPages: 0,
      }
    )
  },
}
