import { useState } from 'react'
import { useAuth } from '@/auth/AuthContext'
import { PageHeader } from '@/components/ui'
import { PaymentMethodsTab } from './PaymentMethodsTab'
import { EmployeesTab } from './EmployeesTab'
import { BranchProfileTab } from './BranchProfileTab'

type TabId = 'medios-pago' | 'empleados' | 'sucursal'

const TABS: { id: TabId; label: string }[] = [
  { id: 'medios-pago', label: 'Medios de pago' },
  { id: 'empleados', label: 'Empleados' },
  { id: 'sucursal', label: 'Mi sucursal' },
]

export function ConfiguracionPage() {
  const { session } = useAuth()
  const branchId = session!.branchId!
  const [tab, setTab] = useState<TabId>('medios-pago')

  return (
    <div>
      <PageHeader title="Configuración" />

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

      {tab === 'medios-pago' && <PaymentMethodsTab branchId={branchId} />}
      {tab === 'empleados' && <EmployeesTab branchId={branchId} />}
      {tab === 'sucursal' && <BranchProfileTab branchId={branchId} />}
    </div>
  )
}
