import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import { branchApi } from '@/lib/api'
import { extractErrorMessage } from '@/lib/apiClient'
import { Button, Input, Modal, useToast } from '@/components/ui'

interface BranchFormModalProps {
  open: boolean
  onClose: () => void
}

/** Alta de una sucursal nueva junto con su Owner, en una sola transacción del backend. */
export function BranchFormModal({ open, onClose }: BranchFormModalProps) {
  const { showToast } = useToast()
  const navigate = useNavigate()

  const [ownerCUIL, setOwnerCUIL] = useState('')
  const [branchName, setBranchName] = useState('')
  const [fiscalAddress, setFiscalAddress] = useState('')
  const [ownerFullName, setOwnerFullName] = useState('')
  const [ownerEmail, setOwnerEmail] = useState('')
  const [ownerPassword, setOwnerPassword] = useState('')
  const [ownerPhone, setOwnerPhone] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  function reset() {
    setOwnerCUIL('')
    setBranchName('')
    setFiscalAddress('')
    setOwnerFullName('')
    setOwnerEmail('')
    setOwnerPassword('')
    setOwnerPhone('')
    setError(null)
  }

  function handleClose() {
    reset()
    onClose()
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    setError(null)
    setLoading(true)
    try {
      const branch = await branchApi.create({
        ownerCUIL,
        branchName,
        fiscalAddress,
        latitude: null,
        longitude: null,
        allowNegativeStock: false,
        owner: { fullName: ownerFullName, email: ownerEmail, password: ownerPassword, telephoneNumber: ownerPhone },
      })
      showToast('Sucursal creada', 'success')
      handleClose()
      navigate(`/admin/sucursales/${branch.id}`)
    } catch (err) {
      setError(extractErrorMessage(err))
    } finally {
      setLoading(false)
    }
  }

  return (
    <Modal open={open} onClose={handleClose} title="Nueva sucursal" size="md">
      <form onSubmit={handleSubmit} className="flex flex-col gap-4">
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <Input label="CUIL del dueño" required value={ownerCUIL} onChange={(e) => setOwnerCUIL(e.target.value)} />
          <Input label="Nombre de la sucursal" required value={branchName} onChange={(e) => setBranchName(e.target.value)} />
          <Input
            label="Dirección fiscal"
            required
            value={fiscalAddress}
            onChange={(e) => setFiscalAddress(e.target.value)}
            className="sm:col-span-2"
          />
        </div>

        <div className="border-t border-neutral-200 pt-4">
          <p className="mb-3 text-sm font-medium text-neutral-700">Datos del dueño</p>
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <Input label="Nombre y apellido" required value={ownerFullName} onChange={(e) => setOwnerFullName(e.target.value)} />
            <Input label="Teléfono" required value={ownerPhone} onChange={(e) => setOwnerPhone(e.target.value)} />
            <Input label="Email" type="email" required value={ownerEmail} onChange={(e) => setOwnerEmail(e.target.value)} />
            <Input
              label="Contraseña inicial"
              type="password"
              required
              minLength={8}
              hint="Mínimo 8 caracteres"
              value={ownerPassword}
              onChange={(e) => setOwnerPassword(e.target.value)}
            />
          </div>
        </div>

        {error && <p className="text-sm text-danger-600">{error}</p>}

        <div className="flex justify-end gap-2 border-t border-neutral-200 pt-3">
          <Button type="button" variant="ghost" onClick={handleClose}>
            Cancelar
          </Button>
          <Button type="submit" loading={loading}>
            Crear sucursal
          </Button>
        </div>
      </form>
    </Modal>
  )
}
