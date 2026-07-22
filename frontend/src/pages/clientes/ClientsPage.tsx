import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { AlertTriangle, Pencil, Plus, Users } from 'lucide-react'
import { useAuth } from '@/auth/AuthContext'
import { clientApi } from '@/lib/api'
import { formatMoney } from '@/lib/salePricing'
import { Badge, Button, Card, EmptyState, FullPageSpinner, Input, PageHeader } from '@/components/ui'
import type { ClientResponse } from '@/types'
import { ClientFormModal } from './ClientFormModal'
import { NewClientModal } from './NewClientModal'

export function ClientsPage({ branchId: branchIdProp }: { branchId?: string } = {}) {
  const { session } = useAuth()
  const branchId = branchIdProp ?? session!.branchId!
  const queryClient = useQueryClient()

  const [search, setSearch] = useState('')
  const [onlyDebtors, setOnlyDebtors] = useState(false)
  const [editing, setEditing] = useState<ClientResponse | null>(null)
  const [newModalOpen, setNewModalOpen] = useState(false)

  const clientsQuery = useQuery({
    queryKey: ['clients', branchId, { search, onlyDebtors }],
    queryFn: () => clientApi.getByBranchId(branchId, search || undefined, onlyDebtors || undefined),
  })

  function invalidate() {
    queryClient.invalidateQueries({ queryKey: ['clients', branchId] })
  }

  const clients = [...(clientsQuery.data ?? [])].sort((a, b) => b.currentAccountAmount - a.currentAccountAmount)

  return (
    <div>
      <PageHeader
        title="Clientes"
        description="Panel de clientes y cuentas corrientes."
        actions={
          <Button size="sm" onClick={() => setNewModalOpen(true)}>
            <Plus size={15} />
            Nuevo cliente
          </Button>
        }
      />

      <div className="mb-4 flex flex-wrap gap-2">
        <Input
          placeholder="Buscar por nombre o WhatsApp..."
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          className="w-64"
        />
        <button
          type="button"
          onClick={() => setOnlyDebtors((v) => !v)}
          className={`flex items-center gap-1.5 rounded-md border px-3 py-2 text-sm font-medium transition-colors ${
            onlyDebtors
              ? 'border-warning-500 bg-warning-50 text-warning-600'
              : 'border-neutral-300 bg-white text-neutral-600 hover:bg-neutral-50'
          }`}
        >
          <AlertTriangle size={14} />
          Solo con cuenta corriente
        </button>
      </div>

      {clientsQuery.isLoading ? (
        <FullPageSpinner />
      ) : clients.length === 0 ? (
        <EmptyState icon={Users} title="No hay clientes" description="Cargá el primero para empezar." />
      ) : (
        <Card className="overflow-x-auto">
          <table className="w-full min-w-[640px] text-sm">
            <thead>
              <tr className="border-b border-neutral-200 text-left text-xs uppercase tracking-wide text-neutral-500">
                <th className="px-4 py-3 font-medium">Cliente</th>
                <th className="px-4 py-3 font-medium">WhatsApp</th>
                <th className="px-4 py-3 font-medium">Cuenta corriente</th>
                <th className="px-4 py-3 text-right font-medium">Saldo / Límite</th>
                <th className="px-4 py-3 text-right font-medium">Acciones</th>
              </tr>
            </thead>
            <tbody>
              {clients.map((client) => {
                const overLimit =
                  client.currentAccountLimit != null && client.currentAccountAmount > client.currentAccountLimit
                return (
                  <tr key={client.id} className="border-b border-neutral-100 last:border-0">
                    <td className="px-4 py-3">
                      <p className="font-medium text-neutral-800">{client.fullName}</p>
                      {client.clientDNI && <p className="text-xs text-neutral-400">DNI {client.clientDNI}</p>}
                    </td>
                    <td className="px-4 py-3 text-neutral-600">{client.whatsappNumber}</td>
                    <td className="px-4 py-3">
                      <Badge variant={client.hasCurrentAccount ? 'primary' : 'neutral'}>
                        {client.hasCurrentAccount ? 'Habilitada' : 'No habilitada'}
                      </Badge>
                    </td>
                    <td className="px-4 py-3 text-right">
                      <span className={overLimit ? 'font-medium text-danger-600' : 'text-neutral-700'}>
                        {formatMoney(client.currentAccountAmount)}
                      </span>
                      {client.currentAccountLimit != null && (
                        <span className="text-neutral-400"> / {formatMoney(client.currentAccountLimit)}</span>
                      )}
                    </td>
                    <td className="px-4 py-3 text-right">
                      <button
                        type="button"
                        onClick={() => setEditing(client)}
                        className="rounded-sm p-1.5 text-neutral-400 hover:bg-neutral-100 hover:text-neutral-700"
                        aria-label="Editar"
                      >
                        <Pencil size={15} />
                      </button>
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </Card>
      )}

      <ClientFormModal open={!!editing} onClose={() => setEditing(null)} onSaved={invalidate} client={editing} />
      <NewClientModal open={newModalOpen} onClose={() => setNewModalOpen(false)} onCreated={invalidate} branchId={branchId} />
    </div>
  )
}
