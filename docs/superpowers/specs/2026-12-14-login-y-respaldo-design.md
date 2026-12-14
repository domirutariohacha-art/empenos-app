# Login, huella, recuperación con Google y respaldo en la nube — diseño

Fecha: 14 dic 2026 · App: EmpeñosApp (Android, Kotlin + Compose, Room 3, minSdk 29)

## Para qué

Hoy la app abre sin pedir nada: quien tenga el teléfono ve cédulas, montos y patrones de los celulares empeñados. Y todo vive solo en el teléfono (`allowBackup="false"` a propósito): si se pierde o se daña, se pierde el negocio.

El usuario quiere:
- entrar con **usuario y contraseña**, o con la **huella**;
- poder **recuperar la contraseña con su cuenta de Google** si se le olvida;
- un **respaldo de los datos en la nube** para no perderlos.

Supabase se usa solo para dos cosas: confirmar la cuenta de Google y guardar el respaldo. Nada más.

## Metas, no-metas y anti-metas

Metas
- Un solo usuario (sin roles), con contraseña y huella; funciona sin internet.
- Recuperar la contraseña con la cuenta de Google vinculada, sin tocar los datos.
- Copia completa diaria en la nube y recuperarla en un teléfono nuevo.

No-metas
- Varios usuarios, roles o permisos (lo pidió así: "solo usuario, contraseña y huella").
- Entrar a diario con Google (Google es solo para recuperar y para el respaldo).
- Sincronizar cambio por cambio o ver los datos desde otro teléfono (enfoque B, para después).

Anti-metas
- Que alguien con el teléfono en la mano entre sin contraseña ni huella.
- Que una clave secreta quede dentro del APK.
- Que recuperar la contraseña o un respaldo borre o mezcle datos sin avisar.

## Enfoques considerados (respaldo)

- **A. Copia completa diaria en Supabase Storage (elegido por mí; el usuario dijo "tú elige").** Simple y segura de recuperar; se pierde a lo sumo lo del día.
- B. Sincronizar cada cambio con tablas en Supabase. Nada se pierde, pero mucho más trabajo (cambios sin internet, choques).
- C. Copia automática de Android en Google Drive. Casi sin código, pero sin control de cuándo ni forma de ver o elegir la copia.

Para confirmar la cuenta de Google se descartó el servidor propio (`servidor/`) porque aún no está publicado en internet; Supabase ya lo está.

## Parte 1 — Usuario, contraseña y huella (sin internet)

Primera vez
- Pantalla "Crea tu usuario": usuario, contraseña, repetir contraseña (mínimo 6 caracteres).
- Debajo: "¿Ya tenías la app en otro teléfono? Recuperar respaldo" (Parte 3).

Entrar
- Franja azul con el logo blanco de EmpeñosApp; campos usuario y contraseña (con ojo para ver la contraseña); botón naranja "Entrar"; botón de texto "Entrar con huella" (solo si está activada); enlace "¿Olvidaste tu contraseña?" (Parte 2).
- Tras 5 intentos fallidos seguidos: "Demasiados intentos. Espera N segundos" (30 s). La espera se guarda, para que cerrar y abrir la app no la salte.
- La contraseña se guarda con PBKDF2-HMAC-SHA256, 210.000 iteraciones y sal aleatoria de 16 bytes (como DomiRuta). Nunca se guarda la contraseña.

Huella
- Después del primer ingreso con contraseña: "¿Activar la huella para entrar más rápido?".
- Usa `androidx.biometric` con `BIOMETRIC_STRONG` y una llave del Android Keystore que exige huella y se invalida si cambian las huellas del teléfono. Si se invalida: se apaga la huella y se pide la contraseña.
- Si el teléfono no tiene huellas, no se ofrece.
- `MainActivity` pasa a `FragmentActivity` (lo exige `BiometricPrompt`).

Cuándo se bloquea
- Al abrir la app, y al volver si estuvo más de 5 minutos en segundo plano.
- Ícono de candado en la barra superior para bloquear al instante.
- Lo que estaba escrito en el formulario se conserva al desbloquear (ya se guarda con `rememberSaveable`).

## Parte 2 — Recuperar la contraseña con Google (necesita internet)

Vincular
- Al crear el usuario: "Vincula tu cuenta de Google para recuperar la contraseña si se te olvida". Botón con la cuenta de Google; se puede saltar con aviso ("Sin esto no hay forma de recuperarla").
- Flujo: Credential Manager (`androidx.credentials` + `googleid`) entrega el ID token de Google con un nonce → `supabase.auth.signInWith(IDToken) { provider = Google }` → se guarda en el teléfono el id de usuario de Supabase y el correo vinculado. La sesión de Supabase queda guardada para el respaldo.

Recuperar
- "¿Olvidaste tu contraseña?" → elegir cuenta de Google → Supabase la confirma → si el id coincide con el vinculado: pantalla "Nueva contraseña" (dos veces). Los datos no se tocan.
- Si es otra cuenta: "Esta cuenta de Google no es la vinculada (termina en …@gmail.com)".
- Sin internet: "Necesitas internet para recuperar la contraseña".
- Si no hay cuenta vinculada: se explica que no hay forma de recuperarla sin borrar los datos de la app.

## Parte 3 — Respaldo en la nube (necesita internet)

Qué se sube
- Una copia completa de la base Room (se hace checkpoint del WAL y se copia el archivo), comprimida.
- A Supabase Storage, bucket privado `respaldos`, carpeta del usuario: `<id de usuario>/AAAA-MM-DD.db.gz`. Se guardan los últimos 7 días; los más viejos se borran.
- Regla de acceso: cada usuario solo lee y escribe en su carpeta (`(storage.foldername(name))[1] = auth.uid()::text`).

Cuándo
- Automático una vez al día con WorkManager, solo con internet.
- Botón "Respaldar ahora" y la fecha del último respaldo ("Último respaldo: hoy 9:15 a. m.").
- Sin cuenta de Google vinculada no hay respaldo: se ofrece vincularla.
- Dónde se ven el botón y la fecha: en la pantalla de Ajustes (se crea aquí con lo mínimo: respaldo, cambiar contraseña, huella; luego el diseño de finanzas le suma tasa y días de espera).

Recuperar en un teléfono nuevo
- Desde la primera pantalla: entrar con Google → lista de respaldos con fecha → "Recuperar". Luego se crea la contraseña de este teléfono.
- **Los patrones de desbloqueo no se pueden leer en el teléfono nuevo** (la llave no sale del teléfono viejo): el detalle muestra "Patrón guardado en otro teléfono" y se puede volver a anotar. Todo lo demás pasa completo.
- Recuperar sobre una app que ya tiene datos pide confirmar: "Se reemplazarán los datos de este teléfono por los del respaldo del …".

## Claves y configuración

- En la app solo van la URL del proyecto de Supabase, su clave pública (publishable/anon) y el client ID web de Google. Se leen de `local.properties` hacia `BuildConfig`, así no quedan en el repositorio. Ninguna clave secreta va en el APK.
- El usuario crea: proyecto gratis en Supabase, credenciales OAuth de Google (cliente Android con el SHA-1 de la firma y cliente web), activa Google en Supabase y el bucket con su regla. Se le guía paso a paso.

## Privacidad

En la nube quedan cédulas, nombres y teléfonos de clientes (Ley 1581 de 2012). Van en un espacio privado al que solo entra la cuenta vinculada. El dueño del local debería estar enterado. Los patrones siguen cifrados.

## Orden de trabajo

1. Parte 1 (no depende de nada externo).
2. Parte 2 y 3 cuando el usuario tenga Supabase y Google configurados.
3. Después, el diseño de detalle y finanzas (`2026-12-13-detalle-y-finanzas-design.md`), que suma su parte a Ajustes.

## Decisiones tomadas al revisar el diseño (se pueden cambiar)

- La espera de 30 s se guarda en el teléfono para que reiniciar la app no la salte.
- El respaldo diario no se sube si no hubo cambios desde el último.
- Si un respaldo falla, se reintenta en el siguiente turno de WorkManager y la fecha del último respaldo bueno sigue a la vista; si pasan 3 días sin respaldo, aparece un aviso en la lista.
- El usuario de la app (nombre de usuario) es solo local; no tiene que ser el correo de Google.
- Las pruebas de PBKDF2, bloqueo por intentos y reglas de recuperación van en JUnit; la parte de Supabase y Google se prueba con un falso en las pruebas y de verdad en el teléfono.

## Queda al criterio de quien construye

- Nombres de clases y dónde vive el estado de sesión.
- Textos exactos, siguiendo el tono de la app y el manual de marca (un solo botón naranja por pantalla).
- Versión exacta de las librerías (supabase-kt, androidx.biometric, credentials), consultando la documentación vigente.
