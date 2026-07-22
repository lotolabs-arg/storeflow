import { formatMoney } from '@/lib/salePricing'
import type { ClientAccountPaymentResponse, PaymentType, SaleResponse } from '@/types'

const PAYMENT_TYPE_LABELS: Record<PaymentType, string> = {
  CASH: 'Efectivo',
  DEBIT: 'Débito',
  CREDIT: 'Crédito',
  TRANSFER: 'Transferencia',
  CURRENT_ACCOUNT: 'Cuenta corriente',
}

/**
 * Arma el texto plano del comprobante de una venta ya confirmada, para
 * enviar por WhatsApp vía `wa.me`. Sigue el mismo orden que ve el cajero en
 * el POS: ítems, Subtotal (solo productos), Ajuste (si tiene, con motivo),
 * el recargo/descuento único de la venta (si aplica, con el medio de pago
 * que lo generó), cómo se pagó (montos tal cual se tipearon, sin fee) y el
 * Total de la compra — más el pie de ticket personalizado si la sucursal lo
 * configuró.
 */
export function buildReceiptText(sale: SaleResponse, branchName: string, ticketFooterText: string | null): string {
  const lines: string[] = []
  lines.push(`*${branchName}*`)
  lines.push('')
  for (const item of sale.items) {
    lines.push(`• ${item.quantity} x ${item.productName} — ${formatMoney(item.subtotal)}`)
  }

  const productSubtotal = sale.items.reduce((sum, item) => sum + item.subtotal, 0)
  lines.push('')
  lines.push(`Subtotal: ${formatMoney(productSubtotal)}`)

  if (sale.adjustmentAmount != null) {
    const sign = sale.adjustmentAmount >= 0 ? '+' : '-'
    lines.push(`Ajuste: ${sign}${formatMoney(Math.abs(sale.adjustmentAmount))}`)
    if (sale.adjustmentDescription) {
      lines.push(sale.adjustmentDescription)
    }
  }

  if (sale.feeAmount != null && sale.feePercentage != null) {
    const label = sale.feeIsSurcharge ? 'Recargo' : 'Descuento'
    const sign = sale.feeIsSurcharge ? '+' : '-'
    const methodLabel = sale.feePaymentType ? ` por ${PAYMENT_TYPE_LABELS[sale.feePaymentType]}` : ''
    lines.push('')
    lines.push(`${label} (${sale.feePercentage}%)${methodLabel}`)
    lines.push(`${sign}${formatMoney(sale.feeAmount)}`)
  }

  lines.push('')
  lines.push('Pagado con')
  for (const payment of sale.payments) {
    const reference = payment.referenceName ? ` (${payment.referenceName})` : ''
    lines.push(`${PAYMENT_TYPE_LABELS[payment.paymentType]}: ${formatMoney(payment.baseAmount)}${reference}`)
  }

  lines.push('')
  lines.push(`*Total de la compra: ${formatMoney(sale.amount)}*`)

  if (ticketFooterText && ticketFooterText.trim() !== '') {
    lines.push('')
    lines.push(ticketFooterText.trim())
  }

  return lines.join('\n')
}

/**
 * Arma el texto plano del comprobante de un pago a cuenta corriente — a
 * diferencia de una venta, no hay ítems ni recargo/descuento: solo el monto
 * pagado, el medio de cobro y el saldo restante.
 */
export function buildAccountPaymentReceiptText(
  payment: ClientAccountPaymentResponse,
  branchName: string,
  ticketFooterText: string | null,
): string {
  const lines: string[] = []
  lines.push(`*${branchName}*`)
  lines.push('')
  lines.push('Pago a cuenta corriente')
  lines.push(`Cliente: ${payment.clientName}`)
  lines.push(`Medio de pago: ${PAYMENT_TYPE_LABELS[payment.paymentType]}`)
  if (payment.referenceName) {
    lines.push(`Referencia: ${payment.referenceName}`)
  }
  lines.push('')
  lines.push(`*Monto pagado: ${formatMoney(payment.amount)}*`)
  lines.push(`Saldo restante: ${formatMoney(payment.remainingAccountAmount)}`)

  if (ticketFooterText && ticketFooterText.trim() !== '') {
    lines.push('')
    lines.push(ticketFooterText.trim())
  }

  return lines.join('\n')
}

/** Deja solo dígitos, como exige el formato de número de `wa.me/<digits>`. */
export function toWhatsappDigits(phone: string): string {
  return phone.replace(/\D/g, '')
}

export function buildWhatsappLink(phone: string, message: string): string {
  return `https://wa.me/${toWhatsappDigits(phone)}?text=${encodeURIComponent(message)}`
}
