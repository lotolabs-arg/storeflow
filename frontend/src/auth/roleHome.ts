import type { Role } from '@/types'

/** Ruta "de inicio" a la que redirigir a cada rol una vez autenticado. */
export function roleHome(role: Role | null): string {
  if (role === 'SUPER_ADMIN') return '/admin/sucursales'
  return '/'
}
