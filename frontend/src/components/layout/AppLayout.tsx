import { useState } from 'react'
import { Outlet } from 'react-router-dom'
import { AlertTriangle } from 'lucide-react'
import { useAuth } from '@/auth/AuthContext'
import { Sidebar } from './Sidebar'
import { Topbar } from './Topbar'

const BRANCH_STATUS_MESSAGES: Record<string, string> = {
  SUSPENDED: 'Sucursal suspendida, no se puede operar',
  CLOSED: 'Sucursal cerrada, no se puede operar',
}

/** Cascarón de toda pantalla autenticada: sidebar + topbar + contenido con scroll propio. */
export function AppLayout() {
  const { session } = useAuth()
  const [mobileNavOpen, setMobileNavOpen] = useState(false)

  // Solo un Owner puede loguearse con la sucursal no-ACTIVE (modo solo consulta) —
  // un Employee es bloqueado directamente en el login, así que nunca llega hasta acá
  // con branchStatus distinto de ACTIVE.
  const branchWarning =
    session?.role === 'OWNER' && session.branchStatus && session.branchStatus !== 'ACTIVE'
      ? BRANCH_STATUS_MESSAGES[session.branchStatus]
      : null

  return (
    <div className="flex h-svh w-full flex-col bg-neutral-50">
      {branchWarning && (
        <div className="flex shrink-0 items-center justify-center gap-2 bg-warning-500 px-4 py-2 text-sm font-medium text-white">
          <AlertTriangle size={16} />
          {branchWarning}
        </div>
      )}
      <div className="flex min-h-0 w-full flex-1">
        <Sidebar mobileOpen={mobileNavOpen} onCloseMobile={() => setMobileNavOpen(false)} />
        <div className="flex min-w-0 flex-1 flex-col">
          <Topbar onOpenMobileNav={() => setMobileNavOpen(true)} />
          <main className="flex-1 overflow-y-auto px-4 py-5 sm:px-6 lg:px-8">
            <Outlet />
          </main>
        </div>
      </div>
    </div>
  )
}
