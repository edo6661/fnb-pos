export type StockMutationType =
  | 'INITIAL'
  | 'STOCK_IN'
  | 'SALE'
  | 'VOID_RETURN'
  | 'OPNAME_ADJUSTMENT'

export interface InventoryStockItem {
  branchId: string
  branchName: string
  productId: string
  sku: string
  productName: string
  categoryId: string
  categoryName: string
  costPrice: number
  sellingPrice: number
  stockQty: number
  lowStockThreshold: number
  lowStock: boolean
  active: boolean
  updatedAt: string
}

export type InventoryStockRow = InventoryStockItem & Record<string, unknown>

export interface StockMutation {
  id: string
  branchId: string
  branchName: string
  productId: string
  sku: string
  productName: string
  actorUserId: string
  actorName: string
  type: StockMutationType
  qtyChange: number
  stockBefore: number
  stockAfter: number
  unitCostPrice: number
  referenceId: string | null
  notes: string | null
  createdAt: string
}

export type StockMutationRow = StockMutation & Record<string, unknown>

export interface RestockPayload {
  productId: string
  qty: number
  notes?: string
}

export interface StockOpnameItemPayload {
  productId: string
  physicalStock: number
  notes?: string
}

export interface StockOpnamePayload {
  notes?: string
  items: StockOpnameItemPayload[]
}

export interface OpnameItemResult {
  productId: string
  sku: string
  productName: string
  systemStock: number
  physicalStock: number
  variance: number
  unitCostPrice: number
  financialVariance: number
}

export interface StockOpnameResponse {
  referenceId: string
  branchId: string
  branchName: string
  totalFinancialVariance: number
  adjustedItemCount: number
  items: OpnameItemResult[]
  createdAt: string
}

export interface InventoryStockFilters {
  lowStockOnly?: boolean
  search?: string
}

export interface StockMutationFilters {
  productId?: string
  type?: StockMutationType | ''
  fromDate?: string
  toDate?: string
}
