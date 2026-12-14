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
