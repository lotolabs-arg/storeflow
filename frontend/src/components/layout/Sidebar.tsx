import { NavLink } from 'react-router-dom'
import {
  BarChart3,
  Building2,
  LayoutGrid,
  Package,
  Settings,
  ShoppingCart,
  Store,
  Tags,
  Users,
  X,
} from 'lucide-react'
import { useAuth } from '@/auth/AuthContext'
import type { Role } from '@/types'

interface NavItem {
  label: string
  to: string
  icon: typeof LayoutGrid
  allow: Role[]
  end?: boolean
}

const navItems: NavItem[] = [
  { label: 'Punto de venta', to: '/', icon: LayoutGrid, allow: ['OWNER', 'EMPLOYEE'], end: true },
  { label: 'Ventas', to: '/ventas', icon: ShoppingCart, allow: ['OWNER', 'EMPLOYEE'] },
  { label: 'Productos', to: '/catalogo/productos', icon: Package, allow: ['OWNER', 'EMPLOYEE'] },
  { label: 'Categorías', to: '/catalogo/categorias', icon: Tags, allow: ['OWNER', 'EMPLOYEE'] },
  { label: 'Clientes', to: '/clientes', icon: Users, allow: ['OWNER'] },
  { label: 'Reportes', to: '/reportes', icon: BarChart3, allow: ['OWNER', 'EMPLOYEE'] },
  { label: 'Configuración', to: '/configuracion', icon: Settings, allow: ['OWNER'] },
  { label: 'Sucursales', to: '/admin/sucursales', icon: Building2, allow: ['SUPER_ADMIN'] },
]

interface SidebarProps {
  mobileOpen: boolean
  onCloseMobile: () => void
}

/**
 * Menú lateral. En mobile es un drawer superpuesto (sin cambios). En
 * desktop/tablet arranca colapsado como un carril angosto de solo íconos
 * (`w-16`) y se expande a `w-64` al pasar el mouse por encima. El `aside`
 * siempre es `fixed` (nunca participa del flujo), así que expandirse no
 * empuja el contenido — se superpone encima. El div espaciador de abajo es
 * lo único que reserva el ancho real del carril colapsado en el layout.
 */
export function Sidebar({ mobileOpen, onCloseMobile }: SidebarProps) {
  const { role } = useAuth()
  const items = navItems.filter((item) => role && item.allow.includes(role))

  return (
    <>
      <div className="hidden shrink-0 lg:block lg:w-16" aria-hidden="true" />

      {mobileOpen && (
        <div className="fixed inset-0 z-40 bg-neutral-900/40 lg:hidden" onClick={onCloseMobile} />
      )}
      <aside
        className={`group fixed inset-y-0 left-0 z-50 flex w-64 flex-col overflow-hidden border-r border-neutral-200 bg-white shadow-lg transition-all duration-200 lg:w-16 lg:translate-x-0 lg:shadow-none lg:hover:w-64 lg:hover:shadow-lg ${
          mobileOpen ? 'translate-x-0' : '-translate-x-full'
        }`}
      >
        <div className="flex items-center justify-between px-4 py-5 lg:justify-center lg:px-0 lg:group-hover:justify-between lg:group-hover:px-4">
          <span className="flex items-center gap-2 whitespace-nowrap text-lg font-semibold text-primary-600">
            <Store size={22} className="shrink-0" />
            <span className="lg:hidden lg:group-hover:inline">StoreFlow</span>
          </span>
          <button
            type="button"
            onClick={onCloseMobile}
            className="shrink-0 rounded-sm p-1 text-neutral-500 hover:bg-neutral-100 lg:hidden"
            aria-label="Cerrar menú"
          >
            <X size={18} />
          </button>
        </div>
        <nav className="flex-1 space-y-1 overflow-y-auto overflow-x-hidden px-3 pb-4">
          {items.map((item) => {
            const Icon = item.icon
            return (
              <NavLink
                key={item.to}
                to={item.to}
                end={item.end}
                onClick={onCloseMobile}
                className={({ isActive }) =>
                  `flex items-center gap-3 whitespace-nowrap rounded-md px-3 py-2.5 text-sm font-medium transition-colors lg:justify-center lg:px-0 lg:group-hover:justify-start lg:group-hover:px-3 ${
                    isActive ? 'bg-primary-50 text-primary-700' : 'text-neutral-600 hover:bg-neutral-100'
                  }`
                }
              >
                <Icon size={18} className="shrink-0" />
                <span className="lg:hidden lg:group-hover:inline">{item.label}</span>
              </NavLink>
            )
          })}
        </nav>
      </aside>
    </>
  )
}
