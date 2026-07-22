import { useEffect, useState } from 'react'
import { MessageCircle } from 'lucide-react'
import { Button, Input, Modal } from '@/components/ui'
import type { SaleResponse } from '@/types'
import { formatMoney } from '@/lib/salePricing'
import { buildReceiptText, buildWhatsappLink } from './receiptText'

interface WhatsappReceiptModalProps {
  open: boolean
  onClose: () => void
  sale: SaleResponse | null
  branchName: string
  ticketFooterText: string | null
  /** Precargado si la venta tuvo un cliente con WhatsApp cargado; editable igual. */
  initialWhatsapp: string
}

/** Modal post-venta: ofrece mandar el comprobante por WhatsApp vía link `wa.me`, sin APIs pagas de Meta. */
export function WhatsappReceiptModal({
  open,
  onClose,
  sale,
  branchName,
  ticketFooterText,
  initialWhatsapp,
}: WhatsappReceiptModalProps) {
  const [whatsapp, setWhatsapp] = useState(initialWhatsapp)

  useEffect(() => {
    if (open) setWhatsapp(initialWhatsapp)
  }, [open, initialWhatsapp])

  if (!open || !sale) return null

  function handleSend() {
    if (!sale || whatsapp.trim() === '') return
    const message = buildReceiptText(sale, branchName, ticketFooterText)
    window.open(buildWhatsappLink(whatsapp, message), '_blank', 'noopener,noreferrer')
    onClose()
  }

  return (
    <Modal open={open} onClose={onClose} title="Venta registrada" size="sm">
      <div className="flex flex-col gap-4">
        <div className="rounded-md bg-success-50 px-3 py-2 text-center">
          <p className="text-sm text-neutral-600">Total cobrado</p>
          <p className="text-2xl font-semibold text-neutral-900">{formatMoney(sale.amount)}</p>
        </div>

        <Input
          label="WhatsApp del cliente"
          placeholder="+549..."
          value={whatsapp}
          onChange={(e) => setWhatsapp(e.target.value)}
        />

        <div className="flex justify-end gap-2">
          <Button type="button" variant="ghost" onClick={onClose}>
            Cerrar
          </Button>
          <Button type="button" onClick={handleSend} disabled={whatsapp.trim() === ''}>
            <MessageCircle size={16} />
            Enviar comprobante
          </Button>
        </div>
      </div>
    </Modal>
  )
}
