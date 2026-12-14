package com.empenos.app.ui.tema

import com.empenos.app.R
import java.text.Normalizer

/**
 * Logos que solo existen como imagen (PNG en res/drawable-nodpi), no como trazo.
 * Van dentro de la app, así que se ven sin internet. Si una marca tiene imagen, gana sobre el trazo.
 */
object LogosImagen {
    private val MARCAS = mapOf(
        "bera" to R.drawable.logo_bera,
        "empirekeeway" to R.drawable.logo_empire_keeway,
        "empire" to R.drawable.logo_empire_keeway,
        "aktelectric" to R.drawable.logo_akt_electric,
        "infinix" to R.drawable.logo_infinix,
        "alcatel" to R.drawable.logo_alcatel,
        // El de Honor a color; el de Simple Icons es negro.
        "honor" to R.drawable.logo_honor,
    )

    /** Modelos de moto con logo propio; se reconocen por cómo empieza el modelo ("NKD 125" -> "nkd"). */
    private val MODELOS = listOf(
        "nkd" to R.drawable.logo_nkd125,
        "ttr" to R.drawable.logo_ttr200,
        "cr4" to R.drawable.logo_cr4,
    )

    fun deMarca(marca: String): Int? = MARCAS[clave(marca)]

    fun deModelo(modelo: String): Int? {
        val buscado = clave(modelo)
        if (buscado.isEmpty()) return null
        return MODELOS.firstOrNull { (inicio, _) -> buscado.startsWith(inicio) }?.second
    }

    private fun clave(texto: String): String =
        Normalizer.normalize(texto.trim().lowercase(), Normalizer.Form.NFD)
            .replace(Regex("[^a-z0-9]"), "")
}
