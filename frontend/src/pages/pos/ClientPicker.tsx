import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Search, UserPlus, X } from 'lucide-react'
import { clientApi } from '@/lib/api'
import { extractErrorMessage } from '@/lib/apiClient'
import { Button, Input, useToast } from '@/components/ui'
import type { SelectedClient } from './types'

interface ClientPickerProps {
  branchId: string
  selected: SelectedClient | null
  onSelect: (client: SelectedClient | null) => void
  /**
   * Controla si se muestra el buscador por nombre/WhatsApp/DNI o solo el
   * alta rápida por WhatsApp exacto. Hoy los 3 roles pueden buscar
   * (`GET /branches/{id}/clients` acepta OWNER, EMPLOYEE y SUPER_ADMIN) —
   * se mantiene como prop para poder restringir a futuro sin tocar este
   * componente.
   */
  canSearch: boolean
}

/** Selección de cliente para la venta: buscar uno existente o cargar uno nuevo rápido (WhatsApp + nombre). */
export function ClientPicker({ branchId, selected, onSelect, canSearch }: ClientPickerProps) {
  const { showToast } = useToast()
  const [search, setSearch] = useState('')
  const [showNewForm, setShowNewForm] = useState(!canSearch)
  const [newWhatsapp, setNewWhatsapp] = useState('')
  const [newName, setNewName] = useState('')
  const [creating, setCreating] = useState(false)

  const clientsQuery = useQuery({
    queryKey: ['clients', branchId, search],
    queryFn: () => clientApi.getByBranchId(branchId, search || undefined),
    enabled: canSearch && search.trim().length >= 2,
  })

  async function handleCreate() {
    if (!newWhatsapp.trim() || !newName.trim()) return
    setCreating(true)
    try {
      const client = await clientApi.findOrCreate(branchId, { whatsappNumber: newWhatsapp, fullName: newName })
      onSelect({
        id: client.id,
        label: client.fullName,
        hasCurrentAccount: client.hasCurrentAccount,
        whatsappNumber: client.whatsappNumber,
      })
      setShowNewForm(!canSearch)
      setNewWhatsapp('')
      setNewName('')
      setSearch('')
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    } finally {
      setCreating(false)
    }
  }

  if (selected) {
    return (
      <div className="flex items-center justify-between rounded-md border border-neutral-200 bg-neutral-50 px-3 py-2">
        <span className="text-sm font-medium text-neutral-800">{selected.label}</span>
        <button
          type="button"
          onClick={() => onSelect(null)}
          className="rounded-sm p-1 text-neutral-400 hover:bg-neutral-200 hover:text-neutral-700"
          aria-label="Quitar cliente"
        >
          <X size={14} />
        </button>
      </div>
    )
  }

  if (showNewForm) {
    return (
      <div className="flex flex-col gap-2 rounded-md border border-neutral-200 p-3">
        {!canSearch && (
          <p className="text-xs text-neutral-500">
            Ingresá el WhatsApp del cliente: si ya está cargado, se asocia automáticamente.
          </p>
        )}
        <Input placeholder="WhatsApp" value={newWhatsapp} onChange={(e) => setNewWhatsapp(e.target.value)} />
        <Input placeholder="Nombre y apellido" value={newName} onChange={(e) => setNewName(e.target.value)} />
        <div className="flex gap-2">
          <Button type="button" size="sm" onClick={handleCreate} loading={creating} className="flex-1">
            {canSearch ? 'Guardar' : 'Buscar / agregar'}
          </Button>
          {canSearch && (
            <Button type="button" size="sm" variant="ghost" onClick={() => setShowNewForm(false)}>
              Cancelar
            </Button>
          )}
        </div>
      </div>
    )
  }

  return (
    <div className="flex flex-col gap-2">
      <div className="flex gap-2">
        <Input
          placeholder="Buscar cliente por nombre o WhatsApp..."
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          className="flex-1"
        />
        <Button type="button" variant="outline" size="md" onClick={() => setShowNewForm(true)} aria-label="Nuevo cliente">
          <UserPlus size={16} />
        </Button>
      </div>
      {search.trim().length >= 2 && (
        <div className="max-h-40 overflow-y-auto rounded-md border border-neutral-200">
          {clientsQuery.isLoading && <p className="p-2 text-xs text-neutral-400">Buscando...</p>}
          {clientsQuery.data?.length === 0 && (
            <p className="flex items-center gap-1.5 p-2 text-xs text-neutral-400">
              <Search size={12} /> Sin resultados
            </p>
          )}
          {clientsQuery.data?.map((client) => (
            <button
              key={client.id}
              type="button"
              onClick={() =>
                onSelect({
                  id: client.id,
                  label: client.fullName,
                  hasCurrentAccount: client.hasCurrentAccount,
                  whatsappNumber: client.whatsappNumber,
                })
              }
              className="flex w-full flex-col items-start px-3 py-2 text-left hover:bg-neutral-50"
            >
              <span className="text-sm text-neutral-800">{client.fullName}</span>
              <span className="text-xs text-neutral-400">{client.whatsappNumber}</span>
            </button>
          ))}
        </div>
      )}
    </div>
  )
}
