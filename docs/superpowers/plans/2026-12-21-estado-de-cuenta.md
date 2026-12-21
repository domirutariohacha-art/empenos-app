# Estado de cuenta del empeño — plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Desde el detalle de un empeño activo, generar el estado de cuenta (imagen PNG o PDF) con el logo de EmpeñosApp y mandarlo por WhatsApp, con las fotos si se elige.

**Architecture:** Una función pura arma las filas de la cuenta a partir del capital, la tasa y los movimientos (misma regla de Intereses.kt). Un dibujante con `android.graphics.Canvas` pinta esa cuenta; el mismo dibujo sale como PNG (Bitmap) o PDF (PdfDocument). Un ayudante arma el Intent para WhatsApp con FileProvider.

**Tech Stack:** Kotlin, Jetpack Compose, android.graphics (Canvas, Bitmap, PdfDocument), FileProvider, JUnit + Robolectric.

**Spec:** docs/superpowers/specs/2026-12-21-estado-de-cuenta-design.md

## Global Constraints
- Solo lo del spec: sin cédula, celular, avalúo, clave, IMEI completo, condiciones ni firmas.
- DEBE HOY del documento = `deuda(capital, tasa, inicioPeriodo, hoy).total` del detalle.
- Colores y letras del manual: #005198, #003A73, un solo acento #F28C1B, #1F2933, #5B6670, #E3E7EC; Poppins (res/font/poppins_bold, poppins_semibold) y Inter (inter_regular, inter_semibold).
- Textos en español sencillo; sin mencionar IA en código ni comentarios.
- Commits sin líneas de atribución; solo cuando el usuario lo pida.

## Review Focus
- Empeño de hoy mismo (0 días): debe salir 1 mes de interés, como cobra la app.
- Dos pagos de intereses seguidos y un abono: el acumulado nunca queda negativo y termina en DEBE HOY.
- Tasa 0 %: sin movimientos de interés; tabla con interés $0 y DEBE HOY = capital.
- Muchos meses (más de 18): la imagen crece hacia abajo sin cortar filas.
- Celular del cliente vacío o con prefijo +57: no se rompe el envío; sin número va al menú de compartir.

---

### Task 1: Cálculo de la cuenta

**Files:**
- Create: `app/src/main/java/com/empenos/app/domain/EstadoCuenta.kt`
- Test: `app/src/test/java/com/empenos/app/domain/EstadoCuentaTest.kt`

**Interfaces:**
- Produces:
  - `enum class TipoFila { MES, PAGO_INTERES, ABONO }`
  - `data class Pago(val fecha: LocalDate, val tipo: TipoFila, val valor: Long)` (tipo PAGO_INTERES o ABONO)
  - `data class FilaCuenta(val numero: Int?, val fecha: LocalDate, val tipo: TipoFila, val valor: Long, val acumulado: Long)` (numero solo en MES; valor positivo; acumulado = capital vigente + intereses pendientes tras la fila)
  - `data class EstadoCuenta(val inicio: LocalDate, val corte: LocalDate, val capitalInicial: Long, val tasa: Int, val filas: List<FilaCuenta>, val capitalHoy: Long, val interesesPendientes: Long, val pagosRecibidos: Long) { val meses: Int; val debeHoy: Long }` (meses = filas MES; debeHoy = capitalHoy + interesesPendientes)
  - `fun estadoDeCuenta(capitalInicial: Long, tasa: Int, inicio: LocalDate, pagos: List<Pago>, hoy: LocalDate): EstadoCuenta`
  - `fun pagosDeMovimientos(movimientos: List<MovimientoEntidad>, zona: ZoneId = ZoneId.systemDefault()): List<Pago>` (INTERES → PAGO_INTERES, ABONO → ABONO; PRESTAMO y otros se ignoran)

Regla: los pagos se agrupan por fecha en orden. Cada fecha con PAGO_INTERES cierra un periodo: `mesesCobrados(inicioPeriodo, fecha)` filas MES con fecha `inicioPeriodo.plusMonths(k)`; luego la fila del pago; si hay ABONO esa fecha, su fila y el capital baja. El último periodo va de su inicio a `hoy`. El interés de cada fila MES es `(capital*tasa+50)/100`, y la última fila de cada periodo ajusta para que el periodo sume `deuda(capital, tasa, inicioPeriodo, fin).interes`.

- [ ] **Step 1: Pruebas**
  - `el ejemplo del documento da 9 meses y 5600000`: capital 2_000_000, tasa 20, inicio 2026-03-13, sin pagos, hoy 2026-12-13 → meses 9, cada fila valor 400_000, última fila acumulado 5_600_000, debeHoy 5_600_000, fecha de la fila 1 = 2026-04-13.
  - `el mismo dia que empieza ya cuenta un mes`: hoy = inicio → meses 1, debeHoy 2_400_000.
  - `pagar intereses baja el acumulado y empieza otro periodo`: pago PAGO_INTERES 800_000 el 2026-05-13, hoy 2026-06-14 → filas MES, MES, PAGO_INTERES(acumulado 2_000_000), MES, MES; debeHoy == deuda(2_000_000, 20, 2026-05-13, 2026-06-14).total; pagosRecibidos 800_000.
  - `un abono baja el capital desde ese dia`: el 2026-05-13 PAGO_INTERES 800_000 + ABONO 500_000, hoy 2026-06-13 → capitalHoy 1_500_000, siguiente fila MES vale 300_000, debeHoy 1_800_000; ningún acumulado < 0.
  - `tasa cero solo debe el capital`: tasa 0 → debeHoy == capital, filas con valor 0.
  - `los movimientos se vuelven pagos`: PRESTAMO se ignora; INTERES y ABONO mapean con su fecha local.
- [ ] **Step 2:** `./gradlew.bat :app:testDebugUnitTest --tests "com.empenos.app.domain.EstadoCuentaTest"` → falla (no existe).
- [ ] **Step 3:** Implementar en `EstadoCuenta.kt`, reutilizando `mesesCobrados` y `deuda` de Intereses.kt.
- [ ] **Step 4:** La misma orden → PASS.

### Task 2: Textos del documento y número de WhatsApp

**Files:**
- Create: `app/src/main/java/com/empenos/app/compartir/TextosCuenta.kt`
- Test: `app/src/test/java/com/empenos/app/compartir/TextosCuentaTest.kt`

**Interfaces:**
- Produces:
  - `fun lineaArticulo(tipo: String, marca: String, modelo: String, imei: String?, placa: String?): String` → celular `"Xiaomi Redmi Note 13 · IMEI ••••7518"`; moto `"Honda CB 190 · Placa ABC12D"`; bicicleta y sin datos `"GW Zeus"`.
  - `fun fechaLarga(f: LocalDate): String` → `"13 de marzo de 2026"`; `fun fechaCorta(f: LocalDate): String` → `"13 abr"`.
  - `fun numeroWhatsApp(telefono: String): String?` → `"3001234567"` → `"573001234567"`; `"+57 300 123 4567"` → igual; `""` o menos de 10 dígitos → null.
- [ ] **Step 1:** Pruebas con esos valores exactos (incluye IMEI null en celular → sin la parte del IMEI, placa null en moto → sin placa).
- [ ] **Step 2:** Correr → falla.
- [ ] **Step 3:** Implementar (meses en español con `Locale("es","CO")`, sin punto en la abreviatura).
- [ ] **Step 4:** Correr → PASS.

### Task 3: Dibujo del documento (PNG y PDF)

**Files:**
- Create: `app/src/main/java/com/empenos/app/compartir/DibujoCuenta.kt`
- Test: `app/src/test/java/com/empenos/app/compartir/DibujoCuentaTest.kt` (Robolectric)

**Interfaces:**
- Consumes: `EstadoCuenta`, `FilaCuenta`, `TipoFila` (Task 1); `lineaArticulo`, `fechaLarga`, `fechaCorta` (Task 2); `formatoPesos` (ui/Formato.kt).
- Produces:
  - `data class DatosDocumento(val estado: EstadoCuenta, val articulo: String, val cliente: String, val vence: LocalDate, val logoMarca: Bitmap?)`
  - `class DibujoCuenta(contexto: Context)` con `fun alto(datos: DatosDocumento): Int`, `fun dibujar(canvas: Canvas, datos: DatosDocumento)`, `fun png(datos: DatosDocumento, salida: File): File`, `fun pdf(datos: DatosDocumento, salida: File): File`. Ancho fijo 1080 px; el PDF usa una página de 1080 × alto escalada a puntos.

Aspecto: banda superior azul #003A73 con ic_launcher_foreground y "Empeños" blanco + "App" naranja; título con `fechaLarga(inicio)`, "Cuenta del empeño (N meses)", "Corte: …"; línea del artículo con `logoMarca` a 40 px de alto; "Cliente: …"; "Préstamo inicial: $… · Interés N % mensual"; tabla con encabezado azul #005198 y filas separadas por #E3E7EC (filas de pago con el valor en #1E7A44 y signo "−"); recuadro final con Capital, Intereses pendientes, Pagos recibidos (si > 0) y DEBE HOY en Poppins Bold con línea naranja; "Vence: …"; pie gris "Cuenta del empeño — <inicio> al <corte>".

- [ ] **Step 1:** Pruebas: `png de 9 meses mide 1080 de ancho y crece con las filas` (alto de 20 filas > alto de 9); `pdf se escribe y empieza con %PDF`.
- [ ] **Step 2:** Correr → falla.
- [ ] **Step 3:** Implementar.
- [ ] **Step 4:** Correr → PASS.

### Task 4: Enviar por WhatsApp desde el detalle

**Files:**
- Create: `app/src/main/java/com/empenos/app/compartir/EnviarCuenta.kt`
- Create: `app/src/main/res/drawable/ic_whatsapp.xml` (logotipo oficial verde #25D366, vector)
- Modify: `app/src/main/res/xml/rutas_fotos.xml` (agregar `<cache-path name="compartir" path="compartir/" />` y `<files-path name="fotos_guardadas" path="fotos/" />`)
- Modify: `app/src/main/java/com/empenos/app/ui/detalle/DetalleScreen.kt`

**Interfaces:**
- Consumes: todo lo anterior; `DetalleEmpeno` (empeno, articulo, cliente, deuda, movimientos, fotos, vencimiento).
- Produces: `fun intentCuenta(contexto: Context, documento: File, tipoMime: String, fotos: List<File>, telefono: String): Intent` — ACTION_SEND o ACTION_SEND_MULTIPLE con URIs de FileProvider (`${packageName}.fotos`) y FLAG_GRANT_READ_URI_PERMISSION; si "com.whatsapp" o "com.whatsapp.w4b" está instalado se fija el paquete y, con `numeroWhatsApp`, el extra `"jid"` = `"<numero>@s.whatsapp.net"`; si no, `Intent.createChooser`.

UI: en el detalle de un empeño ACTIVO, botón secundario "Enviar estado de cuenta" con `ic_whatsapp` a color. Abre un diálogo: opciones "Imagen" (elegida) / "PDF", casilla "Incluir fotos del artículo" (solo si hay fotos), botón "Enviar". El logo de marca se convierte a Bitmap en Compose (logo propio, PNG de LogosImagen o vector de IconosMarca dibujado con `CanvasDrawScope` sobre un `ImageBitmap`). El archivo se genera fuera del hilo principal en `cacheDir/compartir/cuenta-<id>.png|pdf`.

- [ ] **Step 1:** Prueba Robolectric `con WhatsApp instalado va directo al chat del cliente` y `sin WhatsApp abre el menu de compartir` y `con fotos manda varias imagenes`.
- [ ] **Step 2:** Correr → falla.
- [ ] **Step 3:** Implementar `intentCuenta`, el drawable, las rutas y la UI.
- [ ] **Step 4:** Correr todas las pruebas: `./gradlew.bat :app:testDebugUnitTest` → 0 fallas.
- [ ] **Step 5:** `./gradlew.bat :app:assembleRelease`, instalar en el Xiaomi y mandar el estado de cuenta de un empeño de prueba; revisar la imagen (captura) contra el manual.
