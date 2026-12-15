package com.empenos.app.logos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AlmacenLogosTest {
    @get:Rule val carpeta = TemporaryFolder()

    private fun almacen() = AlmacenLogos(carpeta.newFolder("logos"))

    @Test
    fun `la misma marca escrita distinto usa el mismo logo`() {
        val logos = almacen()
        logos.guardar("Empire Keeway", byteArrayOf(1, 2, 3))
        assertTrue(logos.tiene("empire keeway"))
        assertTrue(logos.tiene("  EMPIRE-KEEWAY "))
        assertEquals(listOf<Byte>(1, 2, 3), logos.archivo("empirekeeway")!!.readBytes().toList())
    }

    @Test
    fun `tildes y enies no cambian la marca`() {
        val logos = almacen()
        logos.guardar("Ñapa Motos", byteArrayOf(9))
        assertTrue(logos.tiene("napa motos"))
    }

    @Test
    fun `quitar borra el logo`() {
        val logos = almacen()
        logos.guardar("Blu", byteArrayOf(1))
        logos.quitar("BLU")
        assertFalse(logos.tiene("Blu"))
        assertNull(logos.archivo("Blu"))
    }

    @Test
    fun `una marca vacia no guarda nada`() {
        val logos = almacen()
        logos.guardar("  ", byteArrayOf(1))
        assertTrue(carpeta.root.resolve("logos").listFiles()!!.isEmpty())
        assertFalse(logos.tiene(""))
    }

    @Test
    fun `cambiar el logo reemplaza el anterior`() {
        val logos = almacen()
        logos.guardar("Blu", byteArrayOf(1))
        logos.guardar("blu", byteArrayOf(2))
        assertEquals(listOf<Byte>(2), logos.archivo("Blu")!!.readBytes().toList())
    }
}
