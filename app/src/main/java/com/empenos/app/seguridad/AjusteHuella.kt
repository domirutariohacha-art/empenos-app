package com.empenos.app.seguridad

/** Cómo se ve el interruptor de la huella (o del patrón) en Más. */
data class AjusteHuella(val prendido: Boolean, val sePuedeTocar: Boolean, val detalle: String, val titulo: String)

/**
 * [activa]: la persona la prendió en la app. [hayHuella]: el teléfono tiene cómo desbloquearse (huella, y
 * desde Android 11 también patrón o PIN). [conPatron]: el teléfono deja usar el patrón además de la huella.
 * Sin eso no se puede prender, y se ve apagada aunque antes estuviera prendida.
 */
fun ajusteHuella(activa: Boolean, hayHuella: Boolean, conPatron: Boolean = false): AjusteHuella {
    val titulo = if (conPatron) "Entrar con huella o patrón" else "Entrar con huella"
    val como = if (conPatron) "tu huella o el patrón del teléfono" else "tu huella"
    return when {
        !hayHuella -> AjusteHuella(
            false, false,
            if (conPatron) "Primero pon un patrón, PIN o huella en el teléfono" else "Primero guarda una huella en los ajustes del teléfono",
            titulo,
        )
        activa -> AjusteHuella(true, true, "La app se abre con $como. La contraseña sigue sirviendo", titulo)
        else -> AjusteHuella(false, true, "Abre la app con $como en vez de la contraseña", titulo)
    }
}
