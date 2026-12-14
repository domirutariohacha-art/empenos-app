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
        assertNull(IconosMarca.de("Infinix"))
        assertNull(IconosMarca.de("AKT"))
        assertNull(IconosMarca.de(""))
    }

    @Test
    fun `cada logo trae el color oficial y su trazo`() {
        val samsung = IconosMarca.de("Samsung")!!
        assertEquals(0xFF1428A0.toInt(), samsung.partes.single().color)
        assertTrue(samsung.partes.single().trazo.startsWith("M"))
        assertEquals(24f, samsung.ancho)
    }

    @Test
    fun `Tecno, ZTE, Bajaj y Hero vienen de theSVG con su propio tamano`() {
        val tecno = IconosMarca.de("Tecno")!!
        assertEquals(0xFF0064FE.toInt(), tecno.partes.single().color)
        assertTrue(tecno.partes.single().parImpar)
        assertTrue(tecno.ancho > tecno.alto)
        assertNotNull(IconosMarca.de("ZTE"))
        assertNotNull(IconosMarca.de("Bajaj"))
    }

    @Test
    fun `Hero trae sus partes rojas y negras`() {
        val colores = IconosMarca.de("Hero")!!.partes.map { it.color }.toSet()
        assertEquals(setOf(0xFFD9241C.toInt(), 0xFF000000.toInt()), colores)
    }
}
