import { useState, type FormEvent } from 'react'
import { Button, Input, Modal, useToast } from '@/components/ui'
import { useAuth } from '@/auth/AuthContext'
import { employeeApi, ownerApi } from '@/lib/api'
import { extractErrorMessage } from '@/lib/apiClient'

interface ChangePasswordModalProps {
  open: boolean
  onClose: () => void
}

/**
 * Cambio de contraseña autoservicio, disponible para Owner y Employee desde
 * cualquier pantalla (ver botón en el Topbar). SUPER_ADMIN no tiene
 * contraseña propia — entra siempre por Google — así que este modal nunca
 * se ofrece para ese rol.
 */
export function ChangePasswordModal({ open, onClose }: ChangePasswordModalProps) {
  const { session } = useAuth()
  const { showToast } = useToast()

  const [oldPassword, setOldPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  function reset() {
    setOldPassword('')
    setNewPassword('')
    setConfirmPassword('')
    setError(null)
  }

  function handleClose() {
    reset()
    onClose()
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    setError(null)

    if (newPassword.length < 8) {
      setError('La nueva contraseña debe tener al menos 8 caracteres')
      return
    }
    if (newPassword !== confirmPassword) {
      setError('Las contraseñas nuevas no coinciden')
      return
    }
    if (!session?.accountId || !session.role || session.role === 'SUPER_ADMIN') return

    setLoading(true)
    try {
      if (session.role === 'OWNER') {
        await ownerApi.changePassword(session.accountId, { oldPassword, newPassword })
      } else {
        await employeeApi.changePassword(session.accountId, { oldPassword, newPassword })
      }
      showToast('Contraseña actualizada correctamente', 'success')
      handleClose()
    } catch (err) {
      setError(extractErrorMessage(err))
    } finally {
      setLoading(false)
    }
  }

  return (
    <Modal open={open} onClose={handleClose} title="Cambiar contraseña" size="sm">
      <form onSubmit={handleSubmit} className="flex flex-col gap-4">
        <Input
          label="Contraseña actual"
          type="password"
          required
          autoComplete="current-password"
          value={oldPassword}
          onChange={(e) => setOldPassword(e.target.value)}
        />
        <Input
          label="Nueva contraseña"
          type="password"
          required
          minLength={8}
          hint="Mínimo 8 caracteres"
          autoComplete="new-password"
          value={newPassword}
          onChange={(e) => setNewPassword(e.target.value)}
        />
        <Input
          label="Confirmar nueva contraseña"
          type="password"
          required
          autoComplete="new-password"
          value={confirmPassword}
          onChange={(e) => setConfirmPassword(e.target.value)}
        />
        {error && <p className="text-sm text-danger-600">{error}</p>}
        <div className="flex justify-end gap-2 pt-2">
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
