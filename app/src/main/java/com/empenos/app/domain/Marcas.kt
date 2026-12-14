package com.empenos.app.domain

import java.text.Normalizer

/** Marcas comunes en Colombia por tipo de artículo. Es solo una ayuda: se puede escribir cualquier otra. */
private val CATALOGO = mapOf(
    "CELULAR" to listOf(
        "Samsung", "Xiaomi", "Motorola", "Apple", "Huawei", "Oppo", "Tecno", "Infinix",
        "Realme", "Honor", "Vivo", "ZTE", "Nokia", "Alcatel", "Google", "OnePlus",
    ),
    "MOTO" to listOf(
        "Yamaha", "AKT", "Bajaj", "Honda", "Suzuki", "TVS", "Hero", "Victory",
        "Kawasaki", "KTM", "Auteco", "Kymco", "Royal Enfield", "Benelli",
    ),
    "BICICLETA" to listOf(
        "GW", "Specialized", "Trek", "Giant", "Scott", "Cannondale", "Optimus",
        "Merida", "Orbea", "Shimano", "Bianchi", "Venzo",
    ),
)

private const val MAXIMO = 5

/** Quita tildes y pasa a minúscula, para comparar "Ñapa" con "napa" o "HUA" con "Huawei". */
private fun clave(texto: String): String =
    Normalizer.normalize(texto.trim(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "")
        .lowercase()

/**
 * Sugerencias para el campo de marca: primero las que ya se han usado en este tipo,
 * luego las del catálogo. Las que empiezan por lo escrito van antes que las que solo lo contienen.
 */
fun sugerirMarcas(tipo: String, escrito: String, usadas: List<String>): List<String> {
    val buscado = clave(escrito)
    val todas = (usadas + CATALOGO[tipo].orEmpty())
        .filter { it.isNotBlank() }
        .distinctBy { clave(it) }
    if (todas.any { clave(it) == buscado }) return emptyList()
    val empiezan = todas.filter { clave(it).startsWith(buscado) }
    val contienen = todas.filter { buscado.isNotEmpty() && clave(it).contains(buscado) && it !in empiezan }
    return (empiezan + contienen).take(MAXIMO)
}

/**
 * Deja la marca escrita siempre igual: si ya se conoce, como está en el catálogo o como se usó antes;
 * si es nueva, sin espacios de más y con mayúscula inicial en cada palabra.
 */
fun normalizarMarca(escrito: String, tipo: String, usadas: List<String>): String {
    val limpio = escrito.trim().replace(Regex("\\s+"), " ")
    val conocida = (usadas + CATALOGO[tipo].orEmpty()).firstOrNull { clave(it) == clave(limpio) }
    return conocida ?: limpio.split(" ").joinToString(" ") { palabra ->
        palabra.replaceFirstChar { it.uppercase() }
    }
}
