package com.empenos.app.domain

import java.text.Normalizer

/** Marcas comunes en Colombia por tipo de artículo. Es solo una ayuda: se puede escribir cualquier otra. */
private val CATALOGO = mapOf(
    "CELULAR" to listOf(
        "Samsung", "Xiaomi", "Motorola", "Apple", "Huawei", "Oppo", "Tecno", "Infinix",
        "Realme", "Honor", "Vivo", "ZTE", "Nokia", "Alcatel", "Google", "OnePlus",
        "Redmi", "Poco", "Itel", "Hyundai", "Lenovo", "Asus", "Sony", "LG", "TCL", "Nubia",
        "Nothing", "Blackview", "Ulefone", "Doogee", "Oukitel", "Meizu", "HTC", "CAT",
    ),
    "MOTO" to listOf(
        "Yamaha", "AKT", "Bajaj", "Honda", "Suzuki", "TVS", "Hero", "Victory",
        "Kawasaki", "KTM", "Auteco", "Kymco", "Royal Enfield", "Benelli",
        // Marcas que llegan de Venezuela
        "Bera", "Empire Keeway", "Haojue", "Skygo", "Toro", "MD", "SYM", "CFMoto",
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
 * Sin nada escrito solo se muestran marcas del catálogo, para que una palabra mal puesta antes
 * (por ejemplo "tecnología") no salga de primera; las demás aparecen al empezar a escribirlas.
 */
fun sugerirMarcas(tipo: String, escrito: String, usadas: List<String>): List<String> {
    val buscado = clave(escrito)
    val catalogo = CATALOGO[tipo].orEmpty()
    val usadasVisibles = if (buscado.isEmpty()) usadas.filter { u -> catalogo.any { clave(it) == clave(u) } } else usadas
    val todas = (usadasVisibles + catalogo)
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

/** Si el texto es una marca del catálogo de ese tipo; devuelve como está escrita allí. */
fun marcaDelCatalogo(texto: String, tipo: String): String? =
    CATALOGO[tipo].orEmpty().firstOrNull { clave(it) == clave(texto) }
