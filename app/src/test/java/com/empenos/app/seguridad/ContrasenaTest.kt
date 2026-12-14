package com.empenos.app.seguridad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrasenaTest {

    private val sal = ByteArray(16) { it.toByte() }

    @Test
    fun `la misma clave y sal dan el mismo hash`() {
        val a = Contrasena.hash("secreta1".toCharArray(), sal, 1000)
        val b = Contrasena.hash("secreta1".toCharArray(), sal, 1000)
        assertTrue(a.contentEquals(b))
        assertEquals(32, a.size)
    }

    @Test
    fun `otra sal da otro hash`() {
        val otraSal = ByteArray(16) { (it + 1).toByte() }
        val a = Contrasena.hash("secreta1".toCharArray(), sal, 1000)
        val b = Contrasena.hash("secreta1".toCharArray(), otraSal, 1000)
        assertFalse(a.contentEquals(b))
    }

    @Test
    fun `coincide acepta la clave correcta y rechaza otra`() {
        val guardado = Contrasena.hash("secreta1".toCharArray(), sal, 1000)
        assertTrue(Contrasena.coincide("secreta1".toCharArray(), sal, 1000, guardado))
        assertFalse(Contrasena.coincide("secreta2".toCharArray(), sal, 1000, guardado))
    }

    @Test
    fun `acepta tildes y enie`() {
        val guardado = Contrasena.hash("contraseña1".toCharArray(), sal, 1000)
        assertTrue(Contrasena.coincide("contraseña1".toCharArray(), sal, 1000, guardado))
        assertFalse(Contrasena.coincide("contrasena1".toCharArray(), sal, 1000, guardado))
    }

    @Test
    fun `la sal es de 16 bytes y cambia cada vez`() {
        val a = Contrasena.crearSal()
        val b = Contrasena.crearSal()
        assertEquals(16, a.size)
        assertFalse(a.contentEquals(b))
    }

    @Test
    fun `usa 210000 iteraciones por defecto`() {
        assertEquals(210_000, Contrasena.ITERACIONES)
    }
}
