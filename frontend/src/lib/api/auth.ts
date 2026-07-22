import { apiClient } from '../apiClient'
import type { AuthResponse, LoginRequest, LoginSelectRequest } from '@/types'

export const authApi = {
  login: (data: LoginRequest) =>
    apiClient.post<AuthResponse>('/api/auth/login', data).then((r) => r.data),

  loginSelect: (data: LoginSelectRequest) =>
    apiClient.post<AuthResponse>('/api/auth/login/select', data).then((r) => r.data),
}
