import { apiClient, type ApiResponse } from '@/lib/apiClient'
import type { AuditLogFilters, AuditLogItem } from '../types/audit.types'

export const auditApi = {
  async listAuditLogs(filters: AuditLogFilters = {}): Promise<AuditLogItem[]> {
    const params: Record<string, string> = {}
    if (filters.eventType) params.eventType = filters.eventType
    if (filters.fromDate) params.fromDate = filters.fromDate
    if (filters.toDate) params.toDate = filters.toDate

    const response = await apiClient.get<ApiResponse<AuditLogItem[]>>('/audit-logs', {
      params,
    })
    return response.data.data ?? []
  },
}
