import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Pencil } from 'lucide-react'
import { paymentMethodApi } from '@/lib/api'
import { extractErrorMessage } from '@/lib/apiClient'
import { Badge, Card, FullPageSpinner, useToast } from '@/components/ui'
import type { BranchPaymentMethodResponse, PaymentType } from '@/types'
import { PaymentMethodFormModal } from './PaymentMethodFormModal'

const PAYMENT_TYPE_LABELS: Record<PaymentType, string> = {
  CASH: 'Efectivo',
  DEBIT: 'Débito',
  CREDIT: 'Crédito',
  TRANSFER: 'Transferencia',
  CURRENT_ACCOUNT: 'Cuenta corriente',
}

export function PaymentMethodsTab({ branchId }: { branchId: string }) {
  const { showToast } = useToast()
  const queryClient = useQueryClient()
  const [editing, setEditing] = useState<BranchPaymentMethodResponse | null>(null)

  const methodsQuery = useQuery({
    queryKey: ['payment-methods', branchId, { active: null }],
    queryFn: () => paymentMethodApi.getByBranchId(branchId),
  })

  function invalidate() {
    queryClient.invalidateQueries({ queryKey: ['payment-methods', branchId] })
  }

  async function toggleActive(method: BranchPaymentMethodResponse) {
    try {
      await paymentMethodApi.updateActive(branchId, method.paymentType, { active: !method.active })
      showToast(method.active ? 'Medio de pago desactivado' : 'Medio de pago activado', 'success')
      invalidate()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const methods = [...(methodsQuery.data ?? [])].sort((a, b) => a.paymentType.localeCompare(b.paymentType))

  if (methodsQuery.isLoading) return <FullPageSpinner />

  return (
    <>
      <Card className="overflow-x-auto">
        <table className="w-full min-w-[520px] text-sm">
          <thead>
            <tr className="border-b border-neutral-200 text-left text-xs uppercase tracking-wide text-neutral-500">
              <th className="px-4 py-3 font-medium">Medio de pago</th>
              <th className="px-4 py-3 font-medium">Ajuste</th>
              <th className="px-4 py-3 font-medium">Estado</th>
              <th className="px-4 py-3 text-right font-medium">Acciones</th>
            </tr>
          </thead>
          <tbody>
            {methods.map((method) => (
              <tr key={method.id} className="border-b border-neutral-100 last:border-0">
                <td className="px-4 py-3 font-medium text-neutral-800">{PAYMENT_TYPE_LABELS[method.paymentType]}</td>
                <td className="px-4 py-3 text-neutral-600">
                  {method.isSurcharge ? 'Recargo' : 'Descuento'} {method.percentage}%
                </td>
                <td className="px-4 py-3">
                  <Badge variant={method.active ? 'success' : 'neutral'}>
                    {method.active ? 'Activo' : 'Inactivo'}
                  </Badge>
                </td>
                <td className="px-4 py-3">
                  <div className="flex justify-end gap-2">
                    <button
                      type="button"
                      onClick={() => setEditing(method)}
                      className="rounded-sm p-1.5 text-neutral-400 hover:bg-neutral-100 hover:text-neutral-700"
                      aria-label="Editar"
                    >
                      <Pencil size={15} />
                    </button>
                    <button
                      type="button"
                      onClick={() => toggleActive(method)}
                      className="text-xs font-medium text-primary-600 hover:underline"
                    >
                      {method.active ? 'Desactivar' : 'Activar'}
                    </button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </Card>

      <PaymentMethodFormModal
        open={!!editing}
        onClose={() => setEditing(null)}
        onSaved={invalidate}
        branchId={branchId}
        method={editing}
      />
    </>
  )
}
