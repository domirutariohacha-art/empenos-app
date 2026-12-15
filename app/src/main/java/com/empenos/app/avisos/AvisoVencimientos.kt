package com.empenos.app.avisos

import com.empenos.app.domain.Alerta
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

/** Lo que dice la notificación diaria y qué filtro de la lista abre al tocarla. */
data class AvisoVencimientos(val titulo: String, val abrir: Alerta)

/** Null si no hay nada que revisar: así no se molesta con avisos vacíos. */
fun avisoVencimientos(alertas: List<Alerta>): AvisoVencimientos? {
    val vencidos = alertas.count { it == Alerta.VENCIDO }
    val porVencer = alertas.count { it == Alerta.PROXIMO_VENCIMIENTO }
    return when {
        vencidos > 0 -> {
            val parte = if (vencidos == 1) "1 empeño vencido" else "$vencidos empeños vencidos"
            AvisoVencimientos(if (porVencer > 0) "$parte · $porVencer por vencer" else parte, Alerta.VENCIDO)
        }
        porVencer > 0 -> AvisoVencimientos(
            if (porVencer == 1) "1 empeño vence esta semana" else "$porVencer empeños vencen esta semana",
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
