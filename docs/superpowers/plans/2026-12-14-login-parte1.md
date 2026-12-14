# Login parte 1 (usuario, contraseña y huella) — plan de trabajo

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** La app pide usuario y contraseña (o huella) al abrir y tras 5 minutos en segundo plano, sin necesitar internet.

**Architecture:** Lógica pura y probada en `seguridad/` (contraseña PBKDF2, cuenta con intentos, regla de bloqueo por tiempo) sobre una interfaz de preferencias que en el teléfono es SharedPreferences. La huella usa `androidx.biometric` con una llave del Keystore ligada a la huella. Las pantallas de acceso viven en `ui/acceso/` y `MainActivity` decide si muestra el acceso o la app.

**Tech Stack:** Kotlin 2.2, Compose Material3 (BOM 2026.09.00), androidx.biometric 1.4.0, androidx.fragment 1.9.1, JUnit 4 + Robolectric 4.16.

**Spec:** `docs/superpowers/specs/2026-12-14-login-y-respaldo-design.md` (solo la Parte 1).

## Global Constraints

- Un solo usuario, sin roles. Sin internet.
- Contraseña: mínimo 6 caracteres; PBKDF2-HMAC-SHA256, 210.000 iteraciones, sal aleatoria de 16 bytes, hash de 256 bits. Nunca se guarda la contraseña.
- 5 intentos fallidos seguidos → esperar 30 segundos; la espera se guarda y sobrevive a cerrar la app.
- Se bloquea al abrir la app y al volver tras más de 5 minutos en segundo plano; ícono de candado en la barra superior bloquea al instante.
- Huella: `BIOMETRIC_STRONG`, llave del Keystore que se invalida si cambian las huellas; si se invalida, se apaga la huella y se pide contraseña. Si el teléfono no tiene huellas, no se ofrece.
- Manual de marca: un solo botón naranja por pantalla, texto 14 sp mínimo, zonas táctiles de 48 dp, íconos de línea, nada de emojis.
- Textos en español sencillo. Sin mencionar Claude ni IA en código, comentarios ni commits.
- **Commits:** no ejecutar `git commit`; al final de cada tarea se le da al usuario el comando con la lista explícita de archivos (nunca `git add -A`, nunca `app-web/`).

## Review Focus

1. Usuario escrito con otra mayúscula o con espacios ("Juan " vs "juan") → debe entrar (Task 2).
2. Cerrar la app durante la espera de 30 s → al abrir sigue la espera (Task 2).
3. Reloj del teléfono atrasado después de bloquearse (la espera guardada queda a horas en el futuro) → no debe quedar bloqueado más de 30 s (Task 2).
4. Girar el teléfono o volver de la cámara/escáner con la app abierta → no debe pedir la contraseña de nuevo ni perder lo escrito (Task 5).
5. Contraseña con tildes o ñ ("contraseña1") → crea y entra igual (Task 1).

---

### Task 1: Contraseña cifrada (PBKDF2)

**Files:**
- Create: `app/src/main/java/com/empenos/app/seguridad/Contrasena.kt`
- Test: `app/src/test/java/com/empenos/app/seguridad/ContrasenaTest.kt`

**Interfaces:**
- Produces: `object Contrasena { const val ITERACIONES = 210_000; fun crearSal(): ByteArray; fun hash(clave: CharArray, sal: ByteArray, iteraciones: Int = ITERACIONES): ByteArray; fun coincide(clave: CharArray, sal: ByteArray, iteraciones: Int, esperado: ByteArray): Boolean }`

- [ ] **Step 1: Write the failing tests** en `ContrasenaTest`:
  - `la misma clave y sal dan el mismo hash`: `hash("secreta1".toCharArray(), sal, 1000)` dos veces → `contentEquals` true; tamaño 32 bytes.
  - `otra sal da otro hash`.
  - `coincide acepta la clave correcta y rechaza otra`: `coincide("secreta1"…)` true, `coincide("secreta2"…)` false.
  - `acepta tildes y eñe`: hash de `"contraseña1"` coincide consigo y no con `"contrasena1"`.
  - `la sal es de 16 bytes y cambia cada vez`.
  - `usa 210000 iteraciones por defecto`: `assertEquals(210_000, Contrasena.ITERACIONES)`.
- [ ] **Step 2:** `.\gradlew.bat testDebugUnitTest --tests "com.empenos.app.seguridad.ContrasenaTest"` → FAIL (no existe `Contrasena`).
- [ ] **Step 3:** Implementar con `SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")`, `PBEKeySpec(clave, sal, iteraciones, 256)` (limpiar el spec con `clearPassword()`), `SecureRandom` para la sal y `MessageDigest.isEqual` para comparar.
- [ ] **Step 4:** Repetir el comando → PASS.
- [ ] **Step 5:** Dar al usuario: `git add app/src/main/java/com/empenos/app/seguridad/Contrasena.kt app/src/test/java/com/empenos/app/seguridad/ContrasenaTest.kt` y `git commit -m "feat: contrasena cifrada con PBKDF2"`.

### Task 2: Cuenta local con intentos y regla de bloqueo

**Files:**
- Create: `app/src/main/java/com/empenos/app/seguridad/CuentaLocal.kt`
- Create: `app/src/main/java/com/empenos/app/seguridad/Preferencias.kt`
- Test: `app/src/test/java/com/empenos/app/seguridad/CuentaLocalTest.kt`

**Interfaces:**
- Consumes: `Contrasena` (Task 1).
- Produces:
  - `interface Preferencias { fun texto(clave: String): String?; fun numero(clave: String): Long?; fun ponerTexto(clave: String, valor: String?); fun ponerNumero(clave: String, valor: Long?) }`
  - `class PreferenciasAndroid(contexto: Context) : Preferencias` (SharedPreferences `"cuenta"`; bytes en Base64).
  - `sealed interface ResultadoCrear { data object Lista : ResultadoCrear; data class Error(val motivo: String) : ResultadoCrear }`
  - `sealed interface ResultadoEntrada { data object Adentro : ResultadoEntrada; data object Incorrecto : ResultadoEntrada; data class Espera(val segundos: Long) : ResultadoEntrada }`
  - `class CuentaLocal(prefs: Preferencias, reloj: () -> Long = System::currentTimeMillis, iteraciones: Int = Contrasena.ITERACIONES)` con `fun existe(): Boolean`, `fun usuario(): String?`, `fun crear(usuario: String, clave: CharArray, repetir: CharArray): ResultadoCrear`, `fun entrar(usuario: String, clave: CharArray): ResultadoEntrada`, `var huellaActiva: Boolean`, `var huellaOfrecida: Boolean`.
  - `fun debeBloquear(salioEn: Long?, ahora: Long, limiteMs: Long = 5 * 60_000L): Boolean` (función suelta en `CuentaLocal.kt`): `salioEn == null` → false; true si `ahora - salioEn > limiteMs`.
- Textos de error de `crear`: `"Escribe un usuario"`, `"La contraseña debe tener al menos 6 caracteres"`, `"Las contraseñas no coinciden"`. Mensaje de `Incorrecto` en pantalla: `"Usuario o contraseña incorrectos"`.

- [ ] **Step 1: Write the failing tests** en `CuentaLocalTest` (con un `Preferencias` en memoria hecho con `HashMap`, `iteraciones = 1000` y un reloj falso `var ahora = 1_000_000L`):
  - `sin cuenta no existe y despues de crear si` y `usuario()` devuelve el usuario sin espacios.
  - `crear rechaza usuario vacio, clave corta y claves distintas` (los tres mensajes exactos).
  - `entra con el usuario sin importar mayusculas ni espacios`: crea `"Juan"`, `entrar(" juan ", …)` → `Adentro`.
  - `clave mala da Incorrecto`.
  - `al quinto fallo hay que esperar 30 segundos`: 4 fallos → `Incorrecto`; el 5.º → `Incorrecto`; el 6.º (incluso con la clave buena) → `Espera(30)`; `ahora += 30_000` → la buena da `Adentro`.
  - `la espera sigue si se crea otra CuentaLocal con las mismas preferencias` (simula cerrar la app) → `Espera`.
  - `si el reloj se atrasa la espera no pasa de 30 segundos`: bloquear, luego `ahora -= 3_600_000` → `Espera(s)` con `s <= 30`.
  - `entrar bien reinicia los fallos`: 4 fallos, 1 bueno, 4 fallos más → `Incorrecto`, no `Espera`.
  - `no guarda la clave en texto`: ningún valor de las preferencias contiene `"secreta1"`.
  - `huellaActiva y huellaOfrecida se guardan`.
  - `debeBloquear`: `(null, x)` false; `(0, 300_000)` false; `(0, 300_001)` true.
- [ ] **Step 2:** `.\gradlew.bat testDebugUnitTest --tests "com.empenos.app.seguridad.CuentaLocalTest"` → FAIL.
- [ ] **Step 3:** Implementar. Claves de preferencias: `usuario`, `sal`, `hash`, `iteraciones`, `fallos`, `bloqueadoHasta`, `huella` ("1"/null), `huellaOfrecida`. El usuario se compara con `trim().lowercase()`. Si `bloqueadoHasta - ahora > 30_000` se trata como `ahora + 30_000` (reloj atrasado). Limpiar los `CharArray` con `fill('\u0000')` al terminar.
- [ ] **Step 4:** Repetir el comando → PASS.
- [ ] **Step 5:** Dar al usuario el `git add` de los tres archivos y `git commit -m "feat: cuenta local con intentos y espera"`.

### Task 3: Llave de la huella y dependencias

**Files:**
- Modify: `gradle/libs.versions.toml` (versiones `biometric = "1.4.0"`, `fragment = "1.9.1"`; librerías `androidx-biometric` = `androidx.biometric:biometric`, `androidx-fragment-ktx` = `androidx.fragment:fragment-ktx`)
- Modify: `app/build.gradle.kts` (dos `implementation`)
- Modify: `app/src/main/AndroidManifest.xml` (`<uses-permission android:name="android.permission.USE_BIOMETRIC" />`)
- Create: `app/src/main/java/com/empenos/app/seguridad/LlaveHuella.kt`
- Create: `app/src/main/java/com/empenos/app/seguridad/Huella.kt`

**Interfaces:**
- Produces:
  - `object LlaveHuella { const val ALIAS = "empenos_huella"; fun cifrador(): Cipher?; fun borrar() }` — crea si falta una llave AES-256 GCM con `setUserAuthenticationRequired(true)`, `setInvalidatedByBiometricEnrollment(true)` y en API 30+ `setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)`. `cifrador()` devuelve un `Cipher` en `ENCRYPT_MODE`, o `null` si la llave quedó invalidada (`KeyPermanentlyInvalidatedException`: la borra).
  - `fun puedeUsarHuella(contexto: Context): Boolean` — `BiometricManager.from(contexto).canAuthenticate(BIOMETRIC_STRONG) == BIOMETRIC_SUCCESS`.
  - `fun pedirHuella(actividad: FragmentActivity, alEntrar: () -> Unit, alFallar: (motivo: String) -> Unit, alInvalidarse: () -> Unit)` — si `cifrador()` es null llama `alInvalidarse`; si no, muestra `BiometricPrompt` (título `"Entrar a EmpeñosApp"`, botón negativo `"Usar contraseña"`) con `CryptoObject(cifrador)`; en el éxito hace `doFinal(byteArrayOf(1))` y llama `alEntrar`. Cancelar o "Usar contraseña" no es error: no muestra nada.

- [ ] **Step 1:** Agregar versiones, librerías, `implementation(libs.androidx.biometric)`, `implementation(libs.androidx.fragment.ktx)` y el permiso.
- [ ] **Step 2:** Implementar `LlaveHuella.kt` y `Huella.kt` como dicen las interfaces (no tienen prueba en JVM: el Keystore y la huella se prueban en el teléfono en la Task 5).
- [ ] **Step 3:** `.\gradlew.bat testDebugUnitTest assembleDebug` → BUILD SUCCESSFUL y las pruebas de antes siguen pasando.
- [ ] **Step 4:** Dar al usuario el `git add` de los cinco archivos y `git commit -m "feat: llave de huella en el Keystore"`.

### Task 4: Pantallas de acceso

**Files:**
- Create: `app/src/main/java/com/empenos/app/ui/acceso/AccesoScreen.kt`
- Modify: `app/src/main/java/com/empenos/app/ui/tema/Iconos.kt` (agregar `Candado`, `Huella`, `Ojo`, `OjoTachado` como íconos de línea 24×24, trazo 2)

**Interfaces:**
- Consumes: `Campo`, `BotonPrincipal`, `Tarjeta`, `LogoBlanco` (ui/tema), `ResultadoCrear`/`ResultadoEntrada` (Task 2).
- Produces:
  - `@Composable fun CrearUsuarioScreen(alCrear: (usuario: String, clave: CharArray, repetir: CharArray) -> ResultadoCrear, cargando: Boolean)`
  - `@Composable fun EntrarScreen(usuarioGuardado: String, alEntrar: (usuario: String, clave: CharArray) -> ResultadoEntrada, huellaDisponible: Boolean, alPedirHuella: () -> Unit, mensaje: String?)` — `mensaje` es un aviso que viene de afuera (por ejemplo `"Tus huellas cambiaron. Entra con tu contraseña"`).
  - `@Composable fun OfrecerHuellaDialogo(alActivar: () -> Unit, alNoAhora: () -> Unit)` — título `"¿Activar la huella?"`, texto `"Entra más rápido con tu huella. La contraseña sigue sirviendo."`, botones `"Activar"` y `"Ahora no"`.

Diseño (las dos pantallas): franja azul (`Marca.Azul`) arriba con `LogoBlanco(alto = 40.dp)` y debajo, en una `Tarjeta`, el título (`"Crea tu usuario"` / `"Entrar"`), un texto corto (`"Solo tú vas a poder abrir la app."` / `"Escribe tu usuario y contraseña."`), los campos y el `BotonPrincipal` (`"Crear y entrar"` / `"Entrar"`). La contraseña usa `PasswordVisualTransformation` con `iconoFinal` = ojo para verla (`contentDescription` `"Mostrar contraseña"` / `"Ocultar contraseña"`) y teclado `KeyboardType.Password`. En `EntrarScreen` el usuario viene lleno con `usuarioGuardado`; debajo del botón naranja, `TextButton` con el ícono `Huella` y `"Entrar con huella"` solo si `huellaDisponible`. Errores con el `error` del `Campo`: `Incorrecto` → `"Usuario o contraseña incorrectos"`, `Espera(s)` → `"Demasiados intentos. Espera $s segundos"`. El PBKDF2 tarda: llamar `alEntrar`/`alCrear` en `Dispatchers.Default` y mostrar `cargando` en el botón. Al tocar "Entrar" o la acción del teclado se borra la contraseña escrita si fue incorrecta.

- [ ] **Step 1:** Agregar los cuatro íconos a `Iconos.kt`.
- [ ] **Step 2:** Implementar las tres funciones de `AccesoScreen.kt`.
- [ ] **Step 3:** `.\gradlew.bat testDebugUnitTest assembleDebug` → BUILD SUCCESSFUL.
- [ ] **Step 4:** Dar al usuario el `git add` de los dos archivos y `git commit -m "feat: pantallas para crear usuario y entrar"`.

### Task 5: Puerta de acceso en la app

**Files:**
- Modify: `app/src/main/java/com/empenos/app/MainActivity.kt`
- Create: `app/src/main/java/com/empenos/app/ui/acceso/EstadoAcceso.kt`
- Test: `app/src/test/java/com/empenos/app/ui/acceso/EstadoAccesoTest.kt`

**Interfaces:**
- Consumes: todo lo anterior.
- Produces: `class EstadoAcceso(cuenta: CuentaLocal, reloj: () -> Long = System::currentTimeMillis)` con `var abierta: Boolean` (empieza en false), `fun alIrAlFondo()` (guarda `salioEn`), `fun alVolver()` (si `debeBloquear(salioEn, ahora)` → `abierta = false`; luego `salioEn = null`), `fun bloquear()`, `fun entro()`. Vive en un `ViewModel` (`AccesoViewModel : ViewModel()` que lo contiene) para sobrevivir a giros de pantalla.

- [ ] **Step 1: Write the failing tests** en `EstadoAccesoTest`:
  - `empieza bloqueada y entro la abre`.
  - `volver antes de 5 minutos no bloquea`: `entro()`, `alIrAlFondo()`, `ahora += 299_000`, `alVolver()` → `abierta` true.
  - `volver despues de 5 minutos bloquea`: `ahora += 300_001` → false.
  - `bloquear la cierra al instante`.
  - `volver sin haber salido no bloquea` (por ejemplo al volver de la cámara sin pasar por el fondo).
- [ ] **Step 2:** `.\gradlew.bat testDebugUnitTest --tests "com.empenos.app.ui.acceso.EstadoAccesoTest"` → FAIL.
- [ ] **Step 3:** Implementar `EstadoAcceso` y `AccesoViewModel`.
- [ ] **Step 4:** Repetir el comando → PASS.
- [ ] **Step 5:** En `MainActivity`:
  - `class MainActivity : FragmentActivity()` (de `androidx.fragment.app`).
  - `CuentaLocal(PreferenciasAndroid(applicationContext))` por `lazy`; `AccesoViewModel` con `viewModel()`.
  - `onStop` → `alIrAlFondo()` solo si `!isChangingConfigurations`; `onStart` → `alVolver()`.
  - En `setContent`: si `!cuenta.existe()` → `CrearUsuarioScreen`; si no está `abierta` → `EntrarScreen`; si está abierta → `Aplicacion(...)`. `Aplicacion` se mantiene compuesta debajo con su `rememberSaveable`; la pantalla de acceso se pinta encima (así lo escrito en el formulario no se pierde al bloquear). Mientras está bloqueada, `Aplicacion` va con `Modifier.alpha(0f).clearAndSetSemantics {}` para que no se vea ni la lea el lector de pantalla.
  - Al entrar con contraseña por primera vez, si `puedeUsarHuella()` y `!huellaOfrecida` → `OfrecerHuellaDialogo`; marcar `huellaOfrecida = true` sea cual sea la respuesta; `Activar` pide la huella una vez y solo si sale bien pone `huellaActiva = true`.
  - `EntrarScreen` con `huellaDisponible = huellaActiva && puedeUsarHuella()`; si `huellaActiva` al mostrarse, pedir la huella sola una vez. `alInvalidarse` → `huellaActiva = false` y `mensaje = "Tus huellas cambiaron. Entra con tu contraseña"`.
  - `BarraSuperior` recibe `alBloquear: () -> Unit` y muestra a la derecha un `IconButton` (48 dp) con `Iconos.Candado` en blanco, `contentDescription = "Bloquear la app"`.
  - Con la pantalla de acceso visible, atrás cierra la app (no navega por las pestañas de abajo).
- [ ] **Step 6:** `.\gradlew.bat testDebugUnitTest installDebug` → todas las pruebas pasan e instala.
- [ ] **Step 7: Verificar en el teléfono** (capturas con `cap.ps1`): la primera vez sale "Crea tu usuario"; crear usuario → ofrece la huella → activarla; cerrar y abrir → pide la huella sola; "Usar contraseña" → entra con contraseña; usuario con otra mayúscula entra; 5 claves malas → mensaje de espera; candado bloquea y al entrar el formulario conserva lo escrito; girar el teléfono no pide entrar de nuevo; escanear un IMEI con la cámara no pide entrar de nuevo.
- [ ] **Step 8:** Dar al usuario el `git add` de los tres archivos (y `docs/superpowers/plans/2026-12-14-login-parte1.md`) y `git commit -m "feat: pedir usuario y contrasena o huella para abrir la app"`.
