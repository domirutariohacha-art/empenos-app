package com.empenos.app.ui.tema

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogosConNombreTest {

    @Test
    fun `los logos que ya dicen la marca no repiten el nombre`() {
        for (marca in listOf("Samsung", "Tecno", "Poco", "OPPO", "Infinix", "Keeway", "AKT", "Lenovo")) {
            assertTrue(marca, LogosConNombre.incluye(marca))
        }
    }

    @Test
    fun `los logos que son solo un simbolo llevan el nombre al lado`() {
        for (marca in listOf("Motorola", "Xiaomi", "Apple", "Honda", "Yamaha", "Bera", "Empire Keeway", "Nubank")) {
            assertFalse(marca, LogosConNombre.incluye(marca))
        }
    }

    @Test
    fun `una marca sin logo lleva su nombre`() {
        assertFalse(LogosConNombre.incluye("Realme"))
        assertFalse(LogosConNombre.incluye(""))
    }

    @Test
    fun `sabe si una marca tiene logo, de trazo o de imagen`() {
        assertTrue(LogosConNombre.tieneLogo("samsung"))
        assertTrue(LogosConNombre.tieneLogo("Bera"))
        assertFalse(LogosConNombre.tieneLogo("Realme"))
        assertFalse(LogosConNombre.tieneLogo(""))
    }
}
