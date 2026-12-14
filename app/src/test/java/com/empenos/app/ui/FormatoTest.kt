package com.empenos.app.ui

import com.empenos.app.domain.Alerta
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class FormatoTest {

    private val hoy = LocalDate.of(2026, 12, 13)

    @Test
    fun `pone puntos de miles a los pesos`() {
        assertEquals("$ 1.200.000", formatoPesos(1_200_000))
        assertEquals("$ 950", formatoPesos(950))
        assertEquals("$ 0", formatoPesos(0))
    }

    @Test
    fun `separa miles mientras se escribe`() {
        assertEquals("1.200.000", conPuntos("1200000"))
        assertEquals("12.000", conPuntos("12000"))
        assertEquals("999", conPuntos("999"))
        assertEquals("", conPuntos(""))
    }

    @Test
    fun `dice hace cuantos dias vencio`() {
        assertEquals("Venció hace 3 días", textoVencimiento(hoy.minusDays(3), hoy))
        assertEquals("Venció ayer", textoVencimiento(hoy.minusDays(1), hoy))
    }

    @Test
    fun `dice cuanto falta para vencer`() {
        assertEquals("Vence hoy", textoVencimiento(hoy, hoy))
        assertEquals("Vence mañana", textoVencimiento(hoy.plusDays(1), hoy))
        assertEquals("Vence en 5 días", textoVencimiento(hoy.plusDays(5), hoy))
    }

    @Test
    fun `lejos del vencimiento muestra la fecha`() {
        assertEquals("Vence el 12 ene 2027", textoVencimiento(LocalDate.of(2027, 1, 12), hoy))
    }

    @Test
    fun `nombre del tipo de articulo en minuscula con mayuscula inicial`() {
        assertEquals("Celular", nombreTipo("CELULAR"))
        assertEquals("Bicicleta", nombreTipo("BICICLETA"))
    }

    @Test
    fun `fecha corta para los campos de fecha`() {
        assertEquals("13 dic 2026", fechaCorta(hoy))
    }

    @Test
    fun `cuenta los empenos por alerta`() {
        val conteo = contarAlertas(listOf(Alerta.VENCIDO, Alerta.NINGUNA, Alerta.VENCIDO, Alerta.PROXIMO_VENCIMIENTO))
        assertEquals(2, conteo.vencidos)
        assertEquals(1, conteo.porVencer)
        assertEquals(1, conteo.vigentes)
    }
}
