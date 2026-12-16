import type { CartLineItem, OrderType } from '../types/pos.types'

export interface PosPricingSummary {
  subtotal: number
  discountPercent: number
  discountAmount: number
  netSubtotal: number
  serviceCharge: number
  taxAmount: number
  grandTotal: number
}

/**
 * mirrors backend PricingCalculator step-by-step integer Math.round rules:
 * subtotal -> discount -> netSubtotal -> serviceCharge (5% dine-in only) -> pb1 (10%) -> grandTotal
 */
export function calculatePosPricing(
  items: CartLineItem[],
  orderType: OrderType,
  discountPercent = 0,
): PosPricingSummary {
  const subtotal = items.reduce((sum, item) => {
    const unitTotal = item.unitSellingPrice + item.modifiersTotal
    return sum + unitTotal * item.qty
  }, 0)

  const clampedDiscount = Math.max(0, Math.min(100, Math.round(discountPercent)))
  const discountAmount = Math.round((subtotal * clampedDiscount) / 100)
  const netSubtotal = Math.max(0, subtotal - discountAmount)
  const serviceCharge = orderType === 'DINE_IN' ? Math.round(netSubtotal * 0.05) : 0
  const taxAmount = Math.round((netSubtotal + serviceCharge) * 0.1)
  const grandTotal = netSubtotal + serviceCharge + taxAmount

  return {
    subtotal,
    discountPercent: clampedDiscount,
    discountAmount,
    netSubtotal,
    serviceCharge,
    taxAmount,
    grandTotal,
  }
}
