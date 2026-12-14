package com.empenos.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class PlacaTest {
    @Test
    fun `quita espacios y guiones y pone mayusculas`() {
        assertEquals("ABC12D", normalizarPlaca(" abc-12 d"))
    }

    @Test
    fun `acepta placas de moto nuevas, viejas y de motocarro`() {
        assertEquals(null, problemaPlacaMoto("ABC12D"))
        assertEquals(null, problemaPlacaMoto("ABC12"))
        assertEquals(null, problemaPlacaMoto("123ABC"))
    }

    @Test
    fun `explica como es la placa si esta mal o falta`() {
        assertEquals("Falta la placa de la moto", problemaPlacaMoto(""))
        assertEquals("La placa de moto es como ABC12D", problemaPlacaMoto("AB12"))
        assertEquals("La placa de moto es como ABC12D", problemaPlacaMoto("ABC123"))
    }

    @Test
    fun `motor y chasis quedan en mayusculas sin espacios, y vacios son null`() {
        assertEquals("9C2JC5210PR123456", normalizarSerie(" 9c2 jc5210pr123456 "))
        assertEquals(null, normalizarSerie("  "))
    }
}
