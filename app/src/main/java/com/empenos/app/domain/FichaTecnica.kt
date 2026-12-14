package com.empenos.app.domain

/*
 * Ficha técnica del teléfono (procesador, pantalla, batería...), sacada de imei.info.
 * Se guarda como texto: una característica por línea, "Etiqueta<TAB>Valor".
 */

private fun limpiar(texto: String) = texto.replace(Regex("[\\t\\r\\n]+"), " ").trim()

fun escribirFichaTecnica(ficha: List<Pair<String, String>>): String? =
    ficha.filter { it.first.isNotBlank() && it.second.isNotBlank() }
        .joinToString("\n") { (etiqueta, valor) -> "${limpiar(etiqueta)}\t${limpiar(valor)}" }
        .ifBlank { null }

fun leerFichaTecnica(texto: String?): List<Pair<String, String>> =
    texto.orEmpty().lines().mapNotNull { linea ->
        val partes = linea.split('\t', limit = 2)
        if (partes.size == 2 && partes[0].isNotBlank()) partes[0] to partes[1] else null
    }

/** Una línea corta para reconocer el teléfono: procesador, pantalla, batería y año de lanzamiento. */
fun resumenFichaTecnica(ficha: List<Pair<String, String>>): String {
    fun valor(inicio: String) = ficha.firstOrNull { it.first.lowercase().startsWith(inicio) }?.second?.trim()
    val pantalla = valor("pantalla")?.let { p ->
        Regex("^(\\S+).*\\(([\\d.]+)\\)").find(p)?.let { "${it.groupValues[1]} ${it.groupValues[2]}\"" } ?: p
    }
    val bateria = valor("batería")?.let { b -> Regex("(\\d+)\\s*mah", RegexOption.IGNORE_CASE).find(b)?.let { "${it.groupValues[1]} mAh" } ?: b }
    val lanzado = valor("lanzado")?.let { l -> Regex("\\d{4}").findAll(l).lastOrNull()?.value ?: l }
    return listOfNotNull(valor("chipset"), pantalla, bateria, lanzado).filter { it.isNotBlank() }.joinToString(" · ")
}
