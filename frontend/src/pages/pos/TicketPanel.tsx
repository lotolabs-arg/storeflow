import { Minus, Plus, ShoppingCart, Trash2 } from 'lucide-react'
import { computeItemSubtotal, computeProductSubtotal, formatMoney } from '@/lib/salePricing'
import { EmptyState } from '@/components/ui'
import type { TicketLine } from './types'

interface TicketPanelProps {
  lines: TicketLine[]
  onChangeQuantity: (productId: string, quantity: number) => void
  onRemove: (productId: string) => void
}

function stepFor(line: TicketLine): number {
  if (!line.product.fractionable) return 1
  return line.product.unitType === 'METER' ? 0.5 : 0.1
}

/** Columna "ticket activo": líneas de venta con cantidad editable. */
export function TicketPanel({ lines, onChangeQuantity, onRemove }: TicketPanelProps) {
  const subtotal = computeProductSubtotal(
    lines.map((line) => computeItemSubtotal(line.product.salePrice, line.quantity)),
  )

  return (
    <div className="flex h-full flex-col">
      <div className="flex-1 overflow-y-auto">
        {lines.length === 0 ? (
          <EmptyState icon={ShoppingCart} title="Ticket vacío" description="Elegí productos del catálogo para empezar." />
        ) : (
          <ul className="flex flex-col gap-2">
            {lines.map((line) => {
              const step = stepFor(line)
              const lineSubtotal = computeItemSubtotal(line.product.salePrice, line.quantity)
              return (
                <li
                  key={line.product.id}
                  className="flex items-center gap-3 rounded-md border border-neutral-200 bg-white px-3 py-2.5 shadow-xs"
                >
                  <div className="min-w-0 flex-1">
                    <p className="truncate text-sm font-medium text-neutral-800">{line.product.name}</p>
                    <p className="text-xs text-neutral-500">{formatMoney(line.product.salePrice)} / u.</p>
                  </div>

                  <div className="flex items-center gap-1.5">
                    <button
                      type="button"
                      onClick={() => onChangeQuantity(line.product.id, Math.max(step, line.quantity - step))}
                      className="flex h-7 w-7 items-center justify-center rounded-sm bg-neutral-100 text-neutral-600 hover:bg-neutral-200"
                      aria-label="Restar cantidad"
                    >
                      <Minus size={13} />
                    </button>
                    <span className="w-12 text-center text-sm font-medium text-neutral-800">
                      {line.quantity % 1 === 0 ? line.quantity : line.quantity.toFixed(2)}
                    </span>
                    <button
                      type="button"
                      onClick={() => onChangeQuantity(line.product.id, line.quantity + step)}
                      disabled={line.quantity + step > line.product.inStock}
                      className="flex h-7 w-7 items-center justify-center rounded-sm bg-neutral-100 text-neutral-600 hover:bg-neutral-200 disabled:cursor-not-allowed disabled:opacity-40"
                      aria-label="Sumar cantidad"
                    >
                      <Plus size={13} />
                    </button>
                  </div>

                  <span className="w-20 shrink-0 text-right text-sm font-semibold text-neutral-800">
                    {formatMoney(lineSubtotal)}
                  </span>

                  <button
                    type="button"
                    onClick={() => onRemove(line.product.id)}
                    className="shrink-0 rounded-sm p-1.5 text-neutral-400 hover:bg-danger-50 hover:text-danger-600"
                    aria-label="Quitar del ticket"
                  >
                    <Trash2 size={15} />
                  </button>
                </li>
              )
            })}
          </ul>
        )}
      </div>

      <div className="mt-3 flex items-center justify-between border-t border-neutral-200 pt-3">
        <span className="text-sm font-medium text-neutral-600">Subtotal</span>
        <span className="text-lg font-semibold text-neutral-900">{formatMoney(subtotal)}</span>
      </div>
    </div>
  )
}
