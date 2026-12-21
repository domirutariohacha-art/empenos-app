package com.empenos.app.ui.prestamos

import org.junit.Assert.assertEquals
import org.junit.Test

class TextosPrestamoTest {

    @Test
    fun `los textos van al reves en yo debo`() {
        assertEquals(TextosLado("Me deben", "Me debe", "Abonó", "Le presté más"), textosLado(ME_DEBEN))
        assertEquals(TextosLado("Yo debo", "Le debo", "Pagué", "Me prestó más"), textosLado(YO_DEBO))
    }
}
