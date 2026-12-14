package com.empenos.app.ui.tema

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Íconos de línea del manual: rejilla 24x24, trazo de 2, puntas y uniones redondeadas.
 * El color lo pone el Icon (tint), así que siguen el color del texto.
 */
object Iconos {
    val Mas = linea("mas", "M12 5v14M5 12h14")
    val Lista = linea("lista", "M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01")
    val Buscar = linea("buscar", "M11 19a8 8 0 1 0 0-16 8 8 0 0 0 0 16Z", "m21 21-4.3-4.3")
    val Alerta = linea("alerta", "M12 8v5", "M12 17h.01", "M10.3 3.9 2.4 18a2 2 0 0 0 1.7 3h15.8a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0Z")
    val Check = linea("check", "m5 12 5 5 9-10")
    val Cerrar = linea("cerrar", "M5 5l14 14M19 5L5 19")
    val Reloj = linea("reloj", "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18Z", "M12 7v5l3 2")
    val Calendario = linea(
        "calendario",
        "M8 2v4M16 2v4M3 10h18",
        "M5 4h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2Z",
    )
    val Escanear = linea(
        "escanear",
        "M3 7V5a2 2 0 0 1 2-2h2M17 3h2a2 2 0 0 1 2 2v2M21 17v2a2 2 0 0 1-2 2h-2M7 21H5a2 2 0 0 1-2-2v-2",
        "M7 8v8M10.5 8v8M14 8v8M17 8v8",
    )

    val Camara = linea(
        "camara",
        "M14.5 4h-5L7 7H4a2 2 0 0 0-2 2v9a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2V9a2 2 0 0 0-2-2h-3l-2.5-3Z",
        "M12 16a3 3 0 1 0 0-6 3 3 0 0 0 0 6Z",
    )

    private fun linea(nombre: String, vararg trazos: String): ImageVector {
        val constructor = ImageVector.Builder(
            name = nombre,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        )
        trazos.forEach { d ->
            constructor.addPath(
                pathData = addPathNodes(d),
                stroke = SolidColor(androidx.compose.ui.graphics.Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return constructor.build()
    }
}
