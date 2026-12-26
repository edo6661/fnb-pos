export interface AiChartSeries {
  name: string
  data: number[]
}

export interface AiChartPayload {
  type: 'bar' | 'line'
  title: string
  labels: string[]
  series: AiChartSeries[]
}

export type AiActionType = 'DRAFT_RESTOCK' | 'PROMO_DISCOUNT'

export interface AiActionCardPayload {
  actionKey: string
  type: AiActionType
  label: string
  description: string
  payload: Record<string, unknown>
}

export interface AiChatResponse {
  answer: string
  trace: string[]
  sql: string | null
  chart: AiChartPayload | null
  actionCard: AiActionCardPayload | null
  fallback: boolean
  /** answered by the built-in assistant because the main AI failed */
  backup: boolean
}

export interface AiChatHistoryItem {
  role: 'user' | 'assistant'
  content: string
}

export interface AiChatRequest {
  prompt: string
  language?: 'id' | 'en'
  history?: AiChatHistoryItem[]
}

export interface AiDraftRestockRequest {
  actionKey: string
  branchId?: string | null
  productId: string
  qty: number
  notes?: string
}

export interface AiPromoDiscountRequest {
  actionKey: string
  productId: string
  discountPercent: number
  reason?: string
}

export interface AiActionResponse {
  actionKey: string
  type: string
  alreadyApplied: boolean
  message: string
  referenceId: string | null
}

export interface CopilotMessage {
  id: string
  role: 'user' | 'assistant'
  content: string
  createdAt: string
  trace?: string[]
  sql?: string | null
  chart?: AiChartPayload | null
  actionCard?: AiActionCardPayload | null
  fallback?: boolean
  backup?: boolean
  errorMessage?: string
  actionApplied?: boolean
  actionResultMessage?: string | null
  actionReferenceId?: string | null
}
