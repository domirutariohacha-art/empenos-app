package com.empenos.app.ui.fotos

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.empenos.app.fotos.LADO_FOTO
import com.empenos.app.ui.tema.Iconos
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Fondo = Color(0xFF0B0F14)
private val TextoSecundario = Color(0xD9FFFFFF)
private val FormatoFecha = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.forLanguageTag("es-CO"))

/**
 * Fotos en pantalla completa. Se pasa de una a otra deslizando; pellizcar o tocar dos veces hace zoom
 * (hasta 5x) y la foto no se sale de sus bordes. Con zoom, deslizar mueve la foto en vez de cambiarla.
 */
@Composable
fun VisorFotos(
    archivos: List<File>,
    inicial: Int,
    alCerrar: () -> Unit,
    fechas: List<Long?> = emptyList(),
    alPortada: ((Int) -> Unit)? = null,
) {
    if (archivos.isEmpty()) return
    val paginas = rememberPagerState(initialPage = inicial.coerceIn(0, archivos.lastIndex)) { archivos.size }
    // Escala de cada página: con zoom puesto, el pager no se desliza.
    val escalas = remember { mutableStateMapOf<Int, Float>() }

    Dialog(
        onDismissRequest = alCerrar,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize().background(Fondo)) {
            HorizontalPager(
                state = paginas,
                userScrollEnabled = (escalas[paginas.currentPage] ?: 1f) <= 1f,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize(),
            ) { pagina ->
                FotoConZoom(archivos[pagina], alCambiarEscala = { escalas[pagina] = it })
            }

            Column(Modifier.fillMaxWidth().systemBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = alCerrar, modifier = Modifier.size(48.dp)) {
                        Icon(Iconos.Cerrar, contentDescription = "Cerrar", tint = Color.White)
                    }
                    Text(
                        "${paginas.currentPage + 1} de ${archivos.size}",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    if (alPortada != null) {
                        if (paginas.currentPage == 0) {
                            Text("Portada", color = TextoSecundario, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 16.dp))
                        } else {
                            TextButton(onClick = { alPortada(paginas.currentPage) }) {
                                Text("Usar como portada", color = Color.White)
                            }
                        }
                    }
                }
            }
            fechas.getOrNull(paginas.currentPage)?.let { milis ->
                Text(
                    "Tomada el " + FormatoFecha.format(Instant.ofEpochMilli(milis).atZone(ZoneId.systemDefault())),
                    color = TextoSecundario,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(bottom = 20.dp),
                )
            }
        }
    }
}

@Composable
private fun FotoConZoom(archivo: File, alCambiarEscala: (Float) -> Unit) {
    val imagen by imagenDeArchivo(archivo, LADO_FOTO)
    var contenedor by remember { mutableStateOf(Size.Zero) }
    var escala by remember { mutableFloatStateOf(1f) }
    var desplazamiento by remember { mutableStateOf(Offset.Zero) }
    val actual = imagen
    val tamanoImagen = actual?.let { Size(it.width.toFloat(), it.height.toFloat()) } ?: Size.Zero

    fun aplicar(nuevaEscala: Float, nuevoDesplazamiento: Offset) {
        escala = limitarEscala(nuevaEscala)
        desplazamiento = limitarDesplazamiento(escala, nuevoDesplazamiento, contenedor, tamanoImagen)
        alCambiarEscala(escala)
    }

    Box(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { contenedor = Size(it.width.toFloat(), it.height.toFloat()) }
            .pointerInput(actual) {
                detectTapGestures(onDoubleTap = { punto ->
                    if (escala > 1f) {
                        aplicar(1f, Offset.Zero)
                    } else {
                        // Acerca hacia donde se tocó.
                        val centro = Offset(contenedor.width / 2f, contenedor.height / 2f)
                        aplicar(2.5f, (centro - punto) * 1.5f)
                    }
                })
            }
            .pointerInput(actual) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val evento = awaitPointerEvent()
                        val dedos = evento.changes.count { it.pressed }
                        // Con un dedo y sin zoom no se toca nada: así el pager cambia de foto.
                        if (dedos >= 2 || escala > 1f) {
                            val zoom = evento.calculateZoom()
                            val nueva = limitarEscala(escala * zoom)
                            val factor = if (escala == 0f) 1f else nueva / escala
                            aplicar(nueva, desplazamiento * factor + evento.calculatePan())
                            evento.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (evento.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (actual == null) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(32.dp))
        } else {
            Image(
                actual,
                contentDescription = "Foto del artículo",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    scaleX = escala
                    scaleY = escala
                    translationX = desplazamiento.x
                    translationY = desplazamiento.y
                },
            )
        }
    }
}
