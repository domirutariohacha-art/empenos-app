package com.empenos.app.copia

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.empenos.app.ui.tema.Campo
import com.empenos.app.ui.tema.Marca
import com.empenos.app.ui.tema.Tarjeta
import com.empenos.app.ui.tema.TituloSeccion
import java.time.ZoneId
import kotlinx.coroutines.launch

data class DatosLocales(val empenos: Int, val prestamos: Int, val hayAlgo: Boolean)

/** Lo que la tarjeta de la copia necesita de la app. Todas las funciones suspend corren fuera del hilo principal. */
class AccionesCopia(
    val vinculado: () -> Boolean,
    val activa: () -> Boolean,
    /** Revisa la contraseña de la app y activa la copia. null si quedó; si no, qué pasó. */
    val activar: suspend (CharArray) -> String?,
    val hacerAhora: suspend (reemplazar: Boolean) -> ResultadoCopia,
    /** Cuántos empeños y préstamos hay hoy en el teléfono, y si hay algo (también clientes o anulados) que se perdería. */
    val datosLocales: suspend () -> DatosLocales,
    /** Baja la copia y la pone en lugar de los datos. null si quedó (la app se reinicia); si no, qué pasó. */
    val recuperar: suspend (CharArray) -> String?,
    /** La fecha de la copia del servidor si conviene ofrecer recuperarla (teléfono sin datos, una sola vez); si no, null. */
    val paraOfrecer: suspend () -> String?,
    val noOfrecerMas: () -> Unit,
)

@Composable
private fun azul() = ButtonDefaults.buttonColors(containerColor = Marca.Azul, contentColor = Marca.Blanco)

@Composable
fun TarjetaCopia(acciones: AccionesCopia, alVincular: () -> Unit) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    var vinculado by remember { mutableStateOf(acciones.vinculado()) }
    var activa by remember { mutableStateOf(acciones.activa()) }
    var ultima by remember { mutableStateOf(Copias.ultima(contexto)) }
    var espacio by remember { mutableStateOf(Copias.espacio(contexto)) }
    var error by remember { mutableStateOf(Copias.ultimoError(contexto)) }
    var otraCopia by remember { mutableStateOf(false) }
    var trabajando by remember { mutableStateOf(false) }
    var clave by remember { mutableStateOf("") }
    var recuperando by remember { mutableStateOf(false) }
    var confirmarCero by remember { mutableStateOf(false) }

    fun refrescar() {
        vinculado = acciones.vinculado()
        activa = acciones.activa()
        ultima = Copias.ultima(contexto)
        espacio = Copias.espacio(contexto)
        error = Copias.ultimoError(contexto)
    }
    // Al volver a la app (por ejemplo, después de vincular Google o de la copia de la noche) se revisa otra vez.
    LifecycleResumeEffect(Unit) {
        refrescar()
        onPauseOrDispose {}
    }

    fun copiar(reemplazar: Boolean = false) {
        if (trabajando) return
        trabajando = true
        alcance.launch {
            val r = acciones.hacerAhora(reemplazar)
            otraCopia = r == ResultadoCopia.HayOtraCopia
            refrescar()
            trabajando = false
        }
    }

    Tarjeta {
        TituloSeccion("Copia de seguridad")
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                !vinculado -> {
                    Texto("Cada noche se guarda una copia cifrada de todo en tu servidor. Para eso hace falta tu cuenta de Google.")
                    Button(onClick = alVincular, colors = azul(), shape = MaterialTheme.shapes.small, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Vincular Google")
                    }
                }
                !activa -> {
                    Texto("Escribe la contraseña de la app una sola vez para activar la copia.")
                    Campo(
                        valor = clave,
                        alCambiar = { clave = it },
                        etiqueta = "Contraseña de la app",
                        transformacion = PasswordVisualTransformation(),
                        teclado = KeyboardOptions(keyboardType = KeyboardType.Password),
                        error = error?.takeIf { it.startsWith("Contraseña") || it.startsWith("Espera") },
                    )
                    Button(
                        onClick = {
                            if (trabajando || clave.isEmpty()) return@Button
                            trabajando = true
                            alcance.launch {
                                val texto = clave.toCharArray()
                                val fallo = acciones.activar(texto)
                                texto.fill('\u0000')
                                if (fallo == null) {
                                    clave = ""
                                    trabajando = false
                                    refrescar()
                                    copiar()
                                } else {
                                    error = fallo
                                    trabajando = false
                                }
                            }
                        },
                        enabled = !trabajando,
                        colors = azul(),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(if (trabajando) "Activando…" else "Activar copia") }
                }
                else -> {
                    Texto("Última copia: ${textoUltimaCopia(ultima, System.currentTimeMillis(), ZoneId.systemDefault())}", fuerte = true)
                    espacio?.let { Texto("Ocupa ${textoEspacio(it)} en el servidor") }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { copiar() },
                            enabled = !trabajando,
                            colors = azul(),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            if (trabajando) CircularProgressIndicator(Modifier.padding(end = 8.dp).heightIn(max = 18.dp), color = Marca.Blanco, strokeWidth = 2.dp)
                            Text(if (trabajando) "Guardando…" else "Hacer copia ahora")
                        }
                    }
                }
            }
            error?.takeIf { activa || !it.startsWith("Escribe") }?.takeIf { vinculado }?.let {
                Text(
                    it,
                    color = Marca.AvisoTexto,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (vinculado) {
                Row {
                    TextButton(onClick = { recuperando = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Recuperar una copia", color = Marca.Azul)
                    }
                    if (otraCopia || error == textoDe(ResultadoCopia.HayOtraCopia)) {
                        TextButton(onClick = { confirmarCero = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Empezar de cero", color = Marca.ErrorTexto)
                        }
                    }
                }
            }
            Texto("Si pierdes el teléfono y olvidas la contraseña, nadie puede abrir la copia.")
        }
    }

    if (recuperando) DialogoRecuperar(acciones, alCerrar = { recuperando = false; refrescar() })
    if (confirmarCero) {
        AlertDialog(
            onDismissRequest = { confirmarCero = false },
            title = { Text("¿Empezar de cero?") },
            text = { Text("Las copias que hay en el servidor ya no se podrán abrir. Desde hoy se guardan las de este teléfono.") },
            confirmButton = {
                TextButton(onClick = { confirmarCero = false; copiar(reemplazar = true) }) { Text("Empezar de cero", color = Marca.ErrorTexto) }
            },
            dismissButton = { TextButton(onClick = { confirmarCero = false }) { Text("Cancelar", color = Marca.Azul) } },
        )
    }
}

private enum class PasoRecuperar { CLAVE, AVISO, SEGURO, BAJANDO }

/**
 * Recuperar: pide la contraseña con la que se hizo la copia. Si el teléfono ya tiene datos, avisa cuántos
 * se borran y pregunta otra vez. Nada se toca hasta el final; si algo falla, los datos quedan como estaban.
 */
@Composable
fun DialogoRecuperar(acciones: AccionesCopia, alCerrar: () -> Unit, fecha: String? = null) {
    val alcance = rememberCoroutineScope()
    var paso by remember { mutableStateOf(PasoRecuperar.CLAVE) }
    var clave by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    // Hasta saber qué hay en el teléfono no se deja seguir: así nunca se saltan las confirmaciones.
    var datos by remember { mutableStateOf<DatosLocales?>(null) }
    LaunchedEffect(Unit) { datos = acciones.datosLocales() }
    val empenos = datos?.empenos ?: 0
    val prestamos = datos?.prestamos ?: 0

    fun bajar() {
        paso = PasoRecuperar.BAJANDO
        alcance.launch {
            val texto = clave.toCharArray()
            val fallo = acciones.recuperar(texto)
            texto.fill('\u0000')
            // Si quedó, la app se reinicia sola; si no, se vuelve a la contraseña con el motivo.
            if (fallo != null) {
                error = fallo
                paso = PasoRecuperar.CLAVE
            }
        }
    }

    val hayDatos = datos?.hayAlgo != false
    AlertDialog(
        onDismissRequest = { if (paso != PasoRecuperar.BAJANDO) alCerrar() },
        title = {
            Text(
                when (paso) {
                    PasoRecuperar.CLAVE -> "Recuperar una copia"
                    PasoRecuperar.AVISO -> "Se reemplazan los datos"
                    PasoRecuperar.SEGURO -> "¿Seguro?"
                    PasoRecuperar.BAJANDO -> "Recuperando…"
                },
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (paso) {
                    PasoRecuperar.CLAVE -> {
                        Texto(
                            (fecha?.let { "Tienes una copia del $it. " } ?: "") +
                                "Escribe la última contraseña que tuvo la app en el teléfono de la copia.",
                        )
                        Campo(
                            valor = clave,
                            alCambiar = { clave = it; error = null },
                            etiqueta = "Contraseña de la copia",
                            transformacion = PasswordVisualTransformation(),
                            teclado = KeyboardOptions(keyboardType = KeyboardType.Password),
                            error = error,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    PasoRecuperar.AVISO -> Texto(
                        "Se borran $empenos ${if (empenos == 1) "empeño" else "empeños"} y $prestamos " +
                            "${if (prestamos == 1) "préstamo" else "préstamos"} de este teléfono, con sus clientes, " +
                            "y quedan los de la copia.",
                    )
                    PasoRecuperar.SEGURO -> Texto("No se puede deshacer. La app se cierra y se abre de nuevo con la copia.")
                    PasoRecuperar.BAJANDO -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(color = Marca.Azul, strokeWidth = 2.dp, modifier = Modifier.heightIn(max = 24.dp))
                        Texto("Bajando la copia y las fotos. Puede tardar si el servidor estaba dormido.")
                    }
                }
            }
        },
        confirmButton = {
            if (paso != PasoRecuperar.BAJANDO) {
                TextButton(
                    enabled = datos != null,
                    onClick = {
                        when (paso) {
                            PasoRecuperar.CLAVE -> if (clave.isNotEmpty()) {
                                if (hayDatos) paso = PasoRecuperar.AVISO else bajar()
                            }
                            PasoRecuperar.AVISO -> paso = PasoRecuperar.SEGURO
                            PasoRecuperar.SEGURO -> bajar()
                            PasoRecuperar.BAJANDO -> Unit
                        }
                    },
                ) {
                    Text(
                        when (paso) {
                            PasoRecuperar.CLAVE -> "Recuperar"
                            PasoRecuperar.AVISO -> "Seguir"
                            else -> "Sí, reemplazar"
                        },
                        color = if (paso == PasoRecuperar.CLAVE) Marca.Azul else Marca.ErrorTexto,
                    )
                }
            }
        },
        dismissButton = {
            if (paso != PasoRecuperar.BAJANDO) TextButton(onClick = alCerrar) { Text("Cancelar", color = Marca.Azul) }
        },
    )
}

@Composable
private fun Texto(texto: String, fuerte: Boolean = false) {
    Text(
        texto,
        color = if (fuerte) Marca.GrisOscuro else Marca.Suave,
        style = if (fuerte) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodySmall,
    )
}

/** Al abrir la app en un teléfono sin datos y con una copia en el servidor, se ofrece recuperarla una vez. */
@Composable
fun OfertaRecuperar(acciones: AccionesCopia, clave: Any?) {
    var fecha by remember { mutableStateOf<String?>(null) }
    var recuperando by remember { mutableStateOf(false) }
    LaunchedEffect(clave) { fecha = acciones.paraOfrecer() }
    val f = fecha ?: return
    if (recuperando) {
        DialogoRecuperar(acciones, alCerrar = { recuperando = false; fecha = null }, fecha = f)
        return
    }
    AlertDialog(
        onDismissRequest = { acciones.noOfrecerMas(); fecha = null },
        title = { Text("Tienes una copia guardada") },
        text = { Texto("Hay una copia del $f en tu servidor. ¿Quieres recuperar tus empeños y préstamos?") },
        confirmButton = {
            TextButton(onClick = { acciones.noOfrecerMas(); recuperando = true }) { Text("Recuperar", color = Marca.Azul) }
        },
        dismissButton = {
            TextButton(onClick = { acciones.noOfrecerMas(); fecha = null }) { Text("Ahora no", color = Marca.Azul) }
        },
    )
}
