import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Receipt } from 'lucide-react'
import { reportApi } from '@/lib/api'
import { formatMoney } from '@/lib/salePricing'
import { Card, CardBody, EmptyState, FullPageSpinner, Input } from '@/components/ui'

function isoDaysAgo(days: number): string {
  const d = new Date()
  d.setDate(d.getDate() - days)
  return d.toISOString().slice(0, 10)
}

/** Facturado vs. no facturado en un período seleccionable — a diferencia del arqueo, no es por día ni por medio de pago. */
export function InvoicedTotalsTab({ branchId }: { branchId: string }) {
  const [from, setFrom] = useState(isoDaysAgo(7))
  const [to, setTo] = useState(isoDaysAgo(0))

  const query = useQuery({
    queryKey: ['invoiced-totals', branchId, from, to],
    queryFn: () => reportApi.getInvoicedTotals(branchId, from, to),
    enabled: from <= to,
  })

  const report = query.data
  const total = report ? report.invoicedTotal + report.notInvoicedTotal : 0

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-end gap-3">
        <Input label="Desde" type="date" value={from} onChange={(e) => setFrom(e.target.value)} className="w-44" />
        <Input label="Hasta" type="date" value={to} onChange={(e) => setTo(e.target.value)} className="w-44" />
      </div>

      {from > to ? (
        <p className="text-sm text-danger-600">La fecha "desde" no puede ser posterior a "hasta".</p>
      ) : query.isLoading || !report ? (
        <FullPageSpinner />
      ) : total === 0 ? (
        <EmptyState icon={Receipt} title="Sin datos" description="No hubo ventas completadas en este rango." />
      ) : (
        <Card>
          <CardBody className="flex flex-col gap-2">
            <div className="flex items-center justify-between text-sm">
              <span className="text-neutral-500">Facturado</span>
              <span className="font-medium text-neutral-800">{formatMoney(report.invoicedTotal)}</span>
            </div>
            <div className="flex items-center justify-between text-sm">
              <span className="text-neutral-500">No facturado</span>
              <span className="font-medium text-neutral-800">{formatMoney(report.notInvoicedTotal)}</span>
            </div>
            <div className="flex items-center justify-between border-t border-neutral-200 pt-2 text-sm">
              <span className="font-medium text-neutral-600">Total del período</span>
              <span className="text-lg font-semibold text-neutral-900">{formatMoney(total)}</span>
            </div>
          </CardBody>
        </Card>
      )}
    </div>
  )
}
