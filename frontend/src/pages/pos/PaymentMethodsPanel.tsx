import { useQuery } from '@tanstack/react-query'
import { Plus, Trash2 } from 'lucide-react'
import { paymentMethodApi } from '@/lib/api'
import { computeSaleFee, formatMoney, roundMoney } from '@/lib/salePricing'
import { Button, FullPageSpinner, Input, Select } from '@/components/ui'
import type { PaymentType } from '@/types'
import type { PaymentLine } from './types'

interface PaymentMethodsPanelProps {
  branchId: string
  /** Subtotal de productos + el ajuste de venta (si tiene) — lo que hay que repartir entre los medios de pago. */
  totalToCover: number
  /** Subtotal de productos solo (sin el ajuste de venta) — base sobre la que se calcula el recargo único cuando hay 2+ medios. */
  productSubtotal: number
  payments: PaymentLine[]
  onChange: (payments: PaymentLine[]) => void
}

const PAYMENT_TYPE_LABELS: Record<PaymentType, string> = {
  CASH: 'Efectivo',
  DEBIT: 'Débito',
  CREDIT: 'Crédito',
  TRANSFER: 'Transferencia',
  CURRENT_ACCOUNT: 'Cuenta corriente',
}

export function PaymentMethodsPanel({ branchId, totalToCover, productSubtotal, payments, onChange }: PaymentMethodsPanelProps) {
  const methodsQuery = useQuery({
    queryKey: ['payment-methods', branchId, { active: true }],
    queryFn: () => paymentMethodApi.getByBranchId(branchId, true),
  })

  const methods = methodsQuery.data ?? []

  const usedIds = new Set(payments.map((p) => p.branchPaymentMethodId))
  const availableForNewLine = methods.filter((m) => !usedIds.has(m.id))

  function updateLine(key: string, patch: Partial<PaymentLine>) {
    onChange(payments.map((p) => (p.key === key ? { ...p, ...patch } : p)))
  }

  function removeLine(key: string) {
    onChange(payments.filter((p) => p.key !== key))
  }

  function addLine() {
    const method = availableForNewLine[0]
    if (!method) return
    const assignedSoFar = roundMoney(payments.reduce((sum, p) => sum + (Number(p.baseAmount) || 0), 0))
    const remaining = roundMoney(totalToCover - assignedSoFar)
    onChange([
      ...payments,
      {
        key: crypto.randomUUID(),
        branchPaymentMethodId: method.id,
        paymentType: method.paymentType,
        percentage: method.percentage,
        isSurcharge: method.isSurcharge,
        baseAmount: remaining > 0 ? remaining.toFixed(2) : '0.00',
        referenceName: '',
      },
    ])
  }

  function handleMethodChange(key: string, branchPaymentMethodId: string) {
    const method = methods.find((m) => m.id === branchPaymentMethodId)
    if (!method) return
    updateLine(key, {
      branchPaymentMethodId: method.id,
      paymentType: method.paymentType,
      percentage: method.percentage,
      isSurcharge: method.isSurcharge,
    })
  }

  function distributeEvenly() {
    if (payments.length === 0) return
    const share = roundMoney(totalToCover / payments.length)
    const updated = payments.map((p, index) => {
      if (index === payments.length - 1) {
        const usedSoFar = share * (payments.length - 1)
        return { ...p, baseAmount: roundMoney(totalToCover - usedSoFar).toFixed(2) }
      }
      return { ...p, baseAmount: share.toFixed(2) }
    })
    onChange(updated)
  }

  if (methodsQuery.isLoading) return <FullPageSpinner />

  if (methods.length === 0) {
    return (
      <p className="rounded-md border border-dashed border-neutral-300 bg-neutral-50 p-3 text-xs text-neutral-500">
        No hay medios de pago activos configurados para esta sucursal. Configuralos en Configuración → Medios de pago.
      </p>
    )
  }

  // El recargo/descuento es un único valor a nivel de toda la venta — nunca depende
  // de cuánto se tipeó en cada línea. Solo determinamos qué línea "explica" ese % para
  // mostrarlo junto a ella; el monto del fee (feePreview.amount) es siempre sobre
  // productSubtotal, no sobre el baseAmount de esa línea puntual.
  const feePreview = computeSaleFee(
    payments.map((p) => ({ percentage: p.percentage, isSurcharge: p.isSurcharge })),
    productSubtotal,
  )
  const feeLineKey = !feePreview
    ? null
    : payments.length === 1
      ? payments[0].key
      : (payments.find((p) => p.isSurcharge && p.percentage === feePreview.percentage)?.key ?? null)

  return (
    <div className="flex flex-col gap-3">
      {payments.map((line) => {
        const isFeeLine = line.key === feeLineKey

        return (
          <div key={line.key} className="rounded-md border border-neutral-200 p-3">
            <div className="flex items-end gap-2">
              <Select
                label="Medio de pago"
                value={line.branchPaymentMethodId}
                onChange={(e) => handleMethodChange(line.key, e.target.value)}
                className="flex-1"
              >
                {methods
                  .filter((m) => m.id === line.branchPaymentMethodId || !usedIds.has(m.id))
                  .map((m) => (
                    <option key={m.id} value={m.id}>
                      {PAYMENT_TYPE_LABELS[m.paymentType]} ({m.isSurcharge ? '+' : '-'}
                      {m.percentage}%)
                    </option>
                  ))}
              </Select>
              <Input
                label="Monto base"
                type="number"
                step="0.01"
                min={0}
                value={line.baseAmount}
                onChange={(e) => updateLine(line.key, { baseAmount: e.target.value })}
                className="w-28"
              />
              {payments.length > 1 && (
                <button
                  type="button"
                  onClick={() => removeLine(line.key)}
                  className="mb-1.5 shrink-0 rounded-sm p-2 text-neutral-400 hover:bg-danger-50 hover:text-danger-600"
                  aria-label="Quitar medio de pago"
                >
                  <Trash2 size={15} />
                </button>
              )}
            </div>

            {line.paymentType === 'TRANSFER' && (
              <Input
                label="Nombre en el comprobante"
                value={line.referenceName}
                onChange={(e) => updateLine(line.key, { referenceName: e.target.value })}
                className="mt-2"
              />
            )}

            {isFeeLine && feePreview && (
              <>
                <div className="mt-2 flex items-center justify-between text-xs text-neutral-500">
                  <span>
                    {feePreview.isSurcharge ? 'Recargo' : 'Descuento'} {feePreview.percentage}% de toda la venta
                  </span>
                  <span className="font-medium text-neutral-700">
                    {feePreview.isSurcharge ? '+' : '-'}
                    {formatMoney(feePreview.amount)}
                  </span>
                </div>
                <div className="mt-1.5 flex items-center justify-between rounded-sm bg-primary-50 px-2 py-1.5">
                  <span className="text-xs font-medium text-primary-700">Cobrar por este medio</span>
                  <span className="text-sm font-semibold text-primary-700">
                    {formatMoney(
                      roundMoney(
                        (Number(line.baseAmount) || 0) + (feePreview.isSurcharge ? feePreview.amount : -feePreview.amount),
                      ),
                    )}
                  </span>
                </div>
              </>
            )}
            {!isFeeLine && line.percentage > 0 && (
              <p className="mt-2 text-xs text-neutral-400">
                {line.isSurcharge ? 'Recargo' : 'Descuento'} {line.percentage}% no aplica
                {payments.length > 1 ? `: se combina con otro medio de pago${line.isSurcharge ? ' y no tiene el % más alto' : ''}` : ''}.
              </p>
            )}
          </div>
        )
      })}

      <div className="flex items-center gap-2">
        <Button
          type="button"
          variant="outline"
          size="sm"
          onClick={addLine}
          disabled={availableForNewLine.length === 0}
        >
          <Plus size={14} />
          Agregar medio de pago
        </Button>
        {payments.length > 1 && (
          <Button type="button" variant="ghost" size="sm" onClick={distributeEvenly}>
            Repartir por igual
          </Button>
        )}
      </div>
    </div>
  )
}
