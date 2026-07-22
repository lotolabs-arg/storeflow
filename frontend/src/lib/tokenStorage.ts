import type { BranchStatus, Role } from '@/types'

/**
 * Persistencia de la sesión activa en localStorage. StoreFlow es una API
 * pura (el JWT viaja en el header Authorization, nunca en una cookie), así
 * que el propio front es responsable de guardarlo entre recargas.
 */
const SESSION_KEY = 'storeflow.session'

export interface StoredSession {
  token: string
  role: Role
  accountId: string | null
  branchId: string | null
  branchName: string | null
  /** `null` para SUPER_ADMIN. Un Owner puede loguearse con la sucursal no-ACTIVE (modo solo consulta); un Employee no. */
  branchStatus: BranchStatus | null
  expiresAt: string
}

export function saveSession(session: StoredSession): void {
  localStorage.setItem(SESSION_KEY, JSON.stringify(session))
}

export function loadSession(): StoredSession | null {
  const raw = localStorage.getItem(SESSION_KEY)
  if (!raw) return null
  try {
    return JSON.parse(raw) as StoredSession
  } catch {
    return null
  }
}

export function clearSession(): void {
  localStorage.removeItem(SESSION_KEY)
}

export function getToken(): string | null {
  return loadSession()?.token ?? null
}

/** true si la sesión guardada ya venció (o no existe). */
export function isSessionExpired(session: StoredSession | null): boolean {
  if (!session) return true
  return new Date(session.expiresAt).getTime() <= Date.now()
}
