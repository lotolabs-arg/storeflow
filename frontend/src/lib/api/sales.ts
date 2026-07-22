import { apiClient } from '../apiClient'
import type { SaleCreateRequest, SaleResponse, SaleStatus } from '@/types'

export const saleApi = {
  create: (branchId: string, data: SaleCreateRequest) =>
    apiClient.post<SaleResponse>(`/api/branches/${branchId}/sales`, data).then((r) => r.data),

  getByBranchId: (branchId: string, status?: SaleStatus) =>
    apiClient.get<SaleResponse[]>(`/api/branches/${branchId}/sales`, { params: { status } }).then((r) => r.data),

  getById: (id: string) =>
    apiClient.get<SaleResponse>(`/api/sales/${id}`).then((r) => r.data),

  cancel: (id: string) =>
    apiClient.post<SaleResponse>(`/api/sales/${id}/cancel`).then((r) => r.data),
}
