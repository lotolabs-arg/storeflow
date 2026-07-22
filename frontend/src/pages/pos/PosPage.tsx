import { useEffect, useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { CheckCircle2, Receipt, Trash2 } from 'lucide-react'
import { useAuth } from '@/auth/AuthContext'
import { branchApi, paymentMethodApi, saleApi } from '@/lib/api'
import { extractErrorMessage } from '@/lib/apiClient'
import {
  computeItemSubtotal,
  computeProductSubtotal,
  computeSaleFee,
  formatMoney,
  moneyEquals,
  roundMoney,
} from '@/lib/salePricing'
import { Button, Card, CardBody, Input, useToast } from '@/components/ui'
import type { PaymentType, ProductResponse, SaleCreateRequest, SaleResponse } from '@/types'
import { ProductGrid } from './ProductGrid'
import { TicketPanel } from './TicketPanel'
import { ClientPicker } from './ClientPicker'
import { PaymentMethodsPanel } from './PaymentMethodsPanel'
import { WhatsappReceiptModal } from './WhatsappReceiptModal'
import { CurrentAccountPaymentModal } from './CurrentAccountPaymentModal'
import type { PaymentLine, SelectedClient, TicketLine } from './types'

const PAYMENT_TYPE_LABELS: Record<PaymentType, string> = {
  CASH: 'Efectivo',
  DEBIT: 'Débito',
  CREDIT: 'Crédito',
  TRANSFER: 'Transferencia',
  CURRENT_ACCOUNT: 'Cuenta corriente',
}

export function PosPage() {
  const { session } = useAuth()
  const branchId = session!.branchId!
  const { showToast } = useToast()
  const queryClient = useQueryClient()

  const [lines, setLines] = useState<TicketLine[]>([])
  const [client, setClient] = useState<SelectedClient | null>(null)
  const [payments, setPayments] = useState<PaymentLine[]>([])
  const [fiscallyInvoiced, setFiscallyInvoiced] = useState(false)
  const [adjustmentEnabled, setAdjustmentEnabled] = useState(false)
  const [adjustmentAmount, setAdjustmentAmount] = useState('')
  const [adjustmentDescription, setAdjustmentDescription] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [lastSale, setLastSale] = useState<SaleResponse | null>(null)
  const [receiptModalOpen, setReceiptModalOpen] = useState(false)
  const [receiptWhatsapp, setReceiptWhatsapp] = useState('')
  const [accountPaymentModalOpen, setAccountPaymentModalOpen] = useState(false)

  const methodsQuery = useQuery({
    queryKey: ['payment-methods', branchId, { active: true }],
    queryFn: () => paymentMethodApi.getByBranchId(branchId, true),
  })

  // Solo para el pie de ticket personalizado del comprobante por WhatsApp.
  // GET /api/branches/{id} es SUPER_ADMIN/OWNER únicamente (expone datos del
  // dueño) — un EMPLOYEE arma igual el comprobante, solo que sin el pie
  // personalizado.
  const branchQuery = useQuery({
    queryKey: ['branch', branchId],
    queryFn: () => branchApi.getById(branchId),
    enabled: session?.role === 'OWNER' || session?.role === 'SUPER_ADMIN',
  })

  const productSubtotal = computeProductSubtotal(
    lines.map((line) => computeItemSubtotal(line.product.salePrice, line.quantity)),
  )

  const adjustmentNumber = adjustmentEnabled ? Number(adjustmentAmount) || 0 : 0
  // totalToCover = lo que hay que repartir entre los medios de pago (productos + ajuste).
  // El recargo/descuento NO forma parte de esto — es un valor aparte que se suma/resta recién al final.
  const totalToCover = roundMoney(productSubtotal + adjustmentNumber)

  // Con un solo medio de pago, mantenemos su monto base sincronizado con totalToCover:
  // no tiene sentido pedirle al cajero que reparta manualmente cuando no hay nada que repartir.
  useEffect(() => {
    if (payments.length === 1) {
      setPayments((prev) => [{ ...prev[0], baseAmount: totalToCover.toFixed(2) }])
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [totalToCover])

  // Al cargar los medios de pago activos, arrancamos con uno solo por defecto (preferimos CASH).
  useEffect(() => {
    if (payments.length > 0 || !methodsQuery.data || methodsQuery.data.length === 0) return
    const preferred = methodsQuery.data.find((m) => m.paymentType === 'CASH') ?? methodsQuery.data[0]
    setPayments([
      {
        key: crypto.randomUUID(),
        branchPaymentMethodId: preferred.id,
        paymentType: preferred.paymentType,
        percentage: preferred.percentage,
        isSurcharge: preferred.isSurcharge,
        baseAmount: totalToCover.toFixed(2),
        referenceName: '',
      },
    ])
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [methodsQuery.data])

  function handleSelectProduct(product: ProductResponse) {
    setLines((prev) => {
      const existing = prev.find((l) => l.product.id === product.id)
      if (existing) {
        const newQty = existing.quantity + 1
        if (newQty > product.inStock) {
          showToast('No hay más stock disponible de este producto.', 'error')
          return prev
        }
        return prev.map((l) => (l.product.id === product.id ? { ...l, quantity: newQty } : l))
      }
      if (product.inStock <= 0) {
        showToast('Este producto no tiene stock disponible.', 'error')
        return prev
      }
      return [...prev, { product, quantity: 1 }]
    })
  }

  function handleChangeQuantity(productId: string, quantity: number) {
    setLines((prev) =>
      prev.map((l) => {
        if (l.product.id !== productId) return l
        const clamped = Math.min(Math.max(quantity, 0), l.product.inStock)
        return { ...l, quantity: clamped }
      }),
    )
  }

  function handleRemoveLine(productId: string) {
    setLines((prev) => prev.filter((l) => l.product.id !== productId))
  }

  function resetTicket() {
    setLines([])
    setClient(null)
    setPayments([])
    setFiscallyInvoiced(false)
    setAdjustmentEnabled(false)
    setAdjustmentAmount('')
    setAdjustmentDescription('')
  }

  // Vaciar ticket es una acción explícita del cajero (botón), distinta del
  // vaciado automático que ya ocurre al confirmar una venta — ambas usan
  // resetTicket() porque el resultado es el mismo: ticket y pagos en cero.
  function handleClearTicket() {
    if (lines.length === 0 && payments.length === 0 && !client && !adjustmentEnabled) return
    const confirmed = window.confirm('¿Vaciar el ticket? Se van a perder los productos y pagos cargados.')
    if (!confirmed) return
    resetTicket()
  }

  // Total ingresado = suma de los montos base tipeados por el cajero en cada medio de pago.
  // Tiene que coincidir con totalToCover (productos + ajuste) — es la misma validación que hace el backend.
  const totalIngresado = roundMoney(payments.reduce((sum, p) => sum + (Number(p.baseAmount) || 0), 0))
  const paymentsBalanced = moneyEquals(totalIngresado, totalToCover)

  // El recargo/descuento de la venta es un único valor, calculado como % puro de
  // productSubtotal — JAMÁS depende de cuánto se haya tipeado en ningún medio de pago,
  // ni de totalIngresado. Se recalcula siempre desde cero a partir de productSubtotal
  // y de qué medios de pago están seleccionados (no de sus montos).
  const fee = computeSaleFee(
    payments.map((p) => ({ percentage: p.percentage, isSurcharge: p.isSurcharge })),
    productSubtotal,
  )
  const feeLine =
    !fee || payments.length === 0
      ? null
      : payments.length === 1
        ? payments[0]
        : (payments.find((p) => p.isSurcharge && p.percentage === fee.percentage) ?? null)

  // Total de compra = totalToCover ± fee, calculado siempre desde cero a partir de estos
  // dos componentes — nunca sumando Total ingresado ni acumulando por medio de pago.
  const totalDeCompra = !fee
    ? totalToCover
    : roundMoney(fee.isSurcharge ? totalToCover + fee.amount : totalToCover - fee.amount)

  const usesCurrentAccount = payments.some((p) => p.paymentType === 'CURRENT_ACCOUNT')
  const currentAccountInvalid = usesCurrentAccount && (!client || !client.hasCurrentAccount)

  const adjustmentDescriptionValid = !adjustmentEnabled || adjustmentDescription.trim().length > 0
  const adjustmentAmountValid = !adjustmentEnabled || adjustmentAmount.trim().length > 0

  // Un Owner puede loguearse con la sucursal suspendida/cerrada solo para consultar —
  // el backend ya rechaza la venta (branch.status != ACTIVE), acá replicamos el bloqueo
  // para no dejar que el cajero llene todo el ticket y recién ahí se entere.
  const branchNotOperational = !!session?.branchStatus && session.branchStatus !== 'ACTIVE'

  const canSubmit =
    lines.length > 0 &&
    payments.length > 0 &&
    paymentsBalanced &&
    !currentAccountInvalid &&
    adjustmentDescriptionValid &&
    adjustmentAmountValid &&
    !branchNotOperational &&
    !submitting

  async function handleSubmit() {
    if (!canSubmit) return
    setSubmitting(true)
    try {
      const request: SaleCreateRequest = {
        clientId: client?.id ?? null,
        items: lines.map((l) => ({ productId: l.product.id, quantity: l.quantity })),
        adjustmentAmount: adjustmentEnabled ? Number(adjustmentAmount) : null,
        adjustmentDescription: adjustmentEnabled ? adjustmentDescription.trim() : null,
        payments: payments.map((p) => ({
          branchPaymentMethodId: p.branchPaymentMethodId,
          baseAmount: Number(p.baseAmount),
          referenceName: p.referenceName.trim() || null,
        })),
        fiscallyInvoiced,
      }
      const sale = await saleApi.create(branchId, request)
      showToast(`Venta registrada: ${formatMoney(sale.amount)}`, 'success')
      setLastSale(sale)
      setReceiptWhatsapp(client?.whatsappNumber ?? '')
      setReceiptModalOpen(true)
      resetTicket()
      queryClient.invalidateQueries({ queryKey: ['products', branchId] })
      queryClient.invalidateQueries({ queryKey: ['sales', branchId] })
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="grid h-full grid-cols-1 gap-4 lg:grid-cols-[20%_1fr_1fr] lg:items-start">
      <Card className="flex min-h-[420px] flex-col p-4 lg:h-[calc(100svh-6.5rem)]">
        <ProductGrid
          branchId={branchId}
          onSelect={handleSelectProduct}
          onOpenAccountPayment={() => setAccountPaymentModalOpen(true)}
        />
      </Card>

      <Card className="flex min-h-[300px] flex-col p-4 lg:h-[calc(100svh-6.5rem)]">
        <TicketPanel lines={lines} onChangeQuantity={handleChangeQuantity} onRemove={handleRemoveLine} />
      </Card>

      <Card className="flex flex-col lg:h-[calc(100svh-6.5rem)] lg:overflow-y-auto">
        <CardBody className="flex flex-col gap-4">
          <div>
            <p className="mb-1.5 text-sm font-medium text-neutral-700">Cliente</p>
            <ClientPicker
              branchId={branchId}
              selected={client}
              onSelect={setClient}
              canSearch={session?.role === 'OWNER' || session?.role === 'SUPER_ADMIN' || session?.role === 'EMPLOYEE'}
            />
          </div>

          <div>
            <label className="mb-1.5 flex items-center gap-2 text-sm font-medium text-neutral-700">
              <input
                type="checkbox"
                checked={adjustmentEnabled}
                onChange={(e) => {
                  setAdjustmentEnabled(e.target.checked)
                  if (!e.target.checked) {
                    setAdjustmentAmount('')
                    setAdjustmentDescription('')
                  }
                }}
                className="h-4 w-4 rounded-xs"
              />
              Ajuste de venta
            </label>
            {adjustmentEnabled && (
              <div className="flex items-end gap-2 rounded-md border border-neutral-200 p-3">
                <Input
                  label="Monto (+/-)"
                  type="number"
                  step="0.01"
                  value={adjustmentAmount}
                  onChange={(e) => setAdjustmentAmount(e.target.value)}
                  className="w-40"
                />
                <Input
                  label="Justificación"
                  value={adjustmentDescription}
                  onChange={(e) => setAdjustmentDescription(e.target.value)}
                  className="flex-1"
                />
              </div>
            )}
          </div>

          <div>
            <p className="mb-1.5 text-sm font-medium text-neutral-700">Medios de pago</p>
            <PaymentMethodsPanel
              branchId={branchId}
              totalToCover={totalToCover}
              productSubtotal={productSubtotal}
              payments={payments}
              onChange={setPayments}
            />
            {currentAccountInvalid && (
              <p className="mt-2 text-xs text-danger-600">
                Para cobrar por cuenta corriente necesitás elegir un cliente habilitado.
              </p>
            )}
          </div>

          <label className="flex items-center gap-2 text-sm text-neutral-700">
            <input
              type="checkbox"
              checked={fiscallyInvoiced}
              onChange={(e) => setFiscallyInvoiced(e.target.checked)}
              className="h-4 w-4 rounded-xs"
            />
            Facturar esta venta
          </label>

          <div className="mt-auto flex flex-col gap-3 border-t border-neutral-200 pt-4">
            <div className="flex flex-col gap-1 text-sm">
              <div className="flex items-center justify-between text-neutral-500">
                <span>Subtotal</span>
                <span>{formatMoney(productSubtotal)}</span>
              </div>
              {adjustmentEnabled && adjustmentAmount.trim() !== '' && (
                <div className="flex items-center justify-between text-neutral-500">
                  <span>Ajuste</span>
                  <span>
                    {adjustmentNumber >= 0 ? '+' : '-'}
                    {formatMoney(Math.abs(adjustmentNumber))}
                  </span>
                </div>
              )}
              {fee && (
                <div className="flex items-center justify-between text-neutral-500">
                  <span>
                    {fee.isSurcharge ? 'Recargo' : 'Descuento'} {fee.percentage}%
                    {feeLine ? ` (${PAYMENT_TYPE_LABELS[feeLine.paymentType]})` : ''}
                  </span>
                  <span>
                    {fee.isSurcharge ? '+' : '-'}
                    {formatMoney(fee.amount)}
                  </span>
                </div>
              )}
              <div className="flex items-center justify-between">
                <span className={paymentsBalanced ? 'text-neutral-600' : 'font-medium text-danger-600'}>
                  Total ingresado
                </span>
                <span className={paymentsBalanced ? 'text-neutral-700' : 'font-medium text-danger-600'}>
                  {formatMoney(totalIngresado)}
                </span>
              </div>
            </div>
            <div className="flex items-center justify-between">
              <span className="text-sm font-medium text-neutral-600">Total de compra</span>
              <span className="text-2xl font-semibold text-neutral-900">{formatMoney(totalDeCompra)}</span>
            </div>
            <Button type="button" size="lg" onClick={handleSubmit} disabled={!canSubmit} loading={submitting}>
              <CheckCircle2 size={18} />
              Confirmar venta
            </Button>
            <Button
              type="button"
              size="sm"
              variant="ghost"
              onClick={handleClearTicket}
              disabled={submitting || (lines.length === 0 && payments.length === 0 && !client && !adjustmentEnabled)}
            >
              <Trash2 size={14} />
              Vaciar ticket
            </Button>
            {branchNotOperational ? (
              <p className="text-center text-xs font-medium text-warning-600">
                La sucursal no está activa — no se pueden registrar ventas.
              </p>
            ) : (
              lines.length === 0 && (
                <p className="flex items-center justify-center gap-1.5 text-xs text-neutral-400">
                  <Receipt size={13} /> Agregá productos para poder cobrar
                </p>
              )
            )}
          </div>
        </CardBody>
      </Card>

      <WhatsappReceiptModal
        open={receiptModalOpen}
        onClose={() => setReceiptModalOpen(false)}
        sale={lastSale}
        branchName={session?.branchName ?? 'StoreFlow'}
        ticketFooterText={branchQuery.data?.ticketFooterText ?? null}
        initialWhatsapp={receiptWhatsapp}
      />

      <CurrentAccountPaymentModal
        open={accountPaymentModalOpen}
        onClose={() => setAccountPaymentModalOpen(false)}
        branchId={branchId}
        branchName={session?.branchName ?? 'StoreFlow'}
        ticketFooterText={branchQuery.data?.ticketFooterText ?? null}
      />
    </div>
  )
}
