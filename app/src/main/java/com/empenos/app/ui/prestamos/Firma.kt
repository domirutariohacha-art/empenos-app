package com.empenos.app.ui.prestamos

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.empenos.app.ui.tema.Marca
import java.io.File

private const val COLOR_TRAZO = 0xFF1F2933.toInt()
private const val GROSOR = 6f

/**
 * Guarda la firma como PNG con fondo transparente. Si no hay ningún trazo de dos puntos o más
 * (un toque suelto no es firma), no guarda nada y devuelve null.
 */
fun guardarFirma(trazos: List<List<Offset>>, ancho: Int, alto: Int, salida: File): File? {
    val validos = trazos.filter { it.size >= 2 }
    if (validos.isEmpty() || ancho <= 0 || alto <= 0) return null
    val imagen = Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888)
    val pincel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = COLOR_TRAZO
        style = Paint.Style.STROKE
        strokeWidth = GROSOR
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val lienzo = Canvas(imagen)
    validos.forEach { lienzo.drawPath(camino(it), pincel) }
    salida.parentFile?.mkdirs()
    salida.outputStream().use { imagen.compress(Bitmap.CompressFormat.PNG, 100, it) }
    imagen.recycle()
    return salida
}

private fun camino(puntos: List<Offset>) = Path().apply {
    moveTo(puntos.first().x, puntos.first().y)
    puntos.drop(1).forEach { lineTo(it.x, it.y) }
}

/** Ventana para firmar con el dedo. Al tocar Listo entrega los trazos y el tamaño del lienzo. */
@Composable
fun PanelFirma(alListo: (List<List<Offset>>, Int, Int) -> Unit, alCancelar: () -> Unit) {
    val trazos = remember { mutableStateListOf<List<Offset>>() }
    var actual by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var ancho by remember { mutableStateOf(0) }
    var alto by remember { mutableStateOf(0) }
    val redondeo = RoundedCornerShape(5.dp)

    Dialog(onDismissRequest = alCancelar) {
        Column(
            Modifier.background(Color.White, redondeo).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Firma con el dedo", color = Marca.GrisOscuro)
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .border(1.dp, Marca.Linea, redondeo)
                    .onSizeChanged { ancho = it.width; alto = it.height }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { actual = listOf(it) },
                            onDrag = { cambio, _ -> actual = actual + cambio.position },
                            onDragEnd = { trazos.add(actual); actual = emptyList() },
                            onDragCancel = { trazos.add(actual); actual = emptyList() },
                        )
                    },
            ) {
                val estilo = Stroke(width = GROSOR, cap = StrokeCap.Round, join = StrokeJoin.Round)
                (trazos + listOf(actual)).filter { it.size >= 2 }.forEach { t ->
                    val p = androidx.compose.ui.graphics.Path().apply {
                        moveTo(t.first().x, t.first().y)
                        t.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    drawPath(p, Marca.GrisOscuro, style = estilo)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { trazos.clear() }) { Text("Borrar", color = Marca.Azul) }
                TextButton(onClick = alCancelar) { Text("Cancelar", color = Marca.Azul) }
                Button(
                    onClick = { alListo(trazos.toList(), ancho, alto) },
                    enabled = trazos.any { it.size >= 2 },
                    shape = redondeo,
                    colors = ButtonDefaults.buttonColors(containerColor = Marca.Azul, contentColor = Color.White),
                    modifier = Modifier.weight(1f),
                ) { Text("Listo") }
            }
        }
    }
}
