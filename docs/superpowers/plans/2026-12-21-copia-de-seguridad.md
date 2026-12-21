# Copia de seguridad — plan (parte 1 de 6)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Copia diaria, cifrada en el teléfono, de la base, las fotos, las firmas, las claves de los teléfonos y los ajustes, guardada en el servidor propio y recuperable en un teléfono nuevo.

**Architecture:**
- **Servidor (Render):** se suman rutas `/copias/...` que guardan bytes opacos en un balde privado `copias` de Supabase, con una carpeta por usuario. El usuario sale del token de Supabase que manda el teléfono.
- **Teléfono:** una llave de copia al azar (AES-256-GCM) cifra todo.
  - En el teléfono esa llave queda envuelta con el Keystore.
  - En el servidor queda envuelta con una llave sacada de la contraseña (PBKDF2).
- **Trabajo:** un trabajo diario de WorkManager arma y sube la copia. La tarjeta en Más muestra el estado y deja recuperar.

**Tech Stack:** Node 22 + TypeScript (`node --test`), Kotlin, Room3, WorkManager, JUnit + Robolectric.

**Spec:** docs/superpowers/specs/2026-12-21-negocio-completo-design.md (sección 1)

## Global Constraints
- Las claves (APP_CLAVE, SUPABASE_CLAVE_SECRETA) solo viven en Render. El APK solo lleva la clave publicable de Supabase y la de la app, como hoy.
- El servidor nunca recibe nada en claro: ni datos, ni contraseña, ni llave sin envolver.
- PBKDF2WithHmacSHA256, 210 000 iteraciones (`Contrasena.ITERACIONES`), sal de 16 bytes. AES-256-GCM con nonce de 12 bytes al azar por archivo.
- Se guardan las 7 bases más nuevas. Después de cada copia se borran los archivos que no usa ninguna de esas 7.
- Tamaños máximos en el servidor: base 50 MB, archivo 3 MB, lista 200 KB, llave 4 KB.
- Textos en español sencillo, sin mencionar la IA. Manual de marca. Commits y push solo cuando el dueño lo pida.
- No cambia nada de los empeños ni de los préstamos que ya existen.

## Review Focus
- **Contraseña equivocada al recuperar:** dice "Esa no es la contraseña con la que se hizo la copia" y no toca los datos del teléfono.
- **Servidor dormido o sin internet** (Render gratis tarda hasta ~60 s en despertar): esperas de 90 s. El trabajo se reintenta. La tarjeta dice "No se pudo hacer la copia: sin internet" y no se cuelga.
- **Recuperar encima de datos que ya existen:** dos confirmaciones que dicen cuántos empeños y préstamos se borran.
- **Claves de teléfonos después de recuperar:** se pueden ver en el teléfono nuevo.
- **Sesión de Google vencida o revocada** (refresh token ya usado o borrado): la tarjeta pide "Vuelve a vincular Google" en vez de fallar en silencio.

---

### Task 1: Rutas de copias en el servidor

**Files:**
- Create: `servidor/src/copias.ts`, `servidor/test/copias.test.ts`
- Modify: `servidor/src/app.ts` (rutas y parámetro nuevo `copias`), `servidor/src/index.ts`, `servidor/package.json` (sumar el test al script)

**Interfaces:**
- Produces:
  - `interface FuenteCopias { listar(usuario: string, carpeta: "base" | "lista" | "archivo"): Promise<{ nombre: string; tamano: number; fecha: string }[]>; subir(usuario, carpeta, nombre, datos: Buffer): Promise<void>; bajar(usuario, carpeta, nombre): Promise<Buffer | null>; borrar(usuario, carpeta, nombres: string[]): Promise<void>; subirLlave(usuario, datos: Buffer); bajarLlave(usuario): Promise<Buffer | null> }`, con `CopiasMemoria` (pruebas) y `CopiasSupabase` (balde `copias`, que se crea si falta, igual que `LogosSupabase.crearBalde`).
  - `interface VerificadorSesion { usuario(token: string): Promise<string | null> }`. `SesionSupabase` llama `GET {SUPABASE_URL}/auth/v1/user` con `Authorization: Bearer <token>` y `apikey` (la clave secreta) y devuelve `id`, o null si responde 401/403.
  - `crearCopiasDesdeEntorno(entorno): { fuente: FuenteCopias; sesion: VerificadorSesion } | null`.
  - Las rutas piden `x-clave-app` y `Authorization: Bearer`. Sin token o con token inválido responden 401 `{ "error": "Vuelve a vincular Google" }`.
    - `GET /copias` → `{ bases: [{nombre, tamano, fecha}], archivos: [nombre], llave: boolean, espacio: number }`
    - `PUT /copias/llave`, `GET /copias/llave`
    - `PUT /copias/archivo/<nombre>`, `GET /copias/archivo/<nombre>` (nombre `^[A-Za-z0-9._-]{1,100}$`)
    - `PUT /copias/lista/<base>.json` (lista JSON de nombres de archivo que usa esa base)
    - `PUT /copias/base/<AAAAMMDD-HHMMSS>.bin`: al terminar, deja las 7 bases más nuevas (con sus listas) y borra los archivos que no estén en ninguna lista que quede.
    - `GET /copias/base/<nombre>`
  - Sin Supabase configurado, las rutas responden 503 `{ "error": "Las copias no están activadas en el servidor" }`.

- [ ] **Step 1: Pruebas** (`node --test`, con `CopiasMemoria` y un verificador falso que acepta `"token-ana"` → `"ana"`):
  - `sin token responde 401`; `token de otro no ve las copias de ana` (`"token-beto"` lista vacía).
  - `subir y bajar un archivo devuelve los mismos bytes`.
  - `nombre con barra o puntos dobles responde 400` (`../x`, `a/b`).
  - `base de mas de 50 MB responde 413`.
  - `la octava base borra la mas vieja y los archivos que ya nadie usa`: 8 bases con listas `["f1"]`…, la primera usa `"vieja.jpg"` y ninguna otra la usa → queda borrada; `"f8"` sigue.
  - `GET /copias` dice `llave: true` después de subirla.
- [ ] **Step 2:** `cd servidor && node --test test/copias.test.ts` → falla (no existe).
- [ ] **Step 3:** Implementar. El cuerpo se lee como `Buffer` con límite, como `leerCuerpo` pero sin pasarlo a texto.
- [ ] **Step 4:** `npm test` → todas pasan.

### Task 2: Cifrado de la copia

**Files:**
- Create: `app/src/main/java/com/empenos/app/copia/CifradoCopia.kt`, `app/src/test/java/com/empenos/app/copia/CifradoCopiaTest.kt`

**Interfaces:**
- Produces:
  - `class CopiaDanada(motivo: String) : Exception(motivo)`
  - `data class LlaveEnvuelta(val sal: ByteArray, val iteraciones: Int, val datos: ByteArray) { fun aJson(): String; companion object { fun deJson(texto: String): LlaveEnvuelta } }`
  - `object CifradoCopia { fun nuevaLlave(): ByteArray /*32 bytes*/; fun cifrar(llave: ByteArray, datos: ByteArray): ByteArray; fun descifrar(llave: ByteArray, datos: ByteArray): ByteArray /*CopiaDanada si no cuadra*/; fun envolver(llave: ByteArray, clave: CharArray, iteraciones: Int = Contrasena.ITERACIONES): LlaveEnvuelta; fun desenvolver(envuelta: LlaveEnvuelta, clave: CharArray): ByteArray? /*null si la contraseña no es*/ }`
  - Formato cifrado: `"EMPC"` + byte de versión `1` + nonce de 12 bytes + texto cifrado con la etiqueta GCM.
- [ ] **Step 1: Pruebas** (JVM, con iteraciones 1000 para que sean rápidas):
  - `cifrar y descifrar devuelve lo mismo` (con 0 bytes y con 1 MB).
  - `dos cifrados del mismo texto son distintos`.
  - `con otra llave lanza CopiaDanada`.
  - `un byte cambiado lanza CopiaDanada`.
  - `desenvolver con la contrasena devuelve la llave y con otra devuelve null`.
  - `LlaveEnvuelta sobrevive a json`.
- [ ] **Step 2:** Correr → falla. **Step 3:** Implementar con `javax.crypto`. **Step 4:** PASS.

### Task 3: Sesión de Supabase guardada

**Files:**
- Modify: `red/SupabaseAuth.kt` (`ResultadoGoogle.Verificada` gana `refresco: String?`), `seguridad/Recuperacion.kt` (guarda la sesión al vincular), `seguridad/CuentaLocal.kt` (`vincularGoogle(id, correo)` sin cambio)
- Create: `app/src/main/java/com/empenos/app/copia/SesionCopia.kt`, `app/src/test/java/com/empenos/app/copia/SesionCopiaTest.kt`
- Test: `app/src/test/java/com/empenos/app/red/SupabaseAuthTest.kt` (o el que ya prueba `leerRespuesta`)

**Interfaces:**
- Produces:
  - `internal fun leerSesion(codigo: Int, cuerpo: String): RespuestaSesion` con `sealed interface RespuestaSesion { data class Lista(val acceso: String, val refresco: String); data object Vencida; data object SinInternet; data class Error(val motivo: String) }`. 400/401 con `invalid_grant` o `refresh_token_not_found` → `Vencida`.
  - `interface GuardaSecreto { fun guardar(texto: String?); fun leer(): String? }`. En Android cifra con el Keystore (alias nuevo `empenos_copia`); en pruebas es un mapa.
  - `class SesionCopia(guarda: GuardaSecreto, refrescar: suspend (String) -> RespuestaSesion) { fun guardar(refresco: String); fun hay(): Boolean; suspend fun tokenAcceso(): RespuestaSesion; fun olvidar() }`. Cada refresco guarda el refresh token nuevo, porque Supabase los rota. Con `Vencida` olvida la sesión.
  - `SupabaseAuth.refrescar(refresco: String): RespuestaSesion` → `POST {url}/auth/v1/token?grant_type=refresh_token` `{ "refresh_token": … }`.
- [ ] **Step 1: Pruebas:**
  - `leerRespuesta saca el refresh token`.
  - `leerSesion con invalid_grant es Vencida`.
  - `tokenAcceso guarda el refresco nuevo`.
  - `con Vencida se olvida la sesion y hay() da false`.
  - `vincular guarda la sesion`, en el test de Recuperacion que ya existe.
- [ ] **Step 2:** falla. **Step 3:** Implementar. **Step 4:** PASS.

### Task 4: Paquete de la copia

**Files:**
- Create: `app/src/main/java/com/empenos/app/copia/PaqueteCopia.kt`, `app/src/test/java/com/empenos/app/copia/PaqueteCopiaTest.kt` (Robolectric)
- Modify: `data/db/Daos.kt` (`ArticuloDao.conClave(): List<ArticuloEntidad>` y `ArticuloDao.ponerClave(id, datos: ByteArray?, iv: ByteArray?)`, si no existen)

**Interfaces:**
- Produces:
  - `data class ClaveExportada(val articuloId: Long, val texto: String)`
  - `data class Paquete(val base: ByteArray, val claves: List<ClaveExportada>, val ajustes: Map<String, String>, val archivos: List<String>)`
  - `object PaqueteCopia { fun armar(p: Paquete): ByteArray /*zip: base.db, claves.json, ajustes.json, archivos.json*/; fun abrir(bytes: ByteArray): Paquete /*CopiaDanada si falta base.db*/ }`
  - `fun fotoDeLaBase(db: EmpenosDatabase, destino: File)`: corre `VACUUM INTO` por la conexión de escritura de Room y deja una copia completa y consistente.
  - `fun archivosEnUso(db: EmpenosDatabase): List<String>` = `fotoDao().archivos() + prestamoDao().archivos()`, sin repetidos.
- [ ] **Step 1: Pruebas:**
  - `armar y abrir devuelve lo mismo`.
  - `abrir algo que no es zip lanza CopiaDanada`.
  - `la foto de la base trae los empenos y prestamos guardados`: guarda 1 empeño y 1 préstamo, saca la foto, la abre con `SQLiteDatabase.openDatabase` y cuenta 1 y 1.
  - `archivosEnUso suma fotos, firma y foto del prestamo`.
- [ ] **Step 2:** falla. **Step 3:** Implementar. **Step 4:** PASS.

### Task 5: Hacer y recuperar la copia

**Files:**
- Create: `copia/ClienteCopias.kt` (HTTP con `HttpURLConnection`, esperas de 90 s, cabeceras `X-Clave-App` y `Authorization`), `copia/CopiaSeguridad.kt`, `app/src/test/java/com/empenos/app/copia/CopiaSeguridadTest.kt`

**Interfaces:**
- Consumes: Tasks 2–4.
- Produces:
  - `interface ServidorCopias { suspend fun estado(token): EstadoServidor; suspend fun subirLlave(token, b: ByteArray); suspend fun bajarLlave(token): ByteArray?; suspend fun subirArchivo(token, nombre, b); suspend fun bajarArchivo(token, nombre): ByteArray?; suspend fun subirLista(token, base, nombres: List<String>); suspend fun subirBase(token, nombre, b); suspend fun bajarBase(token, nombre): ByteArray? }`. `data class EstadoServidor(val bases: List<String>, val archivos: Set<String>, val llave: Boolean, val espacio: Long)`. Sin red lanza `SinInternet`; con 401 lanza `SesionVencida`.
  - `sealed interface ResultadoCopia { data class Hecha(val fecha: Long, val archivosNuevos: Int); data object SinGoogle; data object FaltaContrasena; data object SinInternet; data class Error(val motivo: String) }`
  - `sealed interface ResultadoRecuperar { data class Lista(val empenos: Int, val prestamos: Int); data object ContrasenaErrada; data object NoHayCopia; data object SinInternet; data class Error(val motivo: String) }`
  - `class CopiaSeguridad(servidor, sesion: SesionCopia, llaves: LlavesCopia, armarPaquete: suspend () -> Paquete, leerArchivo: (String) -> ByteArray?, ahora: () -> Long)` con `suspend fun hacer(): ResultadoCopia` y `suspend fun bajar(clave: CharArray): Pair<ResultadoRecuperar, Paquete?>`. Bajar también descarga y guarda los archivos con un `guardarArchivo: (String, ByteArray) -> Unit`.
  - `class LlavesCopia(guarda: GuardaSecreto, pendiente: Preferencias)`:
    - `fun llave(): ByteArray`: la crea si falta.
    - `fun envolverCon(clave: CharArray)`: deja `LlaveEnvuelta` pendiente de subir.
    - `fun pendiente(): LlaveEnvuelta?`
    - `fun subida()`: borra la pendiente.
    - `fun activa(): Boolean`: hay llave y ya se envolvió alguna vez.
  - Nombre de la base: `AAAAMMDD-HHMMSS.bin`, en la hora local del teléfono.
  - Reglas de `hacer`:
    1. Sin sesión → `SinGoogle`.
    2. Si no hay llave envuelta, ni pendiente ni subida → `FaltaContrasena`.
    3. Sube la llave pendiente.
    4. Sube cifrados solo los archivos que no están en `estado.archivos`.
    5. Sube la lista y después la base.
- [ ] **Step 1: Pruebas** (servidor falso en memoria):
  - `sin google no sube nada`; `sin contrasena pide la contrasena`.
  - `la primera copia sube llave, archivos, lista y base`.
  - `la segunda copia no vuelve a subir los archivos`.
  - `el servidor solo recibe bytes cifrados`: ningún archivo subido contiene el texto `"Juan Pérez"` ni la clave `"1234"`.
  - `recuperar con la contrasena devuelve el paquete y los archivos`; `con otra contrasena es ContrasenaErrada y no guarda archivos`; `sin copias es NoHayCopia`.
  - `cambiar la contrasena deja la llave pendiente y la copia vieja se abre con la nueva`.
  - `sin internet devuelve SinInternet`.
- [ ] **Step 2:** falla. **Step 3:** Implementar. **Step 4:** PASS.

### Task 6: Trabajo diario, tarjeta en Más y recuperación

**Files:**
- Create: `copia/TrabajoCopia.kt` (`CoroutineWorker` periódico de 24 h, `NetworkType.CONNECTED`, `requiresBatteryNotLow`, nombre único `"copia"`, a las 2 a. m. como `Avisos.esperaHastaLas`; `Result.retry()` con `SinInternet`), `copia/TarjetaCopia.kt`, `copia/Recuperar.kt` (aplicar el paquete), `copia/TextosCopia.kt` + `app/src/test/java/com/empenos/app/copia/TextosCopiaTest.kt`, `app/src/test/java/com/empenos/app/copia/RecuperarTest.kt`
- Modify: `seguridad/CuentaLocal.kt` (llama a `LlavesCopia.envolverCon` en `crear`, en `cambiarClave` y en `entrar` cuando la clave entra bien y la llave aún no está activa), `MainActivity.kt` (programa el trabajo; ofrece recuperar después de vincular si no hay empeños ni préstamos y el servidor tiene copia), `ui/mas/MasScreen.kt` (tarjeta)

**Interfaces:**
- Consumes: Task 5.
- Produces:
  - `fun textoUltimaCopia(fecha: Long?, ahora: Long, zona: ZoneId): String`: "Nunca", "Hoy 2:14 a. m.", "Ayer 9:05 p. m." o "20 dic. 2026".
  - `fun textoEspacio(bytes: Long): String`: "850 KB" o "12,4 MB".
  - `suspend fun aplicarPaquete(contexto, p: Paquete, almacen: AlmacenPatron)`:
    1. Cierra la base de Room.
    2. Escribe `base.db` en el lugar de la base, borrando `-wal` y `-shm`.
    3. Vuelve a cifrar cada `ClaveExportada` con `almacen` y la escribe en `articulos` con `SQLiteDatabase`.
    4. Escribe los ajustes.
    5. Reinicia la app: abre de nuevo `MainActivity` con `FLAG_ACTIVITY_CLEAR_TASK` y luego `Runtime.exit(0)`.
  - Tarjeta "Copia de seguridad":
    - Muestra `textoUltimaCopia` y `textoEspacio`, y el último error en `Marca.AvisoTexto`.
    - Botones: "Hacer copia ahora" (azul) y "Recuperar una copia" (texto).
    - Si falta la contraseña: campo de contraseña y "Activar copia".
    - Sin Google: "Vincular Google". Con sesión vencida: "Vuelve a vincular Google".
    - Siempre lleva la línea: "Si pierdes el teléfono y olvidas la contraseña, nadie puede abrir la copia."
  - Recuperar pide la contraseña.
    - Con datos en el teléfono, primero muestra "Se borran N empeños y M préstamos de este teléfono" y luego "¿Seguro? No se puede deshacer".
    - Con contraseña errada: "Esa no es la contraseña con la que se hizo la copia".
- [ ] **Step 1: Pruebas:**
  - `textos de la ultima copia` (los cuatro casos de arriba) y `textoEspacio`.
  - `aplicar el paquete deja los datos y las claves de la copia` (Robolectric): base con un celular con clave → paquete → base nueva vacía → `aplicarPaquete` sin reiniciar (el reinicio va detrás de un parámetro `reiniciar: () -> Unit`) → hay 1 empeño y `AlmacenPatron.descifrar` del artículo da `"1234"`.
  - `entrar con la contrasena activa la llave` (CuentaLocalTest).
- [ ] **Step 2:** falla. **Step 3:** Implementar la UI con el manual (un acento naranja como máximo; aquí ninguno).
- [ ] **Step 4:** `./gradlew.bat :app:testDebugUnitTest :app:assembleRelease` → 0 fallas.
- [ ] **Step 5: Puesta en marcha.**
  1. Pedir permiso al dueño para commit y push del servidor.
  2. Revisar que Render despliegue solo (el auto-deploy no se ha probado). Si no despliega, pedirle que lo haga desde el panel.
  3. Probar `GET /copias` sin token → 401.
- [ ] **Step 6: Prueba en el Xiaomi.**
  1. Activar la copia con la contraseña. El dueño la escribe, no yo.
  2. "Hacer copia ahora" → muestra la fecha y el espacio.
  3. Recuperar en el mismo teléfono con la contraseña correcta → los datos y las claves siguen bien.
  4. Probar con una contraseña errada → sale el mensaje y nada cambia.
