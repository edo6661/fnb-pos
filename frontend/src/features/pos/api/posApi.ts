import { apiGet, apiPost } from '@/lib/apiClient'
import type {
  CreateOrderPayload,
  CrossSellSuggestion,
  Order,
  OrderStatus,
  QrisInitResponse,
  QrisWebhookResponse,
} from '../types/pos.types'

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

  // the server signs the sandbox callback, so no webhook secret ships to the browser
  simulateQrisPayment(orderId: string, idempotencyKey: string): Promise<QrisWebhookResponse> {
    return apiPost<QrisWebhookResponse, { idempotencyKey: string }>(
      `/pos/orders/${orderId}/qris/simulate-payment`,
      { idempotencyKey },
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
