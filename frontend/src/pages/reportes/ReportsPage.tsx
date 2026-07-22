import { useState } from 'react'
import { useAuth } from '@/auth/AuthContext'
import { reportApi } from '@/lib/api'
import { formatMoney } from '@/lib/salePricing'
import { PageHeader } from '@/components/ui'
import { CashRegisterTab } from './CashRegisterTab'
import { InvoicedTotalsTab } from './InvoicedTotalsTab'
import { RankingTab } from './RankingTab'

type TabId = 'arqueo' | 'facturacion' | 'categorias' | 'productos' | 'clientes' | 'vendedores'

export function ReportsPage({ branchId: branchIdProp }: { branchId?: string } = {}) {
  const { session } = useAuth()
  const branchId = branchIdProp ?? session!.branchId!
  // Los rankings (todo salvo el arqueo) son SUPER_ADMIN/OWNER only en el backend.
  const canSeeRankings = session?.role === 'OWNER' || session?.role === 'SUPER_ADMIN'
  const [tab, setTab] = useState<TabId>('arqueo')

  const tabs: { id: TabId; label: string }[] = [
    { id: 'arqueo', label: 'Arqueo diario' },
    ...(canSeeRankings
      ? ([
          { id: 'facturacion', label: 'Facturación por período' },
          { id: 'categorias', label: 'Ventas por categoría' },
          { id: 'productos', label: 'Top productos' },
          { id: 'clientes', label: 'Top clientes' },
          { id: 'vendedores', label: 'Top vendedores' },
        ] as { id: TabId; label: string }[])
      : []),
  ]

  return (
    <div>
      <PageHeader title="Reportes" />

      <div className="mb-4 flex flex-wrap gap-1 border-b border-neutral-200">
        {tabs.map((t) => (
          <button
            key={t.id}
            type="button"
            onClick={() => setTab(t.id)}
            className={`border-b-2 px-4 py-2.5 text-sm font-medium transition-colors ${
              tab === t.id
                ? 'border-primary-500 text-primary-600'
                : 'border-transparent text-neutral-500 hover:text-neutral-700'
            }`}
          >
            {t.label}
          </button>
        ))}
      </div>

      {tab === 'arqueo' && <CashRegisterTab branchId={branchId} />}

      {tab === 'facturacion' && canSeeRankings && <InvoicedTotalsTab branchId={branchId} />}

      {tab === 'categorias' && canSeeRankings && (
        <RankingTab
          queryKey="sales-by-category"
          branchId={branchId}
          fetch={reportApi.getSalesByCategory}
          rowKey={(row) => row.categoryId}
          emptyLabel="No hubo ventas por categoría en este rango."
          columns={[
            { header: 'Categoría', render: (row) => row.categoryName },
            { header: 'Unidades', align: 'right', render: (row) => row.totalQuantity },
            { header: 'Total', align: 'right', render: (row) => formatMoney(row.totalRevenue) },
          ]}
        />
      )}

      {tab === 'productos' && canSeeRankings && (
        <RankingTab
          queryKey="top-products"
          branchId={branchId}
          fetch={reportApi.getTopProducts}
          rowKey={(row) => row.productId}
          emptyLabel="No hubo ventas de productos en este rango."
          columns={[
            { header: 'Producto', render: (row) => row.productName },
            { header: 'Unidades vendidas', align: 'right', render: (row) => row.totalQuantitySold },
          ]}
        />
      )}

      {tab === 'clientes' && canSeeRankings && (
        <RankingTab
          queryKey="top-clients"
          branchId={branchId}
          fetch={reportApi.getTopClients}
          rowKey={(row) => row.clientId}
          emptyLabel="No hubo ventas con cliente identificado en este rango."
          columns={[
            { header: 'Cliente', render: (row) => row.clientName },
            { header: 'Total gastado', align: 'right', render: (row) => formatMoney(row.totalAmountSpent) },
          ]}
        />
      )}

      {tab === 'vendedores' && canSeeRankings && (
        <RankingTab
          queryKey="top-sellers"
          branchId={branchId}
          fetch={reportApi.getTopSellers}
          rowKey={(row) => row.sellerId}
          emptyLabel="No hubo ventas registradas en este rango."
          columns={[
            { header: 'Vendedor', render: (row) => row.sellerName },
            { header: 'Rol', render: (row) => (row.sellerType === 'OWNER' ? 'Dueño' : 'Empleado') },
            { header: 'Ventas', align: 'right', render: (row) => row.saleCount },
          ]}
        />
      )}
    </div>
  )
}
