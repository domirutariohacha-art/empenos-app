package com.empenos.app.ui

/**
 * Historial de pestañas para el botón atrás: guarda las pestañas por las que se pasó,
 * sin repetir, para que atrás vuelva a la anterior en vez de cerrar la app.
 */
fun <T> irA(historial: List<T>, actual: T, nueva: T): List<T> =
    if (nueva == actual) historial else historial.filter { it != actual && it != nueva } + actual

data class Volver<T>(val historial: List<T>, val pantalla: T)

/** La pestaña a la que vuelve el botón atrás, o null si ya no hay a dónde volver. */
fun <T> volver(historial: List<T>): Volver<T>? =
    historial.lastOrNull()?.let { Volver(historial.dropLast(1), it) }
