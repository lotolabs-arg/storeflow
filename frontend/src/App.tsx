import { Navigate, Route, Routes } from 'react-router-dom'
import { useAuth } from '@/auth/AuthContext'
import { ProtectedRoute } from '@/auth/ProtectedRoute'
import { roleHome } from '@/auth/roleHome'
import { AppLayout } from '@/components/layout/AppLayout'
import { LoginPage } from '@/pages/auth/LoginPage'
import { OAuthCallbackPage } from '@/pages/auth/OAuthCallbackPage'
import { PosPage } from '@/pages/pos/PosPage'
import { SalesListPage } from '@/pages/ventas/SalesListPage'
import { SaleDetailPage } from '@/pages/ventas/SaleDetailPage'
import { ProductsPage } from '@/pages/catalogo/ProductsPage'
import { CategoriesPage } from '@/pages/catalogo/CategoriesPage'
import { ClientsPage } from '@/pages/clientes/ClientsPage'
import { ReportsPage } from '@/pages/reportes/ReportsPage'
import { ConfiguracionPage } from '@/pages/configuracion/ConfiguracionPage'
import { BranchSearchPage } from '@/pages/admin/BranchSearchPage'
import { BranchDetailPage } from '@/pages/admin/BranchDetailPage'

/** Cualquier ruta no reconocida: manda a login (sin sesión) o al home del rol activo. */
function CatchAll() {
  const { isAuthenticated, role } = useAuth()
  if (!isAuthenticated) return <Navigate to="/login" replace />
  return <Navigate to={roleHome(role)} replace />
}

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/auth/callback" element={<OAuthCallbackPage />} />

      <Route element={<ProtectedRoute allow={['OWNER', 'EMPLOYEE']} />}>
        <Route element={<AppLayout />}>
          <Route index element={<PosPage />} />
          <Route path="/ventas" element={<SalesListPage />} />
          <Route path="/ventas/:id" element={<SaleDetailPage />} />
          <Route path="/catalogo/productos" element={<ProductsPage />} />
          <Route path="/catalogo/categorias" element={<CategoriesPage />} />
          <Route path="/reportes" element={<ReportsPage />} />

          {/* Clientes y Configuración: solo OWNER puede — el backend rechaza a EMPLOYEE en estos endpoints. */}
          <Route element={<ProtectedRoute allow={['OWNER']} />}>
            <Route path="/clientes" element={<ClientsPage />} />
            <Route path="/configuracion" element={<ConfiguracionPage />} />
          </Route>
        </Route>
      </Route>

      <Route element={<ProtectedRoute allow={['SUPER_ADMIN']} />}>
        <Route element={<AppLayout />}>
          <Route path="/admin/sucursales" element={<BranchSearchPage />} />
          <Route path="/admin/sucursales/:id" element={<BranchDetailPage />} />
          <Route path="/admin/sucursales/:branchId/ventas/:id" element={<SaleDetailPage />} />
        </Route>
      </Route>

      <Route path="*" element={<CatchAll />} />
    </Routes>
  )
}
