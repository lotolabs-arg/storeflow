import { useMemo, useState, type KeyboardEvent } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Package, Search, Wallet } from 'lucide-react'
import { categoryApi, productApi } from '@/lib/api'
import { extractErrorMessage } from '@/lib/apiClient'
import { formatMoney } from '@/lib/salePricing'
import { EmptyState, FullPageSpinner, Input, useToast } from '@/components/ui'
import type { ProductResponse } from '@/types'

interface ProductGridProps {
  branchId: string
  onSelect: (product: ProductResponse) => void
  /** Abre el modal de cobro de cuenta corriente, mostrado al final de la grilla. */
  onOpenAccountPayment: () => void
}

/** Columna "catálogo rápido": buscador + chips de categoría + grilla de productos activos. */
export function ProductGrid({ branchId, onSelect, onOpenAccountPayment }: ProductGridProps) {
  const { showToast } = useToast()
  const [search, setSearch] = useState('')
  const [categoryId, setCategoryId] = useState<string | null>(null)
  const [scanning, setScanning] = useState(false)

  const categoriesQuery = useQuery({
    queryKey: ['categories', branchId, { active: true }],
    queryFn: () => categoryApi.getByBranchId(branchId, true),
  })

  const productsQuery = useQuery({
    queryKey: ['products', branchId, { search, categoryId, active: true }],
    queryFn: () =>
      productApi.getByBranchId(branchId, {
        search: search || undefined,
        categoryId: categoryId ?? undefined,
        active: true,
      }),
  })

  const categories = categoriesQuery.data ?? []
  const products = useMemo(() => productsQuery.data ?? [], [productsQuery.data])

  // Enter en el buscador = "escaneo": si el texto tipeado coincide con un
  // código de barras exacto, el producto se agrega directo al ticket sin
  // que el cajero tenga que buscarlo ni clickearlo en la grilla.
  async function handleSearchKeyDown(event: KeyboardEvent<HTMLInputElement>) {
    if (event.key !== 'Enter') return
    const barcode = search.trim()
    if (!barcode) return
    event.preventDefault()
    setScanning(true)
    try {
      const product = await productApi.getByBarcode(branchId, barcode)
      onSelect(product)
      setSearch('')
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    } finally {
      setScanning(false)
    }
  }

  return (
    <div className="flex h-full flex-col gap-4">
      <div className="flex flex-col gap-3">
        <Input
          placeholder="Buscar por nombre, o escanear código de barras + Enter..."
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          onKeyDown={handleSearchKeyDown}
          disabled={scanning}
        />
        {categories.length > 0 && (
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => setCategoryId(null)}
              className={`rounded-md px-3 py-1.5 text-xs font-medium transition-colors ${
                categoryId === null
                  ? 'bg-primary-500 text-white'
                  : 'bg-neutral-100 text-neutral-600 hover:bg-neutral-200'
              }`}
            >
              Todas
            </button>
            {categories.map((category) => (
              <button
                key={category.id}
                type="button"
                onClick={() => setCategoryId(category.id)}
                className={`rounded-md px-3 py-1.5 text-xs font-medium transition-colors ${
                  categoryId === category.id
                    ? 'bg-primary-500 text-white'
                    : 'bg-neutral-100 text-neutral-600 hover:bg-neutral-200'
                }`}
              >
                {category.name}
              </button>
            ))}
          </div>
        )}
      </div>

      {productsQuery.isLoading ? (
        <FullPageSpinner />
      ) : products.length === 0 ? (
        <EmptyState
          icon={Search}
          title="No se encontraron productos"
          description="Probá con otra búsqueda o categoría."
        />
      ) : (
        <div className="grid grid-cols-2 gap-3 overflow-y-auto pb-2 sm:grid-cols-3 xl:grid-cols-2">
          {products.map((product) => (
            <button
              key={product.id}
              type="button"
              onClick={() => onSelect(product)}
              disabled={product.inStock <= 0}
              className="flex flex-col items-start gap-1 rounded-md border border-neutral-200 bg-white p-3 text-left shadow-xs transition-colors hover:border-primary-300 hover:bg-primary-50 disabled:cursor-not-allowed disabled:opacity-50"
            >
              <div className="flex h-9 w-9 items-center justify-center rounded-sm bg-neutral-100 text-neutral-400">
                <Package size={16} />
              </div>
              <span className="line-clamp-2 text-sm font-medium text-neutral-800">{product.name}</span>
              <span className="text-sm font-semibold text-primary-600">{formatMoney(product.salePrice)}</span>
              <span className="text-xs text-neutral-400">
                {product.inStock <= 0 ? 'Sin stock' : `Stock: ${product.inStock}`}
              </span>
            </button>
          ))}
        </div>
      )}

      <button
        type="button"
        onClick={onOpenAccountPayment}
        className="flex shrink-0 items-center justify-center gap-2 rounded-md border border-dashed border-neutral-300 bg-neutral-50 py-3 text-sm font-medium text-neutral-600 transition-colors hover:border-primary-300 hover:bg-primary-50 hover:text-primary-700"
      >
        <Wallet size={16} />
        Cuentas corrientes — cobrar deuda
      </button>
    </div>
  )
}
