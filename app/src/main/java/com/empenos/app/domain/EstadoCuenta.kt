package com.empenos.app.domain

import com.empenos.app.data.db.MovimientoEntidad
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Renglones del estado de cuenta: un mes de interés, un pago de intereses, un abono al capital
 * o, en los préstamos de dinero, plata que se prestó de más.
 */
enum class TipoFila { MES, PAGO_INTERES, ABONO, PRESTAMO_MAS }

/** Lo que pagó el cliente en una fecha. [tipo] es PAGO_INTERES o ABONO. */
data class Pago(val fecha: LocalDate, val tipo: TipoFila, val valor: Long)

/**
 * Un renglón de la tabla. [numero] solo lo llevan los meses. [valor] siempre es positivo:
 * en un pago es lo que se resta. [acumulado] es el capital más los intereses que faltan, después de este renglón.
 */
data class FilaCuenta(val numero: Int?, val fecha: LocalDate, val tipo: TipoFila, val valor: Long, val acumulado: Long)

data class EstadoCuenta(
    val inicio: LocalDate,
    val corte: LocalDate,
    val capitalInicial: Long,
    val tasa: Int,
    val filas: List<FilaCuenta>,
    val capitalHoy: Long,
    val interesesPendientes: Long,
    val pagosRecibidos: Long,
    /** Meses del título. En un préstamo con plata de más hay más filas de mes que meses corridos. */
    val mesesCuenta: Int? = null,
) {
    val meses: Int get() = mesesCuenta ?: filas.count { it.tipo == TipoFila.MES }
    val debeHoy: Long get() = capitalHoy + interesesPendientes
}

/**
 * Arma la cuenta con la misma regla con que cobra la app (Intereses.kt): interés simple sobre el capital,
 * mes empezado es mes cobrado. Cada fecha con pagos cierra un periodo y el siguiente arranca ese día;
 * un abono baja el capital desde ese día.
 */
fun estadoDeCuenta(capitalInicial: Long, tasa: Int, inicio: LocalDate, pagos: List<Pago>, hoy: LocalDate): EstadoCuenta {
    val filas = mutableListOf<FilaCuenta>()
    var capital = capitalInicial
    var pendiente = 0L
    var pagado = 0L
    var numero = 0
    var inicioPeriodo = inicio

    fun meses(hasta: LocalDate) {
        val total = deuda(capital, tasa, inicioPeriodo, hasta)
        val porMes = (capital * tasa + 50) / 100
        for (k in 1..total.meses) {
            // El último mes absorbe el redondeo para que el periodo sume lo mismo que cobra la app.
            val valor = if (k < total.meses) porMes else total.interes - porMes * (total.meses - 1)
            pendiente += valor
            numero++
            filas += FilaCuenta(numero, inicioPeriodo.plusMonths(k.toLong()), TipoFila.MES, valor, capital + pendiente)
        }
    }

    pagos.groupBy { it.fecha }.toSortedMap().forEach { (fecha, delDia) ->
        meses(fecha)
        for (pago in delDia.sortedBy { it.tipo.ordinal }) {
            when (pago.tipo) {
                TipoFila.PAGO_INTERES -> pendiente = (pendiente - pago.valor).coerceAtLeast(0)
                TipoFila.ABONO -> capital = (capital - pago.valor).coerceAtLeast(0)
                TipoFila.MES, TipoFila.PRESTAMO_MAS -> continue
            }
            pagado += pago.valor
            filas += FilaCuenta(null, fecha, pago.tipo, pago.valor, capital + pendiente)
        }
        // Pagar deja el periodo en cero: lo que quedara sin pagar no se arrastra, como en la app.
        pendiente = 0
        inicioPeriodo = fecha
    }
    meses(hoy)

    return EstadoCuenta(inicio, hoy, capitalInicial, tasa, filas, capital, pendiente, pagado)
}

/** Los pagos que importan para la cuenta: intereses y abonos. El préstamo y lo demás no van. */
fun pagosDeMovimientos(movimientos: List<MovimientoEntidad>, zona: ZoneId = ZoneId.systemDefault()): List<Pago> =
    movimientos.mapNotNull { m ->
        val tipo = when (m.tipo) {
            "INTERES" -> TipoFila.PAGO_INTERES
            "ABONO" -> TipoFila.ABONO
            else -> return@mapNotNull null
        }
        Pago(Instant.ofEpochMilli(m.fecha).atZone(zona).toLocalDate(), tipo, m.valor)
    }

/**
 * La cuenta de un empeño. El "debe hoy" tiene que ser el mismo que muestra la app: si la historia de pagos
 * no lleva a eso (por ejemplo, corrigieron el monto después de pagar), se muestra solo el periodo que corre.
 */
fun cuentaDelEmpeno(
    monto: Long,
    capital: Long,
    tasa: Int,
    inicio: LocalDate,
    inicioPeriodo: LocalDate,
    pagos: List<Pago>,
    hoy: LocalDate,
): EstadoCuenta {
    val completa = estadoDeCuenta(monto, tasa, inicio, pagos, hoy)
    val app = deuda(capital, tasa, inicioPeriodo, hoy).total
    return if (completa.debeHoy == app && completa.capitalHoy == capital) completa
    else estadoDeCuenta(capital, tasa, inicioPeriodo, emptyList(), hoy)
}
