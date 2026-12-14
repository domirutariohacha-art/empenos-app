package com.empenos.app.domain

import java.text.Normalizer

/**
 * Marcas que el IMEI puede traer con otro nombre. Redmi y Poco son de Xiaomi; los Honor viejos
 * tienen IMEI registrado a nombre de Huawei. Se tratan como la misma marca para no dar falsas alarmas.
 */
private val FAMILIAS = mapOf(
    "redmi" to "xiaomi", "poco" to "xiaomi", "mi" to "xiaomi",
    "honor" to "huawei",
)

/**
 * Si la marca escrita (a mano o leída de la foto) no es la del IMEI, devuelve un aviso.
 * Solo se compara la marca: el IMEI suele traer el modelo como código (CM8, SM-A155M).
 * Un IMEI de otra marca puede ser un error al escribirlo o un equipo con el IMEI cambiado.
 */
fun avisoCambioImei(marcaEscrita: String, porImei: ModeloTac?): String? {
    if (porImei == null || porImei.marca.isBlank() || marcaEscrita.isBlank()) return null
    if (familia(marcaEscrita) == familia(porImei.marca)) return null
    val equipo = "${porImei.marca} ${porImei.modelo}".trim()
    return "Ojo: este IMEI es de un $equipo, no de un ${marcaEscrita.trim()}. Revisa que no le hayan cambiado el IMEI."
}

private fun familia(marca: String): String {
    val clave = Normalizer.normalize(marca.trim().lowercase(), Normalizer.Form.NFD).replace(Regex("[^a-z0-9]"), "")
    return FAMILIAS[clave] ?: clave
}
