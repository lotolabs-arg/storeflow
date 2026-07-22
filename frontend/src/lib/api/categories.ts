import { apiClient } from '../apiClient'
import type {
  CategoryActiveUpdateRequest,
  CategoryCreateRequest,
  CategoryResponse,
  CategoryUpdateRequest,
} from '@/types'

export const categoryApi = {
  create: (branchId: string, data: CategoryCreateRequest) =>
    apiClient.post<CategoryResponse>(`/api/branches/${branchId}/categories`, data).then((r) => r.data),

  getByBranchId: (branchId: string, active?: boolean) =>
    apiClient
      .get<CategoryResponse[]>(`/api/branches/${branchId}/categories`, { params: { active } })
      .then((r) => r.data),

  update: (id: string, data: CategoryUpdateRequest) =>
    apiClient.patch<CategoryResponse>(`/api/categories/${id}`, data).then((r) => r.data),

  updateActive: (id: string, data: CategoryActiveUpdateRequest) =>
    apiClient.patch<CategoryResponse>(`/api/categories/${id}/active`, data).then((r) => r.data),
}
