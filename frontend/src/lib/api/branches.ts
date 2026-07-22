import { apiClient } from '../apiClient'
import type { BranchRequest, BranchResponse, BranchStatusUpdateRequest } from '@/types'

export const branchApi = {
  create: (data: BranchRequest) =>
    apiClient.post<BranchResponse>('/api/branches', data).then((r) => r.data),

  getById: (id: string) =>
    apiClient.get<BranchResponse>(`/api/branches/${id}`).then((r) => r.data),

  /** Lista todas las sucursales, o filtra por CUIL del owner (una persona puede tener varias) si se pasa. */
  list: (ownerCUIL?: string) =>
    apiClient.get<BranchResponse[]>('/api/branches', { params: { ownerCUIL: ownerCUIL || undefined } }).then((r) => r.data),

  update: (id: string, data: BranchRequest) =>
    apiClient.put<BranchResponse>(`/api/branches/${id}`, data).then((r) => r.data),

  updateStatus: (id: string, data: BranchStatusUpdateRequest) =>
    apiClient.patch<BranchResponse>(`/api/branches/${id}/status`, data).then((r) => r.data),
}
