package com.empenos.app.avisos

import com.empenos.app.domain.Alerta
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

/** Lo que dice la notificación diaria y qué abre al tocarla: un filtro de empeños o la lista de préstamos. */
data class AvisoVencimientos(val titulo: String, val abrir: Alerta, val abrePrestamos: Boolean = false)

/**
 * Null si no hay nada que revisar: así no se molesta con avisos vacíos.
 * [prestamos] son los de "Me deben": si también hay empeños, se suman al final y se abre Empeños.
 */
fun avisoVencimientos(alertas: List<Alerta>, prestamos: List<Alerta> = emptyList()): AvisoVencimientos? {
    val empenos = parteDe(alertas, "empeño", "empeños")
    val vencidosP = prestamos.count { it == Alerta.VENCIDO }
    val porVencerP = prestamos.count { it == Alerta.PROXIMO_VENCIMIENTO }
    val paraCobrar = vencidosP + porVencerP
    if (empenos != null) {
        if (paraCobrar == 0) return empenos
        val p = if (paraCobrar == 1) "1 préstamo para cobrar" else "$paraCobrar préstamos para cobrar"
        return empenos.copy(titulo = "${empenos.titulo} · $p")
    }
    return parteDe(prestamos, "préstamo", "préstamos")?.copy(abrePrestamos = true)
}

private fun parteDe(alertas: List<Alerta>, uno: String, varios: String): AvisoVencimientos? {
    val vencidos = alertas.count { it == Alerta.VENCIDO }
    val porVencer = alertas.count { it == Alerta.PROXIMO_VENCIMIENTO }
    return when {
        vencidos > 0 -> {
            val parte = if (vencidos == 1) "1 $uno vencido" else "$vencidos $varios vencidos"
            AvisoVencimientos(if (porVencer > 0) "$parte · $porVencer por vencer" else parte, Alerta.VENCIDO)
        }
        porVencer > 0 -> AvisoVencimientos(
            if (porVencer == 1) "1 $uno vence esta semana" else "$porVencer $varios vencen esta semana",
            Alerta.PROXIMO_VENCIMIENTO,
        )
        else -> null
    }
}

/** Cuánto falta para la próxima vez que el reloj marque esa hora (si es justo ahora, mañana). */
fun esperaHastaLas(hora: Int, ahora: LocalDateTime): Duration {
    var siguiente = ahora.toLocalDate().atTime(LocalTime.of(hora, 0))
    if (!siguiente.isAfter(ahora)) siguiente = siguiente.plusDays(1)
    return Duration.between(ahora, siguiente)
}
