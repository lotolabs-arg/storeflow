import type { PaymentType, ProductResponse } from '@/types'

export interface TicketLine {
  product: ProductResponse
  quantity: number
}

export interface PaymentLine {
  /** Id local para React, no persiste. */
  key: string
  branchPaymentMethodId: string
  paymentType: PaymentType
  percentage: number
  isSurcharge: boolean
  /** Se guarda como string para que el input sea completamente controlado. */
  baseAmount: string
  referenceName: string
}

export interface SelectedClient {
  id: string
  label: string
  hasCurrentAccount: boolean
  whatsappNumber: string
}
