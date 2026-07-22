import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { useNavigate } from 'react-router-dom'
import { Building2, Plus, X } from 'lucide-react'
import { branchApi } from '@/lib/api'
import { Badge, Button, Card, EmptyState, FullPageSpinner, Input, PageHeader } from '@/components/ui'
import type { BranchStatus } from '@/types'
import { BranchFormModal } from './BranchFormModal'

const STATUS_LABEL: Record<BranchStatus, string> = { ACTIVE: 'Activa', SUSPENDED: 'Suspendida', CLOSED: 'Cerrada' }
const STATUS_VARIANT: Record<BranchStatus, 'success' | 'warning' | 'danger'> = {
  ACTIVE: 'success',
  SUSPENDED: 'warning',
  CLOSED: 'danger',
}

/** Panel SUPER_ADMIN: listado completo de sucursales, con filtro opcional por CUIL del dueño. */
export function BranchSearchPage() {
  const navigate = useNavigate()
  const [cuilFilter, setCuilFilter] = useState('')
  const [createOpen, setCreateOpen] = useState(false)

  const trimmedCuil = cuilFilter.trim()

  const branchesQuery = useQuery({
    queryKey: ['branches', trimmedCuil || null],
    queryFn: () => branchApi.list(trimmedCuil || undefined),
  })

  const branches = branchesQuery.data ?? []

  return (
    <div>
      <PageHeader
        title="Sucursales"
        description="Todas las sucursales de la plataforma."
        actions={
          <Button size="sm" onClick={() => setCreateOpen(true)}>
            <Plus size={15} />
            Nueva sucursal
          </Button>
        }
      />

      <div className="mb-4 flex gap-2">
        <Input
          placeholder="Filtrar por CUIL del dueño..."
          value={cuilFilter}
          onChange={(e) => setCuilFilter(e.target.value)}
          className="w-72"
        />
        {trimmedCuil && (
          <Button variant="ghost" size="md" onClick={() => setCuilFilter('')}>
            <X size={15} />
            Limpiar
          </Button>
        )}
      </div>

      {branchesQuery.isLoading ? (
        <FullPageSpinner />
      ) : branches.length === 0 ? (
        <EmptyState
          icon={Building2}
          title="Sin resultados"
          description={trimmedCuil ? 'No hay sucursales registradas con ese CUIL.' : 'Todavía no hay sucursales creadas.'}
        />
      ) : (
        <Card className="overflow-x-auto">
          <table className="w-full min-w-[560px] text-sm">
            <thead>
              <tr className="border-b border-neutral-200 text-left text-xs uppercase tracking-wide text-neutral-500">
                <th className="px-4 py-3 font-medium">Sucursal</th>
                <th className="px-4 py-3 font-medium">Dueño</th>
                <th className="px-4 py-3 font-medium">CUIL</th>
                <th className="px-4 py-3 font-medium">Estado</th>
              </tr>
            </thead>
            <tbody>
              {branches.map((branch) => (
                <tr
                  key={branch.id}
                  onClick={() => navigate(`/admin/sucursales/${branch.id}`)}
                  className="cursor-pointer border-b border-neutral-100 last:border-0 hover:bg-neutral-50"
                >
                  <td className="px-4 py-3">
                    <p className="font-medium text-neutral-800">{branch.branchName}</p>
                    <p className="text-xs text-neutral-400">{branch.fiscalAddress}</p>
                  </td>
                  <td className="px-4 py-3 text-neutral-600">{branch.owner.fullName}</td>
                  <td className="px-4 py-3 text-neutral-600">{branch.ownerCUIL}</td>
                  <td className="px-4 py-3">
                    <Badge variant={STATUS_VARIANT[branch.status]}>{STATUS_LABEL[branch.status]}</Badge>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}

      <BranchFormModal open={createOpen} onClose={() => setCreateOpen(false)} />
    </div>
  )
}
