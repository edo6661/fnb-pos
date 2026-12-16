import axios from 'axios'
import { i18n } from '@/i18n'
import type { ApiResponse } from './apiClient'

const KNOWN_ERROR_CODES = new Set([
  'UNAUTHORIZED',
  'INVALID_CREDENTIALS',
  'USER_NOT_FOUND',
  'FORBIDDEN',
  'BRANCH_REQUIRED',
  'BRANCH_SELECTION_REQUIRED',
  'BRANCH_ACCESS_DENIED',
  'NOT_FOUND',
  'VALIDATION_ERROR',
  'INVALID_REQUEST_BODY',
  'INSUFFICIENT_STOCK',
  'SHIFT_NOT_OPEN',
  'OPEN_BILLS_EXIST',
  'INVALID_PIN',
  'IDEMPOTENCY_CONFLICT',
  'RATE_LIMITED',
  'INTERNAL_ERROR',
  'NETWORK_ERROR',
])

export function getApiErrorMessage(err: unknown): string {
  const t = i18n.global.t

  if (axios.isAxiosError(err)) {
    if (!err.response) {
      return t('errors.NETWORK_ERROR')
    }
    const payload = err.response.data as Partial<ApiResponse<unknown>> | undefined
    const code = payload?.error?.code
    if (code && KNOWN_ERROR_CODES.has(code)) {
      return t(`errors.${code}`)
    }
    if (payload?.error?.message) {
      return payload.error.message
    }
    if (payload?.message) {
      return payload.message
    }
    if (err.response.status === 401) return t('errors.UNAUTHORIZED')
    if (err.response.status === 403) return t('errors.FORBIDDEN')
    if (err.response.status === 404) return t('errors.NOT_FOUND')
    if (err.response.status === 429) return t('errors.RATE_LIMITED')
    if (err.response.status >= 500) return t('errors.INTERNAL_ERROR')
  }

  if (err && typeof err === 'object' && 'code' in err) {
    const code = String((err as { code: unknown }).code)
    if (KNOWN_ERROR_CODES.has(code)) {
      return t(`errors.${code}`)
    }
  }

  if (err instanceof Error && err.message) {
    return err.message
  }

  return t('errors.UNKNOWN')
}
