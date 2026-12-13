package com.empenos.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class EmpenoTest {

    private val inicio = LocalDate.of(2026, 12, 13)

    @Test
    fun `rechaza vencimiento anterior al inicio`() {
        assertTrue(validarFechas(inicio, LocalDate.of(2026, 12, 1)) is Resultado.Error)
    }

    @Test
    fun `rechaza vencimiento igual al inicio`() {
        assertTrue(validarFechas(inicio, inicio) is Resultado.Error)
    }

    @Test
    fun `acepta vencimiento posterior al inicio`() {
        assertEquals(Resultado.Ok, validarFechas(inicio, LocalDate.of(2027, 1, 13)))
    }

    @Test
    fun `alerta de proximo vencimiento a 7 dias`() {
        assertEquals(
            Alerta.PROXIMO_VENCIMIENTO,
            estadoAlerta(LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 13))
        )
    }

    @Test
    fun `vence hoy cuenta como proximo vencimiento`() {
        assertEquals(Alerta.PROXIMO_VENCIMIENTO, estadoAlerta(inicio, inicio))
    }

    @Test
    fun `a 8 dias no hay alerta`() {
        assertEquals(Alerta.NINGUNA, estadoAlerta(LocalDate.of(2026, 12, 21), inicio))
    }

    @Test
    fun `vencido desde ayer`() {
        assertEquals(Alerta.VENCIDO, estadoAlerta(LocalDate.of(2026, 12, 12), inicio))
    }
}
