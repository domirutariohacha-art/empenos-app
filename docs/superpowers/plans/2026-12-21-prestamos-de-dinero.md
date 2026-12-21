# Préstamos de dinero — plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Llevar en la app los préstamos de plata (Me deben / Yo debo) con la misma regla de cobro de los empeños, "prestar más", foto, firma y estado de cuenta por WhatsApp, entrando por un menú ☰.

**Architecture:** Dominio puro en `domain/Prestamo.kt` (tramos de plata, deuda de hoy y filas del estado de cuenta). Tablas propias `prestamos` y `movimientos_prestamo` (BD versión 10). Un `PrestamosViewModel` con las acciones de cobro. Pantallas nuevas en `ui/prestamos/`, el menú ☰ en `MainActivity` y el dibujo/envío de `compartir/` reusado.

**Tech Stack:** Kotlin, Jetpack Compose, Room3, JUnit + Robolectric.

**Spec:** docs/superpowers/specs/2026-12-21-prestamos-de-dinero-design.md

## Global Constraints
- Regla de cobro de los empeños: interés simple mensual, mes empezado = mes cobrado (mínimo 1), redondeo `(capital*tasa*meses+50)/100`.
- Prestar más: cada plata corre sus meses desde el día que se pidió; pagar intereses o abonar junta todo en un periodo desde ese día.
- Constantes de texto: lado `ME_DEBEN` / `YO_DEBO`; estado `ACTIVO` / `PAGADO` / `ANULADO`; movimientos `PRESTAMO`, `PRESTAMO_MAS`, `INTERES`, `ABONO`, `PAGO_CAPITAL`.
- Interés por defecto = `AjustesCobro.tasa`; plazo por defecto 30 días; tasa 0 permitida.
- Manual de marca (azules, un acento naranja, Poppins/Inter, radio 5). Textos en español sencillo; sin mencionar IA. Commits solo cuando el usuario lo pida y sin líneas de atribución.
- No tocar la lógica de empeños; la BD sube de 9 a 10 sin tocar tablas viejas.

## Review Focus
- Abono igual o mayor al capital: no se acepta; dice "Eso es todo lo que debe: usa Pagar y cerrar".
- Prestar más el mismo día del préstamo o el mismo día de un pago: las cuentas siguen cuadrando con "Debe hoy".
- Nombre vacío o monto 0: no guarda y dice qué campo falta.
- Firma sin trazos: no se guarda archivo de firma.
- Préstamo "Yo debo": sin botón de enviar; los textos van al revés.

---

### Task 1: Cálculo del préstamo

**Files:**
- Create: `app/src/main/java/com/empenos/app/domain/Prestamo.kt`
- Modify: `app/src/main/java/com/empenos/app/domain/EstadoCuenta.kt` (agregar `TipoFila.PRESTAMO_MAS` al final del enum y `mesesCuenta: Int? = null` en `EstadoCuenta`; `meses` devuelve `mesesCuenta ?: filas MES`)
- Test: `app/src/test/java/com/empenos/app/domain/PrestamoTest.kt`

**Interfaces:**
- Produces:
  - `data class MovPrestamo(val tipo: String, val valor: Long, val fecha: LocalDate)`
  - `data class Tramo(val capital: Long, val desde: LocalDate)`
  - `fun tramosDe(movs: List<MovPrestamo>): List<Tramo>` (en orden: PRESTAMO/PRESTAMO_MAS agregan tramo; INTERES junta todo en un tramo desde esa fecha; ABONO junta y resta; PAGO_CAPITAL deja la lista vacía)
  - `fun deudaPrestamo(tramos: List<Tramo>, tasa: Int, hoy: LocalDate): Deuda` (capital = suma; interés = suma por tramo con la regla de `deuda()`; meses = los del tramo más viejo, 0 si no hay tramos)
  - `fun estadoDePrestamo(movs: List<MovPrestamo>, tasa: Int, hoy: LocalDate): EstadoCuenta` (inicio = fecha del PRESTAMO; `mesesCuenta = mesesCobrados(inicio, hoy)`)

Filas del estado: se procesa por periodos que cierran en cada fecha con INTERES/ABONO/PAGO_CAPITAL y al final en `hoy`. Dentro de un periodo: filas MES de cada tramo (fecha `desde+k meses`, valor `(c*tasa+50)/100`, la última ajusta para sumar `deuda(c,tasa,desde,cierre).interes`) y la fila PRESTAMO_MAS en su fecha; se ordenan por fecha (PRESTAMO_MAS primero si empatan) y al final del bloque van los pagos. `acumulado` corre desde el monto inicial: MES y PRESTAMO_MAS suman, pagos restan. N.º seguido en las filas MES.

- [ ] **Step 1: Pruebas**
  - `sin pagos es igual a un empeno`: PRESTAMO 1_000_000 el 2026-01-10, tasa 10, hoy 2026-04-10 → `deudaPrestamo(...).total == deuda(1_000_000,10,inicio,hoy).total` (1_300_000) y el estado: 3 filas MES, último acumulado 1_300_000.
  - `prestar mas corre desde su dia`: PRESTAMO 1_000_000 el 2026-01-10 + PRESTAMO_MAS 200_000 el 2026-01-15, tasa 10, hoy 2026-02-12 → interés = 2 meses de 1_000_000 (200_000) + 1 mes de 200_000 (20_000) = 220_000; total 1_420_000; el estado termina en 1_420_000 y trae una fila PRESTAMO_MAS de 200_000.
  - `pagar intereses junta los tramos`: lo anterior + INTERES 220_000 el 2026-02-12, hoy 2026-02-20 → tramos = [Tramo(1_200_000, 2026-02-12)], total 1_320_000.
  - `abonar baja el capital`: PRESTAMO 1_000_000 el 2026-01-10, INTERES 100_000 + ABONO 400_000 el 2026-02-10, hoy 2026-02-11 → capital 600_000, total 660_000; ningún acumulado negativo.
  - `pagar todo deja en cero`: + PAGO_CAPITAL → `tramosDe` vacío, total 0.
  - `prestar mas el mismo dia del prestamo`: PRESTAMO 500_000 y PRESTAMO_MAS 100_000 el mismo día, tasa 10, hoy mismo → total 660_000 y el estado termina en 660_000.
  - `tasa cero`: total = capital.
- [ ] **Step 2:** `./gradlew.bat :app:testDebugUnitTest --tests "com.empenos.app.domain.PrestamoTest"` → falla (no existe).
- [ ] **Step 3:** Implementar en `Prestamo.kt` reutilizando `mesesCobrados` y `deuda`.
- [ ] **Step 4:** La misma orden más `EstadoCuentaTest` → PASS.

### Task 2: Tablas y migración 9 → 10

**Files:**
- Modify: `data/db/Entidades.kt`, `data/db/Daos.kt`, `data/db/EmpenosDatabase.kt` (version 10, entidades nuevas, `prestamoDao()`), `data/db/Migraciones.kt` (`MIGRACION_9_10_SQL`, `MIGRACION_9_10`)
- Test: `app/src/test/java/com/empenos/app/data/db/MigracionesTest.kt`, `app/src/test/java/com/empenos/app/data/db/PrestamoDaoTest.kt`

**Interfaces:**
- Produces:
  - `@Entity("prestamos") data class PrestamoEntidad(id: Long = 0, lado: String, nombre: String, celular: String = "", monto: Long, tasa: Int, plazoDias: Int = 30, fechaInicio: Long, fechaVencimiento: Long, estado: String = "ACTIVO", nota: String? = null, foto: String? = null, firma: String? = null)`
  - `@Entity("movimientos_prestamo", indices=[Index("prestamoId")]) data class MovimientoPrestamoEntidad(id: Long = 0, prestamoId: Long, tipo: String, valor: Long, fecha: Long)`
  - `interface PrestamoDao { insertar(p): Long; actualizar(p); porId(id): PrestamoEntidad?; activos(lado: String): List<PrestamoEntidad>; movimientos(prestamoId): List<MovimientoPrestamoEntidad> (fecha ASC, id ASC); @Transaction aplicar(p: PrestamoEntidad, movs: List<MovimientoPrestamoEntidad>); @Transaction crear(p, movInicial): Long }`

El SQL de la migración se copia de las sentencias que Room genera en `createAllTables` del `_Impl` (build/generated), para que la validación del esquema pase.

- [ ] **Step 1: Pruebas**
  - `la version 10 crea las tablas de prestamos y no toca los empeños` (MigracionesTest): tras `MIGRACION_9_10_SQL`, se inserta un préstamo y un movimiento, y los conteos de `empenos`/`clientes` siguen iguales.
  - `PrestamoDaoTest`: `crear` guarda préstamo + PRESTAMO; `activos("ME_DEBEN")` no trae los de `YO_DEBO` ni los `PAGADO`; `movimientos` en orden.
  - Abrir la BD con `EmpenosDatabase.crearEnMemoria` (valida el esquema).
- [ ] **Step 2:** Correr → falla.
- [ ] **Step 3:** Implementar.
- [ ] **Step 4:** Correr → PASS.

### Task 3: Acciones de cobro

**Files:**
- Create: `app/src/main/java/com/empenos/app/ui/prestamos/PrestamosViewModel.kt`
- Test: `app/src/test/java/com/empenos/app/ui/prestamos/PrestamosViewModelTest.kt`

**Interfaces:**
- Consumes: Task 1 (`MovPrestamo`, `tramosDe`, `deudaPrestamo`, `estadoDePrestamo`), Task 2 (`PrestamoDao`, entidades), `ResultadoCobro` (ui/detalle), `estadoAlerta`/`Alerta` (domain/Empeno.kt).
- Produces:
  - `data class DatosPrestamo(val lado: String, val nombre: String, val celular: String, val monto: Long, val tasa: Int, val plazoDias: Int, val inicio: LocalDate, val nota: String?, val foto: String?, val firma: String?)`
  - `enum class CampoPrestamo(val etiqueta: String) { NOMBRE("Nombre y apellido"), MONTO("Monto") }`; `fun camposPrestamo(d: DatosPrestamo): List<CampoPrestamo>`
  - `data class FilaPrestamo(val prestamo: PrestamoEntidad, val debe: Deuda, val vence: LocalDate, val alerta: Alerta)`
  - `data class DetallePrestamo(val prestamo: PrestamoEntidad, val debe: Deuda, val vence: LocalDate, val alerta: Alerta, val movimientos: List<MovimientoPrestamoEntidad>)`
  - `class PrestamosViewModel(dao: PrestamoDao, ahora: () -> Long)` con: `suspend fun crear(d: DatosPrestamo): Long`, `suspend fun lista(lado: String): List<FilaPrestamo>`, `suspend fun total(lado: String): Long`, `suspend fun cargar(id: Long): DetallePrestamo?`, `suspend fun renovar(id, esperado: Long): ResultadoCobro`, `suspend fun abonar(id, abono: Long, esperado: Long): ResultadoCobro`, `suspend fun prestarMas(id, valor: Long): ResultadoCobro`, `suspend fun pagarTodo(id, esperado: Long): ResultadoCobro`, `suspend fun corregir(id, nombre: String, celular: String, nota: String?, foto: String?, firma: String?): ResultadoCobro`, `fun estado(d: DetallePrestamo): EstadoCuenta`
  - Renovar/abonar: vence = día del pago + plazoDias. Pagar todo: INTERES + PAGO_CAPITAL y estado PAGADO. `esperado` distinto del calculado → `Error("La cuenta cambió, revísala de nuevo")` (como en empeños).

- [ ] **Step 1: Pruebas** (Robolectric + `crearEnMemoria`, reloj fijo como en DetalleViewModelTest)
  - `crear guarda el prestamo y su movimiento inicial`; `camposPrestamo` con nombre en blanco y monto 0 → `[NOMBRE, MONTO]`.
  - `renovar cobra los intereses y vuelve a vencer en el plazo`.
  - `abonar baja el capital` y `abonar todo el capital no se acepta` (mensaje exacto del Review Focus).
  - `prestar mas suma y corre desde ese dia` (debe = el de Task 1).
  - `pagar todo lo cierra y sale de la lista`.
  - `la lista separa me deben y yo debo` y `total` suma el debe hoy de los activos.
- [ ] **Step 2:** Correr → falla.
- [ ] **Step 3:** Implementar.
- [ ] **Step 4:** Correr → PASS.

### Task 4: Firma con el dedo

**Files:**
- Create: `app/src/main/java/com/empenos/app/ui/prestamos/Firma.kt`
- Test: `app/src/test/java/com/empenos/app/ui/prestamos/FirmaTest.kt` (Robolectric, GraphicsMode NATIVE)

**Interfaces:**
- Produces: `fun guardarFirma(trazos: List<List<Offset>>, ancho: Int, alto: Int, salida: File): File?` (null si no hay trazos con 2 puntos o más; PNG con fondo transparente y trazo #1F2933 de 6 px redondeado); `@Composable fun PanelFirma(alListo: (List<List<Offset>>, Int, Int) -> Unit, alCancelar: () -> Unit)` (diálogo con lienzo blanco, "Borrar", "Cancelar", "Listo").
- [ ] **Step 1:** Pruebas: `sin trazos no guarda nada` (null y sin archivo); `con un trazo guarda un png del tamaño pedido`.
- [ ] **Step 2:** Correr → falla. **Step 3:** Implementar. **Step 4:** PASS.

### Task 5: Estado de cuenta del préstamo

**Files:**
- Modify: `compartir/DibujoCuenta.kt` (en `DatosDocumento`: `titulo: String = "Cuenta del empeño"`, `firma: Bitmap? = null`, `nombreFirma: String = ""`; fila `PRESTAMO_MAS` con texto "Prestó más" y valor "+ $…" en gris oscuro; firma a 120 px de alto antes del pie con "Firma de <nombre>")
- Modify: `compartir/DialogoEnviarCuenta.kt` (separar `DialogoEnviar(fotos, telefono, armar: (Boolean) -> File, alCerrar, alAvisar)` para reusarlo; el de empeños lo llama igual que hoy)
- Test: `app/src/test/java/com/empenos/app/compartir/DibujoCuentaTest.kt`

**Interfaces:**
- Consumes: Task 1 (`TipoFila.PRESTAMO_MAS`, `estadoDePrestamo`), Task 4 (archivo de firma).
- Produces: `@Composable fun DialogoEnviarPrestamo(d: DetallePrestamo, estado: EstadoCuenta, foto: File?, firma: File?, alCerrar, alAvisar)` (artículo "Préstamo de dinero", título "Cuenta del préstamo", fotos = la foto de la persona solo si se marca la casilla).
- [ ] **Step 1:** Prueba `la firma hace el documento mas alto` (con `firma` no nula, `alto` mayor) y `un prestamo con prestar mas se dibuja` (png se escribe).
- [ ] **Step 2:** Correr → falla. **Step 3:** Implementar. **Step 4:** PASS, más las pruebas de compartir que ya había.

### Task 6: Pantallas y menú ☰

**Files:**
- Create: `ui/prestamos/PrestamosScreen.kt` (lista con selector Me deben / Yo debo y el total de cada lado), `ui/prestamos/NuevoPrestamoScreen.kt` (formulario; mensaje "Falta llenar o corregir: …" con `camposPrestamo`; foto con la cámara como en el registro; botón "Firmar"), `ui/prestamos/DetallePrestamoScreen.kt` (Debe hoy, vence, "Pagar y cerrar" naranja, Renovar · Abonar · Prestar más azules, enviar solo en ME_DEBEN, movimientos, foto, firma, nota, "Corregir datos"), `ui/prestamos/TextosPrestamo.kt` (textos por lado) + `app/src/test/java/com/empenos/app/ui/prestamos/TextosPrestamoTest.kt`
- Modify: `MainActivity.kt` (`enum class Seccion { EMPENOS, PRESTAMOS }`, `ModalNavigationDrawer` con el logo arriba y las dos secciones, ícono ☰ en la barra azul; en PRESTAMOS la barra de abajo es Nuevo préstamo · Préstamos · Más), `ui/tema/Iconos.kt` si falta el ícono de menú.

**Interfaces:**
- Consumes: Tasks 3–5.
- Produces: `fun textosLado(lado: String): TextosLado` con `data class TextosLado(val titulo: String, val debe: String, val pago: String, val masPrestado: String)`: ME_DEBEN → ("Me deben", "Me debe", "Abonó", "Le presté más"); YO_DEBO → ("Yo debo", "Le debo", "Pagué", "Me prestó más").
- [ ] **Step 1:** Prueba `los textos van al reves en yo debo` con esos valores exactos.
- [ ] **Step 2:** Correr → falla. **Step 3:** Implementar pantallas y menú. **Step 4:** `./gradlew.bat :app:testDebugUnitTest :app:assembleRelease` → 0 fallas.
- [ ] **Step 5:** Instalar en el Xiaomi; crear un préstamo con foto y firma, prestar más, abonar, enviar el estado por WhatsApp a uno mismo; revisar contra el manual.
