package com.empenos.app.ui.tema

import kotlin.math.pow

/** Gris oscuro del manual (#1F2933), para logos que son blancos o casi blancos. */
const val GRIS_OSCURO_LOGO: Int = 0xFF1F2933.toInt()

/**
 * Color con el que se pinta un logo sobre fondo blanco. Si el color oficial es casi blanco
 * (por ejemplo Sony), no se vería: se pinta en gris oscuro. Los demás quedan con su color.
 */
fun colorVisible(color: Int): Int {
    fun canal(desplazamiento: Int): Double {
        val c = ((color shr desplazamiento) and 0xFF) / 255.0
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
    val luminancia = 0.2126 * canal(16) + 0.7152 * canal(8) + 0.0722 * canal(0)
    return if (luminancia > 0.85) GRIS_OSCURO_LOGO else color
}
