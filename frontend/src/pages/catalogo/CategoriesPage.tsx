import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Pencil, Plus, Tags } from 'lucide-react'
import { useAuth } from '@/auth/AuthContext'
import { categoryApi } from '@/lib/api'
import { extractErrorMessage } from '@/lib/apiClient'
import { Badge, Button, Card, EmptyState, FullPageSpinner, PageHeader, Select, useToast } from '@/components/ui'
import type { CategoryResponse } from '@/types'
import { CategoryFormModal } from './CategoryFormModal'

export function CategoriesPage({ branchId: branchIdProp }: { branchId?: string } = {}) {
  const { session } = useAuth()
  const branchId = branchIdProp ?? session!.branchId!
  const canManage = session?.role === 'OWNER' || session?.role === 'SUPER_ADMIN'
  const { showToast } = useToast()
  const queryClient = useQueryClient()

  const [activeFilter, setActiveFilter] = useState<'true' | 'false' | ''>('')
  const [modalOpen, setModalOpen] = useState(false)
  const [editing, setEditing] = useState<CategoryResponse | null>(null)

  const categoriesQuery = useQuery({
    queryKey: ['categories', branchId, { active: activeFilter || null, all: true }],
    queryFn: () => categoryApi.getByBranchId(branchId, activeFilter === '' ? undefined : activeFilter === 'true'),
  })

  function invalidate() {
    queryClient.invalidateQueries({ queryKey: ['categories', branchId] })
  }

  async function toggleActive(category: CategoryResponse) {
    try {
      await categoryApi.updateActive(category.id, { active: !category.active })
      showToast(category.active ? 'Categoría desactivada' : 'Categoría activada', 'success')
      invalidate()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  function openCreate() {
    setEditing(null)
    setModalOpen(true)
  }

  function openEdit(category: CategoryResponse) {
    setEditing(category)
    setModalOpen(true)
  }

  const categories = categoriesQuery.data ?? []

  return (
    <div>
      <PageHeader
        title="Categorías"
        actions={
          <>
            <Select value={activeFilter} onChange={(e) => setActiveFilter(e.target.value as typeof activeFilter)} className="w-40">
              <option value="">Todas</option>
              <option value="true">Activas</option>
              <option value="false">Inactivas</option>
            </Select>
            {canManage && (
              <Button size="sm" onClick={openCreate}>
                <Plus size={15} />
                Nueva categoría
              </Button>
            )}
          </>
        }
      />

      {categoriesQuery.isLoading ? (
        <FullPageSpinner />
      ) : categories.length === 0 ? (
        <EmptyState icon={Tags} title="No hay categorías" description="Creá la primera para empezar a agrupar productos." />
      ) : (
        <Card className="overflow-x-auto">
          <table className="w-full min-w-[420px] text-sm">
            <thead>
              <tr className="border-b border-neutral-200 text-left text-xs uppercase tracking-wide text-neutral-500">
                <th className="px-4 py-3 font-medium">Nombre</th>
                <th className="px-4 py-3 font-medium">Estado</th>
                {canManage && <th className="px-4 py-3 text-right font-medium">Acciones</th>}
              </tr>
            </thead>
            <tbody>
              {categories.map((category) => (
                <tr key={category.id} className="border-b border-neutral-100 last:border-0">
                  <td className="px-4 py-3 text-neutral-800">
                    {category.name}
                    {category.isDefault && (
                      <span className="ml-2">
                        <Badge variant="primary">Por defecto</Badge>
                      </span>
                    )}
                  </td>
                  <td className="px-4 py-3">
                    <Badge variant={category.active ? 'success' : 'neutral'}>
                      {category.active ? 'Activa' : 'Inactiva'}
                    </Badge>
                  </td>
                  {canManage && (
                    <td className="px-4 py-3">
                      {category.isDefault ? (
                        <div className="flex justify-end">
                          <span className="text-xs text-neutral-400">No editable</span>
                        </div>
                      ) : (
                        <div className="flex justify-end gap-2">
                          <button
                            type="button"
                            onClick={() => openEdit(category)}
                            className="rounded-sm p-1.5 text-neutral-400 hover:bg-neutral-100 hover:text-neutral-700"
                            aria-label="Editar"
                          >
                            <Pencil size={15} />
                          </button>
                          <button
                            type="button"
                            onClick={() => toggleActive(category)}
                            className="text-xs font-medium text-primary-600 hover:underline"
                          >
                            {category.active ? 'Desactivar' : 'Activar'}
                          </button>
                        </div>
                      )}
                    </td>
                  )}
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}

      <CategoryFormModal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        onSaved={invalidate}
        branchId={branchId}
        category={editing}
      />
    </div>
  )
}
