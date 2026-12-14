package com.empenos.app.ui.tema

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IconosMarcaTest {

    @Test
    fun `encuentra la marca sin importar mayusculas ni espacios`() {
        assertNotNull(IconosMarca.de("Samsung"))
        assertNotNull(IconosMarca.de("  samsung "))
        assertNotNull(IconosMarca.de("ONEPLUS"))
    }

    @Test
    fun `Yamaha usa el logo de Yamaha Motor y Mastercard el suyo`() {
        assertNotNull(IconosMarca.de("Yamaha"))
        assertNotNull(IconosMarca.de("Mastercard"))
    }

    @Test
    fun `marca sin logo da null`() {
        assertNull(IconosMarca.de("Tecno"))
        assertNull(IconosMarca.de("AKT"))
        assertNull(IconosMarca.de(""))
    }

    @Test
    fun `cada logo trae el color oficial y su trazo`() {
        val samsung = IconosMarca.de("Samsung")!!
        assertEquals(0xFF1428A0.toInt(), samsung.color)
        assertTrue(samsung.trazo.startsWith("M"))
    }
}
