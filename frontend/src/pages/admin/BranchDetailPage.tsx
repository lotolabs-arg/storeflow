import { useEffect, useState, type FormEvent } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useNavigate, useParams } from 'react-router-dom'
import { ArrowLeft, KeyRound } from 'lucide-react'
import { branchApi, ownerApi } from '@/lib/api'
import { extractErrorMessage } from '@/lib/apiClient'
import {
  Badge,
  Button,
  Card,
  CardBody,
  CardHeader,
  FullPageSpinner,
  Input,
  PageHeader,
  Textarea,
  useToast,
} from '@/components/ui'
import type { BranchStatus } from '@/types'
import { ResetOwnerPasswordModal } from './ResetOwnerPasswordModal'
import { EmployeesTab } from '@/pages/configuracion/EmployeesTab'
import { PaymentMethodsTab } from '@/pages/configuracion/PaymentMethodsTab'
import { CategoriesPage } from '@/pages/catalogo/CategoriesPage'
import { ProductsPage } from '@/pages/catalogo/ProductsPage'
import { ClientsPage } from '@/pages/clientes/ClientsPage'
import { SalesListPage } from '@/pages/ventas/SalesListPage'
import { ReportsPage } from '@/pages/reportes/ReportsPage'

const STATUS_LABEL: Record<BranchStatus, string> = { ACTIVE: 'Activa', SUSPENDED: 'Suspendida', CLOSED: 'Cerrada' }
const STATUS_VARIANT: Record<BranchStatus, 'success' | 'warning' | 'danger'> = {
  ACTIVE: 'success',
  SUSPENDED: 'warning',
  CLOSED: 'danger',
}

/** Ver comentario en BranchProfileTab.tsx: el backend exige owner.password no vacío pero nunca lo usa en un update. */
const IGNORED_PASSWORD_PLACEHOLDER = 'unchanged-not-used-by-backend'

type TabId = 'perfil' | 'empleados' | 'medios-pago' | 'categorias' | 'productos' | 'clientes' | 'ventas' | 'reportes'

const TABS: { id: TabId; label: string }[] = [
  { id: 'perfil', label: 'Perfil' },
  { id: 'empleados', label: 'Empleados' },
  { id: 'medios-pago', label: 'Medios de pago' },
  { id: 'categorias', label: 'Categorías' },
  { id: 'productos', label: 'Productos' },
  { id: 'clientes', label: 'Clientes' },
  { id: 'ventas', label: 'Ventas' },
  { id: 'reportes', label: 'Reportes' },
]

export function BranchDetailPage() {
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const { showToast } = useToast()
  const queryClient = useQueryClient()
  const [tab, setTab] = useState<TabId>('perfil')

  const [resetPasswordOpen, setResetPasswordOpen] = useState(false)
  const [statusLoading, setStatusLoading] = useState(false)
  const [ownerToggleLoading, setOwnerToggleLoading] = useState(false)
  const [savingProfile, setSavingProfile] = useState(false)
  const [profileError, setProfileError] = useState<string | null>(null)

  const branchQuery = useQuery({
    queryKey: ['branch', id],
    queryFn: () => branchApi.getById(id!),
    enabled: !!id,
  })

  const [ownerCUIL, setOwnerCUIL] = useState('')
  const [branchName, setBranchName] = useState('')
  const [fiscalAddress, setFiscalAddress] = useState('')
  const [ownerFullName, setOwnerFullName] = useState('')
  const [ownerEmail, setOwnerEmail] = useState('')
  const [ownerPhone, setOwnerPhone] = useState('')
  const [allowNegativeStock, setAllowNegativeStock] = useState(false)
  const [ticketFooterText, setTicketFooterText] = useState('')

  useEffect(() => {
    if (branchQuery.data) {
      setOwnerCUIL(branchQuery.data.ownerCUIL)
      setBranchName(branchQuery.data.branchName)
      setFiscalAddress(branchQuery.data.fiscalAddress)
      setOwnerFullName(branchQuery.data.owner.fullName)
      setOwnerEmail(branchQuery.data.owner.email)
      setOwnerPhone(branchQuery.data.owner.telephoneNumber)
      setAllowNegativeStock(branchQuery.data.allowNegativeStock)
      setTicketFooterText(branchQuery.data.ticketFooterText ?? '')
    }
  }, [branchQuery.data])

  function invalidate() {
    queryClient.invalidateQueries({ queryKey: ['branch', id] })
  }

  async function handleSaveProfile(event: FormEvent) {
    event.preventDefault()
    if (!branchQuery.data) return
    setProfileError(null)
    setSavingProfile(true)
    try {
      await branchApi.update(branchQuery.data.id, {
        ownerCUIL,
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
      showToast('Sucursal actualizada', 'success')
      invalidate()
    } catch (err) {
      setProfileError(extractErrorMessage(err))
    } finally {
      setSavingProfile(false)
    }
  }

  async function handleStatusChange(status: BranchStatus) {
    if (!branchQuery.data) return
    setStatusLoading(true)
    try {
      await branchApi.updateStatus(branchQuery.data.id, { status })
      showToast(`Sucursal ahora está ${STATUS_LABEL[status].toLowerCase()}`, 'success')
      invalidate()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    } finally {
      setStatusLoading(false)
    }
  }

  async function handleToggleOwnerActive() {
    if (!branchQuery.data) return
    setOwnerToggleLoading(true)
    try {
      await ownerApi.updateActive(branchQuery.data.owner.id, { active: !branchQuery.data.owner.active })
      showToast(branchQuery.data.owner.active ? 'Dueño desactivado' : 'Dueño activado', 'success')
      invalidate()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    } finally {
      setOwnerToggleLoading(false)
    }
  }

  if (branchQuery.isLoading || !branchQuery.data) return <FullPageSpinner />

  const branch = branchQuery.data
  const status = branch.status

  return (
    <div>
      <button
        type="button"
        onClick={() => navigate('/admin/sucursales')}
        className="mb-3 flex items-center gap-1.5 text-sm text-neutral-500 hover:text-neutral-700"
      >
        <ArrowLeft size={15} />
        Volver a la búsqueda
      </button>

      <PageHeader
        title={branch.branchName}
        actions={<Badge variant={STATUS_VARIANT[status]}>{STATUS_LABEL[status]}</Badge>}
      />

      {status !== 'CLOSED' && (
        <Card className="mb-4">
          <CardHeader>
            <h2 className="text-sm font-semibold text-neutral-700">Estado de la sucursal</h2>
          </CardHeader>
          <CardBody className="flex flex-wrap gap-2">
            {status !== 'ACTIVE' && (
              <Button size="sm" variant="outline" loading={statusLoading} onClick={() => handleStatusChange('ACTIVE')}>
                Reactivar
              </Button>
            )}
            {status !== 'SUSPENDED' && (
              <Button size="sm" variant="outline" loading={statusLoading} onClick={() => handleStatusChange('SUSPENDED')}>
                Suspender
              </Button>
            )}
            <Button size="sm" variant="danger" loading={statusLoading} onClick={() => handleStatusChange('CLOSED')}>
              Cerrar definitivamente
            </Button>
          </CardBody>
        </Card>
      )}

      <div className="mb-4 flex flex-wrap gap-1 border-b border-neutral-200">
        {TABS.map((t) => (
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

      {tab === 'perfil' && (
        <Card>
          <CardHeader>
            <h2 className="text-sm font-semibold text-neutral-700">Datos de la sucursal</h2>
          </CardHeader>
          <CardBody>
            <form onSubmit={handleSaveProfile} className="flex flex-col gap-4">
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <Input label="CUIL del dueño" required value={ownerCUIL} onChange={(e) => setOwnerCUIL(e.target.value)} />
                <Input label="Nombre de la sucursal" required value={branchName} onChange={(e) => setBranchName(e.target.value)} />
                <Input
                  label="Dirección fiscal"
                  required
                  value={fiscalAddress}
                  onChange={(e) => setFiscalAddress(e.target.value)}
                  className="sm:col-span-2"
                />
              </div>

              <div className="border-t border-neutral-200 pt-4">
                <div className="mb-3 flex items-center justify-between">
                  <p className="text-sm font-medium text-neutral-700">Datos del dueño</p>
                  <div className="flex items-center gap-2">
                    <Badge variant={branch.owner.active ? 'success' : 'neutral'}>
                      {branch.owner.active ? 'Habilitado' : 'Deshabilitado'}
                    </Badge>
                    <button
                      type="button"
                      onClick={handleToggleOwnerActive}
                      disabled={ownerToggleLoading}
                      className="text-xs font-medium text-primary-600 hover:underline disabled:opacity-50"
                    >
                      {branch.owner.active ? 'Deshabilitar' : 'Habilitar'}
                    </button>
                    <button
                      type="button"
                      onClick={() => setResetPasswordOpen(true)}
                      className="flex items-center gap-1 text-xs font-medium text-primary-600 hover:underline"
                    >
                      <KeyRound size={12} />
                      Resetear contraseña
                    </button>
                  </div>
                </div>
                <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                  <Input label="Nombre y apellido" required value={ownerFullName} onChange={(e) => setOwnerFullName(e.target.value)} />
                  <Input label="Teléfono" required value={ownerPhone} onChange={(e) => setOwnerPhone(e.target.value)} />
                  <Input label="Email" type="email" required value={ownerEmail} onChange={(e) => setOwnerEmail(e.target.value)} className="sm:col-span-2" />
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

              {profileError && <p className="text-sm text-danger-600">{profileError}</p>}

              <div className="flex justify-end">
                <Button type="submit" loading={savingProfile}>
                  Guardar cambios
                </Button>
              </div>
            </form>
          </CardBody>
        </Card>
      )}

      {tab === 'empleados' && <EmployeesTab branchId={branch.id} />}
      {tab === 'medios-pago' && <PaymentMethodsTab branchId={branch.id} />}
      {tab === 'categorias' && <CategoriesPage branchId={branch.id} />}
      {tab === 'productos' && <ProductsPage branchId={branch.id} />}
      {tab === 'clientes' && <ClientsPage branchId={branch.id} />}
      {tab === 'ventas' && <SalesListPage branchId={branch.id} basePath={`/admin/sucursales/${branch.id}/ventas`} />}
      {tab === 'reportes' && <ReportsPage branchId={branch.id} />}

      <ResetOwnerPasswordModal open={resetPasswordOpen} onClose={() => setResetPasswordOpen(false)} owner={branch.owner} />
    </div>
  )
}
