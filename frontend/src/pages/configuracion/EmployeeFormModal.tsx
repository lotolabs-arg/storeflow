import { useEffect, useState, type FormEvent } from 'react'
import { employeeApi } from '@/lib/api'
import { extractErrorMessage } from '@/lib/apiClient'
import { Button, Input, Modal, useToast } from '@/components/ui'
import type { EmployeeResponse } from '@/types'

interface EmployeeFormModalProps {
  open: boolean
  onClose: () => void
  onSaved: () => void
  branchId: string
  /** null = alta de un empleado nuevo */
  employee: EmployeeResponse | null
}

export function EmployeeFormModal({ open, onClose, onSaved, branchId, employee }: EmployeeFormModalProps) {
  const { showToast } = useToast()
  const [fullName, setFullName] = useState('')
  const [cuil, setCuil] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [telephoneNumber, setTelephoneNumber] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (!open) return
    setError(null)
    if (employee) {
      setFullName(employee.fullName)
      setTelephoneNumber(employee.telephoneNumber)
      setCuil(employee.CUIL)
      setEmail(employee.email)
      setPassword('')
    } else {
      setFullName('')
      setCuil('')
      setEmail('')
      setPassword('')
      setTelephoneNumber('')
    }
  }, [open, employee])

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    setError(null)
    setLoading(true)
    try {
      if (employee) {
        await employeeApi.update(employee.id, { fullName, telephoneNumber })
        showToast('Empleado actualizado', 'success')
      } else {
        await employeeApi.create(branchId, { fullName, CUIL: cuil, email, password, telephoneNumber })
        showToast('Empleado creado', 'success')
      }
      onSaved()
      onClose()
    } catch (err) {
      setError(extractErrorMessage(err))
    } finally {
      setLoading(false)
    }
  }

  return (
    <Modal open={open} onClose={onClose} title={employee ? 'Editar empleado' : 'Nuevo empleado'} size="sm">
      <form onSubmit={handleSubmit} className="flex flex-col gap-4">
        <Input label="Nombre y apellido" required value={fullName} onChange={(e) => setFullName(e.target.value)} />
        <Input label="Teléfono" required value={telephoneNumber} onChange={(e) => setTelephoneNumber(e.target.value)} />
        {!employee && (
          <>
            <Input label="CUIL" required value={cuil} onChange={(e) => setCuil(e.target.value)} />
            <Input label="Email" type="email" required value={email} onChange={(e) => setEmail(e.target.value)} />
            <Input
              label="Contraseña"
              type="password"
              required
              minLength={8}
              hint="Mínimo 8 caracteres"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          </>
        )}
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
