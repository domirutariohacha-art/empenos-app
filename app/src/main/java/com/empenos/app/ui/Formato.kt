package com.empenos.app.ui

import com.empenos.app.domain.Alerta
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private val MESES = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")

/** 1200000 -> "1.200.000". Recibe solo dígitos. */
fun conPuntos(digitos: String): String =
    digitos.reversed().chunked(3).joinToString(".").reversed()

/** 1200000 -> "$ 1.200.000" */
fun formatoPesos(valor: Long): String = "$ " + conPuntos(valor.toString())

/** 2026-12-13 -> "13 dic 2026" */
fun fechaCorta(fecha: LocalDate): String =
    "${fecha.dayOfMonth} ${MESES[fecha.monthValue - 1]} ${fecha.year}"

/** Frase corta para la tarjeta: cuánto falta o hace cuánto venció. */
fun textoVencimiento(vence: LocalDate, hoy: LocalDate): String {
    val dias = ChronoUnit.DAYS.between(hoy, vence)
    return when {
        dias == -1L -> "Venció ayer"
        dias < 0 -> "Venció hace ${-dias} días"
        dias == 0L -> "Vence hoy"
        dias == 1L -> "Vence mañana"
        dias <= 7 -> "Vence en $dias días"
        else -> "Vence el ${fechaCorta(vence)}"
    }
}

/** "CELULAR" -> "Celular" */
fun nombreTipo(tipo: String): String =
    tipo.lowercase().replaceFirstChar { it.uppercase() }

data class ConteoAlertas(val vencidos: Int, val porVencer: Int, val vigentes: Int)

fun contarAlertas(alertas: List<Alerta>): ConteoAlertas = ConteoAlertas(
    vencidos = alertas.count { it == Alerta.VENCIDO },
    porVencer = alertas.count { it == Alerta.PROXIMO_VENCIMIENTO },
    vigentes = alertas.count { it == Alerta.NINGUNA },
)
