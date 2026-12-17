import { apiGet, apiPost } from '@/lib/apiClient'
import type {
  CreateOrderPayload,
  CrossSellSuggestion,
  Order,
  OrderStatus,
  QrisInitResponse,
  QrisWebhookPayload,
  QrisWebhookResponse,
} from '../types/pos.types'

const QRIS_WEBHOOK_SECRET =
  (import.meta.env.VITE_QRIS_WEBHOOK_SECRET as string | undefined) ||
  'dev-qris-webhook-secret'

export const posApi = {
  listOrders(status?: OrderStatus): Promise<Order[]> {
    return apiGet<Order[]>('/pos/orders', {
      params: status ? { status } : undefined,
    })
  },

  getOrder(orderId: string): Promise<Order> {
    return apiGet<Order>(`/pos/orders/${orderId}`)
  },

  createOrder(payload: CreateOrderPayload): Promise<Order> {
    return apiPost<Order, CreateOrderPayload>('/pos/orders', payload)
  },

  checkoutCash(orderId: string, amountTendered: number): Promise<Order> {
    return apiPost<Order, { amountTendered: number }>(
      `/pos/orders/${orderId}/checkout/cash`,
      { amountTendered },
    )
  },

  initiateQris(orderId: string): Promise<QrisInitResponse> {
    return apiPost<QrisInitResponse>(`/pos/orders/${orderId}/qris`)
  },

  simulateQrisWebhook(payload: QrisWebhookPayload): Promise<QrisWebhookResponse> {
    return apiPost<QrisWebhookResponse, QrisWebhookPayload>(
      '/webhooks/qris',
      payload,
      {
        headers: {
          'X-QRIS-Signature': QRIS_WEBHOOK_SECRET,
        },
      },
    )
  },

  moveTable(orderId: string, targetTableId: string): Promise<Order> {
    return apiPost<Order, { targetTableId: string }>(
      `/pos/orders/${orderId}/move-table`,
      { targetTableId },
    )
  },

  cancelOrder(orderId: string): Promise<Order> {
    return apiPost<Order>(`/pos/orders/${orderId}/cancel`)
  },

  getCrossSell(productIds: string[]): Promise<CrossSellSuggestion[]> {
    if (productIds.length === 0) return Promise.resolve([])
    const params = new URLSearchParams()
    for (const id of productIds) {
      params.append('productIds', id)
    }
    return apiGet<CrossSellSuggestion[]>('/pos/cross-sell', { params })
  },

  verifySupervisorPin(pin: string): Promise<void> {
    return apiPost<void, { pin: string }>('/pos/verify-pin', { pin })
  },
}
