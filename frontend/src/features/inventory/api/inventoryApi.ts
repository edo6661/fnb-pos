import { apiClient, type ApiResponse } from '@/lib/apiClient'
import type {
  InventoryStockFilters,
  InventoryStockItem,
  RestockPayload,
  StockMutation,
  StockMutationFilters,
  StockOpnamePayload,
  StockOpnameResponse,
} from '../types/inventory.types'

export const inventoryApi = {
  async listStocks(filters: InventoryStockFilters = {}): Promise<InventoryStockItem[]> {
    const params: Record<string, string | boolean> = {}
    if (filters.lowStockOnly) params.lowStockOnly = true
    if (filters.search?.trim()) params.search = filters.search.trim()

    const response = await apiClient.get<ApiResponse<InventoryStockItem[]>>(
      '/inventory/stocks',
      { params },
    )
    return response.data.data ?? []
  },

  async listMutations(filters: StockMutationFilters = {}): Promise<StockMutation[]> {
    const params: Record<string, string> = {}
    if (filters.productId) params.productId = filters.productId
    if (filters.type) params.type = filters.type
    if (filters.fromDate) params.fromDate = filters.fromDate
    if (filters.toDate) params.toDate = filters.toDate

    const response = await apiClient.get<ApiResponse<StockMutation[]>>(
      '/inventory/mutations',
      { params },
    )
    return response.data.data ?? []
  },

  async restock(payload: RestockPayload): Promise<StockMutation> {
    const response = await apiClient.post<ApiResponse<StockMutation>>(
      '/inventory/restock',
      payload,
    )
    if (!response.data.data) {
      throw new Error('Failed to restock product')
    }
    return response.data.data
  },

  async opname(payload: StockOpnamePayload): Promise<StockOpnameResponse> {
    const response = await apiClient.post<ApiResponse<StockOpnameResponse>>(
      '/inventory/opname',
      payload,
    )
    if (!response.data.data) {
      throw new Error('Failed to submit stock opname')
    }
    return response.data.data
  },
}
