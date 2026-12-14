package com.empenos.app.ui.registro

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.empenos.app.ui.tema.Marca
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Agrega [nuevo] al patrón. Como en Android, si la línea pasa justo por encima de un punto
 * que aún no se usó (de 0 a 2 pasa por 1), ese punto se agrega primero.
 */
fun agregarPunto(puntos: List<Int>, nuevo: Int): List<Int> {
    if (nuevo in puntos) return puntos
    val ultimo = puntos.lastOrNull() ?: return listOf(nuevo)
    val (f1, c1) = ultimo / 3 to ultimo % 3
    val (f2, c2) = nuevo / 3 to nuevo % 3
    val enMedio = if ((f1 + f2) % 2 == 0 && (c1 + c2) % 2 == 0 && (abs(f1 - f2) == 2 || abs(c1 - c2) == 2)) {
        ((f1 + f2) / 2) * 3 + (c1 + c2) / 2
    } else {
        null
    }
    return if (enMedio != null && enMedio !in puntos) puntos + enMedio + nuevo else puntos + nuevo
}

/** El punto (0 a 8) que está bajo el dedo, solo si se tocó cerca de su centro. */
fun puntoTocado(x: Float, y: Float, lado: Float): Int? {
    val celda = lado / 3
    val columna = (x / celda).toInt().coerceIn(0, 2)
    val fila = (y / celda).toInt().coerceIn(0, 2)
    val cx = celda * columna + celda / 2
    val cy = celda * fila + celda / 2
    return if (hypot(x - cx, y - cy) <= celda * 0.3f) fila * 3 + columna else null
}

/**
 * Cuadrícula de 3x3 para el patrón. Con [alCambiar] se dibuja con el dedo; sin él solo se muestra.
 * Con 4 puntos o más queda fija: así desplazar el formulario no la borra.
 * Con [numerar] cada punto usado lleva su orden (1, 2, 3...), para poder repetirlo en el teléfono.
 */
@Composable
fun CuadriculaPatron(
    puntos: List<Int>,
    modifier: Modifier = Modifier,
    alCambiar: ((List<Int>) -> Unit)? = null,
    numerar: Boolean = false,
) {
    val actuales by rememberUpdatedState(puntos)
    var dedo by remember { mutableStateOf<Offset?>(null) }
    val medidor = rememberTextMeasurer()
    val descripcion = if (puntos.isEmpty()) "Cuadrícula del patrón, sin dibujar"
    else "Patrón de ${puntos.size} puntos: " + puntos.joinToString(", ") { "${it + 1}" }

    var base = modifier.widthIn(max = 260.dp).fillMaxWidth().aspectRatio(1f).semantics { contentDescription = descripcion }
    if (alCambiar != null) {
        base = base.pointerInput(Unit) {
            // Como en Android: el primer punto cuenta desde que el dedo toca, sin esperar a que se mueva.
            awaitEachGesture {
                val lado = size.width.toFloat()
                val abajo = awaitFirstDown()
                // Un patrón ya completo no se toca sin querer al desplazar la pantalla: se cambia con "Borrar".
                if (actuales.size >= 4) return@awaitEachGesture
                abajo.consume()
                dedo = abajo.position
                alCambiar(puntoTocado(abajo.position.x, abajo.position.y, lado)?.let { listOf(it) } ?: emptyList())
                drag(abajo.id) { cambio ->
                    cambio.consume()
                    val punto = cambio.position
                    dedo = punto
                    puntoTocado(punto.x, punto.y, lado)?.let { tocado ->
                        val siguiente = agregarPunto(actuales, tocado)
                        if (siguiente != actuales) alCambiar(siguiente)
                    }
                }
                dedo = null
            }
        }
    }

    Canvas(base) {
        val celda = size.width / 3
        fun centro(p: Int) = Offset(celda * (p % 3) + celda / 2, celda * (p / 3) + celda / 2)
        val grosor = 6.dp.toPx()
        // Líneas del patrón, y la que sigue al dedo mientras se dibuja.
        puntos.zipWithNext { a, b -> drawLine(Marca.Azul, centro(a), centro(b), grosor, StrokeCap.Round) }
        val ultimo = puntos.lastOrNull()
        val posicion = dedo
        if (ultimo != null && posicion != null) {
            drawLine(Marca.Azul.copy(alpha = 0.4f), centro(ultimo), posicion, grosor, StrokeCap.Round)
        }
        for (p in 0..8) {
            val usado = p in puntos
            drawCircle(if (usado) Marca.Azul else Marca.BordeCampo, radius = if (usado) 14.dp.toPx() else 9.dp.toPx(), center = centro(p))
            if (usado) drawCircle(Marca.Blanco, radius = 14.dp.toPx(), center = centro(p), style = Stroke(2.dp.toPx()))
            if (usado && numerar) numero(medidor, "${puntos.indexOf(p) + 1}", centro(p))
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.numero(medidor: TextMeasurer, texto: String, centro: Offset) {
    val medida = medidor.measure(texto, TextStyle(color = Marca.Blanco, fontSize = 13.sp, fontWeight = FontWeight.Bold))
    drawText(medida, topLeft = Offset(centro.x - medida.size.width / 2f, centro.y - medida.size.height / 2f))
}
