import { useEffect, useState, type FormEvent } from 'react'
import { categoryApi } from '@/lib/api'
import { extractErrorMessage } from '@/lib/apiClient'
import { Button, Input, Modal, useToast } from '@/components/ui'
import type { CategoryResponse } from '@/types'

interface CategoryFormModalProps {
  open: boolean
  onClose: () => void
  onSaved: () => void
  branchId: string
  category: CategoryResponse | null
}

export function CategoryFormModal({ open, onClose, onSaved, branchId, category }: CategoryFormModalProps) {
  const { showToast } = useToast()
  const [name, setName] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (open) {
      setName(category?.name ?? '')
      setError(null)
    }
  }, [open, category])

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    setError(null)
    setLoading(true)
    try {
      if (category) {
        await categoryApi.update(category.id, { name })
        showToast('Categoría actualizada', 'success')
      } else {
        await categoryApi.create(branchId, { name })
        showToast('Categoría creada', 'success')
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
    <Modal open={open} onClose={onClose} title={category ? 'Editar categoría' : 'Nueva categoría'} size="sm">
      <form onSubmit={handleSubmit} className="flex flex-col gap-4">
        <Input label="Nombre" required value={name} onChange={(e) => setName(e.target.value)} autoFocus />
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
