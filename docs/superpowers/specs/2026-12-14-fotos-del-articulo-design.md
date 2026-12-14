# Fotos del artículo — diseño

## Para qué

Probar cómo llegó el artículo (si al reclamarlo el cliente dice "esto no tenía ese rayón", se le muestra la foto del día del empeño) y reconocer de un vistazo cuál teléfono o moto es cuando se busca en la lista.

El usuario aprobó la propuesta ("haz lo que tú recomiendes") y pidió además: zoom sin que la foto se desborde, pasar a la siguiente deslizando y poder elegir la foto.

## Metas

- Tomar fotos con la cámara o elegirlas de la galería al registrar o corregir un empeño (hasta 8 por artículo).
- La foto con la que se leen marca y modelo queda guardada como la primera.
- Ver las fotos en pantalla completa: pellizcar o tocar dos veces para zoom, sin salirse de los bordes; deslizar para pasar a la otra cuando no hay zoom.
- Una foto es la portada: sale en la tarjeta de la lista en lugar del logo de la marca. Se cambia con "Usar como portada".
- El detalle del empeño muestra las fotos; la confirmación de Pagar y entregar también, para comparar antes de entregar.

## No metas

- Editar fotos (recortar, rotar, dibujar).
- Subirlas a la nube (eso será parte del respaldo, Parte 3 del diseño de login y respaldo).
- Fotos del cliente o de la cédula.

## Anti-metas

- Que una foto ya guardada se pueda borrar (se perdería la prueba). Solo se borran antes de guardar el empeño.
- Que las fotos salgan en la galería del teléfono (privacidad del cliente, Ley 1581).
- Que la app se ponga lenta o se llene: las fotos se reducen.

## Enfoques considerados

- **A. Archivos JPEG en la carpeta privada de la app + tabla `fotos` con el nombre del archivo (elegido).** La base sigue liviana para el respaldo diario; las fotos se pueden respaldar aparte.
- B. Guardar las fotos dentro de la base (BLOB). Una sola cosa que respaldar, pero la base crece varios MB por empeño y el respaldo diario completo se vuelve pesado.
- C. Usar la galería del teléfono (MediaStore). Las fotos quedarían a la vista de cualquiera y se pueden borrar desde fuera.

Para mostrar las fotos no se agrega librería: se decodifican reducidas con `ImageDecoder` y se guardan en una caché en memoria.

## Cómo funciona

- **Guardado:** cada foto se reduce a 1600 px de lado mayor, JPEG calidad 85 (unos 200–400 KB), en `filesDir/fotos/<uuid>.jpg`. Tabla `fotos(id, articuloId, archivo, fecha, portada)`; migración de la base 4 → 5.
- **Antes de guardar el empeño:** las fotos quedan como pendientes en el formulario (ya en `filesDir/fotos`); se pueden quitar con una X. Al guardar se crean las filas. Si se limpia el formulario, los archivos pendientes se borran.
- **Al corregir:** se ven las fotos guardadas (sin X) y se pueden agregar más.
- **Desde el detalle:** botón "Agregar foto" (por ejemplo, al entregar).
- **Portada:** la primera foto, salvo que se elija otra en el visor.
- **Sección en Nuevo empeño:** título FOTOS con "(2 de 8)", miniaturas de 72 dp con radio de 5, una casilla "Tomar foto" y otra "Galería", y una sugerencia según el tipo (celular: frente, atrás, pantalla prendida y golpes; moto: los dos lados, tablero con kilometraje y placa; bicicleta: los dos lados y el número del marco).
- **Sin fotos:** al guardar sale "No tiene fotos. ¿Guardar así?" (no se obliga, para no demorar cuando hay fila).
- **Visor:** fondo oscuro, contador "2 de 5", fecha y hora de la foto, X para cerrar, "Usar como portada". Zoom de 1× a 5×, limitado a los bordes de la foto.
- Las fotos no se borran al entregar, vender o anular el empeño.

## Lo que queda al constructor

Nombres internos, tamaño exacto de la caché y cómo se organiza el código, siguiendo lo que ya usa la app.
