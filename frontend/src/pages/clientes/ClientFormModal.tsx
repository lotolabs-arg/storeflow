import { useEffect, useState, type FormEvent } from 'react'
import { clientApi } from '@/lib/api'
import { extractErrorMessage } from '@/lib/apiClient'
import { Button, Input, Modal, useToast } from '@/components/ui'
import type { ClientResponse } from '@/types'

interface ClientFormModalProps {
  open: boolean
  onClose: () => void
  onSaved: () => void
  client: ClientResponse | null
}

/**
 * Edición de perfil de cliente. whatsappNumber (clave de unificación) y
 * currentAccountAmount (lo maneja el flujo de ventas) no son editables acá.
 */
export function ClientFormModal({ open, onClose, onSaved, client }: ClientFormModalProps) {
  const { showToast } = useToast()
  const [fullName, setFullName] = useState('')
  const [clientDNI, setClientDNI] = useState('')
  const [hasCurrentAccount, setHasCurrentAccount] = useState(false)
  const [currentAccountLimit, setCurrentAccountLimit] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (open && client) {
      setFullName(client.fullName)
      setClientDNI(client.clientDNI ?? '')
      setHasCurrentAccount(client.hasCurrentAccount)
      setCurrentAccountLimit(client.currentAccountLimit != null ? String(client.currentAccountLimit) : '')
      setError(null)
    }
  }, [open, client])

  const dniMissing = hasCurrentAccount && clientDNI.trim() === ''

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    if (!client || dniMissing) return
    setError(null)
    setLoading(true)
    try {
      await clientApi.update(client.id, {
        fullName,
        clientDNI: clientDNI.trim() || null,
        hasCurrentAccount,
        currentAccountLimit: currentAccountLimit.trim() === '' ? null : Number(currentAccountLimit),
      })
      showToast('Cliente actualizado', 'success')
      onSaved()
      onClose()
    } catch (err) {
      setError(extractErrorMessage(err))
    } finally {
      setLoading(false)
    }
  }

  if (!client) return null

  return (
    <Modal open={open} onClose={onClose} title="Editar cliente" size="sm">
      <form onSubmit={handleSubmit} className="flex flex-col gap-4">
        <Input label="WhatsApp" value={client.whatsappNumber} disabled />
        <Input label="Nombre y apellido" required value={fullName} onChange={(e) => setFullName(e.target.value)} />
        <Input
          label={hasCurrentAccount ? 'DNI (obligatorio para cuenta corriente)' : 'DNI (opcional)'}
          value={clientDNI}
          onChange={(e) => setClientDNI(e.target.value)}
          error={dniMissing ? 'El DNI es obligatorio para habilitar cuenta corriente' : undefined}
        />
        <label className="flex items-center gap-2 text-sm text-neutral-700">
          <input
            type="checkbox"
            checked={hasCurrentAccount}
            onChange={(e) => setHasCurrentAccount(e.target.checked)}
            className="h-4 w-4 rounded-xs"
          />
          Habilitado para cuenta corriente
        </label>
        {hasCurrentAccount && (
          <Input
            label="Límite de cuenta corriente (opcional)"
            type="number"
            step="0.01"
            min={0}
            value={currentAccountLimit}
            onChange={(e) => setCurrentAccountLimit(e.target.value)}
            hint="Vacío significa sin límite"
          />
        )}
        {error && <p className="text-sm text-danger-600">{error}</p>}
        <div className="flex justify-end gap-2">
          <Button type="button" variant="ghost" onClick={onClose}>
            Cancelar
          </Button>
          <Button type="submit" loading={loading} disabled={dniMissing}>
            Guardar
          </Button>
        </div>
      </form>
    </Modal>
  )
}
