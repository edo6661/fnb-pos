import { apiClient, apiGet } from '@/lib/apiClient'
import { todayWIBDateString } from '@/lib/formatWIB'
import type { DashboardFilters, DashboardSummary } from '../types/dashboard.types'

function buildQueryParams(filters: DashboardFilters): Record<string, string | number> {
  const params: Record<string, string | number> = {}
  if (filters.fromDate && filters.toDate) {
    params.fromDate = filters.fromDate
    params.toDate = filters.toDate
  } else if (filters.days) {
    params.days = filters.days
  }
  return params
}

function extractFilename(contentDisposition: string | undefined, fallback: string): string {
  if (!contentDisposition) return fallback
  const match = /filename\*?=(?:UTF-8'')?["']?([^"';]+)["']?/i.exec(contentDisposition)
  return match?.[1] ? decodeURIComponent(match[1]) : fallback
}

export const dashboardApi = {
  getSummary(filters: DashboardFilters): Promise<DashboardSummary> {
    return apiGet<DashboardSummary>('/dashboard/summary', {
      params: buildQueryParams(filters),
    })
  },

  async downloadReport(format: 'excel' | 'pdf', filters: DashboardFilters): Promise<void> {
    const ext = format === 'excel' ? 'xlsx' : 'pdf'
    const fallbackName = `kopinusa-profit-report-${todayWIBDateString()}.${ext}`

    const response = await apiClient.get<Blob>(`/reports/export/${format}`, {
      params: buildQueryParams(filters),
      responseType: 'blob',
    })

    const filename = extractFilename(
      response.headers['content-disposition'] as string | undefined,
      fallbackName,
    )

    const blobUrl = URL.createObjectURL(response.data)
    const link = document.createElement('a')
    link.href = blobUrl
    link.download = filename
    document.body.appendChild(link)
    link.click()
    link.remove()
    URL.revokeObjectURL(blobUrl)
  },
}
