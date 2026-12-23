package com.empenos.app.ui.prestamos

import org.junit.Assert.assertEquals
import com.empenos.app.ui.formatoPesos
import org.junit.Test
import java.time.LocalDate

class TextosPrestamoTest {

    @Test
    fun `los textos van al reves en yo debo`() {
        assertEquals(TextosLado("Me deben", "Me debe", "Abonó", "Le presté más"), textosLado(ME_DEBEN))
        assertEquals(TextosLado("Yo debo", "Le debo", "Pagué", "Me prestó más"), textosLado(YO_DEBO))
    }

    private val vence = LocalDate.of(2027, 1, 20)
    private val hoy = LocalDate.of(2026, 12, 22)

    @Test
    fun `el mensaje dice cuanto debe y cuando vence`() {
        assertEquals(
            "Hola Ana, te escribo por el préstamo. Hoy debes ${formatoPesos(600_000)} con intereses. Vence el 20 ene 2027.",
            mensajePrestamo(ME_DEBEN, " Ana López ", 600_000, vence, hoy),
        )
        assertEquals(
            "Hola Ana, te escribo por el préstamo. Hoy debes ${formatoPesos(600_000)} con intereses. Venció el 20 ene 2027.",
            mensajePrestamo(ME_DEBEN, "Ana López", 600_000, vence, vence.plusDays(1)),
        )
    }

    @Test
    fun `si yo debo el mensaje no cobra y pagado no dice deuda`() {
        assertEquals("Hola Ana, te escribo por la plata que me prestaste.", mensajePrestamo(YO_DEBO, "Ana", 600_000, vence, hoy))
        assertEquals("Hola Ana, te escribo por el préstamo.", mensajePrestamo(ME_DEBEN, "Ana", 0, vence, hoy))
    }
}
