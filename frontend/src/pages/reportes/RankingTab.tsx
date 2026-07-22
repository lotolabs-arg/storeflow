import { useState, type ReactNode } from 'react'
import { useQuery } from '@tanstack/react-query'
import { BarChart3 } from 'lucide-react'
import { Card, EmptyState, FullPageSpinner, Input } from '@/components/ui'

function isoDaysAgo(days: number): string {
  const d = new Date()
  d.setDate(d.getDate() - days)
  return d.toISOString().slice(0, 10)
}

interface Column<T> {
  header: string
  align?: 'left' | 'right'
  render: (row: T) => ReactNode
}

interface RankingTabProps<T> {
  queryKey: string
  fetch: (branchId: string, from: string, to: string) => Promise<T[]>
  branchId: string
  columns: Column<T>[]
  rowKey: (row: T) => string
  emptyLabel: string
}

/** Panel genérico de ranking con rango de fechas: reutilizado por las 4 pestañas de "top N". */
export function RankingTab<T>({ queryKey, fetch, branchId, columns, rowKey, emptyLabel }: RankingTabProps<T>) {
  const [from, setFrom] = useState(isoDaysAgo(7))
  const [to, setTo] = useState(isoDaysAgo(0))

  const query = useQuery({
    queryKey: [queryKey, branchId, from, to],
    queryFn: () => fetch(branchId, from, to),
    enabled: from <= to,
  })

  const rows = query.data ?? []

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-end gap-3">
        <Input label="Desde" type="date" value={from} onChange={(e) => setFrom(e.target.value)} className="w-44" />
        <Input label="Hasta" type="date" value={to} onChange={(e) => setTo(e.target.value)} className="w-44" />
      </div>

      {from > to ? (
        <p className="text-sm text-danger-600">La fecha "desde" no puede ser posterior a "hasta".</p>
      ) : query.isLoading ? (
        <FullPageSpinner />
      ) : rows.length === 0 ? (
        <EmptyState icon={BarChart3} title="Sin datos" description={emptyLabel} />
      ) : (
        <Card className="overflow-x-auto">
          <table className="w-full min-w-[420px] text-sm">
            <thead>
              <tr className="border-b border-neutral-200 text-left text-xs uppercase tracking-wide text-neutral-500">
                {columns.map((col) => (
                  <th
                    key={col.header}
                    className={`px-4 py-3 font-medium ${col.align === 'right' ? 'text-right' : 'text-left'}`}
                  >
                    {col.header}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {rows.map((row) => (
                <tr key={rowKey(row)} className="border-b border-neutral-100 last:border-0">
                  {columns.map((col) => (
                    <td
                      key={col.header}
                      className={`px-4 py-3 ${col.align === 'right' ? 'text-right' : 'text-left'} text-neutral-700`}
                    >
                      {col.render(row)}
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}
    </div>
  )
}
