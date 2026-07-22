import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useNavigate, useParams } from 'react-router-dom'
import { ArrowLeft, Ban } from 'lucide-react'
import { useAuth } from '@/auth/AuthContext'
import { clientApi, saleApi } from '@/lib/api'
import { extractErrorMessage } from '@/lib/apiClient'
import { formatMoney } from '@/lib/salePricing'
import { Badge, Button, Card, CardBody, CardHeader, FullPageSpinner, Modal, PageHeader, useToast } from '@/components/ui'
import type { PaymentType, SaleStatus } from '@/types'

const STATUS_LABEL: Record<SaleStatus, string> = { COMPLETED: 'Completada', CANCELLED: 'Cancelada' }
const PAYMENT_TYPE_LABELS: Record<PaymentType, string> = {
  CASH: 'Efectivo',
  DEBIT: 'Débito',
  CREDIT: 'Crédito',
  TRANSFER: 'Transferencia',
  CURRENT_ACCOUNT: 'Cuenta corriente',
}

function formatDate(iso: string): string {
  return new Date(iso).toLocaleString('es-AR', { dateStyle: 'long', timeStyle: 'short' })
}

export function SaleDetailPage() {
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const { session } = useAuth()
  const { showToast } = useToast()
  const queryClient = useQueryClient()
  const [confirmOpen, setConfirmOpen] = useState(false)
  const [cancelling, setCancelling] = useState(false)

  const saleQuery = useQuery({
    queryKey: ['sale', id],
    queryFn: () => saleApi.getById(id!),
    enabled: !!id,
  })

  const sale = saleQuery.data
  const clientId = sale?.clientId ?? null
  // GET /api/clients/{id} es solo OWNER/SUPER_ADMIN — un EMPLOYEE no puede resolver el nombre.
  const canViewClient = session?.role === 'OWNER' || session?.role === 'SUPER_ADMIN'

  const clientQuery = useQuery({
    queryKey: ['client', clientId],
    queryFn: () => clientApi.getById(clientId!),
    enabled: !!clientId && canViewClient,
  })

  async function handleCancel() {
    if (!sale) return
    setCancelling(true)
    try {
      await saleApi.cancel(sale.id)
      showToast('Venta cancelada. Se repuso el stock afectado.', 'success')
      setConfirmOpen(false)
      queryClient.invalidateQueries({ queryKey: ['sale', sale.id] })
      queryClient.invalidateQueries({ queryKey: ['sales'] })
      queryClient.invalidateQueries({ queryKey: ['products'] })
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    } finally {
      setCancelling(false)
    }
  }

  if (saleQuery.isLoading || !sale) return <FullPageSpinner />

  const canCancel =
    sale.status === 'COMPLETED' &&
    (session?.role === 'OWNER' || session?.role === 'EMPLOYEE' || session?.role === 'SUPER_ADMIN')

  const productSubtotal = sale.items.reduce((sum, item) => sum + item.subtotal, 0)
  const totalIngresado = sale.payments.reduce((sum, p) => sum + p.baseAmount, 0)

  return (
    <div>
      <button
        type="button"
        onClick={() => navigate(-1)}
        className="mb-3 flex items-center gap-1.5 text-sm text-neutral-500 hover:text-neutral-700"
      >
        <ArrowLeft size={15} />
        Volver
      </button>

      <PageHeader
        title={`Venta ${formatDate(sale.saleDate)}`}
        description={sale.fiscallyInvoiced ? 'Facturada' : 'No facturada'}
        actions={
          <>
            <Badge variant={sale.status === 'COMPLETED' ? 'success' : 'danger'}>{STATUS_LABEL[sale.status]}</Badge>
            {canCancel && (
              <Button variant="danger" size="sm" onClick={() => setConfirmOpen(true)}>
                <Ban size={14} />
                Anular venta
              </Button>
            )}
          </>
        }
      />

      <div className="flex flex-col gap-4">
        <Card>
          <CardHeader>
            <h2 className="text-sm font-semibold text-neutral-700">Productos</h2>
          </CardHeader>
          <CardBody className="overflow-x-auto">
            <table className="w-full min-w-[480px] text-sm">
              <thead>
                <tr className="text-left text-xs uppercase tracking-wide text-neutral-500">
                  <th className="pb-2 font-medium">Producto</th>
                  <th className="pb-2 text-right font-medium">Cantidad</th>
                  <th className="pb-2 text-right font-medium">Precio unit.</th>
                  <th className="pb-2 text-right font-medium">Subtotal</th>
                </tr>
              </thead>
              <tbody>
                {sale.items.map((item) => (
                  <tr key={item.id} className="border-t border-neutral-100">
                    <td className="py-2 text-neutral-700">{item.productName}</td>
                    <td className="py-2 text-right text-neutral-600">{item.quantity}</td>
                    <td className="py-2 text-right text-neutral-600">{formatMoney(item.unitPriceAtSale)}</td>
                    <td className="py-2 text-right font-medium text-neutral-800">{formatMoney(item.subtotal)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </CardBody>
        </Card>

        <Card>
          <CardHeader>
            <h2 className="text-sm font-semibold text-neutral-700">Pagado con</h2>
          </CardHeader>
          <CardBody className="flex flex-col gap-2">
            {sale.payments.map((payment) => (
              <div key={payment.id} className="flex items-center justify-between text-sm">
                <div>
                  <span className="font-medium text-neutral-700">{PAYMENT_TYPE_LABELS[payment.paymentType]}</span>
                  {payment.referenceName && (
                    <span className="ml-2 text-xs text-neutral-400">· {payment.referenceName}</span>
                  )}
                </div>
                <span className="font-medium text-neutral-800">{formatMoney(payment.baseAmount)}</span>
              </div>
            ))}
          </CardBody>
        </Card>

        {sale.adjustmentAmount != null && (
          <Card>
            <CardHeader>
              <h2 className="text-sm font-semibold text-neutral-700">Ajuste de venta</h2>
            </CardHeader>
            <CardBody className="flex items-center justify-between text-sm">
              <span className="text-neutral-600">{sale.adjustmentDescription}</span>
              <span
                className={`font-medium ${sale.adjustmentAmount >= 0 ? 'text-success-600' : 'text-danger-600'}`}
              >
                {sale.adjustmentAmount >= 0 ? '+' : '-'}
                {formatMoney(Math.abs(sale.adjustmentAmount))}
              </span>
            </CardBody>
          </Card>
        )}

        {sale.feeAmount != null && (
          <Card>
            <CardHeader>
              <h2 className="text-sm font-semibold text-neutral-700">
                {sale.feeIsSurcharge ? 'Recargo' : 'Descuento'} ({sale.feePercentage}%)
              </h2>
            </CardHeader>
            <CardBody className="flex items-center justify-between text-sm">
              <span className="text-neutral-600">
                {sale.feePaymentType ? `Por ${PAYMENT_TYPE_LABELS[sale.feePaymentType]}` : ''}
              </span>
              <span className={`font-medium ${sale.feeIsSurcharge ? 'text-danger-600' : 'text-success-600'}`}>
                {sale.feeIsSurcharge ? '+' : '-'}
                {formatMoney(sale.feeAmount)}
              </span>
            </CardBody>
          </Card>
        )}

        <Card>
          <CardBody className="flex flex-col gap-2">
            <div className="flex items-center justify-between text-sm">
              <span className="text-neutral-500">Vendedor</span>
              <span className="text-neutral-700">
                {sale.sellerName}
                {sale.sellerId === session?.accountId ? ' (vos)' : ''}
              </span>
            </div>
            <div className="flex items-center justify-between text-sm">
              <span className="text-neutral-500">Cliente</span>
              <span className="text-neutral-700">
                {!clientId
                  ? 'Anónimo'
                  : canViewClient
                    ? (clientQuery.data?.fullName ?? '...')
                    : 'Cliente asociado'}
              </span>
            </div>
            <div className="mt-2 flex flex-col gap-1 border-t border-neutral-200 pt-3 text-sm">
              <div className="flex items-center justify-between text-neutral-500">
                <span>Subtotal</span>
                <span>{formatMoney(productSubtotal)}</span>
              </div>
              <div className="flex items-center justify-between text-neutral-500">
                <span>Total ingresado</span>
                <span>{formatMoney(totalIngresado)}</span>
              </div>
            </div>
            <div className="flex items-center justify-between border-t border-neutral-200 pt-3">
              <span className="text-base font-medium text-neutral-700">Total de compra</span>
              <span className="text-xl font-semibold text-neutral-900">{formatMoney(sale.amount)}</span>
            </div>
          </CardBody>
        </Card>
      </div>

      <Modal open={confirmOpen} onClose={() => setConfirmOpen(false)} title="Anular venta" size="sm">
        <p className="text-sm text-neutral-600">
          Se repondrá el stock de los productos vendidos{sale.clientId ? ' y se revertirá el saldo en cuenta corriente si corresponde' : ''}.
          Esta acción no se puede deshacer. ¿Confirmás la anulación?
        </p>
        <div className="mt-4 flex justify-end gap-2">
          <Button variant="ghost" onClick={() => setConfirmOpen(false)}>
            Cancelar
          </Button>
          <Button variant="danger" onClick={handleCancel} loading={cancelling}>
            Sí, anular
          </Button>
        </div>
      </Modal>
    </div>
  )
}
