package com.empenos.app.ui.prestamos

/** Textos que cambian según el lado: en "Yo debo" van al revés. */
data class TextosLado(val titulo: String, val debe: String, val pago: String, val masPrestado: String)

fun textosLado(lado: String): TextosLado =
    if (lado == YO_DEBO) TextosLado("Yo debo", "Le debo", "Pagué", "Me prestó más")
    else TextosLado("Me deben", "Me debe", "Abonó", "Le presté más")
