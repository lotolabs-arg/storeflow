# 🏪 StoreFlow

> SaaS multi-tenant de **Punto de Venta (POS)** y **gestión de stock** para comercios de barrio en Argentina — ferreterías, almacenes, kioscos.

---

## 📋 Tabla de contenidos

- [🎯 Visión](#-visión)
- [⚡ Principios de diseño](#-principios-de-diseño)
- [🧱 Núcleo del sistema](#-núcleo-del-sistema)
- [✨ Módulos de valor agregado](#-módulos-de-valor-agregado)
- [🚫 Fuera de alcance (MVP)](#-fuera-de-alcance-mvp)
- [👥 Roles y permisos](#-roles-y-permisos)
- [🗄️ Modelo de datos](#️-modelo-de-datos)
- [🏗️ Arquitectura técnica](#️-arquitectura-técnica)
- [🧪 Testing](#-testing)
- [🖥️ Frontend](#️-frontend)
- [🚀 Estado actual](#-estado-actual)

---

## 🎯 Visión

StoreFlow es un SaaS B2B multi-tenant de Punto de Venta y gestión de stock, pensado para comercios de barrio en Argentina. Usuarios con poca alfabetización técnica que necesitan **velocidad extrema** en el mostrador.

**🩹 Problema que resuelve:** el software de POS existente es demasiado complejo, genérico o caro. StoreFlow ofrece una solución hiperlocal y ultrarrápida que entiende la realidad del comercio de barrio: fiado, ventas en negro, inflación constante, múltiples medios de pago.

**💵 Modelo de negocio:** suscripción mensual a precio fijo (SaaS).

**🐳 Infraestructura:** contenedores Docker, arquitectura multi-tenant sólida con aislamiento estricto de datos por cliente.

---

## ⚡ Principios de diseño

- **🏎️ Velocidad ante todo** — operable con lector de código de barras físico o pantalla táctil, en la menor cantidad de clics posible.
- **👁️ Divulgación progresiva** — UI mínima; campos extra (DNI, nombre) aparecen dinámicamente solo cuando la acción específica los requiere.
- **🚫📄 Cero burocracia** — sin facturación electrónica fiscal en este MVP, control de gestión interno únicamente. Un flag `fiscallyInvoiced` permite al comerciante autodeclarar si una venta fue facturada; StoreFlow no tiene lógica fiscal.

---

## 🧱 Núcleo del sistema

El corazón de StoreFlow es la **gestión de stock** y la **gestión de ventas**. Todo lo demás se construye alrededor de este loop transaccional.

### 📦 Catálogo y stock

- **Una sola ventana para cargar/editar producto:** no hay una ventana separada para "reponer stock" — es el mismo formulario de editar producto, precargado con todos sus valores actuales (categoría, nombre, barcode, costo, margen, stock, tipo de unidad, fraccionable, stock mínimo). El stock se pisa con el valor final que se cargue (no se suma una cantidad entrante); lo mismo para costo/margen. Si el usuario no toca un campo, simplemente se reenvía igual. Si el producto no existe, se crea con esa misma ventana pero todo vacío.
- **Categorías planas:** lista simple por sucursal, sin subcategorías anidadas. Botón "+" inline para crear categoría al vuelo.
- **Importación masiva:** carga de CSV/Excel para el stock inicial.

### 🛒 Punto de venta (POS) — interfaz de 3 columnas

| Columna | Función |
|---|---|
| ⬅️ **Izquierda — Catálogo rápido** | Buscador predictivo; lista de productos frecuentes sin código de barras con botón `>` para llevarlos al ticket. |
| ⏺️ **Centro — Ticket activo** | Los escaneos físicos de código de barras caen directo acá, sumando 1 a la cantidad. Controles `+`/`-` y subtotal por línea. |
| ➡️ **Derecha — Checkout dinámico** | Total grande; botones de medio de pago con recargo/descuento automático (divulgación progresiva). |

**Detalle del checkout dinámico:**

- 🏦 **Transferencia:** revela un campo opcional, "Nombre en el comprobante".
- 📒 **Cuenta corriente (fiado):** el monto se bloquea, revela campo DNI. Si el DNI existe, autocompleta nombre y muestra deuda actual, desbloquea el monto. Si es nuevo, revela Nombre + Teléfono; al completarse, desbloquea el monto y crea el cliente en segundo plano.
- 💵💳 **Efectivo/tarjeta (sin cliente registrado):** campo opcional de WhatsApp al cerrar. Un número existente autocompleta el nombre; uno nuevo solo pide el nombre.

---

## ✨ Módulos de valor agregado

### 💬 Fidelización de clientes (comprobante por WhatsApp)

Al cerrar una venta, un botón genera un link nativo `wa.me` (sin APIs pagas de Meta) que abre el WhatsApp del comerciante con un mensaje prellenado: detalle de ítems, total, medio de pago, y estado de cuenta corriente si aplica.

### 🧾 Clientes (cuenta corriente / fiado)

- **Panel de deudores:** clientes con saldo pendiente (pantalla dedicada, solo Owner/SUPER_ADMIN).
- **Buscar cliente en el POS:** los 3 roles (Owner, Employee, SUPER_ADMIN) pueden listar/buscar clientes de su sucursal por nombre, WhatsApp o DNI — un Employee ya podía editar cualquier Client vía `PATCH /clients/{id}`, así que poder encontrarlo (para asociarlo a una venta, o para cobrarle su cuenta corriente) no es una escalada de privilegio adicional.
- **Flujo "pago a cuenta":** desde el POS, buscar cliente (o tipear su DNI como si fuera un código de barras + Enter) → ver deuda total → ingresar pago parcial o total con el medio de cobro real (nunca `CURRENT_ACCOUNT` sobre sí mismo) → descuenta `Client.currentAccountAmount`, queda registrado como `ClientAccountPayment` (distinto de una `Sale`, no hay productos), y ofrece emitir comprobante por WhatsApp igual que una venta.

### 📊 Reportes

- **Arqueo de caja diario:** totales desglosados por medio de pago exacto (efectivo, débito, crédito, transferencia, cuenta corriente), para un único día (00:00 a 23:59 hora local), cada uno con 3 columnas — **Total**, **Facturado** y **No facturado** — según el flag `fiscallyInvoiced` de la venta a la que pertenece cada porción de pago. Las transferencias se listan una por una con el "nombre en el comprobante" capturado al momento de la venta, para cruzar con el homebanking. También lista, una por una, las ventas del día que tuvieron un ajuste manual (monto + descripción), para que quien hace el arqueo sepa si tenerlo en cuenta ante una diferencia. Se calcula siempre en vivo desde las Sales — nunca bloquea ni depende de que exista un cierre. Solo cuenta ventas `COMPLETED`: una venta cancelada no impacta el arqueo aunque se haya cobrado en efectivo (decisión confirmada — no se corrige a futuro sin pedirlo explícitamente). **Importante:** las columnas Total/Facturado/No facturado suman `SalePaymentMethod.baseAmount` (lo tipeado tal cual por el cajero), nunca el recargo/descuento de la venta — el total del día por recargo/descuento no aparece desglosado en ningún medio de pago puntual (es un concepto aparte, ver `Sale.feeAmount`).
- **Facturación por período:** a diferencia del arqueo, no es de un solo día ni por medio de pago — es el total facturado vs. no facturado (usando `Sale.amount`, que ya incluye el recargo/descuento) en cualquier rango de fechas seleccionable, pensado para uso contable.
- **Cierre de caja (opcional):** al final del día, quien cierra ingresa cuánto efectivo hay físicamente en la caja; el sistema calcula la diferencia contra lo esperado y lo guarda como historial (`CashClosing`). No abre/cierra nada, no bloquea ventas, no requiere un monto inicial — es un registro de auditoría inmutable: volver a cerrar el mismo día (por ejemplo para recontar) agrega un nuevo registro en vez de sobrescribir el anterior, y todo el historial del día puede consultarse aparte del arqueo (que siempre muestra el cierre más reciente).
- **Ventas por categoría:** totales de cantidad e importe por Category, en un rango de fechas (sin costo/margen — solo lo vendido).
- **Rankings (rango de fechas, listado completo):** producto más vendido por unidades, cliente que más gastó en total, vendedor con más ventas realizadas (por cantidad, no por monto).
- **Stock bajo:** no es un reporte aparte — es un filtro (`belowMinimumStock=true`) sobre el listado existente de Product, comparando `inStock` contra el `minimumStock` configurado por producto.

### ⚙️ Configuración

- **Perfil de la sucursal:** nombre, dirección, teléfono, texto de pie de ticket personalizado.
- **Reglas de caja:** porcentaje de recargo/descuento configurable por medio de pago (ej. débito +5%, crédito +15%).
- **Switch de stock negativo:** permitir/prohibir vender con stock negativo. Cuando está permitido, el costo actual (el último cargado) aplica a todas las ventas futuras hasta la próxima actualización de stock/costo — sin recálculo retroactivo.

---

## 🚫 Fuera de alcance (MVP)

- ❌ Facturación electrónica fiscal (AFIP/CAE/WSFE).
- ❌ Integración paga de WhatsApp Business API.
- ❌ Categorías anidadas/jerárquicas.

---

## 👥 Roles y permisos

### Jerarquía

| Rol | Alcance | Entidad de sesión | Autenticación |
|---|---|---|---|
| 🛡️ `SUPER_ADMIN` | Todas las sucursales (plataforma) | Cuenta fija de plataforma (sin fila `Branch`) | Google OAuth2 |
| 👑 `OWNER` | Una sucursal | `Owner` (FK → Branch) | Usuario/contraseña (hash) |
| 🧑‍💼 `EMPLOYEE` | Una sucursal (la propia) | `Employee` (FK → Branch) | Usuario/contraseña (hash) |

`OWNER` tiene todos los permisos de `EMPLOYEE` más los administrativos — no hace falta una fila de `Employee` separada para que el usuario principal de la sucursal opere el POS.

### Matriz de permisos

| Acción | 🛡️ SUPER_ADMIN | 👑 OWNER | 🧑‍💼 EMPLOYEE |
|---|:---:|:---:|:---:|
| Crear / suspender / cerrar una Branch | ✅ | ❌ | ❌ |
| Resetear password de OWNER (olvidada del todo) | ✅ | ❌ | ❌ |
| Resetear password de EMPLOYEE (olvidada del todo) | ✅ | ✅ (su sucursal) | ❌ |
| Crear Employee | ✅ (cualquier sucursal) | ✅ (su sucursal) | ❌ |
| Editar Employee | ✅ (cualquier sucursal) | ✅ (su sucursal) | ❌ |
| Deshabilitar/habilitar Employee | ✅ (cualquier sucursal) | ✅ (su sucursal) | ❌ |
| Cambiar la propia contraseña (self-service) | ❌ (usa Google OAuth) | ✅ | ✅ |
| Configurar BranchPaymentMethod (recargos/descuentos) | ✅ (cualquier sucursal) | ✅ (su sucursal) | ❌ |
| Ver BranchPaymentMethod (para el checkout del POS) | ✅ (cualquier sucursal) | ✅ (su sucursal) | ✅ (su sucursal) |
| Gestionar Category (crear/editar) | ✅ (cualquier sucursal) | ✅ (su sucursal) | ❌ |
| Gestionar Product (crear/editar/actualizar stock) | ✅ (cualquier sucursal) | ✅ | ✅ |
| Habilitar/deshabilitar Category o Product | ✅ (cualquier sucursal) | ✅ (su sucursal) | ❌ |
| Operar el POS (vender) | ❌ (sin rol operativo) | ✅ | ✅ |
| Registrar pago a cuenta corriente | ✅ (cualquier sucursal) | ✅ | ✅ |
| Ver listado/detalle de Sales | ✅ (cualquier sucursal) | ✅ (su sucursal, todas) | ✅ (su sucursal, **solo las propias**) |
| Ver arqueo de caja (reporte diario) | ✅ (cualquier sucursal) | ✅ (su sucursal) | ✅ (su sucursal) |
| Registrar cierre de caja (conteo físico) | ✅ (cualquier sucursal) | ✅ (su sucursal) | ✅ (su sucursal) |
| Anular una Sale | ✅ (cualquier sucursal) | ✅ (su sucursal) | ✅ (su sucursal) |
| Listar/buscar Clientes (`GET /branches/{id}/clients`, usado por el picker del POS) | ✅ (cualquier sucursal) | ✅ (su sucursal) | ✅ (su sucursal) |
| Acceder a la pantalla "Clientes" / panel de deudores dedicado | ✅ (cualquier sucursal) | ✅ (su sucursal) | ❌ (solo vía el picker del POS) |
| Registrar/completar Client (find-or-create, perfil, cuenta corriente) | ✅ (cualquier sucursal) | ✅ | ✅ |
| Ver reportes de ventas por categoría / rankings (productos, clientes, vendedores) | ✅ (cualquier sucursal) | ✅ (su sucursal) | ❌ |
| Ver filtro de stock bajo (Product) | ✅ (cualquier sucursal) | ✅ (su sucursal) | ✅ (su sucursal) |

> 💡 **Por qué EMPLOYEE puede cerrar la caja:** el cierre es solo un registro de auditoría (conteo físico + diferencia calculada), no una edición de cifras — no hay nada que "embolsar" manipulando el número, porque `expectedCashAmount` se recalcula siempre desde las Sales reales. Por eso el cajero que atendió el turno es quien naturalmente lo registra. La anulación de venta también está permitida para EMPLOYEE, para corregir errores de carga en el momento; toda anulación queda atribuida vía `cancelledBy` para auditoría del dueño.
>
> 💡 **Por qué EMPLOYEE puede listar/buscar Clientes pero no acceder al panel de deudores:** un EMPLOYEE ya podía editar cualquier Client (`PATCH /clients/{id}`) desde antes — poder encontrarlo por nombre/WhatsApp/DNI no es una escalada adicional, y es imprescindible para el picker del POS y para el flujo de pago a cuenta corriente. La pantalla dedicada "Clientes" del frontend (navegación completa, filtros de deudores) sigue siendo exclusiva de Owner/SUPER_ADMIN por diseño de UI, no por una restricción distinta del endpoint.

### Autenticación

| Rol | Mecanismo | Recuperación de contraseña |
|---|---|---|
| SUPER_ADMIN | Google OAuth2 → emite el mismo JWT que los demás roles | N/A (delegado a la seguridad de la cuenta de Google) |
| OWNER | Usuario/contraseña, hash BCrypt → JWT | Self-service (contraseña anterior + confirmación) si la recuerda. Si la olvidó del todo, SUPER_ADMIN la resetea tipeando una nueva (no se genera random). |
| EMPLOYEE | Usuario/contraseña, hash BCrypt → JWT | Self-service si la recuerda. Si la olvidó del todo, el OWNER de esa sucursal (o SUPER_ADMIN) la resetea tipeando una nueva. |

**Login con email potencialmente ambiguo:** `POST /api/auth/login` prueba el email+contraseña contra Owner y Employee a la vez. Si matchea una sola cuenta, devuelve el token directo. Si matchea en ambas tablas (mismo email, sucursales distintas), devuelve la lista de cuentas candidatas sin token, y `POST /api/auth/login/select` confirma cuál abrir (revalidando todo, nunca confía ciegamente en el id elegido).

**Revocación:** deshabilitar una cuenta (`active=false`) o sacar un email de `SUPER_ADMIN_EMAILS` corta el acceso al instante — el filtro JWT revalida contra la base en cada request, no espera a que el token expire solo.

**Sucursal no-ACTIVE y login:** un OWNER puede loguearse igual aunque su Branch esté `SUSPENDED` o `CLOSED` — el login le sirve para consultar (reportes, deudas, etc.), nunca para operar; el frontend lo señaliza con un cartel amarillo persistente ("Sucursal suspendida/cerrada, no se puede operar") y el backend igual rechaza cualquier venta (`SaleService.create` valida `branch.status == ACTIVE` independientemente de esto). Un EMPLOYEE, en cambio, es bloqueado directamente en el login (`409`) si su Branch no está `ACTIVE` — no tiene un caso de uso de "solo consulta". `AuthResponse.branchStatus` (`null` para SUPER_ADMIN) es lo que el frontend usa para decidir si mostrar el cartel.

**Solo para dev/testing:** `POST /api/auth/dev/super-admin-token` emite un JWT de SUPER_ADMIN sin pasar por Google, gateado por `@Profile("dev")` — ver sección [🧪 Testing](#-testing) para el detalle y la advertencia de seguridad sobre `SPRING_PROFILES_ACTIVE` en producción.

**Autorización por rol:** implementada vía `@PreAuthorize` en cada endpoint según la matriz de arriba. Los casos donde la URL no alcanza a expresar la regla (ej. "este Employee es de MI sucursal" cuando la URL solo tiene el id del Employee, no el branchId) se resuelven con un chequeo adicional dentro del service, comparando contra la sucursal/cuenta del que llama.

### 🏷️ Regla de atribución de venta

`Sale.sellerType` (`OWNER`/`EMPLOYEE`) + `Sale.sellerId` identifican quién hizo la venta, resolviendo a `Owner.id` o `Employee.id` en la capa de aplicación. `Sale.cancelledBy` sigue la misma resolución cuando una venta se anula.

---

## 🗄️ Modelo de datos

> **🔒 Aislamiento multi-tenant:** fila compartida vía `branchId` en cada tabla del tenant. `Branch` es la entidad raíz del tenant. Ninguna query puede omitir el filtro por `branchId`.
> **🔑 Claves primarias:** UUID en todas las entidades. Nunca claves naturales (CUIL, DNI, código de barras) como PK.

### 🏢 Branch
*Entidad raíz del tenant. Una sucursal física. Un mismo CUIL puede tener varias sucursales. Solo datos de negocio — sin credenciales de login.*

| Campo | Tipo | Restricciones |
|---|---|---|
| id | UUID | PK |
| ownerCUIL | String | not null, indexado |
| branchName | String | not null |
| fiscalAddress | String | not null |
| latitude / longitude | Double | nullable |
| status | Enum | `ACTIVE`, `SUSPENDED`, `CLOSED` — default `ACTIVE` |
| allowNegativeStock | Boolean | not null, default `false` — permite vender con stock resultante negativo |
| ticketFooterText | String | nullable, máx. 500 — texto de pie personalizado para el comprobante de venta |
| createdAt | Instant | not null |
| version | Long | `@Version`, optimistic locking |

Único a nivel de constraint de base: `(ownerCUIL, fiscalAddress)`. A nivel de aplicación (`BranchService.create`/`update`), esta unicidad y la del email del Owner (ver más abajo) se relajan cuando la sucursal en conflicto está `CLOSED` (estado terminal, negocio cerrado para siempre) — se puede volver a usar el mismo CUIL+dirección, o el mismo email de Owner, para dar de alta una sucursal nueva. `SUSPENDED` sigue bloqueando, porque esa sucursal podría reabrir.

### 👑 Owner
*Login del usuario principal de la sucursal. 1 por Branch.*

| Campo | Tipo | Restricciones |
|---|---|---|
| id | UUID | PK |
| branchId | UUID | FK → Branch, único |
| fullName | String | not null |
| email | String | not null, único **entre Owners de sucursales no `CLOSED`** — ver nota en `Branch` |
| password | String | not null, hash BCrypt |
| telephoneNumber | String | not null |
| active | Boolean | default `true` |
| createdAt | Instant | not null |

### 🧑‍💼 Employee
*Login subordinado a una Branch. Lo crea el Owner o el SUPER_ADMIN.*

| Campo | Tipo | Restricciones |
|---|---|---|
| id | UUID | PK |
| branchId | UUID | FK → Branch |
| fullName | String | not null |
| CUIL | String | not null |
| email | String | not null, único |
| password | String | not null, hash BCrypt |
| telephoneNumber | String | not null |
| active | Boolean | default `true` |
| createdAt | Instant | not null |

### 🏷️ Category

| Campo | Tipo | Restricciones |
|---|---|---|
| id | UUID | PK |
| name | String | not null |
| branchId | UUID | FK → Branch |
| active | Boolean | default `true` — soft delete |
| isDefault | Boolean | default `false` — `true` solo en la Category permanente "Sin etiqueta" de cada Branch |
| createdAt | Instant | not null |

Único: `(branchId, name)`. Requiere Branch `ACTIVE` para crearse. Solo lectura habilitada para `EMPLOYEE` (necesita ver categorías para asignarlas a un Product); crear/editar/deshabilitar es `SUPER_ADMIN`/`OWNER`.

**Category por defecto ("Sin etiqueta"):** cada Branch tiene, desde su creación, exactamente una Category permanente llamada "Sin etiqueta" (`isDefault=true`), seedeada automáticamente por `CategoryService#seedDefaultForBranch` en la misma transacción que `BranchService#create` — mismo patrón que el seed de `BranchPaymentMethod`. No hay endpoint para crearla ni borrarla manualmente, y `PATCH /categories/{id}` (rename) y `PATCH /categories/{id}/active` (deshabilitar) devuelven 409 si se intentan sobre ella. Cuando se deshabilita cualquier OTRA Category, todos los Products que tenía asignados se reasignan automáticamente, en la misma transacción, a "Sin etiqueta" — así ningún Product queda apuntando a una Category que ya no puede volver a guardarse (antes, al deshabilitar una Category, sus Products quedaban permanentemente bloqueados para cualquier edición, porque `ProductService` exige que la Category asignada esté activa).

### 📦 Product

| Campo | Tipo | Restricciones |
|---|---|---|
| id | UUID | PK |
| barcode | String | nullable, único por branchId |
| branchId | UUID | FK → Branch |
| categoryId | UUID | FK → Category (misma branch, activa) |
| name | String | not null |
| cost | BigDecimal | not null |
| profitMarginPercentage | BigDecimal | not null |
| salePrice | BigDecimal | derivado de cost + margen, persistido, nunca aceptado del cliente |
| inStock | BigDecimal | soporta unidades fraccionadas |
| minimumStock | BigDecimal | default `0`; `0` = sin alerta configurada |
| fractionable | Boolean | not null |
| unitType | Enum | `UNIT`, `KG`, `LITER`, `METER` |
| active | Boolean | default `true` — soft delete |
| createdAt | Instant | not null |
| version | Long | `@Version` |

**Edición unificada, una sola ventana:** `PATCH /products/{id}` es el único endpoint de edición — no existe un endpoint separado de "restock". Recibe todos los campos a la vez (`categoryId`, `barcode`, `name`, `cost`, `profitMarginPercentage`, `inStock`, `fractionable`, `unitType`, `minimumStock`) y recalcula `salePrice` a partir del `cost`/`profitMarginPercentage` recibidos. `inStock` es el **stock final** (se pisa, no se suma) — el front precarga el formulario con `GET /products/{id}` y reenvía todo, tocando solo lo que cambia.

**Stock bajo:** `GET /branches/{branchId}/products?belowMinimumStock=true` filtra el listado a los productos con `minimumStock > 0` e `inStock < minimumStock`. Combinable con los demás filtros existentes (`search`, `categoryId`, `active`).

### 🧾 Client
*Se crea liviano en la primera venta (`whatsappNumber` + `fullName`). Se completa in-place al pedir cuenta corriente — nunca se duplica.*

| Campo | Tipo | Restricciones |
|---|---|---|
| id | UUID | PK |
| branchId | UUID | FK → Branch |
| whatsappNumber | String | único por branchId, clave de unificación, inmutable |
| fullName | String | nullable |
| clientDNI | String | nullable, único por branchId cuando existe; **obligatorio si `hasCurrentAccount=true`** (`ClientService.update` rechaza con 409 si se intenta habilitar cuenta corriente sin DNI) |
| currentAccountAmount | BigDecimal | default `0`, nunca se setea directo desde un request — sube al vender con `CURRENT_ACCOUNT` (`SaleService.create`), baja al registrar un `ClientAccountPayment` o al cancelar la venta que la generó (`SaleService.cancel`) |
| currentAccountLimit | BigDecimal | nullable = sin límite |
| hasCurrentAccount | Boolean | default `false` |
| createdAt | Instant | not null |

`POST /branches/{branchId}/clients/find-or-create` (los 3 roles): recibe `whatsappNumber` + `fullName`. Si ya existe un Client con ese `whatsappNumber`, lo devuelve tal cual (completa `fullName` solo si faltaba, nunca lo pisa) — si no, lo crea. `PATCH /clients/{id}` (los 3 roles) completa el resto del perfil y habilita/deshabilita cuenta corriente; nunca toca `whatsappNumber` ni `currentAccountAmount`. `GET /branches/{branchId}/clients` (listado/búsqueda, los 3 roles) alimenta tanto la pantalla dedicada "Clientes" (Owner/SUPER_ADMIN) como el picker del POS (los 3 roles, con `search` por nombre/WhatsApp/DNI). Detalle por id (`GET /clients/{id}`) sigue siendo solo `SUPER_ADMIN`/`OWNER`. `POST /clients/{id}/account-payments` (los 3 roles) registra un pago contra la cuenta corriente — ver `ClientAccountPayment` más abajo.

### 💵 ClientAccountPayment
*Un pago que el Client hace para saldar (parcial o totalmente) su cuenta corriente. Distinto de una Sale: no hay Products involucrados, y el efecto es el inverso — siempre resta de `Client.currentAccountAmount`, nunca suma. Inmutable una vez registrado, sin edición ni anulación.*

| Campo | Tipo | Restricciones |
|---|---|---|
| id | UUID | PK |
| branchId | UUID | FK → Branch |
| clientId | UUID | FK → Client |
| amount | BigDecimal | not null, > 0, nunca puede superar `Client.currentAccountAmount` al momento del pago |
| branchPaymentMethodId | UUID | FK → BranchPaymentMethod; nunca puede ser el de tipo `CURRENT_ACCOUNT` |
| referenceName | String | nullable, mismo uso que en `SalePaymentMethod` (p. ej. nombre en una transferencia) |
| paidBy | UUID | resuelve a Owner.id o Employee.id, quien registró el pago |
| paidAt | Instant | not null |

`POST /clients/{clientId}/account-payments` (los 3 roles, verificado en el service igual que `PATCH /clients/{id}`): valida que el medio de pago exista en la sucursal del Client, esté activo y no sea `CURRENT_ACCOUNT`; valida que `amount` no supere el saldo actual; resta `amount` de `Client.currentAccountAmount` y devuelve el saldo resultante junto con el pago, para que el frontend pueda armar el comprobante sin una segunda consulta.

### 💰 Sale

| Campo | Tipo | Restricciones |
|---|---|---|
| id | UUID | PK |
| branchId | UUID | FK → Branch |
| sellerType | Enum | `OWNER`, `EMPLOYEE` |
| sellerId | UUID | resuelve a Owner.id o Employee.id según sellerType (capa de app, no FK de DB) |
| clientId | UUID | FK → Client, nullable = venta anónima |
| amount | BigDecimal | not null; total final = `productSubtotal + adjustmentAmount ± feeAmount`, calculado siempre desde cero — nunca sumando los `SalePaymentMethod` |
| adjustmentAmount | BigDecimal | nullable, monto fijo (no %) positivo o negativo. Se suma al subtotal de productos como si fuera un ítem más, antes de repartir entre medios de pago. `null` = sin ajuste |
| adjustmentDescription | String | obligatoria cuando `adjustmentAmount` está presente; ausente si no |
| feePaymentType | Enum | nullable; el `BranchPaymentMethod.paymentType` cuya configuración generó el recargo/descuento único de la venta. `null` = sin fee |
| feePercentage | BigDecimal | nullable, siempre junto con `feePaymentType` |
| feeIsSurcharge | Boolean | nullable; `true` = recargo (se suma), `false` = descuento (se resta) |
| feeAmount | BigDecimal | nullable; `productSubtotal × feePercentage / 100`, nunca negativo (el signo lo da `feeIsSurcharge`) |
| fiscallyInvoiced | Boolean | default `false` |
| saleDate | Instant | not null |
| status | Enum | `COMPLETED`, `CANCELLED` |
| cancelledBy | UUID | nullable, mismo criterio que sellerId |

**`sellerName` en la respuesta de la API:** `SaleResponse` incluye además `sellerName` (String), el `fullName` del Owner o Employee resuelto por `SaleController` a partir de `sellerType`/`sellerId` — no es una columna de la tabla `Sale`, se calcula al armar la respuesta (mismo patrón que `ReportService#resolveSellerName` en el reporte de top vendedores), con un caché por request para no repetir el lookup cuando se listan varias ventas del mismo vendedor.

> 🆕 **Fórmula de cálculo:**
> 1. Por cada `SaleItem`: `unitPriceAtSale` = `Product.salePrice` actual (snapshot), `subtotal` = `unitPriceAtSale × quantity`. Se suma todo → `productSubtotal`.
> 2. Si la venta tiene `adjustmentAmount` (un ajuste manual único a nivel venta, con `adjustmentDescription` obligatoria), se suma a `productSubtotal` → `totalToCover`. Sin ajuste, `totalToCover = productSubtotal`. Rechaza con 409 si el ajuste deja `totalToCover` negativo.
> 3. El cajero reparte `totalToCover` en uno o más `SalePaymentMethod`, indicando cuánto de la base (`baseAmount`) va por cada medio — la suma de todos los `baseAmount` debe dar exactamente `totalToCover` (409 si no). **`SalePaymentMethod` nunca lleva ningún cálculo de recargo/descuento** — solo registra de dónde vino la plata.
> 4. Aparte, y **completamente independiente de cuánto se haya tipeado en cada medio de pago**, se calcula el recargo/descuento único de la venta (`Sale.feePaymentType`/`feePercentage`/`feeIsSurcharge`/`feeAmount`), siempre como un % puro de `productSubtotal` (nunca del `adjustmentAmount`, nunca de ningún `baseAmount`):
>    - **Un solo medio de pago:** se usa el `percentage`/`isSurcharge` de ese medio (si tiene 0%, no hay fee).
>    - **Dos o más medios de pago:** un descuento nunca aplica (se cancela por combinarse). Se toma el porcentaje más alto entre los medios de tipo recargo (`isSurcharge=true`) efectivamente usados; si ninguno es de tipo recargo, no hay fee.
>    - En ambos casos: `feeAmount = productSubtotal × feePercentage / 100`, redondeado — este cálculo no sabe ni le importa cuánto se asignó a ningún medio en particular.
> 5. `Sale.amount = totalToCover ± feeAmount` (suma si `feeIsSurcharge=true`, resta si `false`), calculado directamente a partir de estos tres componentes — **nunca** sumando los `SalePaymentMethod.baseAmount` ni acumulando por línea.
>
> Ejemplo (recargo, 2+ medios): 2 tornillos ($100 c/u) + 1 martillo ($500) → `productSubtotal=$700`. Descuento por cliente frecuente de -$10 (`adjustmentAmount=-10`) → `totalToCover=$690`. Cajero reparte $390 efectivo (0%) + $300 crédito (+15%, el único medio con recargo entre los dos usados): el fee se calcula sobre `productSubtotal` ($700 × 15% = $105), sin importar que solo $300 se hayan puesto en la tarjeta → `feePaymentType=CREDIT`, `feeAmount=$105`. `Sale.amount = $690 + $105 = $795`. Los `SalePaymentMethod` quedan tal cual se tipearon: cash `baseAmount=$390`, credito `baseAmount=$300`.
>
> Ejemplo (descuento cancelado, 2+ medios): mismo carrito, pagando $350 efectivo + $350 con un medio configurado con 10% de descuento (`isSurcharge=false`): al ser dos medios, ese 10% no se aplica — `feeAmount=null`, `Sale.amount = $700`. Si en cambio se paga *todo* ($700) con ese medio de descuento como único medio, sí se aplica: `feeAmount=$70`, `amount=$630`.
>
> **Stock:** cualquier item que dejaría `Product.inStock` negativo rechaza toda la venta (409); nada se persiste. **Cuenta corriente:** un pago `CURRENT_ACCOUNT` requiere `clientId`, valida `Client.hasCurrentAccount=true` y que no supere `currentAccountLimit` (si tiene), y suma el `baseAmount` de esa porción a `Client.currentAccountAmount` (el fee de la venta nunca se prorratea hacia la cuenta corriente). **Cancelación:** repone el stock de cada item vendido y resta de `Client.currentAccountAmount` el `baseAmount` que se hubiera pagado por `CURRENT_ACCOUNT`; cualquier `OWNER`/`EMPLOYEE` de la sucursal puede cancelar cualquier venta de esa sucursal (no solo la propia). `SUPER_ADMIN` no puede vender (no tiene rol operativo).

### 💳 BranchPaymentMethod
*Configuración por sucursal de recargos/descuentos por medio de pago.*

| Campo | Tipo | Restricciones |
|---|---|---|
| id | UUID | PK |
| branchId | UUID | FK → Branch |
| paymentType | Enum | `CASH`, `DEBIT`, `CREDIT`, `TRANSFER`, `CURRENT_ACCOUNT` |
| percentage | BigDecimal | nunca negativo, default `0` |
| isSurcharge | Boolean | `true` = recargo, `false` = descuento |
| active | Boolean | default `true` |
| createdAt | Instant | not null |

Único: `(branchId, paymentType)`. **Sin endpoint de creación/borrado:** las 5 filas se siembran automáticamente al crear la Branch (mismo paso transaccional que Branch + Owner), cada una en `percentage=0`/`isSurcharge=false`/`active=true`. Desde la vista de configuraciones solo se edita `percentage`+`isSurcharge` (`PATCH /branches/{branchId}/payment-methods/{paymentType}`, `SUPER_ADMIN`/`OWNER`) o se activa/desactiva (`PATCH .../active`). Lectura (`GET /branches/{branchId}/payment-methods`) habilitada también para `EMPLOYEE`, que la necesita para mostrar el recargo/descuento automático en el checkout del POS.

### 🧺 SaleItem
*Snapshot inmutable de precio/cantidad al momento de la venta.*

| Campo | Tipo | Restricciones |
|---|---|---|
| id | UUID | PK |
| saleId | UUID | FK → Sale |
| productId | UUID | FK → Product |
| quantity | BigDecimal | not null |
| unitPriceAtSale | BigDecimal | snapshot, inmutable |
| subtotal | BigDecimal | snapshot, inmutable |

### 🔀 SalePaymentMethod
*Soporta pagos combinados (mitad efectivo, mitad tarjeta).*

| Campo | Tipo | Restricciones |
|---|---|---|
| id | UUID | PK |
| saleId | UUID | FK → Sale |
| branchPaymentMethodId | UUID | FK → BranchPaymentMethod |
| baseAmount | BigDecimal | not null; monto asignado a este medio, exactamente como lo tipeó el vendedor — nunca ajustado por ningún % |
| referenceName | String | nullable, "nombre en el comprobante" para TRANSFER |

> 💵 **Ajuste manual y recargo/descuento viven en `Sale`, no acá:** `SalePaymentMethod` es deliberadamente un registro "puro" de dónde vino la plata — nunca lleva `amount`, `percentage` ni `isSurcharge`. El ajuste (`adjustmentAmount`/`adjustmentDescription`) y el recargo/descuento único (`feePaymentType`/`feePercentage`/`feeIsSurcharge`/`feeAmount`) son ambos campos de `Sale`, calculados una sola vez sobre `productSubtotal` — nunca por línea de pago y nunca en función de cuánto se haya asignado a cada medio. Ver la fórmula completa en la sección de `Sale`.

Ver/listar Sales: `SUPER_ADMIN` (cualquier sucursal) y `OWNER` (su sucursal) ven todas; `EMPLOYEE` solo ve las ventas donde `sellerId` es su propio id. Cancelar (`POST /sales/{id}/cancel`) es distinto: cualquier `OWNER`/`EMPLOYEE` de la sucursal puede cancelar cualquier venta de ella, no solo la propia.

### 🧮 CashClosing
*Registro opcional del conteo físico de efectivo al cerrar el día. Una fila ausente es un estado normal y esperado — el arqueo (`ReportService`) se calcula siempre en vivo desde `Sale`, exista o no este registro. Historial inmutable: una Branch puede tener cualquier cantidad de cierres para el mismo `closingDate` — volver a cerrar nunca pisa un cierre anterior, siempre inserta uno nuevo, cada uno con el total esperado del día completo recalculado en ese momento y el efectivo físico contado en ese momento.*

| Campo | Tipo | Restricciones |
|---|---|---|
| id | UUID | PK |
| branchId | UUID | FK → Branch |
| closingDate | LocalDate | no único — puede haber múltiples cierres para el mismo día, todos conservados |
| countedCashAmount | BigDecimal | not null, efectivo contado físicamente |
| expectedCashAmount | BigDecimal | not null, snapshot del total `CASH` esperado según las Sales del día completo al momento de este cierre |
| difference | BigDecimal | not null, `countedCashAmount - expectedCashAmount` |
| notes | String | nullable |
| closedBy | UUID | nullable (resuelve a Owner.id o Employee.id; `null` si lo cerró SUPER_ADMIN) |
| closedAt | Instant | not null, nunca se modifica luego del insert |

`POST /branches/{branchId}/reports/cash-register/close` (los 3 roles, incluido `EMPLOYEE` — es la acción de cierre del cajero a fin de turno): siempre inserta una fila nueva. El arqueo del día (`GET /reports/cash-register`) muestra el cierre **más reciente**. `GET /branches/{branchId}/reports/cash-register/history?date=...` (mismo acceso que el arqueo) devuelve el historial completo de cierres de ese día, más reciente primero, para auditar quién cerró, cuándo y con qué diferencia en cada re-cierre. Nunca bloquea ni gatea ninguna venta.

### 🔗 Diagrama entidad-relación

```mermaid
erDiagram
    direction LR
    BRANCH ||--o| OWNER : "has"
    BRANCH ||--o{ EMPLOYEE : "employs"
    BRANCH ||--o{ CATEGORY : "defines"
    BRANCH ||--o{ PRODUCT : "stocks"
    BRANCH ||--o{ CLIENT : "registers"
    BRANCH ||--o{ SALE : "records"
    BRANCH ||--o{ BRANCH_PAYMENT_METHOD : "configures"
    BRANCH ||--o{ CASH_CLOSING : "closes daily"
    BRANCH ||--o{ CLIENT_ACCOUNT_PAYMENT : "records"
    CATEGORY ||--o{ PRODUCT : "classifies"
    SALE ||--o{ SALE_ITEM : "contains"
    SALE ||--o{ SALE_PAYMENT_METHOD : "paid via"
    SALE }o--o| CLIENT : "billed to"
    PRODUCT ||--o{ SALE_ITEM : "sold in"
    BRANCH_PAYMENT_METHOD ||--o{ SALE_PAYMENT_METHOD : "used in"
    BRANCH_PAYMENT_METHOD ||--o{ CLIENT_ACCOUNT_PAYMENT : "collected via"
    CLIENT ||--o{ CLIENT_ACCOUNT_PAYMENT : "pays down"

    BRANCH {
        UUID id PK
        string ownerCUIL
        string branchName
        string fiscalAddress
        enum status
        instant createdAt
        long version
    }
    OWNER {
        UUID id PK
        UUID branchId FK
        string fullName
        string email
        string password
        boolean active
    }
    EMPLOYEE {
        UUID id PK
        UUID branchId FK
        string fullName
        string CUIL
        string email
        string password
        boolean active
    }
    CATEGORY {
        UUID id PK
        string name
        UUID branchId FK
    }
    PRODUCT {
        UUID id PK
        string barcode
        UUID branchId FK
        UUID categoryId FK
        string name
        bigdecimal cost
        bigdecimal salePrice
        bigdecimal inStock
        boolean fractionable
        enum unitType
        long version
    }
    CLIENT {
        UUID id PK
        UUID branchId FK
        string whatsappNumber
        string fullName
        string clientDNI
        bigdecimal currentAccountAmount
        bigdecimal currentAccountLimit
        boolean hasCurrentAccount
    }
    SALE {
        UUID id PK
        UUID branchId FK
        enum sellerType
        UUID sellerId
        UUID clientId FK
        bigdecimal amount
        bigdecimal adjustmentAmount
        string adjustmentDescription
        enum feePaymentType
        bigdecimal feePercentage
        boolean feeIsSurcharge
        bigdecimal feeAmount
        boolean fiscallyInvoiced
        instant saleDate
        enum status
        UUID cancelledBy
    }
    BRANCH_PAYMENT_METHOD {
        UUID id PK
        UUID branchId FK
        enum paymentType
        bigdecimal percentage
        boolean isSurcharge
        boolean active
    }
    SALE_ITEM {
        UUID id PK
        UUID saleId FK
        UUID productId FK
        bigdecimal quantity
        bigdecimal unitPriceAtSale
        bigdecimal subtotal
    }
    SALE_PAYMENT_METHOD {
        UUID id PK
        UUID saleId FK
        UUID branchPaymentMethodId FK
        bigdecimal baseAmount
        string referenceName
    }
    CASH_CLOSING {
        UUID id PK
        UUID branchId FK
        localdate closingDate
        bigdecimal countedCashAmount
        bigdecimal expectedCashAmount
        bigdecimal difference
        string notes
        UUID closedBy
        instant closedAt
    }
    CLIENT_ACCOUNT_PAYMENT {
        UUID id PK
        UUID branchId FK
        UUID clientId FK
        bigdecimal amount
        UUID branchPaymentMethodId FK
        string referenceName
        UUID paidBy
        instant paidAt
    }
```

### 📐 Reglas transversales

- **🔒 Aislamiento por tenant:** toda query contra Owner, Employee, Category, Product, Client, Sale, BranchPaymentMethod, CashClosing, ClientAccountPayment debe filtrar por `branchId`.
- **🗑️ Solo soft delete:** `Branch.status`, `Owner.active`, `Employee.active`, `Product.active`, `BranchPaymentMethod.active`. Sin hard deletes en datos de tenant.
- **🔐 Optimistic locking:** `Branch` y `Product` llevan `@Version`.
- **📸 Snapshots inmutables:** `SaleItem.unitPriceAtSale`/`subtotal` y `Sale.amount` nunca se recalculan desde precios actuales de `Product`.
- **🔄 Costo de reposición:** `Product.cost` refleja la última compra; aplica a futuro sin recálculo retroactivo.
- **🧬 Unificación de Client:** se busca/crea por `whatsappNumber`; pedir cuenta corriente sobre un cliente liviano existente actualiza esa misma fila, nunca crea un duplicado.
- **✍️ Atribución de venta:** `Sale.sellerType` + `Sale.sellerId` resuelven a Owner o Employee en la capa de aplicación; `cancelledBy` sigue la misma convención.
- **➕ Ajuste de venta + recargo/descuento único, ambos a nivel `Sale`:** el ajuste manual (`Sale.adjustmentAmount`) se suma al subtotal de productos antes del reparto. El recargo/descuento (`Sale.feeAmount`) es un % puro de `productSubtotal` — con un único medio de pago usa el % de ese medio; con 2+ medios, solo el recargo más alto entre los usados (nunca un descuento). Ninguno de los dos depende de cuánto se haya asignado a un medio de pago en particular, y `SalePaymentMethod` nunca lleva ningún cálculo de fee — solo `baseAmount`. Ver la fórmula completa en la sección de `Sale` más arriba.
- **📧 Email no único entre Owner y Employee:** cada tabla exige email único en sí misma, pero nada impide que el mismo email exista una vez como Owner y otra vez como Employee (en sucursales distintas). El login lo resuelve explícitamente — ver sección de Autenticación más abajo.

---

## 🏗️ Arquitectura técnica

**Estilo:** monolito clásico en capas técnicas. Sin hexagonal, sin Screaming Architecture, sin carpetas por contexto de negocio — simple y reconocible para cualquier dev Java.

### 🧰 Stack

| Capa | Elección |
|---|---|
| Lenguaje / runtime | ☕ Java 21 |
| Framework | 🍃 Spring Boot 3.3.4 |
| Build | 🔨 Maven |
| Base de datos | 🐘 PostgreSQL 16 (Docker Compose en dev) |
| Migraciones | 🐦 Flyway |
| ORM | Spring Data JPA / Hibernate |
| Auth (Owner/Employee) | 🔑 JWT (`jjwt` 0.12.6), hash BCrypt |
| Auth (SUPER_ADMIN) | 🔐 Google OAuth2 |
| Mapping | MapStruct (entity ↔ DTO) |
| Boilerplate | Lombok |
| Docs de API | springdoc-openapi (Swagger UI) |
| Testing | JUnit 5, Mockito, Testcontainers (PostgreSQL) |
| Validación | Jakarta Bean Validation en DTOs |

### 📁 Estructura de paquetes

```
com.storeflow/
├── model/        // Entidades JPA + enums
├── repository/   // Spring Data JPA repos, uno por entidad
├── service/      // Lógica de negocio
├── controller/   // REST controllers
├── dto/          // Request/response DTOs
├── mapper/       // MapStruct (entity <-> DTO)
├── security/     // Role, AuthenticatedUser, JwtService, JwtAuthenticationFilter,
│               // OAuth2LoginSuccessHandler, SecurityUtils (ownership checks en service)
├── exception/    // Excepciones propias + GlobalExceptionHandler
└── config/       // OpenAPI/Swagger y otros beans
```

### 🌐 Multi-tenancy

Aislamiento por fila compartida vía FK `branchId` en cada tabla del tenant (no schema-per-tenant ni DB-per-tenant). `Branch` = una sucursal física, no "comerciante" en abstracto — un mismo CUIL puede tener varias filas `Branch`, agrupadas por `ownerCUIL` para operaciones masivas de SUPER_ADMIN (ej. suspender todas las sucursales de un CUIL).

### 📏 Reglas técnicas transversales

- 🔐 Optimistic locking (`@Version`) en `Branch` y `Product`.
- 🗑️ Sin hard deletes en datos de tenant — soft delete vía status/active.
- 📸 Ítems y totales de venta son snapshots inmutables al momento de la venta.
- 📝 Logging: `@Slf4j` con marcadores `[INFO] [START]` / `[INFO] [END]` / `[ERROR] [FAIL]` en métodos de capa service.
- 📖 Javadoc exhaustivo en inglés en todos los paquetes y clases públicas.

---

## 🧪 Testing

### 🤖 Colección de integración automatizada

`StoreFlow.postman_integration_tests.json` (raíz del repo) es una colección de Postman separada de la colección manual (`StoreFlow.postman_collection.json`) — esta corre de punta a punta contra una instancia real y encadena variables de colección (tokens, ids) entre requests, con `pm.test(...)` en cada una: 128 requests en 9 carpetas (`0. Setup` a `8. Branch admin`), cubriendo el happy path y los edge cases (400/401/403/404/409) de cada bounded context. Las carpetas están ordenadas por dependencia — por ejemplo, `8. Branch admin` corre al final a propósito, porque suspender la Branch ahí probada bloquearía las creaciones de las carpetas anteriores si se corriera antes.

Para correrla (Postman Runner o `newman run StoreFlow.postman_integration_tests.json`):

1. Base de datos y app corriendo en local (`docker-compose up -d`, perfil `dev`).
2. `.env` con `JWT_SECRET` y `SUPER_ADMIN_EMAILS` configurados (ver `.env.example`) — ya están seteados en este repo.
3. Correr la colección completa, en orden, desde la carpeta `0. Setup`. Cada corrida genera datos únicos (branches, emails, barcodes) usando un `runId` con el timestamp del run, así que se puede correr las veces que haga falta sin colisionar con corridas anteriores.

### 🔓 Endpoint dev-only para automatizar SUPER_ADMIN

SUPER_ADMIN se autentica por Google OAuth2 real, que no se puede automatizar desde Postman/Newman. Para destrabar esto, `DevAuthController` expone `POST /api/auth/dev/super-admin-token`, gateado por `@Profile("dev")`, que emite un JWT de SUPER_ADMIN (para el primer email de `SUPER_ADMIN_EMAILS`) sin ningún chequeo de credencial más allá de "el profile activo es `dev`".

> ⚠️ **Importante para producción:** `application.yml` define `spring.profiles.active: ${SPRING_PROFILES_ACTIVE:dev}` — es decir, si no se define explícitamente la variable de entorno `SPRING_PROFILES_ACTIVE=prod` en el ambiente productivo, el profile `dev` queda activo por default y este endpoint se convierte en una puerta trasera abierta a SUPER_ADMIN sin login. Antes de cualquier deploy real: confirmar `SPRING_PROFILES_ACTIVE=prod` en las variables de entorno del servidor.

---

## 🖥️ Frontend

React 19 + TypeScript + Vite 8, en `frontend/`. Consume la API descripta arriba end-to-end (incluye el panel SUPER_ADMIN).

### Stack

- **Vite 8** + **React 19** + **TypeScript**, alias `@/*` → `src/*`.
- **Tailwind CSS v4** (`@tailwindcss/vite`, sin `tailwind.config.js`): el sistema de diseño entero — colores cálidos, radios chicos (nunca píldora/óvalo), sombras, tipografía — vive como tokens CSS en `src/index.css` (`@theme { --color-primary-500: ...; --radius-md: ...; --shadow-sm: ...; }`), de los que Tailwind deriva las clases de utilidad automáticamente.
- **TanStack Query** para todo el estado de servidor (fetch/cache/invalidación); no hay Redux ni store global de datos de API.
- **react-router-dom v7** para el ruteo, con guardas de rol (`src/auth/ProtectedRoute.tsx`) calcadas de los `@PreAuthorize` reales del backend — no de una versión simplificada.
- **axios** con una única instancia (`src/lib/apiClient.ts`) que agrega el JWT en cada request y, ante un 401, limpia la sesión y redirige a `/login`.
- **lucide-react** para íconos.

### Cómo correrlo

```bash
cd frontend
npm install
cp .env.example .env   # VITE_API_URL, por defecto http://localhost:8080
npm run dev             # http://localhost:5173
```

El backend debe estar corriendo (ver `docker-compose up -d` + la app en `:8080`) y `storeflow.frontend.url` en `application.yml` debe apuntar al puerto de Vite (`5173` por defecto) para que CORS y el redirect de Google OAuth funcionen.

`npm run build` corre `tsc -b && vite build`; `npm run lint` corre `oxlint`.

### Estructura

```
frontend/src/
├── types.ts              # espejo TS de cada DTO/enum del backend
├── lib/
│   ├── apiClient.ts       # instancia axios + interceptor JWT/401
│   ├── api/                # un módulo por bounded context (auth, sales, products, ...)
│   ├── tokenStorage.ts     # persistencia de sesión en localStorage
│   └── salePricing.ts      # réplica del pipeline de precios de SaleService, para la vista previa del POS
├── auth/                  # AuthContext, ProtectedRoute, roleHome
├── components/
│   ├── layout/              # AppLayout, Sidebar (nav filtrada por rol), Topbar
│   └── ui/                  # Button, Input, Select, Modal, Card, Badge, Toast, etc. — el sistema de diseño
└── pages/
    ├── auth/                 # Login, selector de cuenta, callback de Google, cambio de password
    ├── pos/                  # Punto de venta (3 columnas)
    ├── ventas/                # Historial + detalle + anulación
    ├── catalogo/              # Productos (ventana única alta/edición) + Categorías
    ├── clientes/               # Panel de deudores (solo Owner)
    ├── reportes/                # Arqueo/cierre + 4 rankings (genérico vía RankingTab)
    ├── configuracion/            # Medios de pago, empleados, perfil de sucursal (solo Owner)
    └── admin/                     # Panel SUPER_ADMIN: buscar/crear/editar sucursales, estado, owner
```

Detalle pantalla por pantalla, con qué rol ve qué y dónde vive cada una: `StoreFlow-pantallas-a-disenar.md` (raíz del repo).

### Decisiones no obvias

- **Permisos del sidebar y de cada pantalla siguen exactamente los `@PreAuthorize` del backend**, no una versión "razonable" inventada en el front. Ejemplos que sorprenden a primera vista: un Employee **puede** crear y editar productos (`ProductController.update` es `hasAnyRole(SUPER_ADMIN, OWNER, EMPLOYEE)`) pero **no puede** activarlos/desactivarlos; un Employee **puede** buscar clientes existentes en el POS (`GET /branches/{id}/clients` acepta los 3 roles) pero no tiene acceso a la pantalla dedicada "Clientes" (panel de deudores), que sigue siendo Owner/SUPER_ADMIN only por diseño de UI.
- **`GET /api/branches` lista todas las sucursales (SUPER_ADMIN) y también acepta `?ownerCUIL=` para filtrar** por el CUIL de un owner (agrupación usada en operaciones masivas, ej. suspender todas las sucursales de un CUIL). El panel de sucursales del frontend usa el listado completo, con un buscador por CUIL como filtro opcional sobre esa lista.
- **El token del login de Google viaja en el fragmento de la URL** (`/auth/callback#token=...`), nunca en query string, para que no quede en logs del servidor ni se reenvíe en requests siguientes (`OAuth2LoginSuccessHandler`, backend).
- **El formulario de "editar sucursal" manda un `owner.password` fijo que el backend ignora.** `PUT /api/branches/{id}` reutiliza el mismo DTO que la creación, que exige `owner.password` no vacío por validación — pero `BranchService.update` nunca lo aplica. En vez de mostrarle al usuario un campo de contraseña que no hace nada, se manda un placeholder fijo (ver comentario en `BranchProfileTab.tsx` / `BranchDetailPage.tsx`).
- **No implementado a propósito:** el botón de compartir comprobante por WhatsApp (`wa.me`) mencionado en la visión del POS — quedó fuera de esta pasada, ver `StoreFlow-pantallas-a-disenar.md`.
- **Endpoints implementados sin UI que los consuma todavía (reservados a propósito, no son código muerto):**
  - `GET /api/employees/{id}` — lookup individual de Employee, para una futura pantalla de detalle de empleado.
  - `GET /api/products/{id}` — lookup individual de Product, para una futura pantalla de detalle de producto.
- **`GET /api/branches/{branchId}/products/barcode/{barcode}` — match exacto por código de barras, ahora consumido por el POS:** el buscador del catálogo rápido (`ProductGrid.tsx`) sigue haciendo *contains* por nombre/barcode vía `search` mientras el cajero tipea, pero al presionar **Enter** dispara este lookup exacto y agrega el producto directo al ticket (simula un lector de código de barras físico) — sin pasar por click en la grilla.

---

## 🚀 Estado actual

- Coordenadas Maven: `groupId=com.storeflow`, `artifactId=storeflow`, `version=0.0.1-SNAPSHOT`.
- `pom.xml`, `docker-compose.yml` (Postgres 16), `application.yml` + `application-dev.yml` + `application-prod.yml` en su lugar. `lombok.version` pineado a `1.18.42` (versión gestionada por el parent de Spring Boot no soporta javac 25).
- **Implementado y funcionando:** `Branch` (+ `Owner` creado junto con la sucursal en la misma transacción), `Employee`, login con JWT (Owner/Employee) y Google OAuth2 (SUPER_ADMIN, mismo JWT al final), autorización por rol vía `@PreAuthorize` + chequeos de ownership en el service donde la URL no alcanza, `Category` y `Product` (catálogo/stock, edición unificada en una sola ventana/endpoint que incluye costo/margen/stock con recálculo de `salePrice`, más `minimumStock`/filtro de stock bajo), `Client` (creación perezosa/unificación por `whatsappNumber` + `fullName`, completado de perfil y cuenta corriente, listado/búsqueda accesible a los 3 roles) + `ClientAccountPayment` (pago a cuenta corriente parcial/total desde el POS, con comprobante por WhatsApp), `BranchPaymentMethod` (5 filas sembradas automáticamente al crear la Branch, sin create/delete manual), `Sale` + `SaleItem` + `SalePaymentMethod` (pipeline completo de precio: snapshot de item → ajuste manual opcional a nivel venta → reparto entre medios de pago con % snapshoteado por medio; bloqueo de stock negativo; cuenta corriente; cancelación con reversión automática), y **Reportes** (arqueo diario en vivo con desglose Total/Facturado/No facturado por medio de pago y lista de ajustes del día + historial inmutable de cierres de caja vía `CashClosing`, facturación por período seleccionable, ventas por categoría, y rankings de productos/clientes/vendedores).
- **Colección Postman manual** (`StoreFlow.postman_collection.json`, en la raíz del repo) con todos los endpoints de Branch/Auth/Owner/Employee/Category/Product/Client/BranchPaymentMethod/Sale/Reports y sus bodies de ejemplo (incluye el ejemplo numérico de pago combinado).
- **Colección Postman de integración automatizada** (`StoreFlow.postman_integration_tests.json`) — ver sección [🧪 Testing](#-testing) más arriba.
- **Frontend completo** en `frontend/` (React 19 + TS + Vite + Tailwind v4) — ver sección [🖥️ Frontend](#️-frontend) más arriba. Cubre las ~24 pantallas de `StoreFlow-pantallas-a-disenar.md`, incluido el panel SUPER_ADMIN. `npm run build` (tsc + vite build) y `npm run lint` (oxlint) corren limpios.
- **Convención de trabajo (ya no vigente para código):** Leo ahora prefiere que Claude escriba los archivos directamente en el repo, en vez de pegar el contenido en el chat para copiar a mano.

### 📋 Orden para seguir

1. ✅ ~~`model` + `repository` de `Branch`~~
2. ✅ ~~`Owner` / `Employee` + autenticación JWT + `SecurityConfig`~~
3. ✅ ~~Autorización por rol (`@PreAuthorize`)~~
4. ✅ ~~`Category` + `Product` (catálogo/stock)~~
5. ✅ ~~`Client` (creación perezosa / unificación)~~
6. ✅ ~~`BranchPaymentMethod`~~
7. ✅ ~~`Sale` + `SaleItem` + `SalePaymentMethod`~~
8. ✅ ~~Reportes (arqueo, cierre de caja, ventas por categoría, rankings)~~
9. ✅ ~~Frontend completo (todas las pantallas, incluido SUPER_ADMIN)~~

> 🎉 **Roadmap del MVP (backend + frontend) completo.** Falta correr `npm install` en `frontend/` (Leo, en su máquina — `node_modules` no viaja en el repo) y probar el flujo end-to-end contra el backend real.
>
> ⏳ **Pendiente para el final (deliberadamente fuera de este MVP):** importación masiva CSV/Excel de productos, y el botón de comprobante por WhatsApp en el POS.
