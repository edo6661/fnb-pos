import type { Order, OrderStatus, PaymentMethod } from '@/features/pos/types/pos.types'

export type TransactionRow = Order & Record<string, unknown>

export interface OrderListFilters {
  status?: OrderStatus | ''
  paymentMethod?: PaymentMethod | ''
  fromDate?: string
  toDate?: string
  search?: string
}

export interface VoidOrderPayload {
  supervisorPin: string
  voidReason: string
}
