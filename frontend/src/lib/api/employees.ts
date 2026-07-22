import { apiClient } from '../apiClient'
import type {
  EmployeeActiveUpdateRequest,
  EmployeeCreateRequest,
  EmployeePasswordChangeRequest,
  EmployeePasswordResetRequest,
  EmployeeResponse,
  EmployeeUpdateRequest,
} from '@/types'

export const employeeApi = {
  create: (branchId: string, data: EmployeeCreateRequest) =>
    apiClient.post<EmployeeResponse>(`/api/branches/${branchId}/employees`, data).then((r) => r.data),

  getByBranchId: (branchId: string) =>
    apiClient.get<EmployeeResponse[]>(`/api/branches/${branchId}/employees`).then((r) => r.data),

  getById: (id: string) =>
    apiClient.get<EmployeeResponse>(`/api/employees/${id}`).then((r) => r.data),

  update: (id: string, data: EmployeeUpdateRequest) =>
    apiClient.patch<EmployeeResponse>(`/api/employees/${id}`, data).then((r) => r.data),

  updateActive: (id: string, data: EmployeeActiveUpdateRequest) =>
    apiClient.patch<EmployeeResponse>(`/api/employees/${id}/active`, data).then((r) => r.data),

  changePassword: (id: string, data: EmployeePasswordChangeRequest) =>
    apiClient.patch<void>(`/api/employees/${id}/password`, data).then((r) => r.data),

  resetPassword: (id: string, data: EmployeePasswordResetRequest) =>
    apiClient.post<void>(`/api/employees/${id}/password/reset`, data).then((r) => r.data),
}
