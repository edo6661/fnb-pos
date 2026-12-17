export type AuditEventType =
  | 'VOID_TRANSACTION'
  | 'LARGE_DISCOUNT'
  | 'SHIFT_VARIANCE'
  | 'STOCK_OPNAME'

export interface AuditLogItem {
  id: string
  branchId: string
  branchName: string
  eventType: AuditEventType
  actorUserId: string
  actorName: string
  approverUserId: string | null
  approverName: string | null
  referenceId: string | null
  reason: string | null
  beforeState: string | null
  afterState: string | null
  createdAt: string
}

export type AuditLogRow = AuditLogItem & Record<string, unknown>

export interface AuditLogFilters {
  eventType?: AuditEventType | ''
  fromDate?: string
  toDate?: string
}
