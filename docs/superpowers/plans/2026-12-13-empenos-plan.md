# Empeños App Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** App Android nativa para registrar empeños de celulares, motos y bicicletas, con consulta de IMEI, patrón cifrado, tiquetes PDF y alertas de vencimiento, que funcione sin internet.

**Architecture:** App Kotlin + Jetpack Compose con base local Room (offline). La consulta de IMEI pasa por un servidor propio que guarda la clave del proveedor; si no hay servidor, la app usa el registro manual con IMEI Colombia. Dominio separado de UI para poder probar reglas (IMEI, vencimientos, patrón) sin emulador.

**Tech Stack:** Kotlin, Jetpack Compose, Room, CameraX, ML Kit (códigos de barras y texto), Android Keystore, iText o PdfDocument de Android para PDF, JUnit 5 y Robolectric para pruebas, Retrofit para el cliente del servidor.

**Spec:** `docs/superpowers/specs/2026-12-13-empenos-design.md`

## Global Constraints

- Android 10 (API 29) como mínimo de instalación; el IMEI nunca se lee desde la app, solo se escanea o se escribe.
- Ningún secreto del proveedor de consultas dentro del APK.
- El patrón de desbloqueo solo se guarda cifrado con Android Keystore.
- Los datos personales (cédula, fotos, patrones) no salen del dispositivo, salvo el IMEI enviado al servidor.
- El nombre de la app, paquete y marca quedan como constantes en un único archivo para cambiarlos después: `AppConfig.kt`.

## Review Focus

- IMEI de 14 dígitos o con letras pegadas desde el portapapeles → la app rechaza con mensaje claro, sin consultar.
- Empeño con fecha de vencimiento anterior a la de inicio → la app no guarda y muestra el error.
- Patrón de desbloqueo dibujado con menos de 4 puntos → la app pide dibujarlo de nuevo.
- Sin internet al consultar IMEI → el registro se guarda como "consulta pendiente", no se bloquea.
- Cámara sin permiso concedido → la app ofrece escribir el IMEI a mano sin cerrarse.

Cada línea tiene su prueba en la tarea que la posee (ver tareas 2, 4, 5, 6 y 7).

---

### Task 1: Proyecto base y configuración

**Files:**
- Create: `app/build.gradle.kts`, `settings.gradle.kts`, `build.gradle.kts`
- Create: `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/java/com/empenos/app/AppConfig.kt`
- Create: `app/src/main/java/com/empenos/app/MainActivity.kt`
- Test: `app/src/test/java/com/empenos/app/AppConfigTest.kt`

**Interfaces:**
- Consumes: nada.
- Produces: `object AppConfig { const val APP_NAME: String; const val PACKAGE: String; const val SERVER_BASE_URL: String }`

- [ ] **Step 1: Crear el repositorio y el proyecto de Android Studio con Compose y minSdk 29**

Run: `git init && git add -A && git commit -m "chore: proyecto base Android Compose"`
Expected: commit creado.

- [ ] **Step 2: Escribir la prueba de configuración**

```kotlin
class AppConfigTest {
    @Test fun `el nombre de trabajo está definido`() {
        assertEquals("Empeños", AppConfig.APP_NAME)
    }
}
```

- [ ] **Step 3: Ejecutar la prueba y verificar que falla**

Run: `./gradlew testDebugUnitTest --tests "*AppConfigTest*"`
Expected: FAIL, `AppConfig` no existe.

- [ ] **Step 4: Crear `AppConfig` con las constantes**

- [ ] **Step 5: Ejecutar la prueba y verificar que pasa**

Run: `./gradlew testDebugUnitTest --tests "*AppConfigTest*"`
Expected: PASS

- [ ] **Step 6: Commit**

Run: `git add -A && git commit -m "feat: AppConfig con nombre de trabajo"`

---

### Task 2: Validación de IMEI (formato y Luhn)

**Files:**
- Create: `app/src/main/java/com/empenos/app/domain/Imei.kt`
- Test: `app/src/test/java/com/empenos/app/domain/ImeiTest.kt`

**Interfaces:**
- Consumes: nada.
- Produces: `object Imei { fun validar(texto: String): ResultadoImei; fun esLuhnValido(imei: String): Boolean }` y `sealed interface ResultadoImei { data class Valido(val imei: String); data class Invalido(val motivo: String) }`

- [ ] **Step 1: Escribir las pruebas de formato y Luhn**

```kotlin
class ImeiTest {
    @Test fun `IMEI válido con Luhn correcto`() {
        assertTrue(Imei.validar("490154203237518") is ResultadoImei.Valido)
    }
    @Test fun `rechaza 14 dígitos`() {
        assertTrue(Imei.validar("49015420323751") is ResultadoImei.Invalido)
    }
    @Test fun `rechaza letras y espacios`() {
        assertTrue(Imei.validar("49015420 3237518") is ResultadoImei.Invalido)
    }
    @Test fun `rechaza dígito de control incorrecto`() {
        assertTrue(Imei.validar("490154203237519") is ResultadoImei.Invalido)
    }
}
```

- [ ] **Step 2: Ejecutar y verificar fallo**

Run: `./gradlew testDebugUnitTest --tests "*ImeiTest*"`
Expected: FAIL, `Imei` no existe.

- [ ] **Step 3: Implementar `Imei.validar` y `esLuhnValido`**

Quitar espacios y guiones antes de validar. Longitud exacta de 15 dígitos y algoritmo de Luhn sobre los 15.

- [ ] **Step 4: Ejecutar y verificar que pasa**

Run: `./gradlew testDebugUnitTest --tests "*ImeiTest*"`
Expected: PASS

- [ ] **Step 5: Commit**

Run: `git add -A && git commit -m "feat: validación de IMEI con Luhn"`

---

### Task 3: Modelo de datos local (Room)

**Files:**
- Create: `app/src/main/java/com/empenos/app/data/db/EmpenosDatabase.kt`
- Create: `app/src/main/java/com/empenos/app/data/db/Entidades.kt`
- Create: `app/src/main/java/com/empenos/app/data/db/Daos.kt`
- Test: `app/src/androidTest/java/com/empenos/app/data/db/EmpenosDaoTest.kt`

**Interfaces:**
- Consumes: `ResultadoImei` de la tarea 2 (solo el IMEI validado).
- Produces: entidades `ArticuloEntidad`, `ClienteEntidad`, `EmpenoEntidad`, `ConsultaImeiEntidad`, `TiqueteEntidad`; DAOs `ArticuloDao`, `EmpenoDao`, `ConsultaDao`. `ArticuloEntidad` incluye `imei: String?`, `metodoImei: String` (ESCANEADO, MANUAL o PANTALLA), `tipo: String` (CELULAR, MOTO, BICICLETA), `tipoBloqueo: String` (NINGUNO, PATRON, PIN, CONTRASENA), `patronCifrado: ByteArray?`, `patronIv: ByteArray?`.

- [ ] **Step 1: Escribir la prueba de inserción y consulta por IMEI**

```kotlin
@Test fun `busca un artículo por IMEI`() = runTest {
    dao.insertar(articulo(imei = "490154203237518"))
    assertEquals("490154203237518", dao.buscarPorImei("490154203237518")?.imei)
}
```

- [ ] **Step 2: Ejecutar y verificar fallo**

Run: `./gradlew connectedDebugAndroidTest --tests "*EmpenosDaoTest*"`
Expected: FAIL, entidades no existen.

- [ ] **Step 3: Definir entidades, DAOs y `EmpenosDatabase` con versión 1**

- [ ] **Step 4: Ejecutar y verificar que pasa**

Run: `./gradlew connectedDebugAndroidTest --tests "*EmpenosDaoTest*"`
Expected: PASS

- [ ] **Step 5: Commit**

Run: `git add -A && git commit -m "feat: modelo Room de artículos, empeños y consultas"`

---

### Task 4: Patrón de desbloqueo cifrado

**Files:**
- Create: `app/src/main/java/com/empenos/app/seguridad/AlmacenPatron.kt`
- Test: `app/src/androidTest/java/com/empenos/app/seguridad/AlmacenPatronTest.kt`

**Interfaces:**
- Consumes: nada.
- Produces: `class AlmacenPatron { fun guardar(puntos: List<Int>): Pair<ByteArray, ByteArray>; fun leer(cifrado: ByteArray, iv: ByteArray): List<Int> }`. Los puntos van de 0 a 8 (orden del patrón de Android).

- [ ] **Step 1: Escribir la prueba de ida y vuelta cifrada**

```kotlin
@Test fun `guarda y lee el patrón sin texto plano`() {
    val (cifrado, iv) = almacen.guardar(listOf(0, 1, 2, 5, 8))
    assertFalse(cifrado.contentEquals(byteArrayOf(0, 1, 2, 5, 8)))
    assertEquals(listOf(0, 1, 2, 5, 8), almacen.leer(cifrado, iv))
}
```

- [ ] **Step 2: Ejecutar y verificar fallo**

Run: `./gradlew connectedDebugAndroidTest --tests "*AlmacenPatronTest*"`
Expected: FAIL, clase no existe.

- [ ] **Step 3: Implementar con AES-GCM y clave en Android Keystore**

Clave con `KeyGenParameterSpec` y `setUserAuthenticationRequired(true)`. El IV se devuelve junto al texto cifrado.

- [ ] **Step 4: Ejecutar y verificar que pasa**

Run: `./gradlew connectedDebugAndroidTest --tests "*AlmacenPatronTest*"`
Expected: PASS

- [ ] **Step 5: Commit**

Run: `git add -A && git commit -m "feat: patrón cifrado con Android Keystore"`

---

### Task 5: Reglas de empeño y vencimientos

**Files:**
- Create: `app/src/main/java/com/empenos/app/domain/Empeno.kt`
- Test: `app/src/test/java/com/empenos/app/domain/EmpenoTest.kt`

**Interfaces:**
- Consumes: nada.
- Produces: `fun validarFechas(inicio: LocalDate, vencimiento: LocalDate): Resultado` y `fun estadoAlerta(vencimiento: LocalDate, hoy: LocalDate): Alerta` con `Alerta { NINGUNA, PROXIMO_VENCIMIENTO (7 días o menos), VENCIDO }`.

- [ ] **Step 1: Escribir pruebas de fechas y alertas**

```kotlin
@Test fun `rechaza vencimiento anterior al inicio`() {
    assertTrue(validarFechas(LocalDate.of(2026,12,13), LocalDate.of(2026,12,1)) is Resultado.Error)
}
@Test fun `alerta de próximo vencimiento a 7 días`() {
    assertEquals(Alerta.PROXIMO_VENCIMIENTO,
        estadoAlerta(LocalDate.of(2026,12,20), LocalDate.of(2026,12,13)))
}
```

- [ ] **Step 2: Ejecutar y verificar fallo**

Run: `./gradlew testDebugUnitTest --tests "*EmpenoTest*"`
Expected: FAIL.

- [ ] **Step 3: Implementar ambas funciones**

- [ ] **Step 4: Ejecutar y verificar que pasa**

Run: `./gradlew testDebugUnitTest --tests "*EmpenoTest*"`
Expected: PASS

- [ ] **Step 5: Commit**

Run: `git add -A && git commit -m "feat: reglas de fechas y alertas de empeño"`

---

### Task 6: Cliente de consulta de IMEI con respaldo offline

**Files:**
- Create: `app/src/main/java/com/empenos/app/red/ClienteImei.kt`
- Create: `app/src/main/java/com/empenos/app/red/EstadoImei.kt`
- Test: `app/src/test/java/com/empenos/app/red/ClienteImeiTest.kt`

**Interfaces:**
- Consumes: `Imei.validar` de la tarea 2.
- Produces: `sealed interface EstadoImei { Limpio; Robado; BloqueadoPorMora; Pendiente(val motivo: String) }` y `class ClienteImei(baseUrl: String) { suspend fun consultar(imei: String): EstadoImei }`. Sin conexión devuelve `Pendiente`.

- [ ] **Step 1: Escribir pruebas con servidor simulado**

```kotlin
@Test fun `sin conexión devuelve pendiente y no lanza error`() = runTest {
    val cliente = ClienteImei(baseUrl = "http://localhost:1")
    assertTrue(cliente.consultar("490154203237518") is EstadoImei.Pendiente)
}
```

Agregar una prueba por cada respuesta del servidor simulado: limpio, robado y mora.

- [ ] **Step 2: Ejecutar y verificar fallo**

Run: `./gradlew testDebugUnitTest --tests "*ClienteImeiTest*"`
Expected: FAIL.

- [ ] **Step 3: Implementar con Retrofit y manejo de errores de red**

No se envía ningún dato personal, solo el IMEI.

- [ ] **Step 4: Ejecutar y verificar que pasa**

Run: `./gradlew testDebugUnitTest --tests "*ClienteImeiTest*"`
Expected: PASS

- [ ] **Step 5: Commit**

Run: `git add -A && git commit -m "feat: cliente de consulta IMEI con pendiente offline"`

---

### Task 7: Pantalla de registro de artículo

**Files:**
- Create: `app/src/main/java/com/empenos/app/ui/registro/RegistroScreen.kt`
- Create: `app/src/main/java/com/empenos/app/ui/registro/RegistroViewModel.kt`
- Create: `app/src/main/java/com/empenos/app/ui/registro/EscanerImei.kt`
- Test: `app/src/test/java/com/empenos/app/ui/registro/RegistroViewModelTest.kt`

**Interfaces:**
- Consumes: `Imei.validar` (tarea 2), `ClienteImei` (tarea 6), `ArticuloDao` (tarea 3), `AlmacenPatron` (tarea 4), `validarFechas` (tarea 5).
- Produces: `RegistroViewModel.guardar(datos: DatosRegistro): Unit` y `DatosRegistro` con los campos del empeño.

- [ ] **Step 1: Escribir pruebas del ViewModel**

```kotlin
@Test fun `no guarda si el IMEI es inválido`() = runTest {
    vm.guardar(datos.copy(imei = "49015420323751"))
    assertNotNull(vm.error.value)
    verify(dao, never()).insertar(any())
}
@Test fun `marca consulta pendiente cuando no hay conexión`() = runTest {
    // cliente simulado devuelve Pendiente
    vm.guardar(datosValidos)
    assertEquals("PENDIENTE", dao.ultimo().estadoConsulta)
}
```

- [ ] **Step 2: Ejecutar y verificar fallo**

Run: `./gradlew testDebugUnitTest --tests "*RegistroViewModelTest*"`
Expected: FAIL.

- [ ] **Step 3: Implementar ViewModel, pantalla y escáner con CameraX y ML Kit**

Si el estado es Robado o BloqueadoPorMora, el guardado queda bloqueado hasta una confirmación explícita, que se registra en el historial.

- [ ] **Step 4: Ejecutar y verificar que pasa**

Run: `./gradlew testDebugUnitTest --tests "*RegistroViewModelTest*"`
Expected: PASS

- [ ] **Step 5: Commit**

Run: `git add -A && git commit -m "feat: registro de artículo con escaneo y consulta"`

---

### Task 8: Tiquete PDF

**Files:**
- Create: `app/src/main/java/com/empenos/app/pdf/GeneradorTiquete.kt`
- Test: `app/src/test/java/com/empenos/app/pdf/GeneradorTiqueteTest.kt`

**Interfaces:**
- Consumes: `EmpenoEntidad` y `ArticuloEntidad` (tarea 3).
- Produces: `class GeneradorTiquete { fun generar(empeno: EmpenoEntidad, articulo: ArticuloEntidad, salida: File): File }`. El PDF incluye número consecutivo, IMEI, monto, fechas y la cláusula de consentimiento del patrón.

- [ ] **Step 1: Escribir prueba de que el archivo existe y contiene el IMEI**

```kotlin
@Test fun `el tiquete contiene el número consecutivo y el IMEI`() {
    val pdf = generador.generar(empeno, articulo, tempFile)
    assertTrue(pdf.length() > 0)
    assertTrue(extraerTexto(pdf).contains("490154203237518"))
}
```

- [ ] **Step 2: Ejecutar y verificar fallo**

Run: `./gradlew testDebugUnitTest --tests "*GeneradorTiqueteTest*"`
Expected: FAIL.

- [ ] **Step 3: Implementar con `PdfDocument` de Android**

- [ ] **Step 4: Ejecutar y verificar que pasa**

Run: `./gradlew testDebugUnitTest --tests "*GeneradorTiqueteTest*"`
Expected: PASS

- [ ] **Step 5: Commit**

Run: `git add -A && git commit -m "feat: tiquete PDF del empeño"`

---

### Task 9: Lista de empeños y alertas

**Files:**
- Create: `app/src/main/java/com/empenos/app/ui/lista/ListaScreen.kt`
- Create: `app/src/main/java/com/empenos/app/ui/lista/ListaViewModel.kt`
- Test: `app/src/test/java/com/empenos/app/ui/lista/ListaViewModelTest.kt`

**Interfaces:**
- Consumes: `EmpenoDao` (tarea 3), `estadoAlerta` (tarea 5).
- Produces: `ListaViewModel.empenos: StateFlow<List<FilaEmpeno>>` con `FilaEmpeno(id, descripcion, alerta, vencimiento)`.

- [ ] **Step 1: Escribir prueba de orden y alertas en la lista**

```kotlin
@Test fun `muestra primero los vencidos`() = runTest {
    // empeños de prueba: uno vencido, uno vigente
    assertEquals(Alerta.VENCIDO, vm.empenos.value.first().alerta)
}
```

- [ ] **Step 2: Ejecutar y verificar fallo**

Run: `./gradlew testDebugUnitTest --tests "*ListaViewModelTest*"`
Expected: FAIL.

- [ ] **Step 3: Implementar ViewModel y pantalla de lista con búsqueda por IMEI, cédula o tiquete**

- [ ] **Step 4: Ejecutar y verificar que pasa**

Run: `./gradlew testDebugUnitTest --tests "*ListaViewModelTest*"`
Expected: PASS

- [ ] **Step 5: Commit**

Run: `git add -A && git commit -m "feat: lista de empeños con alertas"`

---

### Task 10: Servidor propio para consultas IMEI

**Files:**
- Create: `servidor/package.json`
- Create: `servidor/src/index.ts`
- Create: `servidor/src/proveedor.ts`
- Test: `servidor/test/consulta.test.ts`

**Interfaces:**
- Consumes: nada de la app.
- Produces: `POST /imei/consulta` con cuerpo `{ "imei": string }` que responde `{ "estado": "LIMPIO" | "ROBADO" | "BLOQUEADO_MORA" }`. El proveedor se llama desde `proveedor.ts` con la clave leída de variables de entorno.

- [ ] **Step 1: Escribir pruebas del endpoint con proveedor simulado**

```ts
test("responde LIMPIO cuando el proveedor no reporta el IMEI", async () => {
  const res = await request(app).post("/imei/consulta").send({ imei: "490154203237518" });
  expect(res.body.estado).toBe("LIMPIO");
});
```

- [ ] **Step 2: Ejecutar y verificar fallo**

Run: `npm test -- consulta`
Expected: FAIL.

- [ ] **Step 3: Implementar endpoint y adaptador del proveedor, con la clave solo en variables de entorno**

- [ ] **Step 4: Ejecutar y verificar que pasa**

Run: `npm test -- consulta`
Expected: PASS

- [ ] **Step 5: Commit**

Run: `git add -A && git commit -m "feat: servidor de consulta IMEI con proveedor"`

---

## Notas para la ejecución

- El proveedor de consultas (GSMA Device Check u otro) y su costo aún no están confirmados. La tarea 10 se puede construir con el proveedor simulado y conectar el real después.
- Las pruebas de Keystore, cámara y PDF requieren un emulador o dispositivo con Android 10 o superior.
- El nombre y la marca se cambian en `AppConfig.kt` cuando estén definidos.
