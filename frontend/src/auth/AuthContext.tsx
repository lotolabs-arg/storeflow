import { createContext, useContext, useState, type ReactNode } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { authApi } from '@/lib/api'
import { clearSession, loadSession, saveSession, type StoredSession } from '@/lib/tokenStorage'
import type { AccountSummary, Role } from '@/types'

interface LoginOutcome {
  requiresSelection: boolean
  accounts?: AccountSummary[]
}

interface AuthContextValue {
  session: StoredSession | null
  isAuthenticated: boolean
  role: Role | null
  /** Email/contraseña. Si hay más de una cuenta con ese email, devuelve la lista para desambiguar. */
  login: (email: string, password: string) => Promise<LoginOutcome>
  /** Segundo paso cuando `login` devolvió `requiresSelection: true`. */
  loginSelect: (email: string, password: string, accountId: string) => Promise<void>
  /** Usado por /auth/callback (Google OAuth de SUPER_ADMIN) y por el token dev de pruebas. */
  setSessionFromToken: (token: string, expiresAt: string, role?: Role) => void
  logout: () => void
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<StoredSession | null>(() => loadSession())
  const queryClient = useQueryClient()

  // El QueryClient es un único módulo compartido (main.tsx, staleTime 30s) — si no se
  // limpia acá, un cambio de cuenta en la misma pestaña puede mostrar por unos segundos
  // datos cacheados de la sesión anterior (ventas, clientes, etc. de otro usuario/sucursal).
  // Se limpia tanto al salir como al entrar, para cubrir el caso de que login se llame
  // sin haber pasado antes por logout (p. ej. sesión expirada silenciosamente).
  function persist(data: StoredSession) {
    queryClient.clear()
    saveSession(data)
    setSession(data)
  }

  async function login(email: string, password: string): Promise<LoginOutcome> {
    const res = await authApi.login({ email, password })
    if (res.requiresSelection) {
      return { requiresSelection: true, accounts: res.accounts ?? [] }
    }
    persist({
      token: res.token!,
      role: res.role!,
      accountId: res.accountId,
      branchId: res.branchId,
      branchName: res.branchName,
      branchStatus: res.branchStatus,
      expiresAt: res.expiresAt!,
    })
    return { requiresSelection: false }
  }

  async function loginSelect(email: string, password: string, accountId: string): Promise<void> {
    const res = await authApi.loginSelect({ email, password, accountId })
    persist({
      token: res.token!,
      role: res.role!,
      accountId: res.accountId,
      branchId: res.branchId,
      branchName: res.branchName,
      branchStatus: res.branchStatus,
      expiresAt: res.expiresAt!,
    })
  }

  function setSessionFromToken(token: string, expiresAt: string, role: Role = 'SUPER_ADMIN'): void {
    persist({ token, role, accountId: null, branchId: null, branchName: null, branchStatus: null, expiresAt })
  }

  function logout(): void {
    queryClient.clear()
    clearSession()
    setSession(null)
  }

  const value: AuthContextValue = {
    session,
    isAuthenticated: session !== null,
    role: session?.role ?? null,
    login,
    loginSelect,
    setSessionFromToken,
    logout,
  }

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth debe usarse dentro de <AuthProvider>')
  return ctx
}
