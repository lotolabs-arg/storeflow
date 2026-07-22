/**
 * Tipos TypeScript espejo de los DTOs y enums del backend
 * (com.storeflow.dto / com.storeflow.model / com.storeflow.security).
 *
 * Convenciones de mapeo Java -> TS:
 * - UUID          -> string
 * - BigDecimal     -> number (Jackson serializa BigDecimal como número JSON)
 * - Instant        -> string (ISO 8601, ej. "2026-07-21T14:30:00Z")
 * - LocalDate      -> string (ISO date, "YYYY-MM-DD")
 * - record Java    -> interface TS con los mismos campos, mismo orden
 */

// ── Enums ────────────────────────────────────────────────────────────────

export type Role = 'SUPER_ADMIN' | 'OWNER' | 'EMPLOYEE'

export type BranchStatus = 'ACTIVE' | 'SUSPENDED' | 'CLOSED'

export type PaymentType = 'CASH' | 'DEBIT' | 'CREDIT' | 'TRANSFER' | 'CURRENT_ACCOUNT'

export type UnitType = 'UNIT' | 'KG' | 'LITER' | 'METER'

export type SaleStatus = 'COMPLETED' | 'CANCELLED'

export type SellerType = 'OWNER' | 'EMPLOYEE'

// ── Auth ─────────────────────────────────────────────────────────────────

export interface LoginRequest {
  email: string
  password: string
}

export interface LoginSelectRequest {
  email: string
  password: string
  accountId: string
}

export interface AccountSummary {
  accountId: string
  role: 'OWNER' | 'EMPLOYEE'
  branchId: string
  branchName: string
}

export interface AuthResponse {
  requiresSelection: boolean
  token: string | null
  role: Role | null
  accountId: string | null
  branchId: string | null
  branchName: string | null
  branchStatus: BranchStatus | null
  expiresAt: string | null
  accounts: AccountSummary[] | null
}

// ── Branch ───────────────────────────────────────────────────────────────

export interface OwnerCreateRequest {
  fullName: string
  email: string
  password: string
  telephoneNumber: string
}

export interface OwnerResponse {
  id: string
  fullName: string
  email: string
  telephoneNumber: string
  active: boolean
}

export interface OwnerActiveUpdateRequest {
  active: boolean
}

export interface OwnerPasswordChangeRequest {
  oldPassword: string
  newPassword: string
}

export interface OwnerPasswordResetRequest {
  newPassword: string
}

export interface BranchRequest {
  ownerCUIL: string
  branchName: string
  fiscalAddress: string
  latitude?: number | null
  longitude?: number | null
  allowNegativeStock: boolean
  ticketFooterText?: string | null
  owner: OwnerCreateRequest
}

export interface BranchResponse {
  id: string
  ownerCUIL: string
  branchName: string
  fiscalAddress: string
  latitude: number | null
  longitude: number | null
  status: BranchStatus
  allowNegativeStock: boolean
  ticketFooterText: string | null
  createdAt: string
  owner: OwnerResponse
}

export interface BranchStatusUpdateRequest {
  status: BranchStatus
}

// ── Employee ─────────────────────────────────────────────────────────────

export interface EmployeeCreateRequest {
  fullName: string
  CUIL: string
  email: string
  password: string
  telephoneNumber: string
}

export interface EmployeeResponse {
  id: string
  branchId: string
  fullName: string
  CUIL: string
  email: string
  telephoneNumber: string
  active: boolean
  createdAt: string
}

export interface EmployeeUpdateRequest {
  fullName: string
  telephoneNumber: string
}

export interface EmployeeActiveUpdateRequest {
  active: boolean
}

export interface EmployeePasswordChangeRequest {
  oldPassword: string
  newPassword: string
}

export interface EmployeePasswordResetRequest {
  newPassword: string
}

// ── Category ─────────────────────────────────────────────────────────────

export interface CategoryCreateRequest {
  name: string
}

export interface CategoryUpdateRequest {
  name: string
}

export interface CategoryActiveUpdateRequest {
  active: boolean
}

export interface CategoryResponse {
  id: string
  branchId: string
  name: string
  active: boolean
  isDefault: boolean
  createdAt: string
}

// ── Product ──────────────────────────────────────────────────────────────

export interface ProductCreateRequest {
  categoryId: string
  barcode?: string | null
  name: string
  cost: number
  profitMarginPercentage: number
  inStock: number
  fractionable: boolean
  unitType: UnitType
  minimumStock?: number | null
}

/** Ventana única de edición: cubre catálogo + costo/margen + stock (se pisa, no se suma). */
export interface ProductUpdateRequest {
  categoryId: string
  barcode?: string | null
  name: string
  cost: number
  profitMarginPercentage: number
  inStock: number
  fractionable: boolean
  unitType: UnitType
  minimumStock?: number | null
}

export interface ProductActiveUpdateRequest {
  active: boolean
}

export interface ProductResponse {
  id: string
  branchId: string
  categoryId: string
  categoryName: string
  barcode: string | null
  name: string
  cost: number
  profitMarginPercentage: number
  salePrice: number
  inStock: number
  fractionable: boolean
  unitType: UnitType
  active: boolean
  createdAt: string
  version: number
  minimumStock: number
}

// ── Client ───────────────────────────────────────────────────────────────

export interface ClientFindOrCreateRequest {
  whatsappNumber: string
  fullName: string
}

export interface ClientUpdateRequest {
  fullName: string
  clientDNI?: string | null
  hasCurrentAccount: boolean
  currentAccountLimit?: number | null
}

export interface ClientResponse {
  id: string
  branchId: string
  whatsappNumber: string
  fullName: string
  clientDNI: string | null
  currentAccountAmount: number
  currentAccountLimit: number | null
  hasCurrentAccount: boolean
  createdAt: string
}

export interface ClientAccountPaymentRequest {
  amount: number
  branchPaymentMethodId: string
  referenceName?: string | null
}

export interface ClientAccountPaymentResponse {
  id: string
  clientId: string
  clientName: string
  amount: number
  paymentType: PaymentType
  referenceName: string | null
  remainingAccountAmount: number
  paidBy: string | null
  paidAt: string
}

// ── BranchPaymentMethod ──────────────────────────────────────────────────

export interface BranchPaymentMethodUpdateRequest {
  percentage: number
  isSurcharge: boolean
}

export interface BranchPaymentMethodActiveUpdateRequest {
  active: boolean
}

export interface BranchPaymentMethodResponse {
  id: string
  branchId: string
  paymentType: PaymentType
  percentage: number
  isSurcharge: boolean
  active: boolean
  createdAt: string
}

// ── Sale ─────────────────────────────────────────────────────────────────

export interface SaleItemRequest {
  productId: string
  quantity: number
}

export interface SaleItemResponse {
  id: string
  productId: string
  productName: string
  quantity: number
  unitPriceAtSale: number
  subtotal: number
}

export interface SalePaymentMethodRequest {
  branchPaymentMethodId: string
  baseAmount: number
  referenceName?: string | null
}

export interface SalePaymentMethodResponse {
  id: string
  branchPaymentMethodId: string
  paymentType: PaymentType
  /** Tal cual lo tipeó el vendedor — nunca ajustado por ningún %. El recargo/descuento vive en SaleResponse.feeAmount, no acá. */
  baseAmount: number
  referenceName: string | null
}

export interface SaleCreateRequest {
  clientId?: string | null
  items: SaleItemRequest[]
  adjustmentAmount?: number | null
  adjustmentDescription?: string | null
  payments: SalePaymentMethodRequest[]
  fiscallyInvoiced?: boolean | null
}

export interface SaleResponse {
  id: string
  branchId: string
  sellerType: SellerType
  sellerId: string
  sellerName: string
  clientId: string | null
  /** productSubtotal + adjustmentAmount ± feeAmount — calculado siempre desde cero, nunca sumando payments. */
  amount: number
  adjustmentAmount: number | null
  adjustmentDescription: string | null
  /** El recargo/descuento único de la venta: un % puro de productSubtotal, independiente de cómo se repartió el pago. null = sin fee. */
  feePaymentType: PaymentType | null
  feePercentage: number | null
  feeIsSurcharge: boolean | null
  feeAmount: number | null
  fiscallyInvoiced: boolean
  saleDate: string
  status: SaleStatus
  cancelledBy: string | null
  items: SaleItemResponse[]
  payments: SalePaymentMethodResponse[]
}

// ── Reportes ─────────────────────────────────────────────────────────────

export interface CashClosingRequest {
  closingDate?: string | null
  countedCashAmount: number
  notes?: string | null
}

export interface CashClosingResponse {
  closingDate: string
  countedCashAmount: number
  expectedCashAmount: number
  difference: number
  notes: string | null
  closedBy: string | null
  closedAt: string
}

export interface PaymentTypeTotalResponse {
  paymentType: PaymentType
  totalAmount: number
  invoicedAmount: number
  notInvoicedAmount: number
}

export interface TransferDetailResponse {
  saleId: string
  amount: number
  referenceName: string | null
}

export interface SaleAdjustmentDetailResponse {
  saleId: string
  saleDate: string
  adjustmentAmount: number
  adjustmentDescription: string
}

export interface CashRegisterReportResponse {
  date: string
  totalsByPaymentType: PaymentTypeTotalResponse[]
  transfers: TransferDetailResponse[]
  adjustments: SaleAdjustmentDetailResponse[]
  closing: CashClosingResponse | null
}

export interface InvoicedTotalsReportItem {
  from: string
  to: string
  invoicedTotal: number
  notInvoicedTotal: number
}

export interface CategorySalesReportItem {
  categoryId: string
  categoryName: string
  totalQuantity: number
  totalRevenue: number
}

export interface TopProductReportItem {
  productId: string
  productName: string
  totalQuantitySold: number
}

export interface TopClientReportItem {
  clientId: string
  clientName: string
  totalAmountSpent: number
}

export interface TopSellerReportItem {
  sellerId: string
  sellerType: SellerType
  sellerName: string
  saleCount: number
}

// ── Errores ──────────────────────────────────────────────────────────────

/**
 * Forma estándar de error devuelta por GlobalExceptionHandler para
 * cualquier request fallido (400/401/403/404/409/500).
 */
export interface ApiErrorBody {
  timestamp: string
  status: number
  error: string
  message: string
  path: string
}
