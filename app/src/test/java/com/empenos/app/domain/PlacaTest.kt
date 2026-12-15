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

    @Test
    fun `placas reales de Colombia de las fotos`() {
        assertEquals(null, problemaPlacaMoto("DAO-67F"))
        assertEquals(null, problemaPlacaMoto("EYO 33E"))
        assertEquals(true, esPlacaColombiana("DAO67F"))
    }

    @Test
    fun `placas reales de Venezuela de las fotos se aceptan pero no son de Colombia`() {
        assertEquals(null, problemaPlacaMoto("AC2V55F"))
        assertEquals(null, problemaPlacaMoto("ap3i07d"))
        assertEquals(false, esPlacaColombiana("AC2V55F"))
    }
}
