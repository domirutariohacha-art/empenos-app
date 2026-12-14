# Fotos del artículo — plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Tomar o elegir fotos del artículo al registrar o corregir un empeño, verlas con zoom y deslizando, y usar una como portada en la lista.

**Architecture:** JPEG reducidos en `filesDir/fotos`, tabla Room `fotos` ligada al artículo (migración 4 → 5). Un `AlmacenFotos` guarda y reduce archivos; la UI muestra miniaturas con un cargador propio (ImageDecoder + LruCache) y un visor de pantalla completa con `HorizontalPager` y zoom limitado.

**Tech Stack:** Kotlin 2.2, Compose BOM 2026.09.00 (Material3, foundation pager), Room3 3.0.3, ActivityResult (TakePicture, PickVisualMedia), JUnit 4 + Robolectric.

**Spec:** `docs/superpowers/specs/2026-12-14-fotos-del-articulo-design.md`

## Global Constraints

- Máximo 8 fotos por artículo.
- Fotos de 1600 px de lado mayor, JPEG calidad 85, en `filesDir/fotos/<uuid>.jpg`; nunca en la galería.
- Una foto guardada no se borra; solo las pendientes (antes de guardar el empeño).
- Zoom de 1× a 5×, sin salirse de los bordes.
- Textos en español sencillo; un solo botón naranja por pantalla; radio de 5 dp.
- No commitear `app-web/`, `package.json`, `herramientas/__pycache__/`. Commits solo cuando el usuario los pida.

## Review Focus

- Formulario limpiado o app cerrada con fotos pendientes: no deben quedar archivos huérfanos para siempre.
- Archivo de una foto que ya no existe en disco: la miniatura muestra un recuadro gris, no se cae la app.
- Corregir un empeño: las fotos guardadas siguen ahí y no muestran la X.
- Deslizar con zoom puesto: mueve la foto, no cambia de página; al volver a 1× sí cambia.
- Más de 8: los botones de agregar se desactivan y la galería permite elegir solo las que faltan.

---

### Task 1: Tabla `fotos` y migración 4 → 5

**Files:** Modify `data/db/Entidades.kt`, `data/db/Daos.kt`, `data/db/Migraciones.kt`, `data/db/EmpenosDatabase.kt`; Test `test/.../data/db/MigracionesTest.kt`, `test/.../data/db/FotoDaoTest.kt`.

**Interfaces — Produces:**
- `@Entity(tableName="fotos", indices=[Index("articuloId")]) data class FotoEntidad(id: Long = 0, articuloId: Long, archivo: String, fecha: Long, portada: Boolean = false)`
- `interface FotoDao { insertar(FotoEntidad): Long; deArticulo(articuloId): List<FotoEntidad>` (orden: portada desc, fecha, id)`; ponerPortada(articuloId, fotoId)` (@Transaction: quita la portada a todas y la pone a una)`; portadas(): List<FotoEntidad> }` (solo `portada = 1`)
- `abstract fun fotoDao(): FotoDao`, versión 5, `MIGRACION_4_5`.
- `FilaCruda.portada: String? = null` (archivo de la portada) y la consulta de `activos()` lo trae con `LEFT JOIN fotos f ON f.articuloId = a.id AND f.portada = 1`.

- [ ] Test: `la version 5 crea la tabla de fotos sin tocar los empenos` (migra 3→4→5; inserta una foto; cuenta empeños igual).
- [ ] Test (FotoDaoTest, Room en memoria): `poner portada deja una sola`; `deArticulo trae la portada primero`.
- [ ] Ver fallar, implementar, ver pasar. Suite completa en verde.

### Task 2: AlmacenFotos (archivos)

**Files:** Create `fotos/AlmacenFotos.kt`; Test `test/.../fotos/AlmacenFotosTest.kt`.

**Interfaces — Produces:**
- `class AlmacenFotos(carpeta: File)`; `fun archivo(nombre: String): File`; `fun nuevoNombre(): String` (`<uuid>.jpg`); `fun guardarJpeg(bytes: ByteArray): String`; `fun borrar(nombre: String)`; `fun limpiarHuerfanas(enUso: Set<String>, antesDe: Long)` (borra archivos no usados y modificados antes de `antesDe`).
- `fun medidaReducida(ancho: Int, alto: Int, lado: Int = 1600): Pair<Int, Int>` (no agranda).
- En Android: `fun reducirFoto(contexto, uri): ByteArray?` (ImageDecoder, 1600 px, JPEG 85) en `ui/fotos/CargaFotos.kt`.

- [ ] Tests: `medida reducida respeta 1600 y la proporcion`, `no agranda fotos pequenas`, `limpiar huerfanas deja las que estan en uso y las recientes`.

### Task 3: Guardar fotos con el empeño

**Files:** Modify `ui/registro/RegistroViewModel.kt`; Test `RegistroViewModelTest.kt`.

**Interfaces:**
- `DatosRegistro.fotosNuevas: List<String> = emptyList()` (nombres de archivos pendientes).
- Constructor: `fotoDao: FotoDao? = null`.
- Al guardar (nuevo o corrección): inserta una `FotoEntidad` por nombre con el `articuloId`; si el artículo no tenía portada, la primera nueva es portada. Máximo 8 en total: si se pasa, `Error("Máximo 8 fotos por artículo")`.
- `suspend fun fotos(empenoId: Long): List<FotoEntidad>`.

- [ ] Tests: `guarda las fotos con el articulo y la primera es portada`; `al corregir agrega fotos sin quitar las que habia`; `no deja pasar de 8 fotos`.

### Task 4: Sección Fotos en Nuevo empeño

**Files:** Create `ui/fotos/SeccionFotos.kt`, `ui/fotos/Miniatura.kt`; Modify `ui/registro/RegistroScreen.kt`, `res/xml/rutas_fotos.xml`.

- `SeccionFotos(guardadas: List<String>, pendientes: List<String>, tipo: String, alTomar, alElegir, alQuitar(String), alVer(indice))`: título "FOTOS (n de 8)", miniaturas 72 dp, casillas "Tomar foto" y "Galería", sugerencia por tipo (texto del spec).
- `Miniatura(archivo: File, modifier)`: carga en segundo plano reducida y la cachea (LruCache por ruta); si falla, recuadro gris con ícono.
- La foto de "Llenar marca y modelo" también se agrega como pendiente (se guarda la versión de 1600 antes de mandarla a leer).
- Galería: `PickMultipleVisualMedia(maxItems = faltantes)`; cámara: `TakePicture` a un archivo de caché y luego `reducirFoto` → `guardarJpeg`.
- Al guardar sin fotos: diálogo "No tiene fotos. ¿Guardar así?". `limpiar()` borra las pendientes.

### Task 5: Visor con zoom

**Files:** Create `ui/fotos/VisorFotos.kt`.

- `VisorFotos(archivos: List<File>, inicial: Int, fechas: List<Long?>, alCerrar, alPortada: ((Int) -> Unit)?)`: Dialog de pantalla completa, `HorizontalPager`, contador "2 de 5", fecha, X, "Usar como portada" (si `alPortada` no es null).
- Zoom por página: pellizco y doble toque (1× ↔ 2.5×), máximo 5×, desplazamiento limitado para que la foto no deje bordes vacíos; con zoom > 1 el pager no se mueve (`userScrollEnabled`).
- Lógica pura testeable en `ui/fotos/Zoom.kt`: `fun limitarDesplazamiento(escala: Float, desplazamiento: Offset, contenedor: Size, imagen: Size): Offset`.
- [ ] Tests: `a escala 1 no hay desplazamiento`, `a escala 2 no deja ver mas alla del borde`.

### Task 6: Fotos en detalle, entrega y lista

**Files:** Modify `ui/detalle/DetalleViewModel.kt`, `ui/detalle/DetalleScreen.kt`, `ui/lista/ListaViewModel.kt`, `ui/lista/ListaScreen.kt`, `MainActivity.kt`.

- `DetalleEmpeno.fotos: List<FotoEntidad>`; `DetalleViewModel(fotoDao: FotoDao? = null, ...)` y `suspend fun agregarFotos(empenoId, nombres): ResultadoCobro`, `ponerPortada(empenoId, fotoId)`.
- Detalle: tarjeta "FOTOS" con miniaturas, "Agregar foto"; tocar abre el visor con "Usar como portada".
- Confirmación de Pagar y entregar: fila de miniaturas con "Compara antes de entregar".
- Lista: `FilaEmpeno.portada: String?`; la tarjeta muestra la miniatura (44 dp) en lugar del logo cuando hay portada.
- Al arrancar la app: `limpiarHuerfanas(enUso = todos los archivos de la tabla, antesDe = ahora − 1 día)`.
- [ ] Tests: `el detalle trae las fotos del articulo`; `agregar fotos desde el detalle`; lista: `la fila trae el archivo de la portada`.

### Cierre

- Suite completa en verde, `installDebug`, prueba en el Xiaomi: tomar, elegir de galería, quitar pendiente, guardar, ver en lista, abrir visor, zoom, deslizar, portada, Pagar y entregar con fotos.
