# Diseño: App de gestión de empeños (Android)

**Estado:** aprobado en conversación (enfoque: servidor propio + respaldo manual)
**Nombre y marca:** pendientes. Mientras tanto se usa "Empeños" como nombre de trabajo.

## Intención y motivo
Quien recibe empeños de celulares, motos y bicicletas necesita dejar de memorizar equipos, verificar si un celular tiene reporte de robo o saldo pendiente, y guardar evidencia del estado en que recibió cada artículo. El motivo principal es no comprar ni recibir equipos robados o con deuda, y tener un registro confiable.

## Objetivos
- Registrar artículos (celular, moto, bicicleta) con fotos, datos del cliente, valor de avalúo y datos del empeño.
- Obtener el IMEI por escaneo con cámara, o escribirlo a mano, con validación de formato (15 dígitos y Luhn) y doble entrada si es manual.
- Consultar el estado del IMEI: robado/extraviado, bloqueado por mora o saldo pendiente.
- Guardar el patrón de desbloqueo cifrado, dibujado por el cliente y confirmado desbloqueando el equipo.
- Generar tiquetes en PDF con número consecutivo, fotos, IMEI, monto, fechas y firma o aceptación.
- Alertas de vencimiento de empeños.
- Funcionar sin internet y sincronizar cuando haya conexión.

## No objetivos (por ahora)
- Versión para iPhone.
- Varios locales con sincronización entre sedes.
- Integración automática con operadoras o financieras.
- Imprimir etiquetas o integrarse con la contabilidad.

## Antiobjetivos (qué haría fracasar la app aunque funcione)
- Que registre un equipo con reporte de robo sin que el operador lo vea.
- Que el patrón quede visible o guardado sin cifrar.
- Que la clave del proveedor de consultas quede dentro de la app.
- Que dependa de internet para registrar un empeño.

## Restricciones
- Android nativo con Kotlin y Jetpack Compose.
- Android 10 o superior no permite leer el IMEI a apps comunes, así que el IMEI se toma de la pantalla del equipo (`*#06#`), de la caja, o se escribe a mano.
- Las consultas de IMEI requieren un proveedor con acceso comercial. Pendiente confirmar precios, cobertura en Colombia y el campo de saldo pendiente.
- Los datos personales (cédula, fotos, patrones) están sujetos a la Ley 1581 de 2012 (habeas data). Hay que revisar la política de privacidad con un abogado.

## Enfoques considerados
1. **Servidor propio que consulta al proveedor (elegido).** La app envía el IMEI al servidor, que consulta y devuelve el estado. La clave no queda en la app. Costo mensual del servidor.
2. **Consulta manual sin servidor (respaldo).** Botón que abre IMEI Colombia y registro manual del resultado. Gratis, sin saldo pendiente.
3. **Consulta directa desde la app.** Descartado: la clave quedaría expuesta en el APK.

## Decisiones tomadas
- **Base de datos local** (Room/SQLite) para funcionar offline. La sincronización con el servidor es posterior.
- **Patrón:** se dibuja en la app, se cifra con Android Keystore, se muestra solo con PIN o huella de la app y cada consulta queda registrada. Se borra al entregar el equipo, según la política de retención.
- **Consentimiento:** se registra en el tiquete que el cliente acepta el guardado de datos y del patrón.
- **Resultados de consulta:** se guardan con fecha, hora, usuario y método de obtención del IMEI.
- **Bloqueo de registro:** si el resultado es robado, extraviado o con saldo pendiente, la app no permite continuar sin una confirmación explícita y queda en el historial.
- **Fallback:** mientras no haya proveedor, el campo de estado se llena con la consulta manual en IMEI Colombia.

## Partes del diseño que quedan para el constructor
- Esquema exacto de la base de datos (tablas de artículos, clientes, empeños, consultas y tiquetes).
- Librerías concretas y versiones.
- Estructura de pantallas y navegación.
- Formato exacto del tiquete PDF.
- Forma de la API del servidor y cómo se despliega.

## Lo que aún no está decidido por el usuario
- Nombre y marca de la app (icono y colores).
- Proveedor de consulta de IMEI (GSMA Device Check u otro) y su costo.
- Si el servidor será propio o en un servicio de nube administrado.
