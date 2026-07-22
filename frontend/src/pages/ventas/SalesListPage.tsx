import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { useNavigate } from 'react-router-dom'
import { Receipt } from 'lucide-react'
import { useAuth } from '@/auth/AuthContext'
import { saleApi } from '@/lib/api'
import { formatMoney } from '@/lib/salePricing'
import { Badge, Card, EmptyState, FullPageSpinner, PageHeader, Select } from '@/components/ui'
import type { SaleStatus } from '@/types'

const STATUS_LABEL: Record<SaleStatus, string> = {
  COMPLETED: 'Completada',
  CANCELLED: 'Cancelada',
}

function formatDate(iso: string): string {
  return new Date(iso).toLocaleString('es-AR', { dateStyle: 'short', timeStyle: 'short' })
}

interface SalesListPageProps {
  branchId?: string
  /** Prefijo de ruta para el detalle de cada venta (el :id se agrega al final). Default `/ventas`. */
  basePath?: string
}

export function SalesListPage({ branchId: branchIdProp, basePath = '/ventas' }: SalesListPageProps = {}) {
  const { session } = useAuth()
  const branchId = branchIdProp ?? session!.branchId!
  const navigate = useNavigate()
  const [status, setStatus] = useState<SaleStatus | ''>('')

  const salesQuery = useQuery({
    queryKey: ['sales', branchId, status || null],
    queryFn: () => saleApi.getByBranchId(branchId, status || undefined),
  })

  const sales = [...(salesQuery.data ?? [])].sort(
    (a, b) => new Date(b.saleDate).getTime() - new Date(a.saleDate).getTime(),
  )

  return (
    <div>
      <PageHeader
        title="Ventas"
        description={session?.role === 'EMPLOYEE' ? 'Tus ventas registradas.' : 'Todas las ventas de la sucursal.'}
        actions={
          <Select value={status} onChange={(e) => setStatus(e.target.value as SaleStatus | '')} className="w-44">
            <option value="">Todas</option>
            <option value="COMPLETED">Completadas</option>
            <option value="CANCELLED">Canceladas</option>
          </Select>
        }
      />

      {salesQuery.isLoading ? (
        <FullPageSpinner />
      ) : sales.length === 0 ? (
        <EmptyState icon={Receipt} title="No hay ventas" description="Todavía no se registró ninguna venta." />
      ) : (
        <Card className="overflow-x-auto">
          <table className="w-full min-w-[560px] text-sm">
            <thead>
              <tr className="border-b border-neutral-200 text-left text-xs uppercase tracking-wide text-neutral-500">
                <th className="px-4 py-3 font-medium">Fecha</th>
                <th className="px-4 py-3 font-medium">Vendedor</th>
                <th className="px-4 py-3 font-medium">Ítems</th>
                <th className="px-4 py-3 font-medium">Estado</th>
                <th className="px-4 py-3 text-right font-medium">Total</th>
              </tr>
            </thead>
            <tbody>
              {sales.map((sale) => (
                <tr
                  key={sale.id}
                  onClick={() => navigate(`${basePath}/${sale.id}`)}
                  className="cursor-pointer border-b border-neutral-100 last:border-0 hover:bg-neutral-50"
                >
                  <td className="px-4 py-3 text-neutral-600">{formatDate(sale.saleDate)}</td>
                  <td className="px-4 py-3 text-neutral-600">
                    {sale.sellerName}
                    {sale.sellerId === session?.accountId ? ' (vos)' : ''}
                  </td>
                  <td className="px-4 py-3 text-neutral-600">{sale.items.length}</td>
                  <td className="px-4 py-3">
                    <Badge variant={sale.status === 'COMPLETED' ? 'success' : 'danger'}>
                      {STATUS_LABEL[sale.status]}
                    </Badge>
                  </td>
                  <td className="px-4 py-3 text-right font-medium text-neutral-800">{formatMoney(sale.amount)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}
    </div>
  )
}
