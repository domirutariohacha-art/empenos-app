# Préstamos de dinero

## Para qué
Además de los empeños, el dueño presta plata en efectivo o por transferencia, sin dejar un artículo. Quiere llevar esa cuenta en la app igual que un empeño ("como los empeños, pero solo de dinero"): cuánto prestó, si la persona pidió más, cuánto abonó, los intereses, cuánto debe hoy, y mandarle su estado de cuenta por WhatsApp. También quiere anotar lo que él le debe a otros.

## Metas
- Registrar préstamos de plata: quién debe, cuánto, desde cuándo y a qué interés.
- Mismas acciones que un empeño: pagar intereses (renovar), abonar al capital, pagar todo. Y una nueva: **prestar más** sobre el mismo préstamo, como una tarjeta de crédito.
- Enviar el estado de cuenta en imagen o PDF por WhatsApp, con el mismo diseño del de empeños.
- Dos lados: **Me deben** (yo presté) y **Yo debo** (me prestaron a mí).
- Un menú ☰ para pasar de Empeños a Préstamos.

## No metas (por ahora)
- Contratos, pagarés o firmas con valor legal. La firma es una constancia, nada más.
- Subir los préstamos a internet o compartirlos entre teléfonos: viven en el teléfono, como los empeños.
- Meter los préstamos en el aviso de la mañana ni en el resumen de empeños.
- Interés por días o un valor fijo acordado: se cobra igual que los empeños.

## Cómo se cobra (igual que los empeños)
- Interés simple mensual en %, sobre lo que debe de capital. El mes que empieza se cobra completo (mínimo 1 mes). Tasa 0 = sin interés.
- **Pagar intereses (renovar):** paga los intereses de hoy y arranca un periodo nuevo; vence de nuevo en su plazo.
- **Abonar:** paga los intereses y además baja el capital; arranca un periodo nuevo.
- **Pagar todo:** paga intereses y capital; el préstamo queda **Pagado** y sale de la lista.
- **Prestar más (decisión mía):** cada plata que pide corre sus meses **desde el día que la pidió**, no desde el inicio. Así, si pidió 200.000 más el día 5, esos 200.000 no pagan el mes que ya corría. Al pagar intereses o abonar, todo queda junto en un solo periodo desde ese día.
  - Por qué: cerrar el periodo al prestar más cobraría dos meses en uno; sumarlo al inicio cobraría meses que no tuvo la plata.
- El "Debe hoy" del estado de cuenta es exactamente el del detalle.

## Qué ve el usuario
**Menú ☰** arriba a la izquierda en la barra azul: **Empeños** y **Préstamos**. La barra de abajo cambia según la parte:
- Empeños: Nuevo empeño · Empeños · Más (como hoy).
- Préstamos: Nuevo préstamo · Préstamos · Más.

**Préstamos (lista):** arriba dos opciones, **Me deben** / **Yo debo**, con el total de cada lado. Tarjetas con: foto pequeña (si hay), nombre, debe hoy, "vence el …" y el estado en texto de color (vencido, por vencer, al día), como en empeños.

**Nuevo préstamo:**
- Lado: Me deben / Yo debo (viene marcado según la pestaña).
- Obligatorio: nombre y apellido, monto, fecha del préstamo.
- Con valor por defecto: interés % mensual (el de los empeños; se puede poner 0), plazo (30 días) → vence.
- Opcional: celular, nota (por ejemplo "por transferencia"), **foto de la persona**, **firma con el dedo**.

**Detalle:**
```
Juan Pérez                         Me debe
DEBE HOY  $1.320.000   (capital $1.200.000 + intereses $120.000)
Vence: 13 de enero de 2027
[ Pagar y cerrar ]                 ← botón naranja
[ Renovar ] [ Abonar ] [ Prestar más ]
[ Enviar estado de cuenta (WhatsApp) ]   ← solo en "Me deben"
Movimientos: Prestó $1.000.000 · Prestó más $200.000 · Pagó intereses … · Abonó …
Foto · Firma · Nota · Corregir datos
```
En "Yo debo" los textos van al revés: "Le debo", "Pagué", "Me prestó más".

**Estado de cuenta:** el mismo dibujo del de empeños. Cambian: el título ("Cuenta del préstamo"), la línea del artículo se reemplaza por "Préstamo de dinero", y en la tabla aparece la fila **"Prestó más +$200.000"** que sube el acumulado. Si hay firma, va pequeña al final como "Firma de <nombre>". No lleva la foto ni el celular.

## Datos
- Tablas nuevas, aparte de los empeños: `prestamos` (lado, nombre, celular, monto inicial, tasa, plazo, fecha de inicio, vence, estado, nota, foto, firma) y `movimientos_prestamo` (PRESTAMO, PRESTAMO_MAS, INTERES, ABONO, PAGO_CAPITAL con valor y fecha). La deuda de hoy se calcula de los movimientos.
- Base de datos versión 10, con su migración y prueba.
- Foto y firma como archivos en la carpeta de fotos de la app.

## Enfoques considerados
1. **Tablas propias para préstamos (elegido):** no toca la lógica de empeños, que ya está probada; los préstamos no tienen artículo ni IMEI.
2. Reusar la tabla de empeños con un artículo "dinero": menos tablas, pero llena de condiciones lo que hoy funciona y mezcla los préstamos en listas, avisos y búsquedas de artículos.
3. Una app aparte: duplica login, diseño y actualizaciones.

## Queda al que construye
- Tamaños, textos de ayuda y orden exacto de campos, siguiendo el manual de marca.
- Cómo se ve el menú ☰ (panel lateral de Material con el logo arriba).
