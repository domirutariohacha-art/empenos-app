package com.empenos.app.ui.tema

import java.text.Normalizer

/**
 * Marcas cuyo logo ya trae el nombre escrito (Samsung, Tecno, Poco…). En los botones de marca
 * se muestra solo el logo, sin repetir el nombre al lado. Los logos que son solo un símbolo
 * (la M de Motorola, la H de Honda, la manzana) sí llevan el nombre.
 */
object LogosConNombre {
    private val CLAVES = setOf(
        // Celulares
        "samsung", "oppo", "honor", "vivo", "nokia", "lenovo", "asus", "sony", "lg", "fairphone",
        "htc", "cat", "caterpillar", "panasonic", "siemens", "tecno", "zte", "poco", "redmi",
        "infinix", "alcatel",
        // Motos
        "ktm", "bajaj", "hero", "keeway", "sym", "cfmoto", "royalenfield", "akt", "aktelectric", "auteco",
        // Pagos
        "visa",
    )

    /** true si la marca tiene logo y ese logo ya dice el nombre. */
    fun incluye(marca: String): Boolean = clave(marca) in CLAVES && tieneLogo(marca)

    /** true si la marca tiene logo, de trazo o de imagen. */
    fun tieneLogo(marca: String): Boolean =
        marca.isNotBlank() && (IconosMarca.de(marca) != null || LogosImagen.deMarca(marca) != null)

    private fun clave(texto: String): String =
        Normalizer.normalize(texto.trim().lowercase(), Normalizer.Form.NFD)
            .replace(Regex("[^a-z0-9]"), "")
}
