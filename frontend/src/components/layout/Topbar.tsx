import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { KeyRound, LogOut, Menu, User } from 'lucide-react'
import { useAuth } from '@/auth/AuthContext'
import { ChangePasswordModal } from '@/pages/auth/ChangePasswordModal'
import type { Role } from '@/types'

function roleLabel(role: Role | null | undefined): string {
  switch (role) {
    case 'SUPER_ADMIN':
      return 'Super admin'
    case 'OWNER':
      return 'Dueño'
    case 'EMPLOYEE':
      return 'Empleado'
    default:
      return ''
  }
}

export function Topbar({ onOpenMobileNav }: { onOpenMobileNav: () => void }) {
  const { session, logout } = useAuth()
  const navigate = useNavigate()
  const [changePasswordOpen, setChangePasswordOpen] = useState(false)

  function handleLogout() {
    logout()
    navigate('/login', { replace: true })
  }

  const canChangePassword = session?.role === 'OWNER' || session?.role === 'EMPLOYEE'

  return (
    <header className="flex h-16 shrink-0 items-center justify-between border-b border-neutral-200 bg-white px-4 sm:px-6 lg:px-8">
      <button
        type="button"
        onClick={onOpenMobileNav}
        className="rounded-md p-2 text-neutral-600 hover:bg-neutral-100 lg:hidden"
        aria-label="Abrir menú"
      >
        <Menu size={20} />
      </button>

      <div className="hidden lg:block">
        {session?.branchName && <p className="text-sm font-medium text-neutral-700">{session.branchName}</p>}
      </div>

      <div className="flex items-center gap-2">
        <div className="hidden items-center gap-2 rounded-md bg-neutral-100 px-3 py-1.5 text-sm text-neutral-700 sm:flex">
          <User size={15} />
          <span>{roleLabel(session?.role)}</span>
        </div>
        {canChangePassword && (
          <button
            type="button"
            onClick={() => setChangePasswordOpen(true)}
            className="flex items-center gap-2 rounded-md px-3 py-2 text-sm font-medium text-neutral-600 hover:bg-neutral-100"
            title="Cambiar contraseña"
          >
            <KeyRound size={16} />
            <span className="hidden sm:inline">Contraseña</span>
          </button>
        )}
        <button
          type="button"
          onClick={handleLogout}
          className="flex items-center gap-2 rounded-md px-3 py-2 text-sm font-medium text-neutral-600 hover:bg-neutral-100"
        >
          <LogOut size={16} />
          <span className="hidden sm:inline">Salir</span>
        </button>
      </div>

      {canChangePassword && (
        <ChangePasswordModal open={changePasswordOpen} onClose={() => setChangePasswordOpen(false)} />
      )}
    </header>
  )
}
