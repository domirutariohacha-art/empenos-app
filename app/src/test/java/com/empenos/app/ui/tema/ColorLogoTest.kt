package com.empenos.app.ui.tema

import org.junit.Assert.assertEquals
import org.junit.Test

class ColorLogoTest {

    @Test
    fun `un logo blanco se pinta gris oscuro para que se vea sobre blanco`() {
        assertEquals(GRIS_OSCURO_LOGO, colorVisible(0xFFFFFFFF.toInt()))
        assertEquals(GRIS_OSCURO_LOGO, colorVisible(0xFFF5F5F5.toInt()))
    }

    @Test
    fun `un logo con color se deja igual`() {
        assertEquals(0xFF1428A0.toInt(), colorVisible(0xFF1428A0.toInt()))
        assertEquals(0xFFFFCD11.toInt(), colorVisible(0xFFFFCD11.toInt()))
    }

    @Test
    fun `un logo con partes blancas sobre color las deja blancas`() {
        val haojue = listOf(0xFFBD1620.toInt(), 0xFFFDF1F2.toInt())
        assertEquals(haojue, coloresVisibles(haojue))
    }

    @Test
    fun `un logo todo blanco pasa entero a gris oscuro`() {
        assertEquals(listOf(GRIS_OSCURO_LOGO, GRIS_OSCURO_LOGO), coloresVisibles(listOf(0xFFFFFFFF.toInt(), 0xFFF0F0F0.toInt())))
    }
}
