import { useEffect, useState, type FormEvent } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { branchApi } from '@/lib/api'
import { extractErrorMessage } from '@/lib/apiClient'
import { Button, Card, CardBody, FullPageSpinner, Input, Textarea, useToast } from '@/components/ui'

/**
 * `PUT /api/branches/{id}` reutiliza el mismo `BranchRequest` que la creación,
 * que exige un `owner.password` no vacío (`@NotBlank`, min 8 caracteres) —
 * pero `BranchService.update` nunca toca la contraseña (ver comentario allí,
 * "The owner's password is never touched here"). Para no confundir al
 * usuario mostrándole un campo de contraseña que en realidad no hace nada,
 * mandamos un valor fijo que solo existe para pasar la validación del
 * backend y nunca se usa.
 */
const IGNORED_PASSWORD_PLACEHOLDER = 'unchanged-not-used-by-backend'

export function BranchProfileTab({ branchId }: { branchId: string }) {
  const { showToast } = useToast()
  const queryClient = useQueryClient()

  const branchQuery = useQuery({
    queryKey: ['branch', branchId],
    queryFn: () => branchApi.getById(branchId),
  })

  const [branchName, setBranchName] = useState('')
  const [fiscalAddress, setFiscalAddress] = useState('')
  const [ownerFullName, setOwnerFullName] = useState('')
  const [ownerEmail, setOwnerEmail] = useState('')
  const [ownerPhone, setOwnerPhone] = useState('')
  const [allowNegativeStock, setAllowNegativeStock] = useState(false)
  const [ticketFooterText, setTicketFooterText] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (branchQuery.data) {
      setBranchName(branchQuery.data.branchName)
      setFiscalAddress(branchQuery.data.fiscalAddress)
      setOwnerFullName(branchQuery.data.owner.fullName)
      setOwnerEmail(branchQuery.data.owner.email)
      setOwnerPhone(branchQuery.data.owner.telephoneNumber)
      setAllowNegativeStock(branchQuery.data.allowNegativeStock)
      setTicketFooterText(branchQuery.data.ticketFooterText ?? '')
    }
  }, [branchQuery.data])

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    if (!branchQuery.data) return
    setError(null)
    setLoading(true)
    try {
      await branchApi.update(branchId, {
        ownerCUIL: branchQuery.data.ownerCUIL,
        branchName,
        fiscalAddress,
        latitude: branchQuery.data.latitude,
        longitude: branchQuery.data.longitude,
        allowNegativeStock,
        ticketFooterText,
        owner: {
          fullName: ownerFullName,
          email: ownerEmail,
          telephoneNumber: ownerPhone,
          password: IGNORED_PASSWORD_PLACEHOLDER,
        },
      })
      showToast('Datos de la sucursal actualizados', 'success')
      queryClient.invalidateQueries({ queryKey: ['branch', branchId] })
    } catch (err) {
      setError(extractErrorMessage(err))
    } finally {
      setLoading(false)
    }
  }

  if (branchQuery.isLoading || !branchQuery.data) return <FullPageSpinner />

  return (
    <Card className="max-w-xl">
      <CardBody>
        <form onSubmit={handleSubmit} className="flex flex-col gap-4">
          <Input label="CUIL del dueño" value={branchQuery.data.ownerCUIL} disabled />
          <Input label="Nombre de la sucursal" required value={branchName} onChange={(e) => setBranchName(e.target.value)} />
          <Input
            label="Dirección fiscal"
            required
            value={fiscalAddress}
            onChange={(e) => setFiscalAddress(e.target.value)}
          />

          <div className="border-t border-neutral-200 pt-4">
            <p className="mb-3 text-sm font-medium text-neutral-700">Datos del dueño</p>
            <div className="flex flex-col gap-3">
              <Input label="Nombre y apellido" required value={ownerFullName} onChange={(e) => setOwnerFullName(e.target.value)} />
              <Input label="Email" type="email" required value={ownerEmail} onChange={(e) => setOwnerEmail(e.target.value)} />
              <Input label="Teléfono" required value={ownerPhone} onChange={(e) => setOwnerPhone(e.target.value)} />
            </div>
          </div>

          <div className="border-t border-neutral-200 pt-4">
            <p className="mb-3 text-sm font-medium text-neutral-700">Configuración</p>
            <div className="flex flex-col gap-3">
              <Textarea
                label="Texto de pie de ticket personalizado"
                placeholder="Ej: ¡Gracias por tu compra! Devoluciones dentro de las 48hs con ticket."
                value={ticketFooterText}
                onChange={(e) => setTicketFooterText(e.target.value)}
              />
              <label className="flex items-center gap-2 text-sm text-neutral-700">
                <input
                  type="checkbox"
                  checked={allowNegativeStock}
                  onChange={(e) => setAllowNegativeStock(e.target.checked)}
                  className="h-4 w-4 rounded-xs"
                />
                Permitir vender con stock negativo
              </label>
            </div>
          </div>

          {error && <p className="text-sm text-danger-600">{error}</p>}

          <div className="flex justify-end">
            <Button type="submit" loading={loading}>
              Guardar cambios
            </Button>
          </div>
        </form>
      </CardBody>
    </Card>
  )
}
