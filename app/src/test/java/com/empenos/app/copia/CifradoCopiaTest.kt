package com.empenos.app.copia

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class CifradoCopiaTest {

    private val llave = CifradoCopia.nuevaLlave()

    @Test
    fun `la llave nueva es de 32 bytes y cada una distinta`() {
        assertEquals(32, llave.size)
        assertFalse(llave.contentEquals(CifradoCopia.nuevaLlave()))
    }

    @Test
    fun `cifrar y descifrar devuelve lo mismo`() {
        val vacio = ByteArray(0)
        assertArrayEquals(vacio, CifradoCopia.descifrar(llave, CifradoCopia.cifrar(llave, vacio)))
        val grande = ByteArray(1_000_000) { (it % 251).toByte() }
        assertArrayEquals(grande, CifradoCopia.descifrar(llave, CifradoCopia.cifrar(llave, grande)))
    }

    @Test
    fun `dos cifrados del mismo texto son distintos`() {
        val texto = "Juan Pérez".toByteArray()
        assertFalse(CifradoCopia.cifrar(llave, texto).contentEquals(CifradoCopia.cifrar(llave, texto)))
    }

    @Test
    fun `el cifrado empieza con la marca y la version`() {
        val c = CifradoCopia.cifrar(llave, byteArrayOf(1, 2, 3))
        assertEquals("EMPC", String(c, 0, 4))
        assertEquals(1, c[4].toInt())
    }

    @Test
    fun `con otra llave lanza CopiaDanada`() {
        val c = CifradoCopia.cifrar(llave, "hola".toByteArray())
        assertThrows(CopiaDanada::class.java) { CifradoCopia.descifrar(CifradoCopia.nuevaLlave(), c) }
    }

    @Test
    fun `un byte cambiado lanza CopiaDanada`() {
        val c = CifradoCopia.cifrar(llave, "hola".toByteArray())
        c[c.size - 1] = (c[c.size - 1] + 1).toByte()
        assertThrows(CopiaDanada::class.java) { CifradoCopia.descifrar(llave, c) }
    }

    @Test
    fun `algo que no es una copia lanza CopiaDanada`() {
        assertThrows(CopiaDanada::class.java) { CifradoCopia.descifrar(llave, "no soy".toByteArray()) }
        assertThrows(CopiaDanada::class.java) { CifradoCopia.descifrar(llave, ByteArray(0)) }
    }

    @Test
    fun `desenvolver con la contrasena devuelve la llave y con otra devuelve null`() {
        val envuelta = CifradoCopia.envolver(llave, "secreta1".toCharArray(), iteraciones = 1000)
        assertArrayEquals(llave, CifradoCopia.desenvolver(envuelta, "secreta1".toCharArray()))
        assertNull(CifradoCopia.desenvolver(envuelta, "secreta2".toCharArray()))
    }

    @Test
    fun `LlaveEnvuelta sobrevive a texto`() {
        val envuelta = CifradoCopia.envolver(llave, "secreta1".toCharArray(), iteraciones = 1000)
        val otra = LlaveEnvuelta.deTexto(envuelta.aTexto())
        assertEquals(1000, otra.iteraciones)
        assertEquals(CifradoCopia.id(llave), otra.id)
        assertEquals(12, otra.id.length)
        assertArrayEquals(llave, CifradoCopia.desenvolver(otra, "secreta1".toCharArray()))
        assertThrows(CopiaDanada::class.java) { LlaveEnvuelta.deTexto("basura") }
    }
}
