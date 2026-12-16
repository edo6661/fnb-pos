import axios, { type AxiosInstance, type AxiosRequestConfig } from 'axios'
import { getCurrentLocale } from '@/i18n'

export interface ApiErrorDetail {
  code: string
  message: string
  details?: unknown
}

export interface ApiResponse<T> {
  success: boolean
  message: string
  data: T | null
  error: ApiErrorDetail | null
}

type TokenProvider = () => string | null
type BranchProvider = () => string | null
type UnauthorizedHandler = () => void

let tokenProvider: TokenProvider = () => null
let branchProvider: BranchProvider = () => null
let unauthorizedHandler: UnauthorizedHandler | null = null

export function configureApiAuth(options: {
  getToken: TokenProvider
  getBranchId?: BranchProvider
  onUnauthorized?: UnauthorizedHandler
}): void {
  tokenProvider = options.getToken
  branchProvider = options.getBranchId ?? (() => null)
  unauthorizedHandler = options.onUnauthorized ?? null
}

export const apiClient: AxiosInstance = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api/v1',
  timeout: 15000,
  headers: {
    'Content-Type': 'application/json',
  },
})

apiClient.interceptors.request.use((config) => {
  config.headers['Accept-Language'] = getCurrentLocale()
  const token = tokenProvider()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  const branchId = branchProvider()
  if (branchId && !config.headers['X-Branch-Id']) {
    config.headers['X-Branch-Id'] = branchId
  }
  return config
})

apiClient.interceptors.response.use(
  (response) => response,
  (error: unknown) => {
    if (axios.isAxiosError(error) && error.response?.status === 401) {
      unauthorizedHandler?.()
    }
    return Promise.reject(error)
  },
)

export async function apiGet<T>(url: string, config?: AxiosRequestConfig): Promise<T> {
  const res = await apiClient.get<ApiResponse<T>>(url, config)
  if (!res.data.success || res.data.data === null) {
    throw res.data.error ?? new Error(res.data.message || 'API error')
  }
  return res.data.data
}

export async function apiPost<T, B = unknown>(
  url: string,
  body?: B,
  config?: AxiosRequestConfig,
): Promise<T> {
  const res = await apiClient.post<ApiResponse<T>>(url, body, config)
  if (!res.data.success || res.data.data === null) {
    throw res.data.error ?? new Error(res.data.message || 'API error')
  }
  return res.data.data
}

export async function apiPut<T, B = unknown>(
  url: string,
  body?: B,
  config?: AxiosRequestConfig,
): Promise<T> {
  const res = await apiClient.put<ApiResponse<T>>(url, body, config)
  if (!res.data.success || res.data.data === null) {
    throw res.data.error ?? new Error(res.data.message || 'API error')
  }
  return res.data.data
}

export async function apiPatch<T, B = unknown>(
  url: string,
  body?: B,
  config?: AxiosRequestConfig,
): Promise<T> {
  const res = await apiClient.patch<ApiResponse<T>>(url, body, config)
  if (!res.data.success || res.data.data === null) {
    throw res.data.error ?? new Error(res.data.message || 'API error')
  }
  return res.data.data
}

export async function apiDelete<T = void>(url: string, config?: AxiosRequestConfig): Promise<T> {
  const res = await apiClient.delete<ApiResponse<T>>(url, config)
  if (!res.data.success) {
    throw res.data.error ?? new Error(res.data.message || 'API error')
  }
  return res.data.data as T
}
