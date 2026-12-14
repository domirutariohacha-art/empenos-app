package com.empenos.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.empenos.app.red.PreguntasTelefono
import com.empenos.app.red.ResultadoPregunta
import com.empenos.app.ui.tema.Campo
import com.empenos.app.ui.registro.LogoNvidia
import com.empenos.app.ui.tema.Marca
import kotlinx.coroutines.launch

/** Quién responde las preguntas sobre teléfonos. Sin él, el botón no aparece. */
val LocalPreguntas = staticCompositionLocalOf<PreguntasTelefono?> { null }

private val PREGUNTAS_RAPIDAS = listOf(
    "¿Cuánta RAM y memoria trae?",
    "¿Qué reviso en Ajustes para saber si es original?",
    "¿Tiene NFC, 5G y carga rápida?",
)

private data class Conversacion(val pregunta: String, val resultado: ResultadoPregunta)

/** ¿Se puede preguntar? Hace falta el servidor y saber marca y modelo. */
@Composable
fun puedePreguntar(marca: String, modelo: String): Boolean =
    LocalPreguntas.current != null && marca.isNotBlank() && modelo.isNotBlank()

/** Fila para abrir las preguntas a la IA. */
@Composable
fun FilaPreguntarTelefono(activo: Boolean, alTocar: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clickable(enabled = activo, role = Role.Button, onClick = alTocar)
            .alpha(if (activo) 1f else 0.45f)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            // La IA que responde es la de NVIDIA: su ojo va a color, como en la lectura de fotos.
            Image(LogoNvidia, contentDescription = null, modifier = Modifier.width(32.dp).height(21.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                "Preguntar sobre este teléfono",
                color = Marca.Azul,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                if (activo) "Con IA de NVIDIA y la ficha de GSMArena" else "Primero hay que saber la marca y el modelo",
                color = Marca.Suave,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/** Botón y hoja juntos, para el detalle del empeño. */
@Composable
fun BotonPreguntarTelefono(marca: String, modelo: String, modifier: Modifier = Modifier) {
    if (!puedePreguntar(marca, modelo)) return
    var abierta by rememberSaveable { mutableStateOf(false) }
    FilaPreguntarTelefono(activo = true, alTocar = { abierta = true }, modifier = modifier)
    if (abierta) HojaPreguntasTelefono(marca, modelo, alCerrar = { abierta = false })
}

/** Hoja de preguntas. Si no hay servidor configurado, no muestra nada. */
@Composable
fun HojaPreguntasTelefono(marca: String, modelo: String, alCerrar: () -> Unit) {
    val preguntas = LocalPreguntas.current ?: return
    HojaPreguntas(marca.trim(), modelo.trim(), preguntas, alCerrar)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HojaPreguntas(marca: String, modelo: String, preguntas: PreguntasTelefono, alCerrar: () -> Unit) {
    val alcance = rememberCoroutineScope()
    val enlaces = LocalUriHandler.current
    val conversaciones = remember { mutableStateListOf<Conversacion>() }
    var texto by remember { mutableStateOf("") }
    var preguntando by remember { mutableStateOf<String?>(null) }
    val desplazamiento = rememberScrollState()
    LaunchedEffect(conversaciones.size, preguntando) { desplazamiento.animateScrollTo(desplazamiento.maxValue) }

    fun enviar(pregunta: String) {
        val limpia = pregunta.trim().take(500)
        if (limpia.isEmpty() || preguntando != null) return
        preguntando = limpia
        texto = ""
        alcance.launch {
            val resultado = preguntas.preguntar(marca, modelo, limpia)
            conversaciones += Conversacion(limpia, resultado)
            preguntando = null
        }
    }

    ModalBottomSheet(
        onDismissRequest = alCerrar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Marca.Blanco,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
            Text("$marca $modelo", color = Marca.GrisOscuro, style = MaterialTheme.typography.titleMedium)
            Text(
                "Cada pregunta consulta GSMArena (unos 20 pesos). La IA puede equivocarse: revisa lo importante en la fuente.",
                color = Marca.Suave,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(8.dp))
            Column(
                Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(desplazamiento)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                if (conversaciones.isEmpty() && preguntando == null) {
                    PREGUNTAS_RAPIDAS.forEach { rapida ->
                        Text(
                            rapida,
                            color = Marca.Azul,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) { enviar(rapida) }
                                .padding(vertical = 12.dp),
                        )
                    }
                }
                conversaciones.forEachIndexed { i, c ->
                    if (i > 0) HorizontalDivider(Modifier.padding(vertical = 10.dp), color = Marca.Linea)
                    Text(
                        c.pregunta,
                        color = Marca.GrisOscuro,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Spacer(Modifier.height(4.dp))
                    when (val r = c.resultado) {
                        is ResultadoPregunta.Respondida -> {
                            Text(r.respuesta, color = Marca.GrisOscuro, style = MaterialTheme.typography.bodyMedium)
                            // La licencia pide mostrar siempre la fuente con su enlace.
                            Text(
                                "Fuente: GSMArena · ${r.titulo}",
                                color = Marca.Azul,
                                style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.Underline),
                                modifier = Modifier.clickable(role = Role.Button, onClickLabel = "Abrir la ficha en GSMArena") {
                                    runCatching { enlaces.openUri(r.url) }
                                }.padding(vertical = 10.dp),
                            )
                        }
                        is ResultadoPregunta.NoRespondida ->
                            Text(r.motivo, color = Marca.ErrorTexto, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                preguntando?.let { pregunta ->
                    if (conversaciones.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = 10.dp), color = Marca.Linea)
                    Text(
                        pregunta,
                        color = Marca.GrisOscuro,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = Marca.Azul, strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Consultando GSMArena…", color = Marca.Suave, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Campo(
                valor = texto,
                alCambiar = { if (it.length <= 500) texto = it },
                etiqueta = "Tu pregunta",
                teclado = KeyboardOptions(imeAction = ImeAction.Send),
                acciones = KeyboardActions(onSend = { enviar(texto) }),
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { enviar(texto) },
                enabled = texto.isNotBlank() && preguntando == null,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(5.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Marca.Azul, contentColor = Marca.Blanco),
            ) { Text("Preguntar") }
        }
    }
}
