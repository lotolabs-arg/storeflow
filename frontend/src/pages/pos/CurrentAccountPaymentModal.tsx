import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { MessageCircle, Search, Wallet } from 'lucide-react'
import { clientApi, paymentMethodApi } from '@/lib/api'
import { extractErrorMessage } from '@/lib/apiClient'
import { formatMoney } from '@/lib/salePricing'
import { Button, Input, Modal, Select, useToast } from '@/components/ui'
import type { ClientAccountPaymentResponse, ClientResponse, PaymentType } from '@/types'
import { buildAccountPaymentReceiptText, buildWhatsappLink } from './receiptText'

interface CurrentAccountPaymentModalProps {
  open: boolean
  onClose: () => void
  branchId: string
  branchName: string
  ticketFooterText: string | null
}

const PAYMENT_TYPE_LABELS: Record<PaymentType, string> = {
  CASH: 'Efectivo',
  DEBIT: 'Débito',
  CREDIT: 'Crédito',
  TRANSFER: 'Transferencia',
  CURRENT_ACCOUNT: 'Cuenta corriente',
}

/**
 * Cobro de una cuenta corriente (fiado), independiente del ticket de venta:
 * buscar al cliente (por nombre/WhatsApp, o tipeando el DNI como si fuera un
 * código de barras + Enter), ver su deuda, y registrar un pago parcial o
 * total con el medio de pago real (nunca CURRENT_ACCOUNT). Al confirmar,
 * ofrece el mismo flujo de comprobante por WhatsApp que una venta.
 */
export function CurrentAccountPaymentModal({
  open,
  onClose,
  branchId,
  branchName,
  ticketFooterText,
}: CurrentAccountPaymentModalProps) {
  const { showToast } = useToast()
  const queryClient = useQueryClient()
  const [search, setSearch] = useState('')
  const [selectedClient, setSelectedClient] = useState<ClientResponse | null>(null)
  const [amount, setAmount] = useState('')
  const [branchPaymentMethodId, setBranchPaymentMethodId] = useState('')
  const [referenceName, setReferenceName] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [completedPayment, setCompletedPayment] = useState<ClientAccountPaymentResponse | null>(null)
  const [whatsapp, setWhatsapp] = useState('')

  const clientsQuery = useQuery({
    queryKey: ['clients', branchId, search, { onlyDebtors: true }],
    queryFn: () => clientApi.getByBranchId(branchId, search || undefined, true),
    enabled: search.trim().length >= 2 && !selectedClient,
  })

  const methodsQuery = useQuery({
    queryKey: ['payment-methods', branchId, { active: true }],
    queryFn: () => paymentMethodApi.getByBranchId(branchId, true),
    enabled: open,
  })

  const collectableMethods = (methodsQuery.data ?? []).filter((m) => m.paymentType !== 'CURRENT_ACCOUNT')

  function reset() {
    setSearch('')
    setSelectedClient(null)
    setAmount('')
    setBranchPaymentMethodId('')
    setReferenceName('')
    setCompletedPayment(null)
    setWhatsapp('')
  }

  function handleClose() {
    reset()
    onClose()
  }

  function handleSearchKeyDown(e: React.KeyboardEvent<HTMLInputElement>) {
    if (e.key !== 'Enter') return
    // Tipear el DNI exacto + Enter selecciona directo, como un código de barras.
    const exactDniMatch = clientsQuery.data?.find((c) => c.clientDNI === search.trim())
    if (exactDniMatch) {
      handleSelectClient(exactDniMatch)
    }
  }

  function handleSelectClient(client: ClientResponse) {
    setSelectedClient(client)
    setWhatsapp(client.whatsappNumber)
    const preferred = collectableMethods.find((m) => m.paymentType === 'CASH') ?? collectableMethods[0]
    setBranchPaymentMethodId(preferred?.id ?? '')
  }

  const amountNumber = Number(amount) || 0
  const balance = selectedClient?.currentAccountAmount ?? 0
  const amountValid = amountNumber > 0 && amountNumber <= balance
  const canSubmit = !!selectedClient && !!branchPaymentMethodId && amountValid && !submitting

  async function handleSubmit() {
    if (!selectedClient || !canSubmit) return
    setSubmitting(true)
    try {
      const payment = await clientApi.payDownAccount(selectedClient.id, {
        amount: amountNumber,
        branchPaymentMethodId,
        referenceName: referenceName.trim() || null,
      })
      showToast(`Pago registrado: ${formatMoney(payment.amount)}`, 'success')
      setCompletedPayment(payment)
      queryClient.invalidateQueries({ queryKey: ['clients', branchId] })
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    } finally {
      setSubmitting(false)
    }
  }

  function handleSendReceipt() {
    if (!completedPayment || whatsapp.trim() === '') return
    const message = buildAccountPaymentReceiptText(completedPayment, branchName, ticketFooterText)
    window.open(buildWhatsappLink(whatsapp, message), '_blank', 'noopener,noreferrer')
    handleClose()
  }

  if (completedPayment) {
    return (
      <Modal open={open} onClose={handleClose} title="Pago registrado" size="sm">
        <div className="flex flex-col gap-4">
          <div className="rounded-md bg-success-50 px-3 py-2 text-center">
            <p className="text-sm text-neutral-600">Monto pagado</p>
            <p className="text-2xl font-semibold text-neutral-900">{formatMoney(completedPayment.amount)}</p>
            <p className="mt-1 text-xs text-neutral-500">
              Saldo restante: {formatMoney(completedPayment.remainingAccountAmount)}
            </p>
          </div>

          <Input
            label="WhatsApp del cliente"
            placeholder="+549..."
            value={whatsapp}
            onChange={(e) => setWhatsapp(e.target.value)}
          />

          <div className="flex justify-end gap-2">
            <Button type="button" variant="ghost" onClick={handleClose}>
              Cerrar
            </Button>
            <Button type="button" onClick={handleSendReceipt} disabled={whatsapp.trim() === ''}>
              <MessageCircle size={16} />
              Enviar comprobante
            </Button>
          </div>
        </div>
      </Modal>
    )
  }

  return (
    <Modal open={open} onClose={handleClose} title="Cobrar cuenta corriente" size="sm">
      <div className="flex flex-col gap-4">
        {!selectedClient ? (
          <div className="flex flex-col gap-2">
            <Input
              label="Buscar cliente"
              placeholder="Nombre, WhatsApp o DNI (Enter para código de barras)..."
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              onKeyDown={handleSearchKeyDown}
            />
            {search.trim().length >= 2 && (
              <div className="max-h-48 overflow-y-auto rounded-md border border-neutral-200">
                {clientsQuery.isLoading && <p className="p-2 text-xs text-neutral-400">Buscando...</p>}
                {clientsQuery.data?.length === 0 && (
                  <p className="flex items-center gap-1.5 p-2 text-xs text-neutral-400">
                    <Search size={12} /> Sin clientes con cuenta corriente que coincidan
                  </p>
                )}
                {clientsQuery.data?.map((client) => (
                  <button
                    key={client.id}
                    type="button"
                    onClick={() => handleSelectClient(client)}
                    className="flex w-full items-center justify-between px-3 py-2 text-left hover:bg-neutral-50"
                  >
                    <span>
                      <span className="block text-sm text-neutral-800">{client.fullName}</span>
                      <span className="block text-xs text-neutral-400">
                        {client.whatsappNumber}
                        {client.clientDNI ? ` · DNI ${client.clientDNI}` : ''}
                      </span>
                    </span>
                    <span className="text-sm font-medium text-danger-600">
                      {formatMoney(client.currentAccountAmount)}
                    </span>
                  </button>
                ))}
              </div>
            )}
          </div>
        ) : (
          <>
            <div className="flex items-center justify-between rounded-md border border-neutral-200 bg-neutral-50 px-3 py-2">
              <div>
                <p className="text-sm font-medium text-neutral-800">{selectedClient.fullName}</p>
                <p className="text-xs text-neutral-400">{selectedClient.whatsappNumber}</p>
              </div>
              <button
                type="button"
                onClick={() => {
                  setSelectedClient(null)
                  setAmount('')
                }}
                className="text-xs font-medium text-primary-600 hover:underline"
              >
                Cambiar
              </button>
            </div>

            <div className="rounded-md bg-danger-50 px-3 py-2 text-center">
              <p className="text-sm text-neutral-600">Deuda actual</p>
              <p className="text-xl font-semibold text-danger-600">{formatMoney(balance)}</p>
            </div>

            <div className="flex items-end gap-2">
              <Input
                label="Monto a pagar"
                type="number"
                step="0.01"
                min={0}
                value={amount}
                onChange={(e) => setAmount(e.target.value)}
                className="flex-1"
              />
              <Button type="button" variant="outline" size="md" onClick={() => setAmount(balance.toFixed(2))}>
                Pagar todo
              </Button>
            </div>
            {amount.trim() !== '' && !amountValid && (
              <p className="text-xs text-danger-600">El monto debe ser mayor a $0 y no superar la deuda.</p>
            )}

            {collectableMethods.length === 0 ? (
              <p className="rounded-md border border-dashed border-neutral-300 bg-neutral-50 p-3 text-xs text-neutral-500">
                No hay medios de pago activos configurados para esta sucursal.
              </p>
            ) : (
              <Select
                label="Medio de pago"
                value={branchPaymentMethodId}
                onChange={(e) => setBranchPaymentMethodId(e.target.value)}
              >
                {collectableMethods.map((m) => (
                  <option key={m.id} value={m.id}>
                    {PAYMENT_TYPE_LABELS[m.paymentType]}
                  </option>
                ))}
              </Select>
            )}

            {methodsQuery.data?.find((m) => m.id === branchPaymentMethodId)?.paymentType === 'TRANSFER' && (
              <Input
                label="Nombre en el comprobante"
                value={referenceName}
                onChange={(e) => setReferenceName(e.target.value)}
              />
            )}

            <div className="flex justify-end gap-2 border-t border-neutral-200 pt-3">
              <Button type="button" variant="ghost" onClick={handleClose}>
                Cancelar
              </Button>
              <Button type="button" onClick={handleSubmit} disabled={!canSubmit} loading={submitting}>
                <Wallet size={16} />
                Confirmar pago
              </Button>
            </div>
          </>
        )}
      </div>
    </Modal>
  )
}
