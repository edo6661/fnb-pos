import { apiGet, apiPost } from '@/lib/apiClient'
import type {
  CreateOrderPayload,
  CrossSellSuggestion,
  Order,
  OrderStatus,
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
}
