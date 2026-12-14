# Detalle del empeño, intereses y finanzas — diseño

Fecha: 13 dic 2026 · App: EmpeñosApp (Android, Kotlin + Compose, Room 3)

## Para qué

Hoy la app registra empeños y los lista, pero no sabe qué pasa después: no calcula cuánto debe el cliente, no hay forma de cerrar un empeño y no queda registro de la plata. El local quiere, sin cuaderno aparte:

- saber cuánto debe un cliente hoy, según como cobran;
- registrar cuando paga y se lleva el artículo, cuando renueva, cuando abona y cuando el artículo pasa a venta;
- ver las finanzas: plata en la calle, caja del día, intereses y ventas del mes.

Quien usa la app es un empleado; las reglas de plata (tasa, días de espera) las decide el dueño.

## Metas, no-metas y anti-metas

Metas
- Cálculo de la deuda exactamente como cobran hoy (abajo).
- Cada acción de plata deja un movimiento; las finanzas salen de esos movimientos.
- Tasa y días de espera configurables por el dueño, sin tocar código.

No-metas (por ahora)
- Gastos del local (arriendo, servicios), varias cajas o varios usuarios.
- Editar o borrar movimientos.
- Exportar a Excel (se puede sumar después leyendo los mismos movimientos).
- Recibo de pago impreso (sí se reimprime el tiquete del empeño).

Anti-metas (sería un fracaso aunque funcione)
- Que la cuenta de la app no coincida con la plata del cajón.
- Que cambiar la tasa recalcule empeños viejos.
- Que un empeño pase solo a venta sin que alguien del local lo decida.

## Reglas de negocio (dichas por el usuario)

- Interés **mensual simple**, por defecto **20 %**: 100.000 → devuelve 120.000 al mes.
- **Mes empezado, mes cobrado**, mínimo un mes. Ejemplo: 100.000 al 20 %: a los 5 o a los 30 días debe 120.000; al mes y 10 días, 140.000.
- La tasa la pone el dueño en Ajustes. **Cada empeño guarda la tasa con la que se hizo.**
- Qué pasa con un vencido lo decide el dueño: hay "días de espera antes de pasar a venta" en Ajustes (por defecto 30) y el paso a venta es **manual**.

Propuestas aceptadas en la conversación (no las corrigió):
- **Renovar**: paga los intereses que lleva; el periodo arranca de nuevo hoy con el mismo capital; vence de nuevo en el mismo plazo.
- **Abonar**: paga los intereses que lleva + una parte del capital; el capital baja y el periodo arranca de nuevo hoy.
- Al vender se anota el precio (opcional) para ver ganancia o pérdida.

## Enfoques considerados

- **A. Registro de movimientos (elegido).** Cada acción deja una línea con fecha, tipo y valor; la caja, el historial y las finanzas salen de ahí. Es lo único que responde "cuánto entró hoy" y deja rastro.
- B. Totales guardados en cada empeño. Menos trabajo, pero sin historial ni caja por día.
- C. Exportar a Excel. Las finanzas no quedarían en la app ni al día.

El usuario eligió A, en dos partes: **Parte 1** detalle + acciones + movimientos + ajustes; **Parte 2** pestaña Finanzas.

## Cálculo

- `mesesCobrados(inicioPeriodo, hoy)` = el menor `n ≥ 1` tal que `inicioPeriodo.plusMonths(n) >= hoy` (meses de calendario). 13 dic → hasta el 13 ene es 1; el 14 ene es 2.
- `interes = capital × tasa / 100 × mesesCobrados`, redondeado al peso (Long, sin decimales).
- `debeHoy = capital + interes`.
- Vive en `domain/` como funciones puras con pruebas (incluye fin de mes: 31 ene + 1 mes = 28/29 feb, como hace `plusMonths`).

## Datos (migración 2 → 3)

`empenos` gana columnas:
- `tasa` (Int, por ciento) — existentes: 20.
- `capital` (Long, lo que aún debe de capital) — existentes: `monto`.
- `inicioPeriodo` (Long, fecha desde la que corre el interés) — existentes: `fechaInicio`.
- `plazoDias` (Int) — existentes: días entre `fechaInicio` y `fechaVencimiento`.
- `estado` pasa a usar: `ACTIVO`, `ENTREGADO` (pagó y se lo llevó), `EN_VENTA`, `VENDIDO`.

Tabla nueva `movimientos`:
- `id`, `empenoId`, `tipo`, `valor` (Long, siempre positivo), `fecha` (Long, momento), `nota` (String, opcional).
- Tipos y sentido: `PRESTAMO` (sale), `INTERES` (entra), `ABONO` (entra, baja capital), `PAGO_CAPITAL` (entra, cierra), `VENTA` (entra).
- La migración crea un `PRESTAMO` por cada empeño existente (fecha = `fechaInicio`, valor = `monto`), para que la plata en la calle cuadre.

`empenos.capital`, `inicioPeriodo`, `fechaVencimiento` y `estado` son el estado actual; se actualizan **en la misma transacción** que el movimiento que los cambia. Los movimientos son la verdad para las finanzas.

## Acciones (Parte 1)

Todas piden confirmación mostrando los valores ("Cobrar $ 140.000: intereses $ 40.000 + capital $ 100.000") y luego quedan registradas.

- **Pagar y entregar** (botón principal naranja): movimientos `INTERES` + `PAGO_CAPITAL`; estado `ENTREGADO`; capital 0.
- **Renovar**: `INTERES`; `inicioPeriodo = hoy`; `fechaVencimiento = hoy + plazoDias`.
- **Abonar**: pide el valor del abono (mayor que 0 y menor que el capital; si es igual, sugiere Pagar y entregar). Movimientos `INTERES` + `ABONO`; capital baja; `inicioPeriodo = hoy`; `fechaVencimiento = hoy + plazoDias`.
- **Pasar a venta**: solo visible si `hoy > fechaVencimiento + diasEspera`. Estado `EN_VENTA`. Sin movimiento.
- **Registrar venta** (en `EN_VENTA`): precio opcional → movimiento `VENTA`; estado `VENDIDO`. Ganancia mostrada = precio − capital.
- **Reimprimir tiquete**: usa `GeneradorTiquete` existente y lo comparte por la hoja de compartir de Android (FileProvider).

## Pantallas

- **Lista**: tocar una tarjeta abre el detalle. Muestra `ACTIVO` y `EN_VENTA` (este con el texto "En venta" en lugar del vencimiento). Cada tarjeta muestra "Debe hoy" en vez del monto prestado.
- **Detalle** (pantalla nueva, con atrás a la lista): artículo, cliente (nombre, cédula, celular), "Debe hoy" grande con el desglose ("Lleva 1 mes y 10 días → cobra 2 meses"), tasa del empeño, vencimiento, botones de acción e historial de movimientos del empeño.
- **Ajustes**: ícono de engranaje en la barra superior. Tasa mensual (%) y días de espera. Se guardan en SharedPreferences. Texto: "Solo afecta a los empeños nuevos".
- **Registro**: debajo del monto, vista previa "Devuelve $ 120.000 al mes · $ 20.000 de interés" con la tasa actual; al guardar, el empeño guarda la tasa, `capital = monto`, `inicioPeriodo = fechaInicio`, `plazoDias`, y se crea el movimiento `PRESTAMO`.

## Finanzas (Parte 2)

Tercera pestaña del menú inferior, "Finanzas":
- **Plata en la calle**: suma de `capital` de empeños `ACTIVO`.
- **Caja de hoy**: entradas − salidas de los movimientos de hoy, con el detalle.
- **Este mes**: intereses cobrados, ventas, préstamos hechos.
- **Movimientos**: lista por día, con filtro de mes.

## Estilo

Manual de marca: un solo botón naranja por pantalla (Pagar y entregar en el detalle), secundarios azules, estados como texto de color, radio 5, zonas táctiles de 48.

## Decisiones tomadas al revisar el diseño (se pueden cambiar)

- La base está en la versión 2 y el estado actual se guarda como `'ACTIVO'`; la migración es 2 → 3 y no toca ese valor.
- El aviso de "cliente que vuelve con empeños vencidos" sigue mirando solo los `ACTIVO`.
- En la lista, los filtros Vencidos / Próximos aplican a los `ACTIVO`; los `EN_VENTA` salen en "Todos" y en "Vencidos".
- No hay deshacer: la confirmación con los valores es la protección contra un toque por error. Si hace falta, se agrega después como movimiento de corrección (nunca borrando).
- Renovar o abonar se permite aunque el empeño esté vencido o ya se pueda pasar a venta: se cobran todos los meses que lleva.
- Fechas en la zona horaria del teléfono; "hoy" es el día local.

## Queda al criterio de quien construye

- Nombres de clases, DAOs y cómo se navega al detalle (la app no usa librería de navegación; hoy cambia de pantalla con un estado).
- Redacción exacta de textos y confirmaciones, siguiendo el tono de la app.
- Cómo se ve el historial de movimientos.
