import { reactive } from 'vue'

export type ToastVariant = 'info' | 'success' | 'warning' | 'danger'

export interface ToastItem {
  id: number
  message: string
  variant: ToastVariant
}

const MAX_TOASTS = 4
let nextId = 1

export const toastState = reactive<{ items: ToastItem[] }>({
  items: [],
})

export function dismissToast(id: number): void {
  const idx = toastState.items.findIndex((item) => item.id === id)
  if (idx !== -1) {
    toastState.items.splice(idx, 1)
  }
}

function pushToast(message: string, variant: ToastVariant = 'info', durationMs = 3500): void {
  const id = nextId++
  toastState.items.push({ id, message, variant })
  if (toastState.items.length > MAX_TOASTS) {
    toastState.items.shift()
  }
  if (durationMs > 0 && typeof window !== 'undefined') {
    window.setTimeout(() => dismissToast(id), durationMs)
  }
}

export const notify = Object.assign(pushToast, {
  info: (message: string, durationMs = 3500) => pushToast(message, 'info', durationMs),
  success: (message: string, durationMs = 3500) => pushToast(message, 'success', durationMs),
  warning: (message: string, durationMs = 3500) => pushToast(message, 'warning', durationMs),
  danger: (message: string, durationMs = 3500) => pushToast(message, 'danger', durationMs),
  error: (message: string, durationMs = 3500) => pushToast(message, 'danger', durationMs),
})
