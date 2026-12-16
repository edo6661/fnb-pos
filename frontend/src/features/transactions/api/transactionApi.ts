import { apiClient, type ApiResponse } from '@/lib/apiClient'
import type { Order } from '@/features/pos/types/pos.types'
import type { OrderListFilters, VoidOrderPayload } from '../types/transaction.types'

export const transactionApi = {
  async listOrders(filters: OrderListFilters = {}): Promise<Order[]> {
    const params: Record<string, string> = {}
    if (filters.status) params.status = filters.status
    if (filters.paymentMethod) params.paymentMethod = filters.paymentMethod
    if (filters.fromDate) params.fromDate = filters.fromDate
    if (filters.toDate) params.toDate = filters.toDate
    if (filters.search?.trim()) params.search = filters.search.trim()

    const { data } = await apiClient.get<ApiResponse<Order[]>>('/orders', { params })
    return data.data ?? []
  },

  async getOrder(id: string): Promise<Order> {
    const { data } = await apiClient.get<ApiResponse<Order>>(`/orders/${id}`)
    if (!data.data) throw new Error(data.message)
    return data.data
  },

  async voidOrder(id: string, payload: VoidOrderPayload): Promise<Order> {
    const { data } = await apiClient.post<ApiResponse<Order>>(`/orders/${id}/void`, payload)
    if (!data.data) throw new Error(data.message)
    return data.data
  },
}
