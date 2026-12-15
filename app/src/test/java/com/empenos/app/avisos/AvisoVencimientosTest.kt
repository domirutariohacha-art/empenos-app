package com.empenos.app.avisos

import com.empenos.app.domain.Alerta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.LocalDateTime

class AvisoVencimientosTest {

    private fun alertas(vencidos: Int, porVencer: Int, vigentes: Int = 2) =
        List(vencidos) { Alerta.VENCIDO } + List(porVencer) { Alerta.PROXIMO_VENCIMIENTO } + List(vigentes) { Alerta.NINGUNA }

    @Test
    fun `sin vencidos ni por vencer no avisa`() {
        assertNull(avisoVencimientos(alertas(0, 0)))
        assertNull(avisoVencimientos(emptyList()))
    }

    @Test
    fun `cuenta vencidos y por vencer en singular y plural`() {
        assertEquals(
            AvisoVencimientos("2 empeños vencidos · 3 por vencer", Alerta.VENCIDO),
            avisoVencimientos(alertas(2, 3)),
        )
        assertEquals(AvisoVencimientos("1 empeño vencido", Alerta.VENCIDO), avisoVencimientos(alertas(1, 0)))
    }

    @Test
    fun `solo por vencer abre ese filtro`() {
        assertEquals(
            AvisoVencimientos("1 empeño vence esta semana", Alerta.PROXIMO_VENCIMIENTO),
            avisoVencimientos(alertas(0, 1)),
        )
        assertEquals(
            AvisoVencimientos("4 empeños vencen esta semana", Alerta.PROXIMO_VENCIMIENTO),
            avisoVencimientos(alertas(0, 4)),
        )
    }

    @Test
    fun `espera hasta las 8 de hoy o de manana`() {
        assertEquals(Duration.ofHours(2), esperaHastaLas(8, LocalDateTime.of(2026, 12, 15, 6, 0)))
        assertEquals(Duration.ofHours(23), esperaHastaLas(8, LocalDateTime.of(2026, 12, 15, 9, 0)))
        assertEquals(Duration.ofHours(24), esperaHastaLas(8, LocalDateTime.of(2026, 12, 15, 8, 0)))
    }
}
