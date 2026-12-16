import { apiClient, type ApiResponse } from '@/lib/apiClient'
import type {
  CloseShiftPayload,
  OpenShiftPayload,
  ShiftSummary,
} from '../types/shift.types'

export const shiftApi = {
  async getCurrentShift(): Promise<ShiftSummary | null> {
    const { data } = await apiClient.get<ApiResponse<ShiftSummary | null>>('/shifts/current')
    return data.data
  },

  async listShifts(): Promise<ShiftSummary[]> {
    const { data } = await apiClient.get<ApiResponse<ShiftSummary[]>>('/shifts')
    return data.data ?? []
  },

  async openShift(payload: OpenShiftPayload): Promise<ShiftSummary> {
    const { data } = await apiClient.post<ApiResponse<ShiftSummary>>('/shifts/open', payload)
    if (!data.data) throw new Error(data.message)
    return data.data
  },

  async closeShift(id: string, payload: CloseShiftPayload): Promise<ShiftSummary> {
    const { data } = await apiClient.post<ApiResponse<ShiftSummary>>(`/shifts/${id}/close`, payload)
    if (!data.data) throw new Error(data.message)
    return data.data
  },
}
