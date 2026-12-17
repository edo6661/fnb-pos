import { apiDelete, apiGet, apiPost, apiPut } from '@/lib/apiClient'
import type {
  Category,
  DiningTable,
  MenuItem,
  MenuPayload,
  TablePayload,
} from '../types/master.types'

export const masterApi = {
  listCategories(activeOnly = false): Promise<Category[]> {
    return apiGet<Category[]>('/categories', { params: { activeOnly } })
  },

  listMenus(params?: { categoryId?: string; activeOnly?: boolean }): Promise<MenuItem[]> {
    return apiGet<MenuItem[]>('/menus', { params })
  },

  createMenu(payload: MenuPayload): Promise<MenuItem> {
    return apiPost<MenuItem, MenuPayload>('/menus', payload)
  },

  updateMenu(id: string, payload: MenuPayload): Promise<MenuItem> {
    return apiPut<MenuItem, MenuPayload>(`/menus/${id}`, payload)
  },

  deleteMenu(id: string): Promise<void> {
    return apiDelete<void>(`/menus/${id}`)
  },

  uploadMenuImage(file: File): Promise<{ imagePath: string }> {
    const formData = new FormData()
    formData.append('file', file)
    return apiPost<{ imagePath: string }, FormData>('/menus/upload-image', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    })
  },

  listTables(activeOnly = false): Promise<DiningTable[]> {
    return apiGet<DiningTable[]>('/tables', { params: { activeOnly } })
  },

  createTable(payload: TablePayload): Promise<DiningTable> {
    return apiPost<DiningTable, TablePayload>('/tables', payload)
  },

  updateTable(id: string, payload: TablePayload): Promise<DiningTable> {
    return apiPut<DiningTable, TablePayload>(`/tables/${id}`, payload)
  },

  deleteTable(id: string): Promise<void> {
    return apiDelete<void>(`/tables/${id}`)
  },
}
