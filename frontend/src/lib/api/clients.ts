import { apiClient } from '../apiClient'
import type {
  ClientAccountPaymentRequest,
  ClientAccountPaymentResponse,
  ClientFindOrCreateRequest,
  ClientResponse,
  ClientUpdateRequest,
} from '@/types'

export const clientApi = {
  findOrCreate: (branchId: string, data: ClientFindOrCreateRequest) =>
    apiClient
      .post<ClientResponse>(`/api/branches/${branchId}/clients/find-or-create`, data)
      .then((r) => r.data),

  getByBranchId: (branchId: string, search?: string, hasCurrentAccount?: boolean) =>
    apiClient
      .get<ClientResponse[]>(`/api/branches/${branchId}/clients`, { params: { search, hasCurrentAccount } })
      .then((r) => r.data),

  getById: (id: string) =>
    apiClient.get<ClientResponse>(`/api/clients/${id}`).then((r) => r.data),

  update: (id: string, data: ClientUpdateRequest) =>
    apiClient.patch<ClientResponse>(`/api/clients/${id}`, data).then((r) => r.data),

  payDownAccount: (clientId: string, data: ClientAccountPaymentRequest) =>
    apiClient
      .post<ClientAccountPaymentResponse>(`/api/clients/${clientId}/account-payments`, data)
      .then((r) => r.data),
}
