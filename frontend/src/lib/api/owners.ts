import { apiClient } from '../apiClient'
import type {
  OwnerActiveUpdateRequest,
  OwnerPasswordChangeRequest,
  OwnerPasswordResetRequest,
  OwnerResponse,
} from '@/types'

export const ownerApi = {
  changePassword: (id: string, data: OwnerPasswordChangeRequest) =>
    apiClient.patch<void>(`/api/owners/${id}/password`, data).then((r) => r.data),

  resetPassword: (id: string, data: OwnerPasswordResetRequest) =>
    apiClient.post<void>(`/api/owners/${id}/password/reset`, data).then((r) => r.data),

  updateActive: (id: string, data: OwnerActiveUpdateRequest) =>
    apiClient.patch<OwnerResponse>(`/api/owners/${id}/active`, data).then((r) => r.data),
}
