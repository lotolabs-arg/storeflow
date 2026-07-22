import { apiClient } from '../apiClient'
import type {
  BranchPaymentMethodActiveUpdateRequest,
  BranchPaymentMethodResponse,
  BranchPaymentMethodUpdateRequest,
  PaymentType,
} from '@/types'

export const paymentMethodApi = {
  getByBranchId: (branchId: string, active?: boolean) =>
    apiClient
      .get<BranchPaymentMethodResponse[]>(`/api/branches/${branchId}/payment-methods`, { params: { active } })
      .then((r) => r.data),

  update: (branchId: string, paymentType: PaymentType, data: BranchPaymentMethodUpdateRequest) =>
    apiClient
      .patch<BranchPaymentMethodResponse>(`/api/branches/${branchId}/payment-methods/${paymentType}`, data)
      .then((r) => r.data),

  updateActive: (branchId: string, paymentType: PaymentType, data: BranchPaymentMethodActiveUpdateRequest) =>
    apiClient
      .patch<BranchPaymentMethodResponse>(`/api/branches/${branchId}/payment-methods/${paymentType}/active`, data)
      .then((r) => r.data),
}
