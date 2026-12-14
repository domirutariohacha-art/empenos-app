package com.empenos.app.ui.fotos

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size

const val ZOOM_MINIMO = 1f
const val ZOOM_MAXIMO = 5f

fun limitarEscala(escala: Float): Float = escala.coerceIn(ZOOM_MINIMO, ZOOM_MAXIMO)

/**
 * La foto se muestra ajustada al contenedor (sin recortar). Con zoom, solo se puede mover hasta
 * que su borde toque el del contenedor: nunca se ve espacio vacío al lado de la foto.
 */
fun limitarDesplazamiento(escala: Float, desplazamiento: Offset, contenedor: Size, imagen: Size): Offset {
    if (imagen.width <= 0f || imagen.height <= 0f) return Offset.Zero
    val ajuste = minOf(contenedor.width / imagen.width, contenedor.height / imagen.height)
    val ancho = imagen.width * ajuste * escala
    val alto = imagen.height * ajuste * escala
    val maxX = maxOf(0f, (ancho - contenedor.width) / 2f)
    val maxY = maxOf(0f, (alto - contenedor.height) / 2f)
    // "+ 0f" convierte un -0 en 0.
    return Offset(desplazamiento.x.coerceIn(-maxX, maxX) + 0f, desplazamiento.y.coerceIn(-maxY, maxY) + 0f)
}
