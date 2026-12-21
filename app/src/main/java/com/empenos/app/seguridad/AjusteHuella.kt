package com.empenos.app.seguridad

/** Cómo se ve el interruptor de la huella en Más. */
data class AjusteHuella(val prendido: Boolean, val sePuedeTocar: Boolean, val detalle: String)

/**
 * [activa]: la persona la prendió en la app. [hayHuella]: el teléfono tiene al menos una huella guardada.
 * Sin huella en el teléfono no se puede prender, y se ve apagada aunque antes estuviera prendida.
 */
fun ajusteHuella(activa: Boolean, hayHuella: Boolean): AjusteHuella = when {
    !hayHuella -> AjusteHuella(false, false, "Primero guarda una huella en los ajustes del teléfono")
    activa -> AjusteHuella(true, true, "La app se abre con tu huella. La contraseña sigue sirviendo")
    else -> AjusteHuella(false, true, "Abre la app con tu huella en vez de la contraseña")
}
