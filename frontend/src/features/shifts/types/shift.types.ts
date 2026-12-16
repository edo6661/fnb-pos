export type ShiftStatus = 'OPEN' | 'CLOSED'

export interface ShiftSummary extends Record<string, unknown> {
  id: string
  branchId: string
  branchName: string
  cashierId: string
  cashierName: string
  status: ShiftStatus
  openingCash: number
  expectedCash: number
  actualCash: number | null
  variance: number | null
  paidCashSales: number
  voidedCashSales: number
  qrisSales: number
  notes: string | null
  openedAt: string
  closedAt: string | null
}

export interface OpenShiftPayload {
  openingCash: number
  notes?: string | null
}

export interface CloseShiftPayload {
  actualCash: number
  notes?: string | null
}

export interface OccupiedTableBlocker {
  orderId: string
  orderNumber: string
  tableId: string | null
  tableName: string
}
