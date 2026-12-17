import { apiPost } from '@/lib/apiClient'
import type {
  AiActionResponse,
  AiChatRequest,
  AiChatResponse,
  AiDraftRestockRequest,
  AiPromoDiscountRequest,
} from '../types/aiCopilot.types'

export const aiCopilotApi = {
  chat(payload: AiChatRequest): Promise<AiChatResponse> {
    return apiPost<AiChatResponse, AiChatRequest>('/ai/copilot/chat', payload, {
      timeout: 30000,
    })
  },

  draftRestock(payload: AiDraftRestockRequest): Promise<AiActionResponse> {
    return apiPost<AiActionResponse, AiDraftRestockRequest>('/ai/actions/draft-restock', payload)
  },

  promoDiscount(payload: AiPromoDiscountRequest): Promise<AiActionResponse> {
    return apiPost<AiActionResponse, AiPromoDiscountRequest>('/ai/actions/promo-discount', payload)
  },
}
