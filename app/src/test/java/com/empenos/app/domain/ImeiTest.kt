package com.empenos.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImeiTest {

    @Test
    fun `IMEI valido con Luhn correcto`() {
        val r = Imei.validar("490154203237518")
        assertTrue(r is ResultadoImei.Valido)
        assertEquals("490154203237518", (r as ResultadoImei.Valido).imei)
    }

    @Test
    fun `rechaza 14 digitos`() {
        assertTrue(Imei.validar("49015420323751") is ResultadoImei.Invalido)
    }

    @Test
    fun `rechaza letras`() {
        assertTrue(Imei.validar("49015420323751A") is ResultadoImei.Invalido)
    }

    @Test
    fun `rechaza digito de control incorrecto`() {
        assertTrue(Imei.validar("490154203237519") is ResultadoImei.Invalido)
    }

    @Test
    fun `quita espacios y guiones antes de validar`() {
        val r = Imei.validar("490154 203237-518")
        assertTrue(r is ResultadoImei.Valido)
        assertEquals("490154203237518", (r as ResultadoImei.Valido).imei)
    }

    @Test
    fun `esLuhnValido acepta otro IMEI valido`() {
        assertTrue(Imei.esLuhnValido("352099001761481"))
    }

    @Test
    fun `esLuhnValido rechaza digito de control incorrecto`() {
        assertTrue(!Imei.esLuhnValido("352099001761482"))
    }
}
