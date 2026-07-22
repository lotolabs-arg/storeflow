/**
 * Réplica en el cliente del pipeline de precios de `SaleService.create`
 * (backend), usada solo para mostrarle al cajero una vista previa del total
 * mientras arma la venta. La verdad final siempre la calcula el servidor —
 * esto es puramente informativo.
 *
 * Pipeline (ver SaleService, com.storeflow.service):
 * 1) cada línea: subtotal = round(salePrice * quantity, 2)
 * 2) productSubtotal = suma de esos subtotales
 * 3) totalToCover = productSubtotal + adjustmentAmount (ajuste de venta, si existe)
 * 4) cada pago tiene un baseAmount, tal cual lo tipeó el cajero — nunca lleva
 *    ningún cálculo de recargo/descuento por línea. La suma de los baseAmount
 *    debe dar exactamente totalToCover.
 * 5) el recargo/descuento de la venta (ver {@link computeSaleFee}) es un único
 *    valor, calculado como un % puro de productSubtotal — completamente
 *    independiente de cuánto se haya tipeado en cualquier medio de pago:
 *    - Un solo medio: usa el % de ese medio (0% = sin fee).
 *    - Dos o más medios: un descuento nunca aplica (se cancela). Se usa el %
 *      de recargo más alto entre los medios de tipo recargo usados.
 * 6) Sale.amount = totalToCover ± feeAmount (según isSurcharge) — calculado
 *    siempre desde cero a partir de estos tres componentes, nunca sumando los
 *    baseAmount ni acumulando por línea de pago.
 */

/** Redondeo HALF_UP a 2 decimales, igual que BigDecimal.setScale(2, HALF_UP). */
export function roundMoney(value: number): number {
  return Math.round((value + Number.EPSILON) * 100) / 100
}

export function computeItemSubtotal(salePrice: number, quantity: number): number {
  return roundMoney(salePrice * quantity)
}

export function computeProductSubtotal(subtotals: number[]): number {
  return roundMoney(subtotals.reduce((sum, s) => sum + s, 0))
}

export interface SaleFeeInput {
  percentage: number
  isSurcharge: boolean
}

export interface SaleFee {
  percentage: number
  isSurcharge: boolean
  /** productSubtotal * percentage / 100, redondeado. Nunca negativo — el signo lo da isSurcharge. */
  amount: number
}

/**
 * Calcula el recargo/descuento único de la venta, replicando
 * `SaleService.computeFee` (backend) al pie de la letra: es un % puro de
 * `productSubtotal`, y NUNCA sabe ni le importa cuánto se tipeó en ningún
 * medio de pago en particular.
 * - Un solo medio de pago: usa su propio %/isSurcharge (null si 0%).
 * - Dos o más medios: un descuento nunca aplica (se cancela al combinarse).
 *   Se usa el % más alto entre los medios de tipo recargo usados (null si
 *   ninguno es de tipo recargo).
 *
 * @param payments        los medios de pago tal como los armó el cajero (solo importa su %/isSurcharge, no su monto)
 * @param productSubtotal el subtotal de productos (sin el ajuste de venta)
 * @returns el fee a aplicar, o `null` si no corresponde ninguno
 */
export function computeSaleFee(payments: SaleFeeInput[], productSubtotal: number): SaleFee | null {
  if (payments.length === 0) return null

  if (payments.length === 1) {
    const only = payments[0]
    if (only.percentage <= 0) return null
    return { percentage: only.percentage, isSurcharge: only.isSurcharge, amount: feeAmountOf(productSubtotal, only.percentage) }
  }

  const maxSurchargePercentage = payments
    .filter((p) => p.isSurcharge)
    .reduce((max, p) => Math.max(max, p.percentage), 0)
  if (maxSurchargePercentage <= 0) return null

  return { percentage: maxSurchargePercentage, isSurcharge: true, amount: feeAmountOf(productSubtotal, maxSurchargePercentage) }
}

function feeAmountOf(productSubtotal: number, percentage: number): number {
  return roundMoney(productSubtotal * (percentage / 100))
}

/** Compara dos montos de dinero tolerando error de punto flotante (medio centavo). */
export function moneyEquals(a: number, b: number): boolean {
  return Math.abs(a - b) < 0.005
}

export function formatMoney(value: number): string {
  return value.toLocaleString('es-AR', { style: 'currency', currency: 'ARS', minimumFractionDigits: 2 })
}
