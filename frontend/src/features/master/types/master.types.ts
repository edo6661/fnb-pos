export type ModifierSelectionType = 'SINGLE' | 'MULTIPLE'
export type TableStatus = 'AVAILABLE' | 'OCCUPIED'

export interface Category {
  id: string
  slug: string
  name: string
  sortOrder: number
  active: boolean
}

export interface ModifierOption {
  id?: string
  name: string
  priceDelta: number
  isDefault: boolean
  active: boolean
  sortOrder: number
}

export interface ModifierGroup {
  id?: string
  name: string
  selectionType: ModifierSelectionType
  required: boolean
  sortOrder: number
  modifiers: ModifierOption[]
}

export interface MenuItem extends Record<string, unknown> {
  id: string
  categoryId: string
  sku: string
  slug: string
  name: string
  description: string | null
  sellingPrice: number
  costPrice: number
  lowStockThreshold: number
  imagePath: string | null
  promoDiscountPercent: number
  stockQty: number
  active: boolean
  modifierGroups: ModifierGroup[]
}

export interface MenuPayload {
  categoryId: string
  sku: string
  slug: string
  name: string
  description: string | null
  sellingPrice: number
  costPrice: number
  lowStockThreshold: number
  imagePath: string | null
  promoDiscountPercent: number
  active: boolean
  modifierGroups: ModifierGroup[]
}

export interface DiningTable extends Record<string, unknown> {
  id: string
  branchId: string
  code: string
  name: string
  capacity: number
  status: TableStatus
  activeOrderId: string | null
  active: boolean
}

export interface TablePayload {
  code: string
  name: string
  capacity: number
  active: boolean
}
