import axios from 'axios'
import type { ApiErrorBody } from '@/types'
import { clearSession, getToken } from './tokenStorage'

export const API_URL = (import.meta.env.VITE_API_URL as string | undefined) ?? 'http://localhost:8080'

export const apiClient = axios.create({
  baseURL: API_URL,
})

apiClient.interceptors.request.use((config) => {
  const token = getToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

apiClient.interceptors.response.use(
  (response) => response,
  (error: unknown) => {
    if (axios.isAxiosError(error) && error.response?.status === 401) {
      clearSession()
      if (!window.location.pathname.startsWith('/login')) {
        window.location.href = '/login'
      }
    }
    return Promise.reject(error)
  },
)

/**
 * Extrae un mensaje legible de cualquier error lanzado por una llamada a la
 * API, priorizando el {@code message} que arma {@code GlobalExceptionHandler}
 * (backend) sobre el mensaje genérico de axios.
 */
export function extractErrorMessage(error: unknown): string {
  if (axios.isAxiosError(error)) {
    const body = error.response?.data as ApiErrorBody | undefined
    if (body?.message) return body.message
    if (error.message) return error.message
  }
  if (error instanceof Error) return error.message
  return 'Ocurrió un error inesperado. Intentá de nuevo.'
}
