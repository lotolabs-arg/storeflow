import { useState, type FormEvent } from 'react'
import { clientApi } from '@/lib/api'
import { extractErrorMessage } from '@/lib/apiClient'
import { Button, Input, Modal, useToast } from '@/components/ui'

interface NewClientModalProps {
  open: boolean
  onClose: () => void
  onCreated: () => void
  branchId: string
}

/** Alta rápida de cliente (WhatsApp + nombre). Si ya existe con ese WhatsApp, se reutiliza. */
export function NewClientModal({ open, onClose, onCreated, branchId }: NewClientModalProps) {
  const { showToast } = useToast()
  const [whatsappNumber, setWhatsappNumber] = useState('')
  const [fullName, setFullName] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    setError(null)
    setLoading(true)
    try {
      await clientApi.findOrCreate(branchId, { whatsappNumber, fullName })
      showToast('Cliente guardado', 'success')
      setWhatsappNumber('')
      setFullName('')
      onCreated()
      onClose()
    } catch (err) {
      setError(extractErrorMessage(err))
    } finally {
      setLoading(false)
    }
  }

  return (
    <Modal open={open} onClose={onClose} title="Nuevo cliente" size="sm">
      <form onSubmit={handleSubmit} className="flex flex-col gap-4">
        <Input label="WhatsApp" required value={whatsappNumber} onChange={(e) => setWhatsappNumber(e.target.value)} />
        <Input label="Nombre y apellido" required value={fullName} onChange={(e) => setFullName(e.target.value)} />
        {error && <p className="text-sm text-danger-600">{error}</p>}
        <p className="text-xs text-neutral-500">
          Para dar cuenta corriente o cargar el DNI, guardá y después editá el cliente desde la lista.
        </p>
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
