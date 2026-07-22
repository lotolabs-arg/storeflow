import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from './AuthContext'
import { roleHome } from './roleHome'
import type { Role } from '@/types'

interface ProtectedRouteProps {
  /** Roles permitidos; si se omite, cualquier usuario autenticado puede entrar. */
  allow?: Role[]
}

/**
 * Guarda de ruta: exige sesión activa y, opcionalmente, un rol específico.
 * Se usa como elemento padre de rutas anidadas (`<Route element={<ProtectedRoute .../>}>`).
 */
export function ProtectedRoute({ allow }: ProtectedRouteProps) {
  const { isAuthenticated, role } = useAuth()
  const location = useLocation()

  if (!isAuthenticated) {
    return <Navigate to="/login" state={{ from: location }} replace />
  }

  if (allow && role && !allow.includes(role)) {
    return <Navigate to={roleHome(role)} replace />
  }

  return <Outlet />
}
