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
    val Opciones = linea("opciones", "M12 5h.01M12 12h.01M12 19h.01")
    val Lista = linea("lista", "M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01")
    val Menu = linea("menu", "M4 6h16M4 12h16M4 18h16")
    val Plata = linea("plata", "M3 7h18v10H3zM12 9.5a2.5 2.5 0 1 0 0 5a2.5 2.5 0 1 0 0-5M6 10v4M18 10v4")
    val Buscar = linea("buscar", "M11 19a8 8 0 1 0 0-16 8 8 0 0 0 0 16Z", "m21 21-4.3-4.3")
    val Alerta = linea("alerta", "M12 8v5", "M12 17h.01", "M10.3 3.9 2.4 18a2 2 0 0 0 1.7 3h15.8a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0Z")
    val Check = linea("check", "m5 12 5 5 9-10")
    val Flecha = linea("flecha", "m6 9 6 6 6-6")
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

    val Imagen = linea(
        "imagen",
        "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2Z",
        "M9 10a1.5 1.5 0 1 0 0-3 1.5 1.5 0 0 0 0 3Z",
        "m21 15-5-5L5 21",
    )

    val Linterna = linea("linterna", "M13 2 4 14h7l-1 8 9-12h-7l1-8Z")

    val Camara = linea(
        "camara",
        "M14.5 4h-5L7 7H4a2 2 0 0 0-2 2v9a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2V9a2 2 0 0 0-2-2h-3l-2.5-3Z",
        "M12 16a3 3 0 1 0 0-6 3 3 0 0 0 0 6Z",
    )

    val Candado = linea(
        "candado",
        "M6 11h12a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2Z",
        "M8 11V7a4 4 0 0 1 8 0v4",
        "M12 15v2",
    )
    val Huella = linea(
        "huella",
        "M6.5 19.5c1.5-2 2.5-4.5 2.5-7.5a3 3 0 0 1 6 0c0 1-.1 2-.3 3",
        "M12 12c0 3.5-1 6.5-3 9",
        "M14.5 18.5c-.3 1-.7 2-1.2 2.9",
        "M4.5 15.5A10 10 0 0 0 5 12a7 7 0 0 1 12.2-4.7",
        "M19 10.5c.3 1 .3 2.2.1 3.9",
    )
    val Ojo = linea(
        "ojo",
        "M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z",
        "M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6Z",
    )
    val OjoTachado = linea(
        "ojo-tachado",
        "M9.9 5.2A9.7 9.7 0 0 1 12 5c6.5 0 10 7 10 7a17 17 0 0 1-2.2 3.2",
        "M6.6 6.6A17 17 0 0 0 2 12s3.5 7 10 7a9.6 9.6 0 0 0 5.4-1.6",
        "M9.9 9.9a3 3 0 0 0 4.2 4.2",
        "M3 3l18 18",
    )

    /** Persona con un más: escoger a alguien de los contactos. */
    val Contacto = linea("contacto", "M14 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8Z", "M6 21v-1a6 6 0 0 1 6-6h4a6 6 0 0 1 6 6v1", "M5 6v6M2 9h6")

    // Para los artículos cuya marca no tiene logo.
    val Celular = linea("celular", "M8 2.5h8a2 2 0 0 1 2 2v15a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2v-15a2 2 0 0 1 2-2Z", "M11 18.5h2")
    val Moto = linea(
        "moto",
        "M5 19a3 3 0 1 0 0-6 3 3 0 0 0 0 6Z",
        "M19 19a3 3 0 1 0 0-6 3 3 0 0 0 0 6Z",
        "M8 16h6l3-5",
        "M4 12h5l2 2h4l1-3",
        "M16 7h2l1 2-2.5 1.5",
        "M3.5 9.5h4",
    )
    val Bicicleta = linea(
        "bicicleta",
        "M5.5 19a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7Z",
        "M18.5 19a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7Z",
        "M5.5 15.5 9 9h6.5l3 6.5",
        "M9 9l3.5 6.5 3-6.5",
        "M8 6.5h3",
        "M15.5 9 14.8 6h2",
    )

    /** Ícono del tipo de artículo (CELULAR, MOTO, BICICLETA), o null si el tipo no se conoce. */
    fun deTipo(tipo: String): ImageVector? = when (tipo) {
        "CELULAR" -> Celular
        "MOTO" -> Moto
        "BICICLETA" -> Bicicleta
        else -> null
    }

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
