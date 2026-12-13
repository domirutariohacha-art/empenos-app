package com.empenos.app.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

sealed interface Resultado {
    data object Ok : Resultado
    data class Error(val motivo: String) : Resultado
}

enum class Alerta { NINGUNA, PROXIMO_VENCIMIENTO, VENCIDO }

/** El vencimiento debe ser posterior a la fecha de inicio del empeño. */
fun validarFechas(inicio: LocalDate, vencimiento: LocalDate): Resultado =
    if (vencimiento.isAfter(inicio)) Resultado.Ok
    else Resultado.Error("El vencimiento debe ser posterior al inicio")

/**
 * VENCIDO si el vencimiento ya pasó; PROXIMO_VENCIMIENTO si vence hoy o en 7 días o menos;
 * NINGUNA en cualquier otro caso.
 */
fun estadoAlerta(vencimiento: LocalDate, hoy: LocalDate): Alerta {
    val diasRestantes = ChronoUnit.DAYS.between(hoy, vencimiento)
    return when {
        diasRestantes < 0 -> Alerta.VENCIDO
        diasRestantes <= 7 -> Alerta.PROXIMO_VENCIMIENTO
        else -> Alerta.NINGUNA
    }
}
