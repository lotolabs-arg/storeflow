import { useState, type FormEvent } from 'react'
import { ownerApi } from '@/lib/api'
import { extractErrorMessage } from '@/lib/apiClient'
import { Button, Input, Modal, useToast } from '@/components/ui'
import type { OwnerResponse } from '@/types'

interface ResetOwnerPasswordModalProps {
  open: boolean
  onClose: () => void
  owner: OwnerResponse | null
}

export function ResetOwnerPasswordModal({ open, onClose, owner }: ResetOwnerPasswordModalProps) {
  const { showToast } = useToast()
  const [newPassword, setNewPassword] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  function handleClose() {
    setNewPassword('')
    setError(null)
    onClose()
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    if (!owner) return
    setError(null)
    setLoading(true)
    try {
      await ownerApi.resetPassword(owner.id, { newPassword })
      showToast(`Contraseña de ${owner.fullName} actualizada`, 'success')
      handleClose()
    } catch (err) {
      setError(extractErrorMessage(err))
    } finally {
      setLoading(false)
    }
  }

  if (!owner) return null

  return (
    <Modal open={open} onClose={handleClose} title={`Resetear contraseña — ${owner.fullName}`} size="sm">
      <form onSubmit={handleSubmit} className="flex flex-col gap-4">
        <Input
          label="Nueva contraseña"
          type="password"
          required
          minLength={8}
          hint="Mínimo 8 caracteres"
          value={newPassword}
          onChange={(e) => setNewPassword(e.target.value)}
        />
        {error && <p className="text-sm text-danger-600">{error}</p>}
        <div className="flex justify-end gap-2">
          <Button type="button" variant="ghost" onClick={handleClose}>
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
