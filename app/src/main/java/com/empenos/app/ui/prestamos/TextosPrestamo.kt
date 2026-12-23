package com.empenos.app.ui.prestamos

import com.empenos.app.ui.fechaCorta
import com.empenos.app.ui.formatoPesos
import java.time.LocalDate

/** Textos que cambian según el lado: en "Yo debo" van al revés. */
data class TextosLado(val titulo: String, val debe: String, val pago: String, val masPrestado: String)

fun textosLado(lado: String): TextosLado =
    if (lado == YO_DEBO) TextosLado("Yo debo", "Le debo", "Pagué", "Me prestó más")
    else TextosLado("Me deben", "Me debe", "Abonó", "Le presté más")

/** El mensaje que queda escrito al tocar "Escribirle". [debe] en 0 es que ya pagó: no se cobra nada. */
fun mensajePrestamo(lado: String, nombre: String, debe: Long, vence: LocalDate, hoy: LocalDate): String {
    val saludo = "Hola ${nombre.trim().substringBefore(' ')}, te escribo por"
    if (lado == YO_DEBO) return "$saludo la plata que me prestaste."
    if (debe <= 0) return "$saludo el préstamo."
    val plazo = if (vence.isBefore(hoy)) "Venció" else "Vence"
    return "$saludo el préstamo. Hoy debes ${formatoPesos(debe)} con intereses. $plazo el ${fechaCorta(vence)}."
}
