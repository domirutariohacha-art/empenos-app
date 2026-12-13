package com.empenos.app.seguridad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.KeyGenerator

class AlmacenPatronTest {

    private val almacen = AlmacenPatron(
        KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    )

    @Test
    fun `cifrar y descifrar devuelven el patron original`() {
        val cifrado = almacen.cifrar("0125")
        assertEquals("0125", almacen.descifrar(cifrado))
    }

    @Test
    fun `dos cifrados del mismo patron usan IV y datos distintos`() {
        val a = almacen.cifrar("0125")
        val b = almacen.cifrar("0125")
        assertFalse(a.iv.contentEquals(b.iv))
        assertFalse(a.datos.contentEquals(b.datos))
    }

    @Test
    fun `un cifrado alterado no se puede descifrar`() {
        val cifrado = almacen.cifrar("0125")
        val alterado = cifrado.datos.copyOf().also { it[0] = (it[0] + 1).toByte() }
        val resultado = runCatching { almacen.descifrar(PatronCifrado(alterado, cifrado.iv)) }
        assertTrue(resultado.isFailure)
    }

    @Test
    fun `acepta un patron de 4 a 9 puntos sin repetir`() {
        assertEquals(ResultadoPatron.Valido("0125"), AlmacenPatron.validar("0125"))
        assertEquals(ResultadoPatron.Valido("012345678"), AlmacenPatron.validar("012345678"))
    }

    @Test
    fun `rechaza patrones con 3 puntos o con 10`() {
        assertTrue(AlmacenPatron.validar("012") is ResultadoPatron.Invalido)
        assertTrue(AlmacenPatron.validar("0123456789") is ResultadoPatron.Invalido)
    }

    @Test
    fun `rechaza digitos fuera de 0 a 8 y puntos repetidos`() {
        assertTrue(AlmacenPatron.validar("0129") is ResultadoPatron.Invalido)
        assertTrue(AlmacenPatron.validar("0112") is ResultadoPatron.Invalido)
    }
}
