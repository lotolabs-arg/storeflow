import { useEffect, useState, type FormEvent } from 'react'
import { paymentMethodApi } from '@/lib/api'
import { extractErrorMessage } from '@/lib/apiClient'
import { Button, Input, Modal, Select, useToast } from '@/components/ui'
import type { BranchPaymentMethodResponse, PaymentType } from '@/types'

interface PaymentMethodFormModalProps {
  open: boolean
  onClose: () => void
  onSaved: () => void
  branchId: string
  method: BranchPaymentMethodResponse | null
}

const PAYMENT_TYPE_LABELS: Record<PaymentType, string> = {
  CASH: 'Efectivo',
  DEBIT: 'Débito',
  CREDIT: 'Crédito',
  TRANSFER: 'Transferencia',
  CURRENT_ACCOUNT: 'Cuenta corriente',
}

export function PaymentMethodFormModal({ open, onClose, onSaved, branchId, method }: PaymentMethodFormModalProps) {
  const { showToast } = useToast()
  const [percentage, setPercentage] = useState('')
  const [isSurcharge, setIsSurcharge] = useState(false)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (open && method) {
      setPercentage(String(method.percentage))
      setIsSurcharge(method.isSurcharge)
      setError(null)
    }
  }, [open, method])

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    if (!method) return
    setError(null)
    setLoading(true)
    try {
      await paymentMethodApi.update(branchId, method.paymentType, {
        percentage: Number(percentage) || 0,
        isSurcharge,
      })
      showToast('Medio de pago actualizado', 'success')
      onSaved()
      onClose()
    } catch (err) {
      setError(extractErrorMessage(err))
    } finally {
      setLoading(false)
    }
  }

  if (!method) return null

  return (
    <Modal open={open} onClose={onClose} title={PAYMENT_TYPE_LABELS[method.paymentType]} size="sm">
      <form onSubmit={handleSubmit} className="flex flex-col gap-4">
        <div className="flex gap-2">
          <Input
            label="Porcentaje"
            type="number"
            step="0.01"
            min={0}
            required
            value={percentage}
            onChange={(e) => setPercentage(e.target.value)}
            className="w-28"
          />
          <Select label="Tipo" value={isSurcharge ? 'surcharge' : 'discount'} onChange={(e) => setIsSurcharge(e.target.value === 'surcharge')} className="flex-1">
            <option value="discount">Descuento</option>
            <option value="surcharge">Recargo</option>
          </Select>
        </div>
        {error && <p className="text-sm text-danger-600">{error}</p>}
        <div className="flex justify-end gap-2">
          <Button type="button" variant="ghost" onClick={onClose}>
            Cancelar
          </Button>
          <Button type="submit" loading={loading}>
            Guardar
          </Button>
        </div>
      </form>
    </Modal>
  )
}
