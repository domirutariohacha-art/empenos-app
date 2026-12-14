package com.empenos.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClaveTelefonoTest {

    @Test
    fun `un patron necesita 4 puntos distintos de la cuadricula`() {
        assertNull(ClaveTelefono.Patron(listOf(0, 1, 2, 5)).problema())
        assertEquals("Une al menos 4 puntos", ClaveTelefono.Patron(listOf(0, 1, 2)).problema())
        assertEquals("Un punto no puede repetirse", ClaveTelefono.Patron(listOf(0, 1, 2, 1)).problema())
        assertEquals("Ese punto no está en la cuadrícula", ClaveTelefono.Patron(listOf(0, 1, 2, 9)).problema())
    }

    @Test
    fun `un PIN son de 4 a 16 numeros`() {
        assertNull(ClaveTelefono.Pin("1234").problema())
        assertEquals("El PIN debe tener al menos 4 números", ClaveTelefono.Pin("123").problema())
        assertEquals("El PIN solo lleva números", ClaveTelefono.Pin("12a4").problema())
        assertEquals("El PIN no puede pasar de 16 números", ClaveTelefono.Pin("1".repeat(17)).problema())
    }

    @Test
    fun `una contrasena no puede ir vacia`() {
        assertNull(ClaveTelefono.Contrasena("hola 123").problema())
        assertEquals("Escribe la contraseña", ClaveTelefono.Contrasena("").problema())
    }

    @Test
    fun `se guarda como texto y se lee igual, con si se probo`() {
        val claves = listOf(
            ClaveTelefono.Patron(listOf(6, 3, 0, 4, 8)),
            ClaveTelefono.Pin("0042"),
            ClaveTelefono.Contrasena("a|b c"),
        )
        for (clave in claves) {
            for (probada in listOf(true, false)) {
                val guardada = ClaveGuardada(clave, probada)
                assertEquals(guardada, ClaveGuardada.leer(clave.tipo, guardada.aTexto()))
            }
        }
    }

    @Test
    fun `cada clase de clave tiene su nombre para la base de datos`() {
        assertEquals("PATRON", ClaveTelefono.Patron(listOf(0, 1, 2, 3)).tipo)
        assertEquals("PIN", ClaveTelefono.Pin("1234").tipo)
        assertEquals("CONTRASENA", ClaveTelefono.Contrasena("x").tipo)
        assertNull(ClaveGuardada.leer("NINGUNO", "1|x"))
    }
}
