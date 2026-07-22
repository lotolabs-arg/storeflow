# StoreFlow — Plan de testing manual (frontend)

Documento diseñado para ejecutar a mano, navegando la aplicación como lo haría un usuario real (Owner, Employee o
SUPER_ADMIN). Cada caso está en formato **LLTC** (paso a paso, dato exacto, resultado exacto) salvo que se indique *
*HLTC** con su justificación.

No incluye pruebas de performance/estrés. Los casos límite son los que un humano realmente puede llegar a hacer en el
mostrador — no se testea, por ejemplo, cargar 3000 productos en 3 minutos.

Fuente de verdad: el código actual (`SaleService`, `ReportService`, DTOs con sus `@Valid`, y las pantallas reales del
frontend) y `README.md`. Donde encontré una contradicción entre ellos, la marqué con **⚠️ CONTRADICCIÓN** dentro del
caso correspondiente — son hallazgos, no supuestos.

---

## 0. Convenciones y datos de prueba

- **Roles**: 🛡️ SUPER_ADMIN (Google), 👑 OWNER, 🧑‍💼 EMPLOYEE. Vas a necesitar al menos: 1 cuenta SUPER_ADMIN, 2
  sucursales distintas (A y B) cada una con su Owner, y 1 Employee en la sucursal A.
    - **Sucursal de pruebas ("Sucursal A")**: configurar en *Configuración → Medios de pago* antes de la sección 8 (
      POS):

  | Medio de pago | % | Tipo | 
  |---|---|---|
  | Efectivo | 0 | — (sin cambios) |
  | Débito | 5 | Recargo |
  | Crédito | 15 | Recargo |
  | Transferencia | 10 | Descuento |
  | Cuenta corriente | 0 | — (sin cambios) |
- **Producto de prueba "Prod A"**: costo $100, margen 0% → precio de venta $100, fraccionable = No, stock inicial 10.
- **Producto de prueba "Prod B"** (para el caso de centavos): costo $33.33, margen 0% → precio de venta $33.33,
  fraccionable = No, stock inicial 10.
- Los montos esperados en cada caso están calculados a mano con la fórmula real del backend:
  `totalToCover = productSubtotal + adjustmentAmount`; `feeAmount = productSubtotal * porcentaje / 100` (redondeo
  HALF_UP a 2 decimales); `Total de compra = totalToCover ± feeAmount`.
- "✅ Resultado esperado" describe lo que **debería** pasar. Si al ejecutar el caso ves algo distinto, anotalo en la
  sección 13.

---

## 1. Autenticación - Fallidos: AUTH-03, 

**AUTH-01 — Login OWNER con credenciales correctas - CORRECTO**
Acción: en `/login`, ingresar el email y contraseña de un Owner activo → clic en "Ingresar".
Resultado esperado: redirige a `/` (home del rol Owner), sin mensaje de error.

**AUTH-02 — Login con contraseña incorrecta - CORRECTO**
Acción: mismo email, contraseña equivocada → "Ingresar".
Resultado esperado: no navega; aparece en rojo un mensaje de error (401, "Invalid email or password" o equivalente
traducido). El campo contraseña no se limpia solo, pero tampoco se guarda el intento.  - Correcto

**AUTH-03 — Login con cuenta deshabilitada - FALLÓ en sucursales (cuentas de owners)**
OBSERVACIÓN: desde el superadmin se suspende, pero el inicio de sesión sigue SIENDO posible, lo mismo pasa con sucursales cerradas definitivamente, con empleados funciona
Precondición: un Employee con `active=false` (ver EMP-05).
Acción: intentar loguearse con esas credenciales.
Resultado esperado: error 403 ("This account has been disabled" o equivalente), no navega.

**AUTH-04 — Email ambiguo (mismo email como Owner en una sucursal y Employee en otra) - CORRECTO**
Precondición (setup poco común, requiere que un SUPER_ADMIN o vos mismo carguen un Employee con el mismo email que un
Owner existente en otra sucursal — en la práctica esto es raro pero el código lo contempla explícitamente).
Acción: loguearse con ese email/contraseña compartido.
Resultado esperado: no entra directo — aparece una lista "Ese email está asociado a más de una cuenta. Elegí con cuál
querés ingresar" con 2 opciones (nombre de sucursal + rol). Clic en una de las dos → entra con esa cuenta específica.

**AUTH-05 — Login Google (SUPER_ADMIN) - CORRECTO**
Acción: clic en "Ingresar con Google (Super Admin)" con una cuenta de Google autorizada (email en `SUPER_ADMIN_EMAILS`).
Resultado esperado: redirige a Google, vuelve autenticado como SUPER_ADMIN, ve el panel de sucursales.

**AUTH-06 — Login Google con cuenta no autorizada - CORRECTO** (HLTC — depende de tener a mano una cuenta de Google real que no
esté en la lista blanca; no es replicable con datos de la app únicamente)
Acción: iniciar el flujo de Google con un email que no está en `SUPER_ADMIN_EMAILS`.
Resultado esperado: vuelve a `/login` (o pantalla de callback) con el mensaje "Esa cuenta de Google no está autorizada
como SUPER_ADMIN."

**AUTH-07 — Cambio de contraseña autoservicio (Owner o Employee) - CORRECTO**
Acción: desde el ícono de usuario en el Topbar → "Cambiar contraseña" → completar "Contraseña actual" (correcta), "Nueva
contraseña" (8+ caracteres), "Confirmar nueva contraseña" (igual a la anterior) → Guardar.
Resultado esperado: toast "Contraseña actualizada correctamente", modal se cierra. Deslogueate y volvé a entrar con la
nueva contraseña → funciona.

**AUTH-08 — Cambio de contraseña con "actual" incorrecta - CORRECTO**
OBSERVACIÓN: pero se cierra la sesión (puede llegar a ser un método de seguridad apropiado)
Acción: mismo formulario, "Contraseña actual" mal escrita.
Resultado esperado: error en rojo dentro del modal (401), modal sigue abierto, contraseña no cambia.

**AUTH-09 — Nueva contraseña muy corta (validación de frontend) - CORRECTO**
Acción: "Nueva contraseña" con 5 caracteres.
Resultado esperado: el frontend bloquea el envío *antes* de llamar al backend, mostrando "La nueva contraseña debe tener
al menos 8 caracteres" — no debería verse ni un instante el spinner de carga.

**AUTH-10 — Confirmación no coincide - CORRECTO**
Acción: "Nueva contraseña" y "Confirmar nueva contraseña" con valores distintos.
Resultado esperado: "Las contraseñas nuevas no coinciden", sin llamar al backend.

---

## 2. Sucursales (SUPER_ADMIN) Fallidos: BRANCH-04 - Bloqueados: BRANCH-05,

**BRANCH-01 — Crear sucursal nueva - CORRECTO**
Acción: como SUPER_ADMIN, ir a sucursales → "Nueva sucursal" → completar CUIL del dueño, Nombre, Dirección fiscal, y
en "Datos del dueño": Nombre y apellido, Teléfono, Email, Contraseña inicial (8+ caracteres) → "Crear sucursal".
Resultado esperado: toast "Sucursal creada", redirige a `/admin/sucursales/{id}` de la nueva sucursal, estado "Activa".

**BRANCH-02 — CUIL + dirección fiscal duplicados - CORRECTO + Pregunta**
OBSERVACIÓN: no debería bloquear la acción si la sucursal anterior está definitivamente cerrada ¿que te parece a vos?
Acción: repetir BRANCH-01 con el mismo CUIL y misma dirección fiscal ya usados.
Resultado esperado: error 409 ("A branch already exists for ownerCUIL=... and fiscalAddress=..."), el modal no se
cierra.

**BRANCH-03 — Email de owner ya usado por otro owner - CORRECTO + Pregunta**
OBSERVACIÓN: no debería bloquear la acción si la sucursal anterior está definitivamente cerrada ¿que te parece a vos?
Acción: crear sucursal con CUIL/dirección nuevos pero el email del owner igual al de un owner existente.
Resultado esperado: error 409 ("An owner already exists with email=...").

**BRANCH-04 — Suspender sucursal - FALLÓ en sucursales (cuentas de owners)**
OBSERVACIÓN: desde el superadmin se suspende, pero el inicio de sesión sigue SIENDO posible, lo mismo pasa con sucursales cerradas definitivamente, con empleados funciona
Acción: en el detalle de la sucursal → "Suspender".
Resultado esperado: badge pasa a "Suspendida" (amarillo/warning). Intentar loguearse como el Owner/Employee de esa
sucursal y hacer una venta → falla (409, "Cannot register a sale under a branch with status SUSPENDED").

**BRANCH-05 — Reactivar sucursal suspendida - BLOQUEADO, NO SE PUEDE PROBAR: CAUSA BRANCH-04**
Acción: "Reactivar" sobre una sucursal Suspendida.
Resultado esperado: vuelve a "Activa"; la venta que fallaba en BRANCH-04 ahora funciona.

**BRANCH-06 — Cerrar sucursal definitivamente - FALLÓ en sucursales (cuentas de owners)**
OBSERVACIÓN: desde el superadmin se suspende, pero el inicio de sesión sigue SIENDO posible, lo mismo pasa con sucursales cerradas definitivamente, con empleados funciona
Acción: "Cerrar definitivamente" → confirmar.
Resultado esperado: badge "Cerrada"; la sección "Estado de la sucursal" desaparece por completo (no hay botón para
volver a Activa desde acá — verificar que efectivamente no hay forma de revertir desde la UI).

**BRANCH-07 — Buscar sucursales por CUIL - CORRECTO**
Acción: en el buscador de sucursales, escribir el CUIL de un owner con 2+ sucursales.
Resultado esperado: solo aparecen las sucursales de ese CUIL, no el resto.

**BRANCH-08 — Editar perfil de sucursal + permitir stock negativo + pie de ticket - CORRECTO Se guarda**
Acción: en "Perfil" (o desde el panel SUPER_ADMIN), tildar "Permitir vender con stock negativo", escribir un texto en "
Texto de pie de ticket personalizado", "Guardar cambios".
Resultado esperado: toast de éxito; al recargar la página los valores persisten (`allowNegativeStock=true`, el texto
guardado).
**⚠️ Ver VENTA-16 más abajo** — aunque este flag se guarda correctamente, no pude confirmar que tenga efecto real en el
POS (ver contradicción documentada ahí).

**BRANCH-09 — Habilitar/deshabilitar al Owner desde el panel SUPER_ADMIN - FALLÓ en sucursales (cuentas de owners)**
OBSERVACIÓN: desde el superadmin se suspende, pero el inicio de sesión sigue SIENDO posible, lo mismo pasa con sucursales cerradas definitivamente, con empleados funciona
Acción: en el detalle de sucursal, clic en "Deshabilitar" junto a los datos del dueño.
Resultado esperado: badge pasa a "Deshabilitado"; ese Owner ya no puede loguearse (ver AUTH-03, mismo mecanismo).

**BRANCH-10 — Resetear contraseña del Owner (SUPER_ADMIN) - CORRECTO**
Acción: "Resetear contraseña" → escribir una nueva (8+ caracteres) → Guardar.
Resultado esperado: toast "Contraseña de {nombre} actualizada"; el Owner puede loguearse con la nueva contraseña sin
necesitar la vieja.

---

## 3. Empleados - BLOQUEADOS EMP-03

**EMP-01 — Crear empleado - CORRECTO**
Acción: Configuración → Empleados → "Nuevo empleado" → Nombre y apellido, Teléfono, CUIL, Email, Contraseña (8+) →
Guardar.
Resultado esperado: aparece en la lista, activo por defecto.

**EMP-02 — Email duplicado entre empleados - CORRECTO**
Acción: crear un segundo empleado con el mismo email que EMP-01.
Resultado esperado: error 409 ("An employee already exists with email=...").

**EMP-03 — Crear empleado bajo sucursal suspendida/cerrada - CORRECTO**
Observaciones: No se puede, la acción se bloquea para todos los casos, pero el loggin es posible y no debería
Precondición: sucursal en estado Suspendida (ver BRANCH-04).
Acción: intentar "Nuevo empleado".
Resultado esperado: error 409 ("Cannot create an employee under a branch with status SUSPENDED").

**EMP-04 — Editar empleado (no toca credenciales) - CORRECTO**
Acción: editar Nombre y Teléfono de un empleado existente. El formulario de edición no muestra CUIL/Email/Contraseña.
Resultado esperado: se actualizan nombre/teléfono; el email/password quedan intactos (confirmar que sigue pudiendo
loguearse con la contraseña vieja).

**EMP-05 — Deshabilitar empleado - CORRECTO**
Acción: toggle "Deshabilitar" en la lista.
Resultado esperado: badge inactivo; ver AUTH-03 para confirmar que no puede loguearse más.

**EMP-06 — Resetear contraseña de empleado (Owner) - CORRECTO**
Acción: Configuración → Empleados → "Resetear contraseña" de un empleado → nueva contraseña (8+) → Guardar.
Resultado esperado: toast de éxito; el empleado entra con la nueva sin la vieja.

**EMP-07 — Employee no puede ver la pestaña Empleados - CORRECTO**
Acción: loguearse como Employee, revisar el menú lateral/Configuración.
Resultado esperado: no hay acceso a la gestión de empleados (coincide con la matriz de permisos:
crear/editar/deshabilitar Employee es solo Owner/SUPER_ADMIN).

---

## 4. Categorías

**CAT-01 — Crear categoría - CORRECTO**
Acción: Productos → Categorías → "Nueva categoría" → Nombre → Guardar.
Resultado esperado: aparece en la lista, activa.

**CAT-02 — Nombre duplicado dentro de la misma sucursal - CORRECTO**
Acción: crear otra categoría con el mismo nombre.
Resultado esperado: error 409 ("A category already exists with name=...").

**CAT-03 — Mismo nombre en sucursales distintas (no debe chocar) - CORRECTO**
Acción: crear una categoría con nombre "Bebidas" en Sucursal A y otra "Bebidas" en Sucursal B.
Resultado esperado: ambas se crean sin error — la unicidad es por sucursal, no global.

**CAT-04 — Deshabilitar categoría con productos activos asignados - CORRECTO**
Observacion: Los productos siguen siendo vendibles a pesar de que ya no exista la categroia.
Acción: deshabilitar una categoría que tiene productos activos.
Resultado esperado: se deshabilita sin error (no hay bloqueo por productos existentes). Verificar en CAT-05 qué pasa al
intentar editar esos productos.

**CAT-05 — No se puede asignar un producto a una categoría deshabilitada - CORRECTO**
Acción: editar un producto (o crear uno nuevo) e intentar elegir la categoría deshabilitada de CAT-04 en el selector.
Resultado esperado: la categoría deshabilitada **no debería aparecer en el desplegable** (el modal la pide con
`getByBranchId(branchId, true)`, solo activas) — confirmar que efectivamente no aparece. Si de algún modo se enviara
igual (ej. vía Postman), el backend devuelve 409 ("Cannot assign a product to a disabled category").

---

## 5. Productos

**PROD-01 — Crear producto - CORRECTO**
Acción: Productos → "Nuevo producto" → Nombre "Prod A", Categoría, Costo 100, Margen 0, Stock inicial 10, Unidad "
Unidad", fraccionable sin tildar.
Resultado esperado: hint "Precio de
venta: $100,00" se actualiza en vivo mientras se tipea; al guardar, aparece en la lista con precio $100,00 y stock 10.

**PROD-02 — Cálculo de precio de venta con margen - CORRECTO**
Acción: Costo 200, Margen 25.
Resultado esperado: hint muestra "Precio de
venta: $250,00" (200 + 200×0,25) **antes** de guardar, y el producto guardado muestra exactamente $250,00.

**PROD-03 — Barcode duplicado dentro de la sucursal - CORRECTO**
Acción: crear un producto con un código de barras ya usado por otro producto de la misma sucursal.
Resultado esperado: error 409 ("A product already exists with barcode=...").

**PROD-04 — Mismo barcode en sucursales distintas (no debe chocar) - CORRECTO**
Acción: usar el mismo código de barras en un producto de la Sucursal B.
Resultado esperado: se crea sin error (unicidad por sucursal).

**PROD-05 — Editar producto: el stock se pisa, no se suma - CORRECTO**
Acción: editar "Prod A" (stock actual 10) y escribir "Stock (se pisa el valor actual)" = 3 → Guardar.
Resultado esperado: el stock queda en exactamente 3 (no en 13). El label del campo lo aclara explícitamente — confirmar
que el comportamiento coincide con lo que dice el label.

**PROD-06 — Producto fraccionable con unidad Kg - CORRECTO**
Observación, debería haber una forma más facil de sumar productos, por ejemplo, una persona quiere vender 145kg de fierro, debe hacer 145 clicks en fierros
Acción: crear producto con "Se puede vender en fracciones" tildado, Unidad "Kilogramo".
Resultado esperado: se guarda correctamente; ver VENTA-14 para el comportamiento en el ticket.

**PROD-07 — Deshabilitar producto - CORRECTO**
Acción: toggle activo/inactivo desde la lista de productos.
Resultado esperado: pasa a inactivo; en el POS (ProductGrid) deja de aparecer en la grilla (el buscador filtra
`active: true`).

**PROD-08 — Filtro de stock bajo - CORRECTO**
Observación: se les podría agregar una columan donde diga stok bjo si/no para poder devisarlos mas fácil si están en esa condición, sin necesidad de aplicar el filtro, tambien podría aparecer un circulito rojo en la tabla de productos mientras se está vendiendo 
Precondición: producto con "Stock mínimo" = 5 y stock actual = 3.
Acción: activar el filtro de stock bajo en el listado de productos.
Resultado esperado: aparece en la lista filtrada; un producto con stock mínimo = 0 (sin configurar) nunca debe aparecer
acá aunque tenga stock 0, porque el mínimo es 0 (nunca se marca).

**PROD-09 — Buscador por nombre y por código de barras - CORRECTO**
observacion, buscar por código de barras debería directamente sumarlo al tiket, es decir. Si exsiste una coincidencia exacta siendo esta codigo de barra y se preciona enter, el producto salata en una unidad (fracción o entero) al ticket
Acción: en Productos (o en el POS), buscar por un fragmento del nombre, y por separado por un fragmento del código de
barras.
Resultado esperado: ambas búsquedas encuentran el producto (contains, case-insensitive), coincide con el placeholder "
Buscar por nombre o código de barras...".

---

## 6. Medios de pago

**PM-01 — Los 5 medios ya existen al crear la sucursal - CORRECTO**
Acción: revisar Configuración → Medios de pago de una sucursal recién creada.
Resultado esperado: aparecen exactamente 5 filas (Efectivo, Débito, Crédito, Transferencia, Cuenta corriente), todas en
0% y activas — sin botón para crear ni borrar ninguna.

**PM-02 — Configurar recargo - CORRECTO**
Acción: editar Crédito → Porcentaje 15, Tipo "Recargo" → Guardar.
Resultado esperado: la fila muestra "Crédito (+15%)" en los selectores del POS.

**PM-03 — Configurar descuento - CORRECTO**
Acción: editar Transferencia → Porcentaje 10, Tipo "Descuento" → Guardar.
Resultado esperado: se ve "Transferencia (-10%)".

**PM-04 — Deshabilitar un medio de pago - CORRECTO**
Acción: deshabilitar Débito.
Resultado esperado: deja de aparecer como opción en el selector "Medio de pago" del POS (`getByBranchId(branchId, true)`
solo trae activos). Si ya había una línea de pago usando Débito antes de deshabilitarlo, decidí y anotá qué observás (
ver sección 13).

**PM-05 — Porcentaje negativo (validación) - CORRECTO**
Acción: intentar guardar un porcentaje negativo (ej. escribir "-5").
Resultado esperado: el campo es `type="number" min={0}`, así que el navegador debería impedir tipear/enviar un valor
negativo desde el spinner; si se logra igual (pegando texto), el backend devuelve 400 ("percentage must not be
negative").

---

## 7. Clientes - PELIGRO CLI-03

**CLI-01 — Alta rápida por WhatsApp (find-or-create) - CORRECTO**
Observacion: al querer crear al cliente deberían aparecer todos los campos y la chekbox de cuenta corriente en opcional, así cuando el cliente de repente diga Ay no me alcanza, hagame la cuenta, el vendedor no se tenga que mover de ahí, puede ser implementada, dentro de esa ventana que aparece si se quiere crear, separadao por una linea los que complementarian al perfil lightway
Acción: Clientes → "Nuevo cliente" → WhatsApp "5491122334455", Nombre "Juan Pérez" → Guardar.
Resultado esperado: aparece en la lista con ese nombre y WhatsApp.

**CLI-02 — Buscar el mismo WhatsApp no duplica - CORRECTO**
Acción: repetir CLI-01 con el mismo WhatsApp pero un nombre distinto.
Resultado esperado: **no se crea un segundo cliente** — se reutiliza el existente. Si el cliente ya tenía nombre
cargado, el nombre original se mantiene (no se pisa); si no tenía nombre, se completa con el nuevo.

**CLI-03 — Habilitar cuenta corriente con límite - INCORRECTO!**
observacion: Habilité una cuenta corriente sin registrar el dni, eso no pude pasar jamás 
Acción: editar un cliente → tildar "Habilitado para cuenta corriente" → "Límite de cuenta corriente" = 5000 → Guardar.
Resultado esperado: el campo de límite solo aparece cuando el checkbox está tildado; se guarda 5000,00.

**CLI-04 — DNI duplicado dentro de la sucursal - CORRECTO**
Acción: editar dos clientes distintos de la misma sucursal con el mismo DNI.
Resultado esperado: el segundo falla con 409 ("A client already exists with clientDNI=...").

**CLI-05 — Employee no puede ver el listado/panel de deudores - CORRECTO**
Acción: loguearse como Employee, buscar la sección de Clientes en el menú.
Resultado esperado: no está disponible (matriz de permisos: listado de clientes es solo Owner/SUPER_ADMIN). El Employee
sí puede seguir enganchando clientes por WhatsApp en el POS vía `ClientPicker` (ver VENTA-16).

---

## 8. POS / Ventas — matemática y reglas de negocio
observaciones generales, No se ve el cliente en el histrial de venta ni en sus detalles. En esta ventana, el detalle de cada una. Debe haber la mayor cantidad de infromacion posible 


> Antes de esta sección, configurar los medios de pago de la Sucursal A como se indica en el punto 0, y tener "Prod
> A" ($100, no fraccionable, stock 10) y "Prod B" ($33,33, no fraccionable, stock 10) cargados.

**VENTA-01 — Venta simple, un solo medio sin recargo - CORRECTO**
Acción: agregar 2× "Prod A" al ticket (subtotal $200,00). Pagar completo con Efectivo. Confirmar venta.
Resultado esperado exacto: Subtotal $200,00 · sin fila de Recargo/Descuento · Total
ingresado $200,00 (verde/neutro) · Total de compra **$200,00**.

**VENTA-02 — Un solo medio con recargo (15%) - CORRECTO**
Acción: mismo ticket ($200,00), pagar completo con Crédito.
Resultado esperado exacto: fila "Recargo 15% (Crédito): +$30,00" · Total de compra **$230,00** (200 + 200×0,15).

**VENTA-03 — Un solo medio con descuento (10%) - CORRECTO**
Acción: mismo ticket ($200,00), pagar completo con Transferencia.
Resultado esperado exacto: fila "Descuento 10% (Transferencia): -$20,00" · Total de compra **$180,00** (200 − 200×0,10).

**VENTA-04 — Dos medios: recargo gana sobre "sin fee" - CORRECTO**
Observación: en el medio de pago donde está apareciendo en este caso el +20 porque credito tiene +10% debería salir en rojo Cobrar 120 no se si me explico, para que sea más visual. iMAGEN ADJUNTADA AL FINAL
Acción: ticket $200,00. Agregar 2 líneas de pago: Efectivo $100,00 +
Crédito $100,00 (usar "Repartir por igual" o tipear a mano).
Resultado esperado exacto: **el recargo se calcula sobre el subtotal completo ($200), no sobre
los $100 de Crédito**: fila "Recargo 15% (Crédito): +$30,00" · Total de compra **$230,00**. El badge de recargo debe
aparecer **solo en la línea de Crédito**, nunca en la de Efectivo.

**VENTA-05 — Dos medios: descuento + recargo combinados → el descuento se cancela - CORRECTO**
Acción: ticket $200,00. Transferencia $100,00 (-10% descuento) + Crédito $100,00 (+15% recargo).
Resultado esperado exacto: el descuento de Transferencia **no aplica** (queda "Descuento 10% no aplica: se combina con otro medio de pago" bajo esa línea). Solo se aplica el recargo de Crédito: **+$
30,00** sobre $200 → Total de compra **$230,00**. El badge de recargo aparece **una sola vez**, únicamente bajo la línea
de Crédito — este es el escenario exacto del bug de badge duplicado que ya se corrigió (colisión de `key` entre líneas
de pago); confirmar explícitamente que no reaparece con 2, 3 y 4 líneas de pago.

**VENTA-06 — Dos medios, ambos sin recargo (0% o descuento) → sin fee - CORRECTO**
Acción: ticket $200,00. Efectivo $100,00 +
Transferencia $100,00 (Transferencia sigue en -10% descuento, Efectivo en 0%).
Resultado esperado exacto: no hay ningún método de tipo recargo entre los usados → **no aparece fila de Recargo/Descuento** · Total de compra **$
200,00** (igual al subtotal).

**VENTA-07 — Ajuste positivo: el recargo ignora el ajuste - CORRECTO**
Observación: El campo justificacion todavía se ve muy poco alto, aumetarle la altura
Acción:
ticket $200,00 (2× Prod A). Tildar "Ajuste de venta" → Monto +50, Justificación "Envío". Pagar completo con Crédito ($
250,00, que es lo que exige "Total ingresado").
Resultado esperado exacto: Subtotal $200,00 · Ajuste +$50,00 · **Recargo 15%: +$30,00 (15% de $200, no
de $250)** · Total ingresado $250,00 · Total de
compra **$280,00** (250 + 30). Si en algún momento ves que el recargo se calculó sobre $250 (dando $37,50), es un bug —
anotalo en la sección 13, es exactamente el comportamiento que el rediseño de recargo/descuento buscaba evitar.

**VENTA-08 — Ajuste negativo: el descuento también ignora el ajuste - CORRECTO**
Acción: ticket $200,00. Ajuste -50, Justificación "Producto con rotura". Pagar completo con Transferencia ($150,00).
Resultado esperado exacto: Ajuste -$50,00 · **Descuento 10%: -$20,00 (10% de $200, no de $150)** · Total de compra **$
130,00** (150 − 20).

**VENTA-09 — Ajuste con monto pero sin motivo - CORRECTO**
Acción: tildar "Ajuste de venta", escribir un monto, dejar "Justificación" vacía.
Resultado esperado: el botón "Confirmar venta" queda **deshabilitado** (no llega a pegarle al backend).

**VENTA-10 — Ajuste con motivo pero sin monto - CORRECTO**
Acción: tildar "Ajuste de venta", escribir una justificación, dejar "Monto" vacío.
Resultado esperado: "Confirmar venta" deshabilitado, mismo criterio que VENTA-09.

**VENTA-11 — Precisión de centavos (HALF_UP) - CORRECTO**
Acción: ticket con 3× "Prod B" ($33,33 c/u = $99,99 subtotal). Pagar completo con Crédito.
Resultado esperado exacto: $99,99 × 0,15 = $14,9985 → redondeo HALF_UP a **$15,00** (no $14,99
ni $14,998). Total de compra **$114,99** (99,99 + 15,00). Confirmar que el número que muestra el POS **antes** de
confirmar coincide centavo a centavo con el que queda guardado en el detalle de la venta después de confirmar.

**VENTA-12 — "Repartir por igual" con residuo de centavos - CORRECTO**
Acción: ticket $100,00 (subtotal exacto). Agregar 3 líneas de pago (cualquier medio), clic en "Repartir por igual".
Resultado esperado exacto: dos líneas quedan en $33,33 y la tercera (la última)
en **$33,34** — la suma debe dar exactamente $100,00, "Total ingresado" en color normal (no rojo), botón "Confirmar
venta" habilitado. Si alguna vez ves 3 líneas en $33,33 (sumando $99,99) con el total igual en verde/habilitado, es un
bug de redondeo — anotalo.

**VENTA-13 — Descuadre real de 1 centavo no debe pasar como "balanceado" - CORRECTO**
Acción: ticket $100,00 con 3 líneas de pago. Tipear a mano $33,33 en las 3 (suma $99,99, falta 1 centavo).
Resultado esperado exacto: "Total ingresado" en color de advertencia/rojo, "Confirmar venta" **deshabilitado**. Esto
verifica que la tolerancia de comparación de montos (pensada para errores de punto flotante invisibles) no sea tan floja
como para esconder un descuadre real de 1 centavo.

**VENTA-14 — Producto no fraccionable: la cantidad nunca admite decimales vía UI - CORRECTO** (HLTC — el ticket solo permite
sumar/restar de a 1 unidad con los botones +/-, no hay forma de tipear un número arbitrario desde el frontend; para
forzar 1,5 unidades de un producto no fraccionable hay que ir por API directamente, lo cual excede "testing manual vía
frontend")
Resultado esperado: dado que la UI nunca ofrece un paso menor a 1 para productos no fraccionables, este caso de
rechazo (409, "Product is not fractionable...") solo es alcanzable desde Postman, no desde la pantalla. Dejalo anotado
como cobertura pendiente si te interesa validarlo igual con Postman.

**VENTA-15 — Producto fraccionable en Kg: pasos de 0,5 - CORRECTO**
Acción: agregar un producto fraccionable con unidad "Kilogramo" al ticket, usar "+"/"-".
Resultado esperado: la cantidad avanza de a 0,5 en 0,5 (1 → 1,5 → 2 ...), el subtotal de la línea se recalcula
proporcionalmente (`salePrice × cantidad`, redondeado a 2 decimales).

**VENTA-16 — ⚠️ CONTRADICCIÓN: "Permitir vender con stock negativo" no tiene efecto en el POS - CORRECTO**
Observación: Agregar funcionalidad
Precondición: en Sucursal A, tildar "Permitir vender con stock negativo" (ver BRANCH-08) y guardar. Tomar un producto
con stock = 1.
Acción: en el POS, intentar sumar una segunda unidad de ese producto (botón "+" del ticket, o agregarlo dos veces desde
la grilla).
Resultado esperado según el código actual: el botón "+" queda **deshabilitado** apenas la cantidad llegaría a superar el
stock (`TicketPanel.tsx`, `disabled={line.quantity + step > line.product.inStock}`), y `PosPage.handleSelectProduct`/
`handleChangeQuantity` **recortan la cantidad al stock disponible sin importar el valor de `allowNegativeStock`**. El
backend (`SaleService.create`) sí soporta vender en negativo cuando el flag está activo, y el `README.md` lo documenta
como una función real ("Switch de stock negativo: permitir/prohibir vender con stock negativo") — pero la pantalla del
POS nunca deja llegar a ese escenario, con el flag activado o no. **Confirmá este comportamiento al ejecutar el caso**:
si efectivamente no podés superar el stock desde la pantalla aunque el flag esté tildado, es una funcionalidad a medio
implementar (backend listo, frontend no la expone) — no un bug menor, sino un hallazgo para decidir si se prioriza.

**VENTA-17 — Bloqueo de stock sin el flag activado (comportamiento base, sin contradicción) - CORRECTO**
Observacion: VENTA-16 se comporta igual
Precondición: `allowNegativeStock = false` (default). Producto con stock = 1.
Acción: intentar sumar una segunda unidad.
Resultado esperado: igual que VENTA-16 — bloqueado en la UI. Este caso sí es 100% coherente con el negocio (sin el flag,
nunca debería poder vender en negativo).

**VENTA-18 — Producto sin stock no se puede agregar - CORRECTO**
Acción: en la grilla de productos, intentar hacer clic en un producto con stock 0.
Resultado esperado: el botón del producto aparece deshabilitado ("Sin stock" en vez del stock numérico), no se agrega al
ticket.

**VENTA-19 — Cuenta corriente sin cliente seleccionado - CORRECTO**
Acción: agregar una línea de pago con "Cuenta corriente", sin elegir cliente.
Resultado esperado: aparece el mensaje "Para cobrar por cuenta corriente necesitás elegir un cliente habilitado.", "
Confirmar venta" deshabilitado.

**VENTA-20 — Cuenta corriente con cliente no habilitado - CORRECTO**
Precondición: cliente con `hasCurrentAccount = false`.
Acción: seleccionar ese cliente, agregar línea de "Cuenta corriente".
Resultado esperado: mismo bloqueo que VENTA-19 (el mensaje no distingue "sin cliente" de "cliente no habilitado", pero
en ambos casos bloquea).

**VENTA-21 — Venta completa por cuenta corriente - CORRECTO**
Observacion: Se debería poder ver el historial de la cuenta corrietne, y poder cancelar saldo ahí como si fuera un producto (con sus diferentes medios de pago excepto la misma cuenta corriente obviamente)
Precondición: cliente con `hasCurrentAccount = true`, sin límite configurado, saldo actual $0.
Acción: ticket $200,00, pagar completo con Cuenta corriente, cliente seleccionado. Confirmar venta.
Resultado esperado: venta exitosa; entrar al perfil del cliente y verificar que su saldo de cuenta corriente ahora es
exactamente **$200,00**.

**VENTA-22 — Límite de cuenta corriente excedido - CORRECTO**
Precondición: cliente con `currentAccountLimit = 100,00` y saldo actual $0.
Acción: intentar una venta de $200,00 completa por Cuenta corriente con ese cliente.
Resultado esperado: la venta **falla** con un error visible (409, "This sale would exceed the client's running tab
limit"); no se descuenta stock ni se modifica el saldo del cliente (transacción revertida por completo — confirmar
entrando al detalle del producto y del cliente después del intento fallido).

**VENTA-23 — Aislamiento entre líneas de pago (agregar/quitar sin cruces)- FALLIDO**
OBSERVACION: SIGUE HABIENDO ERRORES AL MOMETO DEL CÁLCILO IMAGEN DEBAJO
Acción: armar un ticket con 4 líneas de pago distintas (Efectivo, Débito, Crédito, Transferencia), cada una con un monto
distinto y fácil de identificar (ej. $50, $60, $70, $20 sobre un subtotal
de $200). Eliminar la **segunda** línea (Débito) con el ícono de tacho.
Resultado esperado: quedan exactamente 3 líneas, cada una conservando su propio medio de pago y monto original (Efectivo $
50, Crédito $70, Transferencia $20) — ninguna cambió de valor ni de medio por el solo hecho de haber borrado otra.

**VENTA-24 — Cambiar el medio de pago de una línea a mitad de armado - CORRECTO**
Acción: con 2+ líneas de pago cargadas, cambiar el "Medio de pago" de una de ellas (dropdown) a un método distinto que
no esté usado.
Resultado esperado: solo cambia el % / tipo / badge de **esa** línea; el resto no se ve afectado, y el recargo/descuento
total se recalcula acorde al nuevo conjunto de medios usados.

**VENTA-25 — Facturar esta venta (flag informativo) - CORRECTO**
Acción: tildar "Facturar esta venta" antes de confirmar.
Resultado esperado: la venta se guarda con `fiscallyInvoiced = true`; verificar en el detalle de la venta que dice "
Facturada", y que en el arqueo del día (sección 10) esta venta cuenta dentro de la columna "Facturado".

**VENTA-26 — Comprobante por WhatsApp - CORRECTO**
Acción: al confirmar una venta, se abre el modal de comprobante — completar/editar el WhatsApp y enviar.
Resultado esperado: se abre `wa.me` con un mensaje prellenado que incluye ítems, Subtotal, Ajuste (si hubo),
Recargo/Descuento (si hubo, con el medio que lo generó), "Pagado con" (montos tal cual tipeados) y "Total de la
compra" — en ese orden, coincidiendo con el ticket mostrado en pantalla.

> **⚠️ CONTRADICCIÓN (documentación interna, no afecta el comportamiento probado arriba)**: los Javadoc de
`SaleCreateRequest.java` y `SalePaymentMethodRequest.java` todavía dicen *"the method's own surcharge/discount
percentage is applied automatically by the server on top of it"* — una frase que quedó de antes del rediseño y que hoy
> es falsa: el recargo/descuento nunca se aplica "encima" de un pago puntual, es un único valor a nivel de toda la
> venta (
> justamente lo que confirman VENTA-02 a VENTA-08). El comportamiento real es correcto; el comentario en el código no se
> actualizó. No requiere ninguna acción de tu parte para testear — lo dejo anotado para corregir el comentario cuando
> quieras.

---

## 9. Detalle e historial de ventas

**SALE-01 — Ver detalle de una venta propia (Employee) - CORRECTO**
Acción: como Employee, entrar al historial de ventas y abrir una venta que él mismo cargó.
Resultado esperado: se ve el detalle completo (ítems, pagos, ajuste, recargo/descuento, total).

**SALE-02 — Employee no puede ver ventas de otro Employee - FALLIDO**
Al instante de haber cambiado la cuneta, se ven las ventas del otro vendedor en lugar de las propias. Hay que robustecer eso
Precondición: 2 Employees en la misma sucursal, cada uno con al menos 1 venta propia.
Acción: Employee 1 intenta acceder por URL directa al detalle de una venta de Employee 2 (copiando/editando el id en la
barra de direcciones).
Resultado esperado: **403** ("Not authorized to view this sale" / mensaje genérico) — esto es un chequeo de seguridad
tipo IDOR, probalo explícitamente escribiendo la URL a mano, no solo navegando por los links de la propia UI.

**SALE-03 — Owner ve todas las ventas de su sucursal - CORRECTO**
Observación, se deberían ver los datos del vendedor
Acción: como Owner, abrir el historial — deben listarse las ventas de ambos Employees más las propias.
Resultado esperado: lista completa, sin restricción por vendedor.

**SALE-04 — Anular una venta - CORRECTO**
Acción: abrir una venta con estado "Completada" → "Anular venta" → confirmar en el modal.
Resultado esperado: estado pasa a "Cancelada"; el stock de los productos vendidos se repone (verificar en Productos);
toast "Venta cancelada. Se repuso el stock afectado."

**SALE-05 — Anular repone también el saldo de cuenta corriente - CORRECTO**
Precondición: venta pagada (parcial o totalmente) con Cuenta corriente (ver VENTA-21).
Acción: anular esa venta.
Resultado esperado: el saldo de cuenta corriente del cliente vuelve a bajar exactamente en el monto que esa venta le
había sumado.

**SALE-06 — No se puede anular dos veces - CORRECTO** (HLTC — una vez cancelada, el botón "Anular venta" directamente desaparece de
la pantalla, así que repetir la acción por UI normal es imposible; forzarlo requiere reenviar la misma request por
Postman/devtools, fuera del alcance de "testing manual vía frontend")
Resultado esperado si se fuerza vía API: 409 ("Sale is already cancelled").

**SALE-07 — Filtro por estado en el historial - CORRECTO**
Acción: usar el filtro de estado (Completada/Cancelada) en el listado de ventas.
Resultado esperado: cada filtro muestra solo las ventas con ese estado exacto.

---

## 10. Reportes - Todo bien, pero es importante que haya un historial inmutable de cierre de caja por día, indicando quien cerró con qué monto y a qué hora

**REP-01 — Arqueo del día: totales por medio de pago excluyen ventas canceladas - CORRECTO**
Precondición: 1 venta de $100 en Efectivo hoy, luego cancelada; 1 venta de $50 en Efectivo hoy, activa.
Acción: abrir Reportes → Arqueo diario, fecha de hoy.
Resultado esperado exacto: la fila Efectivo → Total **$50,00** (no $150,00) — la cancelada no debe sumar.

**REP-02 — Columnas Total / Facturado / No facturado - CORRECTO**
Precondición: 2 ventas de $100 en Efectivo el mismo día — una con "Facturar esta venta" tildado, otra sin tildar.
Acción: abrir el arqueo de ese día.
Resultado esperado exacto: fila Efectivo → Total **$200,00**, Facturado **$100,00**, No facturado **$100,00** (
Facturado + No facturado = Total, siempre).

**REP-03 — Recargo/descuento del día no aparece prorrateado en ningún medio de pago - CORRECTO**
Precondición: 1 venta de $200 pagada con Crédito 15% (recargo $30, total $230).
Acción: revisar la tabla de totales por medio de pago del arqueo de ese día.
Resultado esperado (documentado, no es un bug): la fila Crédito muestra Total **$200,00** (el `baseAmount` tipeado), *
*no** $230,00 — el recargo de $30 no aparece desglosado en ninguna columna de ningún medio de pago. Confirmá que
entendés y estás de acuerdo con este criterio para el arqueo físico de caja (ya lo señalamos como punto de diseño a
confirmar).

**REP-04 — Ajustes del día listados - CORRECTO**
Precondición: al menos 1 venta del día con ajuste de venta (ver VENTA-07 u 08).
Acción: revisar la card "Ajustes del día" en el arqueo.
Resultado esperado: aparece una fila por cada venta con ajuste, con la hora, el monto (con signo) y la justificación
exacta que se cargó. Si no hubo ajustes ese día, la card no debe aparecer.

**REP-05 — Transferencias itemizadas - CORRECTO**
Precondición: 2 ventas del día pagadas (parcial o total) con Transferencia, cada una con un "Nombre en el comprobante"
distinto.
Acción: revisar la card "Transferencias".
Resultado esperado: aparecen ambas, cada una con su nombre y monto (el `baseAmount`, sin el descuento/recargo si
Transferencia tuviera alguno).

**REP-06 — Cierre de caja: diferencia calculada - CORRECTO**
Acción: "Cerrar caja" → ingresar un "Efectivo contado" distinto al Total de Efectivo del arqueo (
ej. $5 de menos) → notas opcionales → Confirmar cierre.
Resultado esperado exacto: Diferencia = contado − esperado = **-$5,00** (en rojo, ya que no es 0).

**REP-07 — Volver a cerrar el mismo día actualiza, no duplica - CORRECTO**
Acción: repetir el cierre de caja del mismo día con un monto contado distinto.
Resultado esperado: el registro se **actualiza** (mismo día), no aparecen dos cierres separados para la misma fecha.

**REP-08 — Facturación por período - CORRECTO**
Precondición: al menos 2 ventas en un rango de 7 días, alguna facturada y alguna no.
Acción: Reportes → "Facturación por período" → elegir Desde/Hasta cubriendo ese rango.
Resultado esperado exacto: "Facturado" + "No facturado" = "Total del período", y cada número coincide con la suma de
`Total de compra` (no del subtotal) de las ventas correspondientes de ese rango.

**REP-09 — Rango de fechas invertido - CORRECTO**
Acción: en "Facturación por período" o en cualquier ranking, poner una fecha "Desde" posterior a "Hasta".
Resultado esperado: mensaje "La fecha 'desde' no puede ser posterior a 'hasta'." en vez de una lista vacía o un error
crudo.

**REP-10 — Rankings: top productos/clientes/vendedores - CORRECTO**
Acción: revisar cada uno de los 4 rankings (categorías, productos, clientes, vendedores) sobre un rango con datos
conocidos.
Resultado esperado: los números coinciden con lo cargado a mano (unidades vendidas, monto gastado, cantidad de ventas
por vendedor) — verificar al menos un número de cada ranking contra un cálculo manual simple.

**REP-11 — Employee no ve pestañas de rankings ni facturación por período - CORRECTO**
Acción: loguearse como Employee y entrar a Reportes.
Resultado esperado: solo ve "Arqueo diario"; las demás pestañas (incluida la nueva "Facturación por período") no
aparecen, coincidiendo con la matriz de permisos (rankings son Owner/SUPER_ADMIN only).

---

## 11. Seguridad transversal (cross-tenant / roles)

**SEC-01 — Owner A no puede ver el arqueo de la Sucursal B**
Acción: autenticado como Owner A, intentar acceder por URL directa al arqueo de la Sucursal B (cambiando el id en la
ruta si el frontend lo expone, o vía la barra de direcciones).
Resultado esperado: 403.

**SEC-02 — Owner A no puede editar un producto de la Sucursal B**
Acción: igual que SEC-01 pero apuntando a un producto de otra sucursal.
Resultado esperado: 403 ("Not authorized to access this product").

**SEC-03 — Employee no puede acceder a `/admin` (panel SUPER_ADMIN)**
Acción: loguearse como Employee y navegar manualmente a la URL del panel de sucursales.
Resultado esperado: redirige/bloquea (no debería poder ver el listado de sucursales de la plataforma).

**SEC-04 — Un Employee no puede escalar a Owner de su propia sucursal**
Acción: buscar en la UI cualquier acción reservada a Owner (crear empleado, configurar medios de pago, ver clientes)
estando logueado como Employee.
Resultado esperado: ninguna de esas acciones está disponible en el menú/pantallas del Employee.

**SEC-05 — Token expirado / sesión inválida**
Acción: esperar a que expire el JWT (o borrar/corromper el token guardado) y luego hacer cualquier acción que llame a la
API.
Resultado esperado: la sesión se limpia y redirige a `/login` automáticamente (interceptor de 401 en `apiClient.ts`).

---

## 12. UI/UX general

**UI-01 — Responsive del POS - CORRECTO**
Acción: abrir el POS en una ventana angosta (simular tablet/celular, ~375px de ancho).
Resultado esperado: las 3 columnas (catálogo, ticket, checkout) se apilan verticalmente sin desbordar la pantalla ni
cortar contenido; todos los botones siguen siendo clickeables.

**UI-02 — Inputs numéricos sin flechitas nativas - CORRECTO**
Acción: mirar lado a lado el campo "Monto (+/-)" del ajuste de venta y el campo "Justificación".
Resultado esperado: ambos deberían verse con la misma altura/proporción (sin las flechitas de incremento nativas del
navegador en el campo numérico). Confirmá si el fix aplicado resolvió esto en tu navegador — es justo el punto que
pediste validar en las pruebas.

**UI-03 — Botones de "+"/"-" y "Quitar" en el ticket, completamente aislados - CORRECTO**
Acción: con 3+ productos distintos en el ticket, usar "+" y "-" en el del medio, y "Quitar" en el primero.
Resultado esperado: solo se modifica/elimina la línea señalada; las otras dos no cambian de cantidad ni de posición.

**UI-04 — Botón "Confirmar venta" deshabilitado bloquea de verdad - CORRECTO**
Acción: con el ticket vacío, o sin medios de pago, o descuadrado (ver VENTA-13), verificar visualmente que el botón está
en estado disabled (opacidad reducida, cursor "not-allowed").
Resultado esperado: además de verse deshabilitado, un clic sobre él no debe disparar ninguna request de red (podés
confirmarlo con las herramientas de desarrollador del navegador, pestaña Network).

---

## 13. 📝 Cosas no cubiertas por este documento

Esta sección queda a propósito en blanco para que la completes vos con cualquier cosa que encuentres al ejecutar los
casos de arriba y que no esté contemplada acá, o cualquier área que sientas que falta cubrir.

| # | Área / pantalla                                                                                                                                                                                                                                                                                                  | Qué falta testear | Prioridad (a tu criterio) |
|---|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-------------------|---------------------------|
| 1 | el campo justificacion de Ajuste de venta se sigue viendo mas pequeño que el del monto                                                                                                                                                                                                                           |                   |                           |
| 2 | de un empleado creado solo se puede modificar el nombre y el teléfono, el cambio de contraseña funciona                                                                                                                                                                                                          |                   |                           |
| 3 | Los productos en el tiket desaparecen si el vendedor se mueve de la vista, esto no debería pasar debido a que el cliente puede querer consultar otros precios, debería exsistir un boton de limpiar tiket, limipar métodos de pago, pero que no se borren automáticamente, salvo que la venta se haya concretado |                   |                           |
| 5 | por lo que estoy viendo, es necesario que el empleado pueda ver las cuentas correitens y vender. No debe poder deshabilitarlas por ejemplo ni editarlas.                                                                                                                                                         |                   |                           |
| 4 | No ewncontré la opcion para canvelar cuenta corriente como si se comprar un producto, este apartado debería estar en la sección POS/POV y que las cuentas corrientes aoarezcan al final de todos los productos y que se le pueda ingresar el dni como si fuera un código de barras (como identificador)          |                   |                           |
| 6 | Se pueden añadir y modificar la cantiadad de producto en decimales a pesar de que el producto no admita decimales                                                                                                                                                                                                |                   |                           |

#1
![img.png](img.png)

VENTA-04
![img_1.png](img_1.png)

**VENTA-23 — Aislamiento entre líneas de pago (agregar/quitar sin cruces)- FALLIDO**
![img_2.png](img_2.png)

bug general relacionado al de las ventas propias de los empeados
Los datos demoran entre 1 y 3 segundos en reflejarse, por eso es que las ceuntas corrientes demeoran un poco en registrarle, el estado actual de la sesion (quien es) también, etc. Eso es un riesgo de seguridad importante y deuda técnica para cuandp la aplicacion crezca