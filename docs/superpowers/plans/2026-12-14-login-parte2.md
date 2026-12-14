# Login Parte 2 — Recuperar la contraseña con Google — Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Vincular una cuenta de Google al usuario de la app y, si se olvida la contraseña, poner una nueva tras confirmar esa misma cuenta, sin tocar los datos.

**Architecture:** Credential Manager entrega el ID token de Google (con nonce). La app lo manda a Supabase Auth por REST (`POST /auth/v1/token?grant_type=id_token`), que lo valida y devuelve el id y el correo del usuario. `CuentaLocal` guarda ese id y lo compara al recuperar. La lógica de vincular y recuperar vive en una clase pura, probada con un verificador falso; lo de Google y Supabase de verdad se prueba en el teléfono.

**Tech Stack:** Kotlin 2.2.10, Compose (BOM 2026.09.00), `androidx.credentials` + `credentials-play-services-auth` + `com.google.android.libraries.identity.googleid:googleid` (la versión estable más nueva de Google Maven al ejecutar), `HttpURLConnection` (como `ClienteImei`), JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-14-login-y-respaldo-design.md` (sección "Parte 2").

## Global Constraints

- En la app solo van la URL de Supabase, la clave publicable y el client ID web de Google, leídos de `local.properties` (`supabase.url`, `supabase.publishableKey`, `google.webClientId`) hacia `BuildConfig`. Ninguna clave secreta va en el APK.
- Recuperar la contraseña no toca los datos (Room) ni la huella.
- Google es solo para recuperar (y luego para el respaldo); se sigue entrando con usuario/contraseña o huella, sin internet.
- Textos en español sencillo; un solo botón naranja por pantalla (manual de marca).
- Nada de Claude, IA ni atribuciones en código, comentarios ni commits.

## Decisiones (rulings) de este plan

- **REST en vez de supabase-kt.** Solo se necesita una llamada (`/auth/v1/token?grant_type=id_token`); supabase-kt suma Ktor y el plugin de serialización. Se sigue el patrón de `ClienteImei`. Si la Parte 3 necesita más, se reevalúa. Costo si es un error: cambiar una clase.
- **La sesión de Supabase (refresh token) no se guarda en la Parte 2.** Solo el id y el correo vinculados. La Parte 3 decide cómo guardar la sesión (cifrada) cuando la necesite. Costo: la Parte 3 pedirá Google una vez más al activar el respaldo.
- **El correo se muestra oculto:** primera letra + `•••` + dos últimas letras antes de la `@` + dominio (`t•••18@gmail.com`).
- **Usuarios que ya existen** (como el de este teléfono) ven la oferta de vincular una sola vez al entrar con la contraseña.

## Review Focus

1. Entrar con otra cuenta de Google al recuperar: debe decir cuál es la vinculada (oculta) y no cambiar nada. → prueba en Task 2.
2. Sin internet o tiempo agotado: "Necesitas internet para recuperar la contraseña", sin cerrar la app. → Task 1 y Task 2.
3. La persona cierra el selector de cuentas de Google: se vuelve a la pantalla anterior sin mensaje de error. → Task 3 (`TokenGoogle.Cancelado`, prueba en el teléfono).
4. Recuperar estando en la espera de 30 s: tras la nueva contraseña se borran fallos y espera, y entra. → Task 2.
5. Falta la configuración (campos vacíos en `BuildConfig`): el botón de Google avisa "Google no está configurado" en vez de fallar. → Task 2.

---

### Task 1: Configuración y verificación con Supabase

**Files:**
- Modify: `gradle/libs.versions.toml`, `app/build.gradle.kts`
- Create: `app/src/main/java/com/empenos/app/red/SupabaseAuth.kt`
- Test: `app/src/test/java/com/empenos/app/red/SupabaseAuthTest.kt`

**Interfaces:**
- Produces:
  - `sealed interface ResultadoGoogle { data class Verificada(val id: String, val correo: String); data object SinInternet; data class Rechazada(val motivo: String) }`
  - `fun interface VerificadorGoogle { suspend fun verificar(idToken: String, nonce: String): ResultadoGoogle }`
  - `class SupabaseAuth(url: String, clave: String, tiempoLimiteMs: Int = 10_000) : VerificadorGoogle`
  - Funciones internas probables: `fun cuerpoIdToken(idToken: String, nonce: String): String` y `fun leerRespuesta(codigo: Int, cuerpo: String): ResultadoGoogle`
  - `BuildConfig.SUPABASE_URL`, `BuildConfig.SUPABASE_CLAVE`, `BuildConfig.GOOGLE_WEB_CLIENT_ID` (texto; vacío si falta en `local.properties`).

- [ ] **Step 1: Pruebas que fallan** en `SupabaseAuthTest`:
  - `el cuerpo lleva provider google, el token y el nonce` → `cuerpoIdToken("abc", "n1")` contiene `"provider":"google"`, `"id_token":"abc"`, `"nonce":"n1"`; comillas y `\` del token van escapadas.
  - `200 con usuario da Verificada` → `leerRespuesta(200, """{"access_token":"x","user":{"id":"u-1","aud":"authenticated","email":"ana@gmail.com"}}""")` == `Verificada("u-1", "ana@gmail.com")`.
  - `400 da Rechazada con el mensaje de Supabase` → `leerRespuesta(400, """{"error_code":"bad_jwt","msg":"Bad ID token"}""")` es `Rechazada` y su motivo contiene `Bad ID token`.
  - `200 sin user da Rechazada` (no `Verificada` con id vacío).
- [ ] **Step 2:** Correr `probar.ps1 "*SupabaseAuthTest*"` → falla por referencias sin resolver.
- [ ] **Step 3:** Implementar `SupabaseAuth`: `POST {url}/auth/v1/token?grant_type=id_token`, cabeceras `apikey: <clave>` y `Content-Type: application/json`; `IOException` (incluye `SocketTimeoutException`) → `SinInternet`. Leer `user.id` y `user.email` con expresiones regulares, como `ClienteImei` (no hay `org.json` en pruebas de JVM). `url` sin `/` final.
- [ ] **Step 4:** En `app/build.gradle.kts` leer `local.properties` (`java.util.Properties`) y crear los tres `buildConfigField` en `defaultConfig` (vacíos si faltan). Agregar las tres librerías de credenciales al catálogo y a `dependencies`.
- [ ] **Step 5:** Correr `probar.ps1` → todas pasan (145 + nuevas); `gradlew assembleDebug` → BUILD SUCCESSFUL.
- [ ] **Step 6: Commit** `feat: verificar la cuenta de Google con Supabase` (solo los archivos de esta tarea).

### Task 2: Vincular y recuperar (lógica)

**Files:**
- Modify: `app/src/main/java/com/empenos/app/seguridad/CuentaLocal.kt`
- Create: `app/src/main/java/com/empenos/app/seguridad/Recuperacion.kt`
- Test: `app/src/test/java/com/empenos/app/seguridad/CuentaLocalTest.kt`, `app/src/test/java/com/empenos/app/seguridad/RecuperacionTest.kt`

**Interfaces:**
- Consumes: `VerificadorGoogle`, `ResultadoGoogle` (Task 1).
- Produces:
  - En `CuentaLocal`: `fun vincularGoogle(id: String, correo: String)`, `fun googleId(): String?`, `fun correoGoogle(): String?`, `var vinculoOfrecido: Boolean`, `fun cambiarClave(nueva: CharArray, repetir: CharArray): ResultadoCrear` (mismas reglas que `crear`: mínimo 6 y que coincidan; limpia los arreglos; borra `FALLOS` y `BLOQUEADO_HASTA`; nueva sal; error si no existe el usuario).
  - `fun ocultarCorreo(correo: String): String`
  - `sealed interface ResultadoVincular { data class Vinculada(val correo: String); data object SinInternet; data class Error(val motivo: String) }`
  - `sealed interface ResultadoRecuperar { data object Permitida; data class OtraCuenta(val vinculada: String); data object SinVincular; data object SinInternet; data class Error(val motivo: String) }`
  - `class Recuperacion(cuenta: CuentaLocal, verificador: VerificadorGoogle?)` con `suspend fun vincular(idToken: String, nonce: String): ResultadoVincular` y `suspend fun recuperar(idToken: String, nonce: String): ResultadoRecuperar`. `verificador == null` (sin configuración) → `Error("Google no está configurado en esta app")`.

- [ ] **Step 1: Pruebas que fallan.**
  - `CuentaLocalTest`: `cambiar la clave deja entrar con la nueva y no con la vieja`; `cambiar la clave borra la espera por intentos` (5 fallos → `cambiarClave` → `entrar` con la nueva da `Adentro`); `cambiar la clave valida largo y que coincidan` (mismos mensajes que `crear`); `vincular guarda id y correo`.
  - `RecuperacionTest` (verificador falso):
    - `vincular guarda la cuenta y devuelve el correo`.
    - `recuperar con la misma cuenta da Permitida`.
    - `recuperar con otra cuenta da OtraCuenta con el correo oculto y no cambia nada` → `OtraCuenta("a•••na@gmail.com")` para `adriana@gmail.com` vinculada; `googleId()` sigue igual.
    - `recuperar sin cuenta vinculada da SinVincular` (no llama al verificador).
    - `sin internet da SinInternet` (en vincular y en recuperar).
    - `Supabase rechaza el token da Error con el motivo`.
    - `sin configuracion da Error Google no está configurado`.
    - `ocultarCorreo`: `"tecnoventas318@gmail.com"` → `"t•••18@gmail.com"`; correos con 1–3 letras antes de la `@` no muestran más de la primera letra (`"ab@x.co"` → `"a•••@x.co"`).
- [ ] **Step 2:** Correr `probar.ps1 "*seguridad*"` → falla por referencias sin resolver.
- [ ] **Step 3:** Implementar en `CuentaLocal` y `Recuperacion.kt`. Claves nuevas de preferencias: `googleId`, `googleCorreo`, `vinculoOfrecido`.
- [ ] **Step 4:** Correr `probar.ps1` → todas pasan.
- [ ] **Step 5: Commit** `feat: vincular la cuenta de Google y cambiar la clave al recuperar`.

### Task 3: Pantallas y flujo

**Files:**
- Create: `app/src/main/java/com/empenos/app/seguridad/LoginGoogle.kt`
- Modify: `app/src/main/java/com/empenos/app/ui/acceso/AccesoScreen.kt`, `app/src/main/java/com/empenos/app/MainActivity.kt`

**Interfaces:**
- Consumes: `Recuperacion`, `ResultadoVincular`, `ResultadoRecuperar`, `CuentaLocal.vinculoOfrecido`, `CuentaLocal.cambiarClave` (Task 2); `BuildConfig.*` (Task 1).
- Produces:
  - `sealed interface TokenGoogle { data class Listo(val idToken: String, val nonce: String); data object Cancelado; data class Fallo(val motivo: String) }`
  - `suspend fun pedirTokenGoogle(actividad: Activity, webClientId: String): TokenGoogle` — Credential Manager con `GetSignInWithGoogleOption` (siempre muestra el selector de cuentas), nonce = UUID aleatorio, se envía a Google su SHA-256 en hexadecimal y a Supabase el nonce sin cifrar. `GetCredentialCancellationException` → `Cancelado`; `NoCredentialException` → `Fallo("No hay cuentas de Google en este teléfono")`.
  - `VincularGoogleScreen(correoVinculado: String?, cargando, mensaje, alVincular, alSaltar)`, `NuevaClaveScreen(alGuardar: (CharArray, CharArray) -> ResultadoCrear, alCancelar)`, y en `EntrarScreen` un parámetro `alOlvidar: () -> Unit` con el botón de texto "¿Olvidaste tu contraseña?".

- [ ] **Step 1:** `LoginGoogle.kt` como arriba.
- [ ] **Step 2:** Pantallas en `AccesoScreen.kt`, con `PantallaAcceso` y `CampoClave` que ya existen:
  - Vincular: título "Vincula tu cuenta de Google", texto "Si olvidas la contraseña, la recuperas con esta cuenta. Tus datos no salen del teléfono.", botón naranja "Vincular con Google", botón de texto "Ahora no". Al tocar "Ahora no" se muestra un diálogo de aviso: "Sin esto no hay forma de recuperar la contraseña", con "Saltar" y "Volver".
  - Nueva contraseña: título "Nueva contraseña", dos campos, botón naranja "Guardar y entrar".
  - En `CrearUsuarioScreen`, cambiar la nota "Anótala en un lugar seguro: por ahora no hay forma de recuperarla." por "Después podrás vincular tu cuenta de Google para recuperarla.".
- [ ] **Step 3:** Flujo en `Acceso` (`MainActivity`):
  - Después de `entroConClave()`: si `googleId() == null && !vinculoOfrecido` → mostrar Vincular antes de abrir la app (y antes de la oferta de huella). "Vincular" o "Saltar" ponen `vinculoOfrecido = true`.
  - En Entrar, "¿Olvidaste tu contraseña?" → si `googleId() == null`, diálogo: "No vinculaste una cuenta de Google, así que no hay forma de recuperarla sin borrar los datos de la app." con "Entendido". Si hay cuenta: `pedirTokenGoogle` → `recuperar` → `Permitida` abre Nueva contraseña (al guardar: `estado.entro()`), `OtraCuenta(c)` → "Esta cuenta de Google no es la vinculada ($c)", `SinInternet` → "Necesitas internet para recuperar la contraseña", `Cancelado` → nada.
  - La llamada de red va en una corrutina; mientras tanto el botón muestra "Revisando…".
- [ ] **Step 4:** `probar.ps1` → todas pasan; `gradlew installDebug` → instalada.
- [ ] **Step 5: Paso manual del usuario (antes de probar):** en Google Auth Platform → Público, **publicar la app** (los permisos básicos de correo no piden revisión) o agregar su correo como usuario de prueba. Sin eso, Google rechaza las cuentas que no estén en la lista.
- [ ] **Step 6: Prueba en el teléfono** (el usuario entra con su contraseña; nunca la escribe el asistente):
  - Aparece "Vincula tu cuenta de Google" una vez; vincular con su cuenta muestra el correo.
  - Bloquear → "¿Olvidaste tu contraseña?" → misma cuenta → Nueva contraseña → entra. Los empeños siguen ahí.
  - Repetir con otra cuenta (si tiene) → mensaje de cuenta no vinculada.
  - Modo avión → mensaje de internet.
  - Cerrar el selector de Google → vuelve sin error.
- [ ] **Step 7: Commit** `feat: recuperar la contraseña con la cuenta de Google`.

## Final

- Revisión de toda la rama con un revisor nuevo (modelo más capaz) contra este plan y la Parte 2 del diseño, con el Review Focus de arriba.
- Commit y push solo cuando el usuario lo pida.

## Decisiones después de probar

- Riesgo aceptado: quien tenga el teléfono desbloqueado y con la cuenta de Google vinculada puede recuperar la contraseña de la app. No se pide el PIN del teléfono antes de recuperar (decisión del dueño).
- Vincular o cambiar la cuenta de Google desde el menú (tres puntos) pide la contraseña actual.
- "Ahora no" en la oferta de vincular ya no deja sin salida: se puede vincular después desde el menú.
- Se usa `GetGoogleIdOption` (hoja de cuentas). En un TECNO CAMON 40 Pro los servicios de Google dieron "[16] Account reauth failed" y "NetworkError"; en un Xiaomi funcionó todo.
- En Supabase, el proveedor Google va activado solo con el client ID web; el client secret no hace falta para esta forma de entrar.
