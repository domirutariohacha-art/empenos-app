package com.empenos.app.ui.registro

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.empenos.app.ui.tema.Iconos

private val Fondo = Color(0xFF0B0F14)
private val Velo = Color(0xB3000000)
private val TextoClaro = Color.White
private val TextoSecundario = Color(0xD9FFFFFF)

/**
 * Escáner del IMEI a pantalla completa: la cámara de fondo, un recuadro para el código de barras,
 * linterna y botón para cerrar. Los textos van en blanco sobre un velo oscuro para que se lean.
 */
@Composable
fun PantallaEscaner(alDetectar: (String) -> Unit, alCerrar: () -> Unit) {
    var linterna by remember { mutableStateOf(false) }
    var hayLinterna by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = alCerrar,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Fondo)) {
            EscanerImei(
                onImeiDetectado = alDetectar,
                modifier = Modifier.fillMaxSize(),
                linterna = linterna,
                alSaberSiHayLinterna = { hayLinterna = it },
            )

            // Recuadro ancho y bajo: el código de barras del IMEI es alargado.
            val anchoMarco = maxWidth * 0.84f
            val altoMarco = anchoMarco * 0.42f
            val arribaMarco = maxHeight * 0.36f
            VeloConRecuadro(arribaMarco.value, anchoMarco.value, altoMarco.value)

            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = alCerrar, modifier = Modifier.size(48.dp)) {
                        Icon(Iconos.Cerrar, contentDescription = "Cerrar el escáner", tint = TextoClaro)
                    }
                    Text(
                        "Escanear IMEI",
                        color = TextoClaro,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f).padding(start = 4.dp),
                    )
                    if (hayLinterna) {
                        IconButton(onClick = { linterna = !linterna }, modifier = Modifier.size(48.dp)) {
                            Icon(
                                Iconos.Linterna,
                                contentDescription = if (linterna) "Apagar la linterna" else "Prender la linterna",
                                tint = if (linterna) Color(0xFFFFD54F) else TextoClaro,
                            )
                        }
                    }
                }
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .offset(y = arribaMarco + altoMarco + 24.dp)
                    .padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    "Pon el código de barras del IMEI dentro del recuadro",
                    color = TextoClaro,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    textAlign = TextAlign.Center,
                )
                Text(
                    "Sirve el de la caja, la bandeja de la SIM o la pantalla que sale al marcar *#06#. Se lee solo.",
                    color = TextoSecundario,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }

            OutlinedButton(
                onClick = alCerrar,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .systemBarsPadding()
                    .padding(bottom = 24.dp, start = 28.dp, end = 28.dp)
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(5.dp),
                border = BorderStroke(1.dp, TextoSecundario),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextoClaro),
            ) { Text("Escribirlo a mano") }
        }
    }
}

/** Oscurece todo menos el recuadro, le pone esquinas blancas y una línea que lo recorre. */
@Composable
private fun VeloConRecuadro(arribaDp: Float, anchoDp: Float, altoDp: Float) {
    val recorrido by rememberInfiniteTransition(label = "linea").animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Reverse),
        label = "linea",
    )
    Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        val ancho = anchoDp.dp.toPx()
        val alto = altoDp.dp.toPx()
        val origen = Offset((size.width - ancho) / 2f, arribaDp.dp.toPx())
        val radio = CornerRadius(5.dp.toPx())

        drawRect(Velo)
        drawRoundRect(Color.Transparent, origen, Size(ancho, alto), radio, blendMode = BlendMode.Clear)

        val largo = 28.dp.toPx()
        val trazo = 4.dp.toPx()
        val esquinas = Path().apply {
            val (x, y) = origen
            val x2 = x + ancho
            val y2 = y + alto
            moveTo(x, y + largo); lineTo(x, y); lineTo(x + largo, y)
            moveTo(x2 - largo, y); lineTo(x2, y); lineTo(x2, y + largo)
            moveTo(x2, y2 - largo); lineTo(x2, y2); lineTo(x2 - largo, y2)
            moveTo(x + largo, y2); lineTo(x, y2); lineTo(x, y2 - largo)
        }
        drawPath(esquinas, Color.White, style = Stroke(trazo, cap = StrokeCap.Round))

        val yLinea = origen.y + alto * recorrido
        drawLine(
            Color.White.copy(alpha = 0.7f),
            Offset(origen.x + 12.dp.toPx(), yLinea),
            Offset(origen.x + ancho - 12.dp.toPx(), yLinea),
            strokeWidth = 2.dp.toPx(),
        )
    }
}
