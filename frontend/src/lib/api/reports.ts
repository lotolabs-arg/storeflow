import { apiClient } from '../apiClient'
import type {
  CashClosingRequest,
  CashClosingResponse,
  CashRegisterReportResponse,
  CategorySalesReportItem,
  InvoicedTotalsReportItem,
  TopClientReportItem,
  TopProductReportItem,
  TopSellerReportItem,
} from '@/types'

export const reportApi = {
  getCashRegister: (branchId: string, date?: string) =>
    apiClient
      .get<CashRegisterReportResponse>(`/api/branches/${branchId}/reports/cash-register`, { params: { date } })
      .then((r) => r.data),

  closeCashRegister: (branchId: string, data: CashClosingRequest) =>
    apiClient
      .post<CashClosingResponse>(`/api/branches/${branchId}/reports/cash-register/close`, data)
      .then((r) => r.data),

  getCashClosingHistory: (branchId: string, date?: string) =>
    apiClient
      .get<CashClosingResponse[]>(`/api/branches/${branchId}/reports/cash-register/history`, { params: { date } })
      .then((r) => r.data),

  getSalesByCategory: (branchId: string, from: string, to: string) =>
    apiClient
      .get<CategorySalesReportItem[]>(`/api/branches/${branchId}/reports/sales-by-category`, { params: { from, to } })
      .then((r) => r.data),

  getTopProducts: (branchId: string, from: string, to: string) =>
    apiClient
      .get<TopProductReportItem[]>(`/api/branches/${branchId}/reports/top-products`, { params: { from, to } })
      .then((r) => r.data),

  getTopClients: (branchId: string, from: string, to: string) =>
    apiClient
      .get<TopClientReportItem[]>(`/api/branches/${branchId}/reports/top-clients`, { params: { from, to } })
      .then((r) => r.data),

  getTopSellers: (branchId: string, from: string, to: string) =>
    apiClient
      .get<TopSellerReportItem[]>(`/api/branches/${branchId}/reports/top-sellers`, { params: { from, to } })
      .then((r) => r.data),

  getInvoicedTotals: (branchId: string, from: string, to: string) =>
    apiClient
      .get<InvoicedTotalsReportItem>(`/api/branches/${branchId}/reports/invoiced-totals`, { params: { from, to } })
      .then((r) => r.data),
}
