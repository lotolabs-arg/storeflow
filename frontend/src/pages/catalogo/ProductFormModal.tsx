import { useEffect, useState, type FormEvent } from 'react'
import { useQuery } from '@tanstack/react-query'
import { categoryApi, productApi } from '@/lib/api'
import { extractErrorMessage } from '@/lib/apiClient'
import { roundMoney, formatMoney } from '@/lib/salePricing'
import { Button, Input, Modal, Select, useToast } from '@/components/ui'
import type { ProductResponse, UnitType } from '@/types'

interface ProductFormModalProps {
  open: boolean
  onClose: () => void
  onSaved: () => void
  branchId: string
  /** Producto a editar; null significa alta. */
  product: ProductResponse | null
}

const UNIT_LABELS: Record<UnitType, string> = {
  UNIT: 'Unidad',
  KG: 'Kilogramo',
  LITER: 'Litro',
  METER: 'Metro',
}

/**
 * Ventana única de alta/edición de producto: cubre catálogo, costo/margen y
 * stock (que se pisa, no se suma) en un solo formulario. Si `product` viene
 * cargado, todos los campos aparecen precargados; si no, aparecen vacíos.
 */
export function ProductFormModal({ open, onClose, onSaved, branchId, product }: ProductFormModalProps) {
  const { showToast } = useToast()

  const categoriesQuery = useQuery({
    queryKey: ['categories', branchId, { active: true }],
    queryFn: () => categoryApi.getByBranchId(branchId, true),
    enabled: open,
  })

  const [categoryId, setCategoryId] = useState('')
  const [barcode, setBarcode] = useState('')
  const [name, setName] = useState('')
  const [cost, setCost] = useState('')
  const [margin, setMargin] = useState('')
  const [inStock, setInStock] = useState('')
  const [fractionable, setFractionable] = useState(false)
  const [unitType, setUnitType] = useState<UnitType>('UNIT')
  const [minimumStock, setMinimumStock] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (!open) return
    setError(null)
    if (product) {
      setCategoryId(product.categoryId)
      setBarcode(product.barcode ?? '')
      setName(product.name)
      setCost(String(product.cost))
      setMargin(String(product.profitMarginPercentage))
      setInStock(String(product.inStock))
      setFractionable(product.fractionable)
      setUnitType(product.unitType)
      setMinimumStock(String(product.minimumStock))
    } else {
      setCategoryId('')
      setBarcode('')
      setName('')
      setCost('')
      setMargin('')
      setInStock('')
      setFractionable(false)
      setUnitType('UNIT')
      setMinimumStock('')
    }
  }, [open, product])

  const costNumber = Number(cost) || 0
  const marginNumber = Number(margin) || 0
  const salePricePreview = roundMoney(costNumber * (1 + marginNumber / 100))

  // Un producto no fraccionable se vende siempre en unidades enteras — su
  // stock (inicial, editado o mínimo) no puede tener decimales.
  const stockStep = fractionable ? '0.01' : '1'
  const inStockHasDecimals = !fractionable && inStock.trim() !== '' && !Number.isInteger(Number(inStock))
  const minimumStockHasDecimals = !fractionable && minimumStock.trim() !== '' && !Number.isInteger(Number(minimumStock))
  const hasDecimalError = inStockHasDecimals || minimumStockHasDecimals

  function handleFractionableChange(checked: boolean) {
    setFractionable(checked)
    if (!checked) {
      // Al desmarcar "se puede vender en fracciones", redondeamos lo ya
      // cargado para no dejar un decimal residual invisible en el submit.
      setInStock((prev) => (prev.trim() === '' ? prev : String(Math.round(Number(prev)))))
      setMinimumStock((prev) => (prev.trim() === '' ? prev : String(Math.round(Number(prev)))))
    }
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    setError(null)
    if (hasDecimalError) {
      setError('El stock no puede tener decimales para un producto no fraccionable.')
      return
    }
    setLoading(true)
    try {
      const payload = {
        categoryId,
        barcode: barcode.trim() || null,
        name,
        cost: costNumber,
        profitMarginPercentage: marginNumber,
        inStock: Number(inStock) || 0,
        fractionable,
        unitType,
        minimumStock: minimumStock.trim() === '' ? null : Number(minimumStock),
      }
      if (product) {
        await productApi.update(product.id, payload)
        showToast('Producto actualizado', 'success')
      } else {
        await productApi.create(branchId, payload)
        showToast('Producto creado', 'success')
      }
      onSaved()
      onClose()
    } catch (err) {
      setError(extractErrorMessage(err))
    } finally {
      setLoading(false)
    }
  }

  const categories = categoriesQuery.data ?? []

  return (
    <Modal open={open} onClose={onClose} title={product ? 'Editar producto' : 'Nuevo producto'} size="md">
      <form onSubmit={handleSubmit} className="flex flex-col gap-4">
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <Input label="Nombre" required value={name} onChange={(e) => setName(e.target.value)} className="sm:col-span-2" />
          <Select label="Categoría" required value={categoryId} onChange={(e) => setCategoryId(e.target.value)}>
            <option value="" disabled>
              Elegí una categoría
            </option>
            {categories.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </Select>
          <Input label="Código de barras (opcional)" value={barcode} onChange={(e) => setBarcode(e.target.value)} />

          <Input
            label="Costo"
            type="number"
            step="0.01"
            min={0}
            required
            value={cost}
            onChange={(e) => setCost(e.target.value)}
          />
          <Input
            label="Margen de ganancia (%)"
            type="number"
            step="0.01"
            min={0}
            required
            value={margin}
            onChange={(e) => setMargin(e.target.value)}
            hint={`Precio de venta: ${formatMoney(salePricePreview)}`}
          />

          <Input
            label={product ? 'Stock (se pisa el valor actual)' : 'Stock inicial'}
            type="number"
            step={stockStep}
            min={0}
            required
            value={inStock}
            onChange={(e) => setInStock(e.target.value)}
            error={inStockHasDecimals ? 'No puede tener decimales (producto no fraccionable)' : undefined}
          />
          <Input
            label="Stock mínimo (opcional)"
            type="number"
            step={stockStep}
            min={0}
            value={minimumStock}
            onChange={(e) => setMinimumStock(e.target.value)}
            hint="Para avisar cuando el stock esté bajo"
            error={minimumStockHasDecimals ? 'No puede tener decimales (producto no fraccionable)' : undefined}
          />

          <Select label="Unidad de medida" value={unitType} onChange={(e) => setUnitType(e.target.value as UnitType)}>
            {Object.entries(UNIT_LABELS).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </Select>
          <label className="flex items-end gap-2 pb-2.5 text-sm text-neutral-700">
            <input
              type="checkbox"
              checked={fractionable}
              onChange={(e) => handleFractionableChange(e.target.checked)}
              className="h-4 w-4 rounded-xs"
            />
            Se puede vender en fracciones (ej. 0.5 kg)
          </label>
        </div>

        {error && <p className="text-sm text-danger-600">{error}</p>}

        <div className="flex justify-end gap-2 border-t border-neutral-200 pt-3">
          <Button type="button" variant="ghost" onClick={onClose}>
            Cancelar
          </Button>
          <Button type="submit" loading={loading} disabled={hasDecimalError}>
            Guardar
          </Button>
        </div>
      </form>
    </Modal>
  )
}
