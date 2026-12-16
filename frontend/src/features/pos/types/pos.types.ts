export type OrderType = 'DINE_IN' | 'TAKE_AWAY'
export type OrderStatus =
  | 'OPEN_BILL'
  | 'PENDING_PAYMENT'
  | 'PAID'
  | 'VOIDED'
  | 'CANCELLED'
export type PaymentMethod = 'CASH' | 'QRIS'

export interface OrderItemModifier {
  id: string
  modifierId: string
  groupName: string
  modifierName: string
  priceDelta: number
}

export interface OrderItem {
  id: string
  productId: string
  productName: string
  qty: number
  unitSellingPrice: number
  modifiersTotal: number
  lineTotal: number
  notes: string | null
  modifiers: OrderItemModifier[]
}

export interface Order {
  id: string
  branchId: string
  shiftId: string
  cashierId: string
  tableId: string | null
  orderNumber: string
  orderType: OrderType
  status: OrderStatus
  paymentMethod: PaymentMethod | null
  subtotal: number
  discountPercent: number
  discountAmount: number
  netSubtotal: number
  serviceCharge: number
  taxAmount: number
  grandTotal: number
  amountTendered: number | null
  changeAmount: number | null
  approvedByPin: boolean
  voidReason?: string | null
  createdAt: string
  paidAt: string | null
  voidedAt?: string | null
  cancelledAt: string | null
  items: OrderItem[]
}

export interface CreateOrderItemPayload {
  productId: string
  qty: number
  modifierIds: string[]
  notes?: string | null
}

export interface CreateOrderPayload {
  orderType: OrderType
  tableId?: string | null
  discountPercent?: number
  supervisorPin?: string | null
  paymentMethod?: PaymentMethod | null
  amountTendered?: number | null
  items: CreateOrderItemPayload[]
}

export interface CrossSellSuggestion {
  productId: string
  sku: string
  name: string
  sellingPrice: number
  imagePath: string | null
  stockQty: number
  coOccurrenceCount: number
}

export interface CartModifierSelection {
  id: string
  groupName: string
  name: string
  priceDelta: number
}

export interface CartLineItem {
  lineKey: string
  productId: string
  productName: string
  sku: string
  imagePath: string | null
  unitSellingPrice: number
  modifiersTotal: number
  qty: number
  stockQty: number
  notes: string
  modifiers: CartModifierSelection[]
}

export interface QrisInitResponse {
  orderId: string
  orderNumber: string
  grandTotal: number
  status: OrderStatus
  idempotencyKey: string
  qrContent: string
}

export interface QrisWebhookPayload {
  orderId: string
  idempotencyKey: string
  eventType: string
  amount?: number
}

export interface QrisWebhookResponse {
  orderId: string
  idempotencyKey: string
  orderStatus: OrderStatus
  duplicate: boolean
  signatureStatus: 'VERIFIED' | 'INVALID' | 'MISSING'
  message: string
}
