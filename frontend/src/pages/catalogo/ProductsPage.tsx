import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { AlertTriangle, Package, Pencil, Plus } from 'lucide-react'
import { useAuth } from '@/auth/AuthContext'
import { categoryApi, productApi } from '@/lib/api'
import { extractErrorMessage } from '@/lib/apiClient'
import { formatMoney } from '@/lib/salePricing'
import { Badge, Button, Card, EmptyState, FullPageSpinner, Input, PageHeader, Select, useToast } from '@/components/ui'
import type { ProductResponse } from '@/types'
import { ProductFormModal } from './ProductFormModal'

export function ProductsPage({ branchId: branchIdProp }: { branchId?: string } = {}) {
  const { session } = useAuth()
  const branchId = branchIdProp ?? session!.branchId!
  // Crear/editar producto: cualquier rol de la sucursal (incluido EMPLOYEE) puede — así lo permite el backend.
  const canEdit = session?.role === 'OWNER' || session?.role === 'EMPLOYEE' || session?.role === 'SUPER_ADMIN'
  // Activar/desactivar (soft delete): solo OWNER/SUPER_ADMIN — EMPLOYEE recibe 403 en ese endpoint.
  const canToggleActive = session?.role === 'OWNER' || session?.role === 'SUPER_ADMIN'
  const showActionsColumn = canEdit || canToggleActive
  const { showToast } = useToast()
  const queryClient = useQueryClient()

  const [search, setSearch] = useState('')
  const [categoryId, setCategoryId] = useState('')
  const [activeFilter, setActiveFilter] = useState<'true' | 'false' | ''>('true')
  const [belowMinimumStock, setBelowMinimumStock] = useState(false)
  const [modalOpen, setModalOpen] = useState(false)
  const [editing, setEditing] = useState<ProductResponse | null>(null)

  const categoriesQuery = useQuery({
    queryKey: ['categories', branchId, { active: true }],
    queryFn: () => categoryApi.getByBranchId(branchId, true),
  })

  const productsQuery = useQuery({
    queryKey: ['products', branchId, { search, categoryId, activeFilter, belowMinimumStock }],
    queryFn: () =>
      productApi.getByBranchId(branchId, {
        search: search || undefined,
        categoryId: categoryId || undefined,
        active: activeFilter === '' ? undefined : activeFilter === 'true',
        belowMinimumStock: belowMinimumStock || undefined,
      }),
  })

  function invalidate() {
    queryClient.invalidateQueries({ queryKey: ['products', branchId] })
  }

  async function toggleActive(product: ProductResponse) {
    try {
      await productApi.updateActive(product.id, { active: !product.active })
      showToast(product.active ? 'Producto desactivado' : 'Producto activado', 'success')
      invalidate()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  function openCreate() {
    setEditing(null)
    setModalOpen(true)
  }

  function openEdit(product: ProductResponse) {
    setEditing(product)
    setModalOpen(true)
  }

  const products = productsQuery.data ?? []
  const categories = categoriesQuery.data ?? []

  return (
    <div>
      <PageHeader
        title="Productos"
        actions={
          canEdit && (
            <Button size="sm" onClick={openCreate}>
              <Plus size={15} />
              Nuevo producto
            </Button>
          )
        }
      />

      <div className="mb-4 flex flex-wrap gap-2">
        <Input
          placeholder="Buscar por nombre o código..."
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          className="w-56"
        />
        <Select value={categoryId} onChange={(e) => setCategoryId(e.target.value)} className="w-44">
          <option value="">Todas las categorías</option>
          {categories.map((c) => (
            <option key={c.id} value={c.id}>
              {c.name}
            </option>
          ))}
        </Select>
        <Select value={activeFilter} onChange={(e) => setActiveFilter(e.target.value as typeof activeFilter)} className="w-36">
          <option value="true">Activos</option>
          <option value="false">Inactivos</option>
          <option value="">Todos</option>
        </Select>
        <button
          type="button"
          onClick={() => setBelowMinimumStock((v) => !v)}
          className={`flex items-center gap-1.5 rounded-md border px-3 py-2 text-sm font-medium transition-colors ${
            belowMinimumStock
              ? 'border-warning-500 bg-warning-50 text-warning-600'
              : 'border-neutral-300 bg-white text-neutral-600 hover:bg-neutral-50'
          }`}
        >
          <AlertTriangle size={14} />
          Stock bajo
        </button>
      </div>

      {productsQuery.isLoading ? (
        <FullPageSpinner />
      ) : products.length === 0 ? (
        <EmptyState icon={Package} title="No hay productos" description="Probá cambiar los filtros o creá el primero." />
      ) : (
        <Card className="overflow-x-auto">
          <table className="w-full min-w-[720px] text-sm">
            <thead>
              <tr className="border-b border-neutral-200 text-left text-xs uppercase tracking-wide text-neutral-500">
                <th className="px-4 py-3 font-medium">Producto</th>
                <th className="px-4 py-3 font-medium">Categoría</th>
                <th className="px-4 py-3 text-right font-medium">Precio</th>
                <th className="px-4 py-3 text-right font-medium">Stock</th>
                <th className="px-4 py-3 font-medium">Estado</th>
                {showActionsColumn && <th className="px-4 py-3 text-right font-medium">Acciones</th>}
              </tr>
            </thead>
            <tbody>
              {products.map((product) => {
                const lowStock = product.inStock <= product.minimumStock && product.minimumStock > 0
                return (
                  <tr key={product.id} className="border-b border-neutral-100 last:border-0">
                    <td className="px-4 py-3">
                      <p className="font-medium text-neutral-800">{product.name}</p>
                      {product.barcode && <p className="text-xs text-neutral-400">{product.barcode}</p>}
                    </td>
                    <td className="px-4 py-3 text-neutral-600">{product.categoryName}</td>
                    <td className="px-4 py-3 text-right font-medium text-neutral-800">
                      {formatMoney(product.salePrice)}
                    </td>
                    <td className="px-4 py-3 text-right">
                      {lowStock ? (
                        <span className="inline-flex items-center gap-1 rounded-sm bg-warning-50 px-2 py-0.5 font-medium text-warning-700">
                          <AlertTriangle size={13} />
                          {product.inStock}
                        </span>
                      ) : (
                        <span className="text-neutral-600">{product.inStock}</span>
                      )}
                    </td>
                    <td className="px-4 py-3">
                      <Badge variant={product.active ? 'success' : 'neutral'}>
                        {product.active ? 'Activo' : 'Inactivo'}
                      </Badge>
                    </td>
                    {showActionsColumn && (
                      <td className="px-4 py-3">
                        <div className="flex justify-end gap-2">
                          {canEdit && (
                            <button
                              type="button"
                              onClick={() => openEdit(product)}
                              className="rounded-sm p-1.5 text-neutral-400 hover:bg-neutral-100 hover:text-neutral-700"
                              aria-label="Editar"
                            >
                              <Pencil size={15} />
                            </button>
                          )}
                          {canToggleActive && (
                            <button
                              type="button"
                              onClick={() => toggleActive(product)}
                              className="text-xs font-medium text-primary-600 hover:underline"
                            >
                              {product.active ? 'Desactivar' : 'Activar'}
                            </button>
                          )}
                        </div>
                      </td>
                    )}
                  </tr>
                )
              })}
            </tbody>
          </table>
        </Card>
      )}

      <ProductFormModal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        onSaved={invalidate}
        branchId={branchId}
        product={editing}
      />
    </div>
  )
}
