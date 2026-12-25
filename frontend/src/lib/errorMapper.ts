import axios from 'axios'
import { i18n } from '@/i18n'
import type { ApiResponse } from './apiClient'

// every code with a text in locales/*/common.json is translated; i18n:check covers the backend codes
function hasErrorText(code: string): boolean {
  return i18n.global.te(`errors.${code}`)
}

export function getApiErrorMessage(err: unknown): string {
  const t = i18n.global.t

  if (axios.isAxiosError(err)) {
    if (!err.response) {
      return t('errors.NETWORK_ERROR')
    }
    const payload = err.response.data as Partial<ApiResponse<unknown>> | undefined
    const code = payload?.error?.code
    if (code && hasErrorText(code)) {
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
    if (hasErrorText(code)) {
      return t(`errors.${code}`)
    }
  }

  if (err instanceof Error && err.message) {
    return err.message
  }

  return t('errors.UNKNOWN')
}
