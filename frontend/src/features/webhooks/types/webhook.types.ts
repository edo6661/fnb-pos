export type WebhookSignatureStatus = 'VERIFIED' | 'INVALID' | 'MISSING'

export interface WebhookLogItem {
  id: string
  orderId: string | null
  branchId: string | null
  branchName: string
  idempotencyKey: string
  eventType: string
  signatureStatus: WebhookSignatureStatus
  httpStatus: number
  duplicate: boolean
  requestPayload: string | null
  responsePayload: string | null
  createdAt: string
  createdAtWib: string
}

export type WebhookLogRow = WebhookLogItem & Record<string, unknown>

export interface PagedWebhookLogs {
  content: WebhookLogItem[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface WebhookLogFilters {
  signatureStatus?: WebhookSignatureStatus | ''
  duplicate?: '' | 'true' | 'false'
  fromDate?: string
  toDate?: string
  page?: number
  size?: number
}
