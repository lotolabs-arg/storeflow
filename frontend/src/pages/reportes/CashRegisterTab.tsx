import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Lock } from 'lucide-react'
import { useAuth } from '@/auth/AuthContext'
import { reportApi } from '@/lib/api'
import { extractErrorMessage } from '@/lib/apiClient'
import { formatMoney } from '@/lib/salePricing'
import { Badge, Button, Card, CardBody, CardHeader, FullPageSpinner, Input, Modal, Textarea, useToast } from '@/components/ui'
import type { PaymentType } from '@/types'

const PAYMENT_TYPE_LABELS: Record<PaymentType, string> = {
  CASH: 'Efectivo',
  DEBIT: 'Débito',
  CREDIT: 'Crédito',
  TRANSFER: 'Transferencia',
  CURRENT_ACCOUNT: 'Cuenta corriente',
}

function todayISO(): string {
  return new Date().toISOString().slice(0, 10)
}

function formatTime(iso: string): string {
  return new Date(iso).toLocaleTimeString('es-AR', { hour: '2-digit', minute: '2-digit' })
}

export function CashRegisterTab({ branchId: branchIdProp }: { branchId?: string } = {}) {
  const { session } = useAuth()
  const branchId = branchIdProp ?? session!.branchId!
  const { showToast } = useToast()
  const queryClient = useQueryClient()

  const [date, setDate] = useState(todayISO())
  const [closeModalOpen, setCloseModalOpen] = useState(false)
  const [countedCash, setCountedCash] = useState('')
  const [notes, setNotes] = useState('')
  const [closing, setClosing] = useState(false)

  const reportQuery = useQuery({
    queryKey: ['cash-register-report', branchId, date],
    queryFn: () => reportApi.getCashRegister(branchId, date),
  })

  const historyQuery = useQuery({
    queryKey: ['cash-register-history', branchId, date],
    queryFn: () => reportApi.getCashClosingHistory(branchId, date),
  })

  async function handleClose() {
    setClosing(true)
    try {
      await reportApi.closeCashRegister(branchId, {
        closingDate: date,
        countedCashAmount: Number(countedCash) || 0,
        notes: notes.trim() || null,
      })
      showToast('Arqueo cerrado correctamente', 'success')
      setCloseModalOpen(false)
      setCountedCash('')
      setNotes('')
      queryClient.invalidateQueries({ queryKey: ['cash-register-report', branchId] })
      queryClient.invalidateQueries({ queryKey: ['cash-register-history', branchId] })
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    } finally {
      setClosing(false)
    }
  }

  const report = reportQuery.data
  const history = historyQuery.data ?? []

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-end gap-3">
        <Input label="Fecha" type="date" value={date} onChange={(e) => setDate(e.target.value)} className="w-44" />
        <Button variant="outline" size="md" onClick={() => setCloseModalOpen(true)}>
          <Lock size={15} />
          {report?.closing ? 'Volver a cerrar caja' : 'Cerrar caja'}
        </Button>
      </div>

      {reportQuery.isLoading || !report ? (
        <FullPageSpinner />
      ) : (
        <>
          <Card>
            <CardHeader>
              <h2 className="text-sm font-semibold text-neutral-700">Totales por medio de pago</h2>
            </CardHeader>
            <CardBody className="overflow-x-auto">
              {report.totalsByPaymentType.length === 0 ? (
                <p className="text-sm text-neutral-400">No hubo ventas completadas este día.</p>
              ) : (
                <table className="w-full min-w-[420px] text-sm">
                  <thead>
                    <tr className="text-left text-xs uppercase tracking-wide text-neutral-500">
                      <th className="pb-2 font-medium">Medio de pago</th>
                      <th className="pb-2 text-right font-medium">Total</th>
                      <th className="pb-2 text-right font-medium">Facturado</th>
                      <th className="pb-2 text-right font-medium">No facturado</th>
                    </tr>
                  </thead>
                  <tbody>
                    {report.totalsByPaymentType.map((t) => (
                      <tr key={t.paymentType} className="border-t border-neutral-100">
                        <td className="py-2 text-neutral-600">{PAYMENT_TYPE_LABELS[t.paymentType]}</td>
                        <td className="py-2 text-right font-medium text-neutral-800">{formatMoney(t.totalAmount)}</td>
                        <td className="py-2 text-right text-neutral-600">{formatMoney(t.invoicedAmount)}</td>
                        <td className="py-2 text-right text-neutral-600">{formatMoney(t.notInvoicedAmount)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
            </CardBody>
          </Card>

          {report.adjustments.length > 0 && (
            <Card>
              <CardHeader>
                <h2 className="text-sm font-semibold text-neutral-700">Ajustes del día</h2>
              </CardHeader>
              <CardBody className="flex flex-col gap-2">
                {report.adjustments.map((adjustment) => (
                  <div key={adjustment.saleId} className="flex items-center justify-between gap-3 text-sm">
                    <div className="min-w-0">
                      <span className="text-neutral-500">{formatTime(adjustment.saleDate)}</span>
                      <span className="ml-2 truncate text-neutral-600">{adjustment.adjustmentDescription}</span>
                    </div>
                    <span
                      className={`shrink-0 font-medium ${adjustment.adjustmentAmount >= 0 ? 'text-success-600' : 'text-danger-600'}`}
                    >
                      {adjustment.adjustmentAmount >= 0 ? '+' : '-'}
                      {formatMoney(Math.abs(adjustment.adjustmentAmount))}
                    </span>
                  </div>
                ))}
              </CardBody>
            </Card>
          )}

          {report.transfers.length > 0 && (
            <Card>
              <CardHeader>
                <h2 className="text-sm font-semibold text-neutral-700">Transferencias</h2>
              </CardHeader>
              <CardBody className="flex flex-col gap-2">
                {report.transfers.map((transfer, index) => (
                  <div key={`${transfer.saleId}-${index}`} className="flex items-center justify-between text-sm">
                    <span className="text-neutral-600">{transfer.referenceName || 'Sin nombre'}</span>
                    <span className="font-medium text-neutral-800">{formatMoney(transfer.amount)}</span>
                  </div>
                ))}
              </CardBody>
            </Card>
          )}

          <Card>
            <CardHeader className="flex items-center justify-between">
              <h2 className="text-sm font-semibold text-neutral-700">Arqueo de caja</h2>
              {report.closing && <Badge variant="success">Cerrado</Badge>}
            </CardHeader>
            <CardBody>
              {report.closing ? (
                <div className="flex flex-col gap-2 text-sm">
                  <div className="flex justify-between">
                    <span className="text-neutral-500">Contado</span>
                    <span className="font-medium text-neutral-800">{formatMoney(report.closing.countedCashAmount)}</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-neutral-500">Esperado (efectivo)</span>
                    <span className="font-medium text-neutral-800">{formatMoney(report.closing.expectedCashAmount)}</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-neutral-500">Diferencia</span>
                    <span
                      className={`font-medium ${report.closing.difference === 0 ? 'text-success-600' : 'text-danger-600'}`}
                    >
                      {formatMoney(report.closing.difference)}
                    </span>
                  </div>
                  {report.closing.notes && (
                    <p className="mt-1 rounded-md bg-neutral-50 p-2 text-xs text-neutral-600">{report.closing.notes}</p>
                  )}
                </div>
              ) : (
                <p className="text-sm text-neutral-400">Todavía no se registró el arqueo físico de este día.</p>
              )}
            </CardBody>
          </Card>

          {history.length > 1 && (
            <Card>
              <CardHeader>
                <h2 className="text-sm font-semibold text-neutral-700">Historial de cierres del día</h2>
              </CardHeader>
              <CardBody className="overflow-x-auto">
                <table className="w-full min-w-[480px] text-sm">
                  <thead>
                    <tr className="text-left text-xs uppercase tracking-wide text-neutral-500">
                      <th className="pb-2 font-medium">Hora</th>
                      <th className="pb-2 text-right font-medium">Contado</th>
                      <th className="pb-2 text-right font-medium">Esperado</th>
                      <th className="pb-2 text-right font-medium">Diferencia</th>
                      <th className="pb-2 font-medium">Notas</th>
                    </tr>
                  </thead>
                  <tbody>
                    {history.map((entry, index) => (
                      <tr key={`${entry.closedAt}-${index}`} className="border-t border-neutral-100">
                        <td className="py-2 text-neutral-600">{formatTime(entry.closedAt)}</td>
                        <td className="py-2 text-right text-neutral-800">{formatMoney(entry.countedCashAmount)}</td>
                        <td className="py-2 text-right text-neutral-600">{formatMoney(entry.expectedCashAmount)}</td>
                        <td
                          className={`py-2 text-right font-medium ${entry.difference === 0 ? 'text-success-600' : 'text-danger-600'}`}
                        >
                          {formatMoney(entry.difference)}
                        </td>
                        <td className="py-2 max-w-[200px] truncate text-neutral-500">{entry.notes || '—'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </CardBody>
            </Card>
          )}
        </>
      )}

      <Modal open={closeModalOpen} onClose={() => setCloseModalOpen(false)} title="Cerrar caja" size="sm">
        <div className="flex flex-col gap-4">
          <Input
            label="Efectivo contado"
            type="number"
            step="0.01"
            min={0}
            value={countedCash}
            onChange={(e) => setCountedCash(e.target.value)}
          />
          <Textarea
            label="Notas (opcional)"
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            placeholder="Explicá alguna diferencia si la hay"
          />
          <div className="flex justify-end gap-2">
            <Button variant="ghost" onClick={() => setCloseModalOpen(false)}>
              Cancelar
            </Button>
            <Button onClick={handleClose} loading={closing}>
              Confirmar cierre
            </Button>
          </div>
        </div>
      </Modal>
    </div>
  )
}
