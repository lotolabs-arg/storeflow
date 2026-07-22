import { apiClient } from '../apiClient'
import type {
  ProductActiveUpdateRequest,
  ProductCreateRequest,
  ProductResponse,
  ProductUpdateRequest,
} from '@/types'

export interface ProductFilters {
  search?: string
  categoryId?: string
  active?: boolean
  belowMinimumStock?: boolean
}

export const productApi = {
  create: (branchId: string, data: ProductCreateRequest) =>
    apiClient.post<ProductResponse>(`/api/branches/${branchId}/products`, data).then((r) => r.data),

  getByBranchId: (branchId: string, filters?: ProductFilters) =>
    apiClient
      .get<ProductResponse[]>(`/api/branches/${branchId}/products`, { params: filters })
      .then((r) => r.data),

  getByBarcode: (branchId: string, barcode: string) =>
    apiClient
      .get<ProductResponse>(`/api/branches/${branchId}/products/barcode/${encodeURIComponent(barcode)}`)
      .then((r) => r.data),

  getById: (id: string) =>
    apiClient.get<ProductResponse>(`/api/products/${id}`).then((r) => r.data),

  /** Ventana única de alta/edición: catálogo + costo/margen + stock (se pisa). */
  update: (id: string, data: ProductUpdateRequest) =>
    apiClient.patch<ProductResponse>(`/api/products/${id}`, data).then((r) => r.data),

  updateActive: (id: string, data: ProductActiveUpdateRequest) =>
    apiClient.patch<ProductResponse>(`/api/products/${id}/active`, data).then((r) => r.data),
}
