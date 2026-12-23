# Préstamos completos — plan

**Meta:** que un préstamo mal anotado se pueda corregir o anular, que la lista se pueda buscar y que la app abra con la huella o el patrón del teléfono.

**Diseño:** `docs/superpowers/specs/2026-12-21-negocio-completo-design.md`, parte 2. El dueño pidió además entrar con el patrón del teléfono (21 dic. 2026).

**Rama:** `prestamos-completos`. Sin commits hasta que el dueño lo pida.

## Reglas de todo el plan

- No hay migración de base: ANULADO ya es un estado de `prestamos`.
- Los movimientos nunca se borran. Corregir la plata solo cambia el único movimiento PRESTAMO cuando no hay otro.
- Textos en español sencillo; el rojo solo para "Anular préstamo".
- Prueba primero: cada tarea abre con una prueba que falla.

## Lo que se debe revisar a mano (no lo cubren las pruebas)

- Anular y tocar Deshacer: el préstamo vuelve con su deuda igual.
- Corregir la fecha a una vieja: el interés se cuenta desde esa fecha hasta hoy.
- Un préstamo con pagos: la plata sale bloqueada con su nota.
- Teléfono con solo patrón (sin huella): se puede prender y entrar.
- Cambiar las huellas del teléfono: en Android 10 la app pide la contraseña; desde Android 11 no (la llave va atada al patrón).

---

### Tarea 1: Anular y deshacer

- `PrestamosViewModel.anular(id): ResultadoCobro` deja el préstamo ANULADO (activo o pagado); `deshacerAnular(id)` lo vuelve a ACTIVO si estaba activo antes (se guarda el estado anterior en el mensaje; solo se anulan activos).
- Prueba: `anular saca el prestamo de la lista y del total y deshacer lo devuelve`.
- Detalle: "Anular préstamo" en rojo al final, diálogo de confirmación; al anular vuelve a la lista con un aviso "Préstamo anulado" y "Deshacer".

### Tarea 2: Corregir la plata

- `PrestamosViewModel.corregirPlata(id, monto, inicio, tasa, plazoDias): ResultadoCobro`.
  - Si hay otro movimiento además de PRESTAMO → Error "Ya tiene pagos: la plata no se cambia, anúlalo y anótalo de nuevo".
  - Monto ≤ 0 → "Escribe el monto". Tasa > 100 → "Máximo 100 %". Fecha futura → "La fecha no puede ser después de hoy".
  - Cambia monto, tasa, plazo, inicio y vencimiento del préstamo y el valor y la fecha del PRESTAMO, en una transacción.
- `puedeCorregirPlata(d: DetallePrestamo): Boolean`.
- Pruebas: `corregir la plata cambia monto fecha e interes`, `con pagos la plata no se corrige`, `interes de mas de 100 no se acepta`.
- UI: el diálogo "Corregir datos" suma monto, fecha, interés y plazo; bloqueados con la nota cuando no se puede. En "Nuevo préstamo", interés > 100 muestra "Máximo 100 %".

### Tarea 3: Buscador

- `filtrarPrestamos(filas, texto): List<FilaPrestamo>` busca en nombre y celular sin tildes ni mayúsculas; los espacios del celular no cuentan.
- Prueba: `buscar sin tildes por nombre o por celular`.
- UI: campo "Buscar por nombre o celular" arriba de la lista.

### Tarea 4: Huella o patrón

- `autenticadores(sdk: Int): Int` → en Android 11+ `BIOMETRIC_STRONG or DEVICE_CREDENTIAL`; en Android 10 solo `BIOMETRIC_STRONG`.
- Llave nueva `empenos_desbloqueo` que acepta huella o bloqueo del teléfono (Android 11+); la vieja `empenos_huella` se borra.
- `ajusteHuella(activa, hayBloqueo, conPatron)` con textos "Entrar con huella o patrón", "Primero pon un patrón, PIN o huella en el teléfono".
- Pruebas: `autenticadores segun la version`, textos de `ajusteHuella`.
- Con patrón permitido Android no deja botón "Usar contraseña" en la ventana: se quita y la pantalla de entrada sigue mostrando la contraseña.

### Tarea 5: Detalles pendientes

- Atrás en Préstamos vuelve a Empeños antes de salir.
- Firmar de nuevo borra el archivo de la firma vieja.
- Aviso de la mañana suma los préstamos de "Me deben" vencidos o por vencer.

## Al final

`./gradlew.bat :app:testDebugUnitTest :app:assembleRelease -q` en verde, revisión de toda la rama y prueba en el Xiaomi.
