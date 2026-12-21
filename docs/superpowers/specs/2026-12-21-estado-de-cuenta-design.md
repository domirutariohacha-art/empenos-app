# Estado de cuenta del empeño para WhatsApp

## Para qué
El dueño le manda al cliente cómo van las cuentas de su empeño: cuánto se le prestó, el interés mes a mes y cuánto debe hoy. Toma como modelo el documento "13 de Marzo — 2026" (préstamo, tabla de meses, total), con diseño propio de EmpeñosApp. No es un comprobante formal.

## Qué lleva (solo esto)
- Arriba: logo y nombre EmpeñosApp. Título con la fecha de inicio ("13 de marzo de 2026"), "Cuenta del empeño (N meses)" y "Corte: <hoy>".
- El artículo en una línea, con su logo de marca: celular → marca, modelo y los últimos 4 dígitos del IMEI; moto → marca, modelo y placa; bicicleta → marca y modelo. El cliente: solo el nombre.
- Préstamo inicial (capital) y la tasa mensual.
- Tabla: N.º, Mes (la fecha de corte de ese mes), Interés del mes, Acumulado (capital + intereses que faltan por pagar).
  - Si el cliente pagó intereses o abonó, esos pagos salen como filas propias en la tabla ("Pagó intereses −$400.000", "Abono al capital −$500.000") y el acumulado baja.
- Recuadro final: capital que debe hoy, intereses pendientes, pagos recibidos (si hubo) y **DEBE HOY** en grande; debajo "Vence: <fecha>".
- Pie: "Cuenta del empeño — <inicio> al <corte>".
- No lleva: cédula, celular, avalúo, clave del teléfono, IMEI completo, condiciones ni firmas.

## Cálculo
Igual al de la app (Intereses.kt): interés simple mensual sobre el capital, y el mes que empieza se cobra completo. Pagar intereses arranca un periodo nuevo; un abono baja el capital desde ese día. El DEBE HOY del documento es exactamente lo que muestra el detalle del empeño.

## Cómo se comparte
- En el detalle del empeño, botón "Enviar estado de cuenta" con el ícono oficial de WhatsApp.
- Se genera una **imagen** (PNG), que en WhatsApp se ve sin abrir nada. Opción secundaria "Como PDF".
- Casilla "Incluir fotos del artículo": se mandan también las fotos guardadas, en el mismo envío.
- Si hay WhatsApp, se abre directo; si no, el menú de compartir de Android. Con el celular del cliente guardado, se intenta abrir su chat.

## Aspecto
Manual de marca: azul #005198 y azul profundo en encabezado y tabla, un solo acento naranja (el DEBE HOY o su línea), Poppins en títulos, Inter en textos, radio 5, estados como texto. Mismo diseño para los tres tipos; solo cambia la línea del artículo.

## Enfoques considerados
1. **Dibujar con Canvas de Android** (elegido): un solo dibujo sirve para la imagen y para el PDF (PdfDocument usa Canvas). Sin librerías nuevas.
2. Pintar una pantalla de Compose a imagen: el PDF saldría como foto pegada y depende de que la pantalla exista.
3. Armar HTML y pasarlo por WebView: pesado y lento para algo tan pequeño.

## Lo que decide quien lo construya
Medidas exactas, separaciones y cómo partir la tabla si pasan de unos 18 meses (seguir en una segunda imagen o resumir los primeros meses).
