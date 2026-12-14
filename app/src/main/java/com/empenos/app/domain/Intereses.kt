package com.empenos.app.domain

import java.time.LocalDate
import java.time.Period

/**
 * Meses que se cobran desde [inicio] hasta [hoy]: mes empezado, mes cobrado, mínimo uno.
 * Son meses de calendario: del 13 dic al 13 ene es 1; el 14 ene ya son 2.
 */
fun mesesCobrados(inicio: LocalDate, hoy: LocalDate): Int {
    var meses = 1
    while (inicio.plusMonths(meses.toLong()).isBefore(hoy)) meses++
    return meses
}

/** Lo que debe un empeño hoy. Interés mensual simple sobre el capital que falta. */
data class Deuda(
    val capital: Long,
    val tasa: Int,
    val meses: Int,
    val interes: Long,
) {
    val total: Long get() = capital + interes
}

fun deuda(capital: Long, tasa: Int, inicio: LocalDate, hoy: LocalDate): Deuda {
    val meses = mesesCobrados(inicio, hoy)
    // Redondeado al peso: (capital × tasa × meses) / 100, sin decimales.
    val interes = (capital * tasa * meses + 50) / 100
    return Deuda(capital, tasa, meses, interes)
}

/** "1 mes y 10 días", "20 días", "2 meses": el tiempo desde que empezó a correr el interés. */
fun tiempoQueLleva(inicio: LocalDate, hoy: LocalDate): String {
    val periodo = Period.between(inicio, hoy)
    val meses = periodo.toTotalMonths().toInt().coerceAtLeast(0)
    val dias = if (hoy.isBefore(inicio)) 0 else periodo.days
    val textoMeses = if (meses == 1) "1 mes" else "$meses meses"
    val textoDias = if (dias == 1) "1 día" else "$dias días"
    return when {
        meses == 0 -> textoDias
        dias == 0 -> textoMeses
        else -> "$textoMeses y $textoDias"
    }
}

/** Un empeño vencido se puede pasar a venta cuando ya pasaron los días de espera que puso el dueño. */
fun puedePasarAVenta(vencimiento: LocalDate, hoy: LocalDate, diasEspera: Int): Boolean =
    hoy.isAfter(vencimiento.plusDays(diasEspera.toLong()))
