package com.empenos.app.domain

import java.time.LocalDate

/** Movimientos de un préstamo de dinero: PRESTAMO, PRESTAMO_MAS, INTERES, ABONO o PAGO_CAPITAL. */
data class MovPrestamo(val tipo: String, val valor: Long, val fecha: LocalDate)

/** Una plata prestada que corre sus meses desde [desde]. */
data class Tramo(val capital: Long, val desde: LocalDate)

const val MOV_PRESTAMO = "PRESTAMO"
const val MOV_PRESTAMO_MAS = "PRESTAMO_MAS"
const val MOV_INTERES = "INTERES"
const val MOV_ABONO = "ABONO"
const val MOV_PAGO_CAPITAL = "PAGO_CAPITAL"

private fun esPago(tipo: String) = tipo == MOV_INTERES || tipo == MOV_ABONO || tipo == MOV_PAGO_CAPITAL

/**
 * Lo que se debe hoy por tramos: cada plata que se pidió corre desde su día. Pagar intereses o abonar
 * junta todo en un solo tramo desde ese día; pagar el capital lo deja en cero.
 */
fun tramosDe(movs: List<MovPrestamo>): List<Tramo> {
    var tramos = listOf<Tramo>()
    for (m in movs) {
        tramos = when (m.tipo) {
            MOV_PRESTAMO, MOV_PRESTAMO_MAS -> tramos + Tramo(m.valor, m.fecha)
            MOV_INTERES -> juntar(tramos, 0, m.fecha)
            MOV_ABONO, MOV_PAGO_CAPITAL -> juntar(tramos, m.valor, m.fecha)
            else -> tramos
        }
    }
    return tramos
}

private fun juntar(tramos: List<Tramo>, menos: Long, fecha: LocalDate): List<Tramo> {
    val capital = (tramos.sumOf { it.capital } - menos).coerceAtLeast(0)
    return if (capital == 0L) emptyList() else listOf(Tramo(capital, fecha))
}

/** Interés de un tramo con la misma regla de los empeños. */
private fun interesTramo(t: Tramo, tasa: Int, hasta: LocalDate) = deuda(t.capital, tasa, t.desde, hasta)

fun deudaPrestamo(tramos: List<Tramo>, tasa: Int, hoy: LocalDate): Deuda {
    if (tramos.isEmpty()) return Deuda(0, tasa, 0, 0)
    val meses = mesesCobrados(tramos.minOf { it.desde }, hoy)
    return Deuda(tramos.sumOf { it.capital }, tasa, meses, tramos.sumOf { interesTramo(it, tasa, hoy).interes })
}

/**
 * El estado de cuenta de un préstamo. Se arma por periodos que cierran el día de cada pago y hoy.
 * En cada periodo van los meses de cada tramo y la plata de más, por fecha; al final, los pagos.
 */
fun estadoDePrestamo(movs: List<MovPrestamo>, tasa: Int, hoy: LocalDate): EstadoCuenta {
    val inicio = movs.firstOrNull { it.tipo == MOV_PRESTAMO }?.fecha ?: hoy
    val capitalInicial = movs.firstOrNull { it.tipo == MOV_PRESTAMO }?.valor ?: 0
    val filas = mutableListOf<FilaCuenta>()
    var tramos = listOf<Tramo>()
    var capitalBloque = 0L // capital al empezar el periodo, sin la plata de más que llegó en él
    val masDelBloque = mutableListOf<MovPrestamo>()
    var pendiente = 0L
    var pagado = 0L
    var numero = 0
    var anterior: MovPrestamo? = null

    fun cerrar(fecha: LocalDate) {
        // Lo que quedara sin pagar del periodo anterior no se arrastra, como en la app.
        pendiente = 0
        data class Item(val fecha: LocalDate, val tipo: TipoFila, val valor: Long)
        val items = mutableListOf<Item>()
        for (t in tramos) {
            val d = interesTramo(t, tasa, fecha)
            val porMes = (t.capital * tasa + 50) / 100
            for (k in 1..d.meses) {
                val valor = if (k < d.meses) porMes else d.interes - porMes * (d.meses - 1)
                items += Item(t.desde.plusMonths(k.toLong()), TipoFila.MES, valor)
            }
        }
        masDelBloque.forEach { items += Item(it.fecha, TipoFila.PRESTAMO_MAS, it.valor) }
        var capital = capitalBloque
        for (i in items.sortedWith(compareBy({ it.fecha }, { if (it.tipo == TipoFila.PRESTAMO_MAS) 0 else 1 }))) {
            if (i.tipo == TipoFila.MES) {
                pendiente += i.valor
                numero++
            } else {
                capital += i.valor
            }
            filas += FilaCuenta(if (i.tipo == TipoFila.MES) numero else null, i.fecha, i.tipo, i.valor, capital + pendiente)
        }
        masDelBloque.clear()
        capitalBloque = capital
    }

    for (m in movs) {
        when {
            m.tipo == MOV_PRESTAMO -> {
                tramos = tramos + Tramo(m.valor, m.fecha)
                capitalBloque += m.valor
            }
            m.tipo == MOV_PRESTAMO_MAS -> {
                tramos = tramos + Tramo(m.valor, m.fecha)
                masDelBloque += m
            }
            esPago(m.tipo) -> {
                // Un pago de intereses siempre cierra su periodo, aunque sea el mismo día de otro pago.
                // El abono o el pago del capital que van justo después de ese pago son la misma operación.
                val mismaOperacion = anterior?.let { esPago(it.tipo) && it.fecha == m.fecha } == true
                if (m.tipo == MOV_INTERES || !mismaOperacion) cerrar(m.fecha)
                pagado += m.valor
                val tipo = if (m.tipo == MOV_INTERES) TipoFila.PAGO_INTERES else TipoFila.ABONO
                if (m.tipo == MOV_INTERES) pendiente = (pendiente - m.valor).coerceAtLeast(0)
                else capitalBloque = (capitalBloque - m.valor).coerceAtLeast(0)
                tramos = if (capitalBloque > 0) listOf(Tramo(capitalBloque, m.fecha)) else emptyList()
                filas += FilaCuenta(null, m.fecha, tipo, m.valor, capitalBloque + pendiente)
            }
        }
        anterior = m
    }
    if (tramos.isNotEmpty()) cerrar(hoy)
    if (tramos.isEmpty()) pendiente = 0

    return EstadoCuenta(
        inicio = inicio, corte = hoy, capitalInicial = capitalInicial, tasa = tasa, filas = filas,
        capitalHoy = tramos.sumOf { it.capital }, interesesPendientes = pendiente, pagosRecibidos = pagado,
        mesesCuenta = mesesCobrados(inicio, hoy),
    )
}
