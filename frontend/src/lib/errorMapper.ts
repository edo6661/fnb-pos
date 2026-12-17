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
  'OUT_OF_STOCK',
  'SHIFT_NOT_OPEN',
  'NO_OPEN_SHIFT',
  'SHIFT_ALREADY_OPEN',
  'SHIFT_ALREADY_CLOSED',
  'SHIFT_NOT_FOUND',
  'INVALID_OPENING_CASH',
  'INVALID_ACTUAL_CASH',
  'OPEN_BILLS_EXIST',
  'ORDER_NOT_FOUND',
  'VOID_REASON_REQUIRED',
  'VOID_CLOSED_SHIFT_FORBIDDEN',
  'INVALID_PIN',
  'SUPERVISOR_PIN_REQUIRED',
  'INVALID_SUPERVISOR_PIN',
  'TABLE_NOT_AVAILABLE',
  'TABLE_REQUIRED',
  'INVALID_TABLE_FOR_TAKE_AWAY',
  'MOVE_TABLE_NOT_ALLOWED',
  'INVALID_ORDER_STATE',
  'INSUFFICIENT_PAYMENT',
  'INVALID_MODIFIER',
  'EMPTY_ORDER_ITEMS',
  'FILE_REQUIRED',
  'FILE_TOO_LARGE',
  'INVALID_FILE_TYPE',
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
