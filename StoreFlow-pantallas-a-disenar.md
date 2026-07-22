# StoreFlow — inventario de pantallas del frontend

> **Actualización:** este archivo empezó como un checklist para planificar diseños que Leo iba a pasar como imágenes. Leo después pidió que el frontend completo lo construyera Claude directamente (incluyendo el panel SUPER_ADMIN, que abajo figuraba "fuera de alcance"). Se deja el checklist como registro de qué se construyó y dónde vive cada pantalla.

Roles: **O** = Owner, **E** = Employee, **SA** = Super Admin.

---

## 0. Login y sesión

- [x] **Login** (email + contraseña) — `src/pages/auth/LoginPage.tsx`. Maneja el caso de cuentas ambiguas (mismo email como Owner y Employee) mostrando el selector de cuenta inline.
- [x] **Cambiar mi contraseña** — `src/pages/auth/ChangePasswordModal.tsx`, accesible desde el botón "Contraseña" del Topbar (O/E).
- [x] **Login de Google (SUPER_ADMIN)** — botón en LoginPage + `src/pages/auth/OAuthCallbackPage.tsx`, que lee el token del fragment de la URL que devuelve `OAuth2LoginSuccessHandler`.
- [x] **Sesión expirada / no autorizado** — un 401 global limpia la sesión y redirige a `/login` (interceptor en `src/lib/apiClient.ts`); un rol sin permiso para una ruta se redirige silenciosamente a su home (`ProtectedRoute.tsx`); errores 403 puntuales (ej. una acción no permitida) se muestran como toast.

## 1. Estructura general

- [x] **Header/topbar persistente** — `src/components/layout/Topbar.tsx`: nombre de sucursal, rol, cambiar contraseña, salir.
- [x] **Sidebar de navegación con diferencias por rol** — `src/components/layout/Sidebar.tsx`, filtrada según el rol activo y calcada de los `@PreAuthorize` reales del backend (no de una suposición): Employee ve POS/Ventas/Catálogo/Reportes(arqueo); Owner ve además Clientes/Configuración y todos los reportes; SUPER_ADMIN ve Sucursales.

## 2. POS (punto de venta)

- [x] **Pantalla principal de venta**, 3 columnas — `src/pages/pos/PosPage.tsx` + `ProductGrid.tsx` / `TicketPanel.tsx` / `ClientPicker.tsx` / `PaymentMethodsPanel.tsx`.
  - Selección de cliente: búsqueda (solo Owner/SUPER_ADMIN, por permisos del backend) o alta rápida por WhatsApp+nombre (cualquier rol, vía find-or-create).
  - Medios de pago con reparto entre varios (`baseAmount` por línea), % automático por medio, ajuste manual explícito opcional, referencia para transferencia.
  - Ajuste general de la venta (recargo/descuento + motivo obligatorio).
  - Vista previa del total calculada en el cliente (`src/lib/salePricing.ts`, réplica exacta del pipeline de `SaleService`).
  - Errores de stock/negocio se muestran vía toast con el mensaje real del backend.
  - Pendiente/no incluido: botón de compartir comprobante por WhatsApp (`wa.me`) — no implementado en esta pasada.

## 3. Ventas

- [x] **Listado de ventas** — `src/pages/ventas/SalesListPage.tsx`, filtro por estado.
- [x] **Detalle de venta + anulación** — `src/pages/ventas/SaleDetailPage.tsx`.

## 4. Catálogo

- [x] **Listado de productos** con búsqueda/categoría/activo/stock bajo — `src/pages/catalogo/ProductsPage.tsx`.
- [x] **Ventana única de alta/edición de producto** — `src/pages/catalogo/ProductFormModal.tsx`, precargada en edición, precio de venta calculado en vivo. Crear/editar lo puede hacer cualquier rol de la sucursal; activar/desactivar es solo Owner/SUPER_ADMIN (así lo exige el backend).
- [x] **Listado y alta/edición de categorías** — `src/pages/catalogo/CategoriesPage.tsx` + `CategoryFormModal.tsx`. Employee solo lectura.

## 5. Clientes — solo Owner

- [x] **Listado de clientes / panel de deudores** — `src/pages/clientes/ClientsPage.tsx`, filtro "solo con cuenta corriente", alta rápida.
- [x] **Edición de cliente** — `src/pages/clientes/ClientFormModal.tsx`.

## 6. Reportes

- [x] **Arqueo de caja del día + cierre de caja** — `src/pages/reportes/CashRegisterTab.tsx`. Owner y Employee.
- [x] **Ventas por categoría / top productos / top clientes / top vendedores** — `src/pages/reportes/RankingTab.tsx` (componente genérico reutilizado por las 4 pestañas), `ReportsPage.tsx`. Solo Owner (y SUPER_ADMIN si operara sobre una sucursal, aunque en la práctica no lo hace).

## 7. Configuración — solo Owner

- [x] **Medios de pago** (las 5 filas fijas) — `src/pages/configuracion/PaymentMethodsTab.tsx`.
- [x] **Empleados**: listado, alta, edición, activar/desactivar, resetear contraseña — `src/pages/configuracion/EmployeesTab.tsx`.
- [x] **Perfil de la sucursal** — `src/pages/configuracion/BranchProfileTab.tsx`.

## 8. Panel SUPER_ADMIN (agregado luego, ya no está "fuera de alcance")

- [x] **Buscador de sucursales por CUIL** — `src/pages/admin/BranchSearchPage.tsx`. El backend no tiene un endpoint de "listar todas las sucursales", solo búsqueda por `ownerCUIL`, así que esta pantalla es un buscador, no un listado navegable.
- [x] **Alta de sucursal + Owner** — `src/pages/admin/BranchFormModal.tsx`.
- [x] **Detalle/edición de sucursal, transición de estado, activar/desactivar Owner, resetear password de Owner** — `src/pages/admin/BranchDetailPage.tsx` + `ResetOwnerPasswordModal.tsx`.

---

## Fuera de alcance (confirmado, sigue sin construirse)

- Importación masiva de productos por CSV/Excel.
- Switch de "permitir venta con stock negativo" y otras configuraciones avanzadas de sucursal.
- Botón de comprobante por WhatsApp en el POS.
