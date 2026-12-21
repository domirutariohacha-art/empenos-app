package com.empenos.app.copia

import java.time.Instant
import java.time.ZoneId
import java.util.Locale

private val MESES = listOf("ene.", "feb.", "mar.", "abr.", "may.", "jun.", "jul.", "ago.", "sep.", "oct.", "nov.", "dic.")

/** "Nunca", "Hoy 2:14 a. m.", "Ayer 9:05 p. m." o "20 dic. 2026". */
fun textoUltimaCopia(fecha: Long?, ahora: Long, zona: ZoneId): String {
    if (fecha == null) return "Nunca"
    val momento = Instant.ofEpochMilli(fecha).atZone(zona)
    val hoy = Instant.ofEpochMilli(ahora).atZone(zona).toLocalDate()
    val hora12 = (momento.hour + 11) % 12 + 1
    val hora = "$hora12:%02d ${if (momento.hour < 12) "a. m." else "p. m."}".format(momento.minute)
    return when (momento.toLocalDate()) {
        hoy -> "Hoy $hora"
        hoy.minusDays(1) -> "Ayer $hora"
        else -> "${momento.dayOfMonth} ${MESES[momento.monthValue - 1]} ${momento.year}"
    }
}

/** "850 KB" o "12,4 MB". */
fun textoEspacio(bytes: Long): String =
    if (bytes < 1_000_000) "${(bytes + 999) / 1000} KB"
    else String.format(Locale.forLanguageTag("es-CO"), "%.1f MB", bytes / 1_000_000.0)

/** "20261220-021405" (como se llaman las copias en el servidor) → "20 dic. 2026". */
fun textoNombreCopia(nombre: String): String {
    val m = Regex("^(\\d{4})(\\d{2})(\\d{2})-\\d{6}$").find(nombre) ?: return "una fecha que no se entiende"
    val (anio, mes, dia) = m.destructured
    val nombreMes = MESES.getOrNull(mes.toInt() - 1) ?: return "una fecha que no se entiende"
    return "${dia.toInt()} $nombreMes $anio"
}
