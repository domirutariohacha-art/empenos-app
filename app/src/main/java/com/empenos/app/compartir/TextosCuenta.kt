package com.empenos.app.compartir

import java.time.LocalDate

// Los nombres van escritos aquí: según el teléfono, Java abrevia "sep." o "sept." y con punto.
private val MESES = listOf(
    "enero", "febrero", "marzo", "abril", "mayo", "junio",
    "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre",
)
private val MESES_CORTOS = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sept", "oct", "nov", "dic")

/**
 * El artículo en una línea, sin datos de más: del IMEI solo los últimos 4 dígitos
 * (el completo no se comparte), de la moto la placa.
 */
fun lineaArticulo(tipo: String, marca: String, modelo: String, imei: String?, placa: String?): String {
    val nombre = listOf(marca, modelo).map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" ")
    val dato = when {
        tipo == "CELULAR" && !imei.isNullOrBlank() -> "IMEI ••••${imei.takeLast(4)}"
        tipo == "MOTO" && !placa.isNullOrBlank() -> "Placa $placa"
        else -> null
    }
    return listOfNotNull(nombre.takeIf { it.isNotEmpty() }, dato).joinToString(" · ")
}

/** "13 de marzo de 2026" */
fun fechaLarga(f: LocalDate): String = "${f.dayOfMonth} de ${MESES[f.monthValue - 1]} de ${f.year}"

/** "13 abr" */
fun fechaCorta(f: LocalDate): String = "${f.dayOfMonth} ${MESES_CORTOS[f.monthValue - 1]}"

/** Número para abrir el chat de WhatsApp: celular colombiano de 10 dígitos con el 57 adelante. */
fun numeroWhatsApp(telefono: String): String? {
    val digitos = telefono.filter(Char::isDigit)
    val local = if (digitos.length == 12 && digitos.startsWith("57")) digitos.drop(2) else digitos
    return if (local.length == 10) "57$local" else null
}
