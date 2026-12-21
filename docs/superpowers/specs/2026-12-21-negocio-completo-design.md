# Negocio completo: copia de seguridad, préstamos completos, medio de pago, resumen y Mi negocio

## Para qué

La persona que usa EmpeñosApp presta plata con empeños y con préstamos. Hoy la app le guarda las cuentas, pero:
- si el teléfono se pierde o se daña, se pierde todo, porque no hay copia de seguridad;
- un préstamo mal anotado no se puede anular ni corregir;
- no sabe cuánto gana de verdad, cuánto le cuestan las transferencias (4x1000) ni cuánta plata le queda para volver a prestar.

Lo pidió el dueño así: hacerlo "súper profesional", sin fallas, y dejar por fuera las finanzas personales.

## Metas

1. **Copia de seguridad** automática, diaria, cifrada, en el servidor del dueño, y recuperable en un teléfono nuevo.
2. **Préstamos completos:** anular, corregir la plata mientras no haya pagos, buscador por nombre, aviso de vencidos, y los detalles pendientes.
3. **Efectivo o transferencia** en cada movimiento de plata, con su costo.
4. **Resumen** con la plata en la calle, la ganancia del mes, lo que ya debió entrar, lo que debo, y un gráfico por mes.
5. **Caja del negocio:** gastos del negocio, "Lo que saco para mí" y la plata disponible para volver a prestar.
6. **Mi negocio:** nombre, celular y logo, que salen en el menú y en el estado de cuenta.

## No metas

- Finanzas personales (mercado, servicios, presupuesto de la casa).
- Contabilidad formal, facturas o declaraciones.
- Varios usuarios o varios teléfonos sincronizados a la vez.
- Calcular el 4x1000 exacto de cada banco o el tope exento de cada año.

## Lo que sería un fracaso aunque funcione

- Una copia que el servidor u otra persona pueda leer.
- Una copia que se recupera pero pierde fotos, firmas o claves de los teléfonos.
- Un Resumen cuyos números no cuadran con el detalle de cada empeño o préstamo.
- Que un cambio de esta obra toque o rompa las cuentas de los empeños que ya existen.

## Restricciones

- Las claves (APP_CLAVE, Supabase secreta) nunca van en el APK. Ya viven en Render.
- Manual de marca: azules, un solo acento naranja por pantalla, Poppins e Inter, radio 5, estados como texto de color.
- Textos en español sencillo, sin mencionar la IA.
- La base de datos sube de versión con migración y prueba. No se toca lo que ya hay.
- Commits solo cuando el dueño lo pida.

## Enfoques considerados (copia de seguridad)

1. **Elegido: en el servidor, cifrada en el teléfono.** La app cifra todo antes de subirlo, con una llave que sale de la contraseña de la app. El servidor solo guarda bytes que no puede leer. Ventaja: es automática y se recupera aunque el teléfono se pierda. Costo: usa espacio en Supabase.
2. **Archivo a mano:** la app arma el archivo y la persona lo guarda en Drive o WhatsApp. Se descartó porque depende de que la persona se acuerde.
3. **Respaldo de Android (Google):** está apagado a propósito. Las claves del Keystore no viajan, y el dueño no controla dónde queda la copia.

## 1. Copia de seguridad

**Quién es quién.** Al vincular Google, Supabase devuelve una sesión. La app guarda el *refresh token*, cifrado con el Keystore. Para cada copia pide un token de acceso nuevo. El servidor de Render revisa ese token con Supabase (`/auth/v1/user`) y saca de ahí el id del usuario. Así nadie puede subir ni bajar la copia de otro, aunque tenga la clave de la app. Sin Google vinculado no hay copia, y Más lo dice con un botón para vincular.

**Qué se cifra y cómo.**
- Hay una **llave de copia** al azar (AES-256), creada una sola vez. Todo se cifra con ella (AES-GCM).
- En el teléfono, la llave de copia se guarda envuelta con el Keystore. Así la copia nocturna corre sin pedir la contraseña, también a quien entra con huella.
- En el servidor se guarda la llave de copia envuelta con otra llave que sale de la contraseña de la app (PBKDF2, como `Contrasena`, con sal al azar).
- **Al cambiar la contraseña**, sea la normal o la recuperada con Google, la app vuelve a envolver la llave de copia con la contraseña nueva y la sube. Las copias y fotos de antes siguen sirviendo y no se vuelven a subir.
- **Para activarla una vez:** como el teléfono no conoce la contraseña de quien entra con huella, la tarjeta "Copia de seguridad" pide escribirla una sola vez. También pide vincular Google de nuevo si se vinculó antes de esta versión, porque hace falta guardar la sesión.
- **Límite honesto:** si se pierde el teléfono *y* se olvida la contraseña, la copia no se puede abrir. Nadie puede, ni el dueño del servidor. La tarjeta lo dice en una línea.

**Qué va en la copia.**
- **Base de datos:** una foto consistente de la base (`VACUUM INTO` a un archivo temporal), cifrada, una vez al día.
- **Claves de teléfonos:** hoy están cifradas con el Keystore, y el Keystore no sale del teléfono. En la copia van descifradas, dentro del archivo cifrado. Al recuperar, se vuelven a cifrar con el Keystore del teléfono nuevo.
- **Fotos y firmas:** cada archivo se sube cifrado una sola vez, con su nombre. Si un archivo ya está en el servidor, no se vuelve a subir.
- **Ajustes:** tasa, días de espera y Mi negocio.

**Servidor (Render).**
- Bucket privado `copias` en Supabase, con una carpeta por id de usuario.
- `POST /copias/base`, `PUT /copias/archivo/:nombre`, `GET /copias` (lista y fecha de la última), `GET /copias/base/ultima`, `GET /copias/archivo/:nombre`.
- Todo pide la clave de la app y el token de Supabase.
- Se guardan las últimas 7 bases y la llave envuelta.
- Después de cada copia se borran del servidor las fotos que ninguna de esas 7 bases usa. Las fotos ya van reducidas, como se guardan hoy.
- La tarjeta muestra cuánto espacio usa la copia.

**Cuándo.** Un trabajo diario con WorkManager, con internet y sin batería baja, junto al de los avisos. También hay un botón "Hacer copia ahora" en Más.

**Pantalla en Más, tarjeta "Copia de seguridad":**
- Muestra "Última copia: hoy 2:14 a. m." o "Nunca".
- Si falló, lo dice en texto de aviso.
- Botones: "Hacer copia ahora" y "Recuperar una copia".

**Recuperar en un teléfono nuevo.**
1. Se instala la app, se crea la cuenta y se vincula Google.
2. Si no hay datos y el servidor tiene una copia, la app ofrece "Tienes una copia del 20 dic. ¿Recuperarla?".
3. Pide la contraseña con la que se hizo la copia.
4. Baja la base y las fotos y vuelve a cifrar las claves de los teléfonos.
5. Reemplaza los datos y reinicia las pantallas.

Recuperar encima de datos que ya existen pide confirmar dos veces y dice qué se borra.

## 2. Préstamos completos

- **Anular**, en el detalle con "Anular préstamo" (texto rojo, abajo):
  - pide confirmar;
  - el préstamo queda ANULADO y sale de la lista y de los totales;
  - sale "Deshacer" unos segundos;
  - se puede anular con pagos o sin pagos;
  - los movimientos no se borran.
- **Corregir la plata:** si solo existe el movimiento PRESTAMO (nadie ha pagado ni pedido más), "Corregir datos" deja cambiar el monto, la fecha, el interés y el plazo. Si hay más movimientos, la plata sale bloqueada con la nota "Ya tiene pagos: la plata no se cambia, anúlalo y anótalo de nuevo".
- **Buscador** por nombre o celular en la lista, sin importar tildes ni mayúsculas.
- **Avisos:** el aviso de la mañana suma los préstamos de "Me deben" vencidos o por vencer. Al tocarlo, abre Préstamos.
- **Detalles pendientes:**
  - los avisos de Renovar y Abonar van al revés en "Yo debo";
  - el botón "Ver" del aviso abre la sección Préstamos;
  - atrás en Préstamos vuelve a Empeños antes de salir;
  - firmar de nuevo borra la firma vieja.
- **Interés:** si se escribe más de 100 %, se muestra el error "Máximo 100 %" en vez de cambiarlo sin avisar.

## 3. Efectivo o transferencia

- En cada movimiento de plata de empeños y de préstamos (prestar, prestar más, renovar, abonar, pagar, vender), el diálogo pregunta **Efectivo / Transferencia**, con Efectivo elegido de entrada.
- Con Transferencia aparece **"Costo (4x1000 o comisión)"**:
  - cuando la plata **sale** de su cuenta (presta o le presta más), el costo sugerido es el 4x1000 (valor × 4 / 1000, redondeado);
  - cuando la plata **entra**, el costo sugerido es 0;
  - siempre se puede cambiar, también a 0 si su cuenta está exenta.
- En Ajustes de cobro hay un interruptor "Sugerir el 4x1000", encendido de entrada.
- **Datos:** `movimientos` y `movimientos_prestamo` ganan `medio TEXT NOT NULL DEFAULT 'EFECTIVO'` y `costo INTEGER NOT NULL DEFAULT 0` (migración 10 → 11). Lo de antes queda como efectivo y sin costo.
- El costo no cambia lo que debe el cliente: es un gasto del negocio y resta en la ganancia.

## 4. Resumen

Es una entrada nueva del menú ☰, la primera de la lista: **Resumen**. La app sigue abriendo en Empeños. Tiene su propia barra de abajo con Resumen · Caja · Más.

Arriba, un selector de mes (‹ diciembre 2026 ›). Las tarjetas son:
- **Plata en la calle:** capital activo de empeños (activos y en venta) + capital de préstamos "Me deben". Debajo va el desglose por tipo.
- **Ganancia del mes:**
  - suma los intereses cobrados (empeños + préstamos "Me deben") y la ganancia de ventas (precio de venta − capital que quedaba);
  - resta las pérdidas por ventas bajo el capital, los costos de transferencias, los gastos del negocio y los intereses que él pagó en "Yo debo";
  - muestra el número grande; si es negativo, va en texto de error.
- **Por cobrar vencido:** lo que deben hoy los empeños y préstamos vencidos, con cuántos son. Al tocarlo abre la lista filtrada.
- **Lo que debo:** el total de "Yo debo".
- **Gráfico:** barras de la ganancia de los últimos 6 meses, en azul, con el mes elegido en azul profundo y el valor encima. Va dibujado a mano en Compose, sin librerías.

Un empeño o préstamo anulado no cuenta en nada. Toda la cuenta sale de los movimientos, con funciones puras con pruebas. La regla: el Resumen cuadra con la suma de los detalles.

## 5. Caja del negocio

Es la pestaña **Caja** del Resumen.

- **Plata disponible para prestar:** sale de un saldo inicial que la persona escribe una vez ("¿Cuánta plata tienes hoy para el negocio?"), más todo lo que entró, menos todo lo que salió desde ese momento (fecha y hora; lo anotado antes no cuenta):
  - entra: cobros, ventas y la plata que le prestan ("Yo debo");
  - sale: préstamos, lo que él paga de lo que debe, gastos, retiros y costos.
  - Debajo va una línea: "De esa plata, $X es prestada" (lo que debe en "Yo debo").
- Si no hay saldo inicial, la tarjeta invita a ponerlo. Después solo se cambia con "Ajustar caja", que anota un AJUSTE con la diferencia.
- Un empeño o préstamo **anulado** se toma como un error que no pasó: sus movimientos no cuentan en la Caja ni en el Resumen.
- **Botones:** "Anotar gasto" y "Saqué para mí".
  - Un gasto tiene valor, fecha (hoy de entrada), categoría (Transporte, Recargas, Local, Papelería, Otro), nota opcional y Efectivo o Transferencia.
  - "Saqué para mí" tiene valor, fecha y nota.
- **Lista del mes** con lo anotado y su total. Cada anotación se puede anular con Deshacer.
- **Datos:** tabla nueva `caja` (id, tipo GASTO/RETIRO/AJUSTE/INICIAL, valor, fecha, categoria, nota, medio, estado). Va en la misma migración 10 → 11.
- "Lo que saco para mí" **no** es gasto: no baja la ganancia, pero sí baja la plata disponible.

## 6. Mi negocio

- Es una tarjeta en Más con nombre del negocio, celular y logo o foto (cámara o galería, recortado en cuadro).
- **Menú ☰:** arriba sale el logo y el nombre del negocio. Si no hay, sale el logo de EmpeñosApp.
- **Estado de cuenta:** el encabezado azul lleva el logo y el nombre del negocio, y su celular va al pie. Si no hay, sale "EmpeñosApp", como hoy. Al pie siempre queda pequeño "Hecho con EmpeñosApp".
- Estos datos van en la copia de seguridad.

## Orden de construcción

1. Copia de seguridad (servidor + app).
2. Préstamos completos.
3. Efectivo o transferencia (migración 10 → 11, que también crea `caja`).
4. Caja del negocio.
5. Resumen.
6. Mi negocio.

Cada parte se prueba sola, se instala en el Xiaomi y pasa por una revisión.

## Lo que decido yo (puede corregirse)

- Se guardan 7 copias y la copia corre de noche.
- El 4x1000 sugerido solo cuando la plata sale de su cuenta.
- Las categorías de gastos.
- El Resumen va primero en el menú, con su propia barra, pero la app abre en Empeños.
- La llave de copia es al azar y se vuelve a envolver al cambiar la contraseña.
- La plata de "Yo debo" mueve la Caja, y lo anulado no cuenta.
- Se pide escribir la contraseña y volver a vincular Google una sola vez para activar la copia.
- El gráfico va dibujado a mano, sin librerías nuevas.

## Lo que queda al constructor

- Nombres de clases y archivos, mientras sigan el estilo del proyecto.
- El formato interno del archivo de copia (cabecera con versión, sal y nonce).
- Cómo se reinician las pantallas después de recuperar.
