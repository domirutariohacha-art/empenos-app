package com.empenos.app.ui.registro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImeiColombiaTest {

    @Test
    fun `el guion escribe el IMEI en el campo de la pagina`() {
        val guion = ImeiColombia.guionLlenar("490154203237518")
        assertTrue(guion.contains("getElementById('imei')"))
        assertTrue(guion.contains("'490154203237518'"))
        assertTrue(guion.contains("captchaRespuesta"))
    }

    @Test
    fun `solo pasan los digitos, nada de codigo`() {
        val guion = ImeiColombia.guionLlenar("4901'); alert('x")
        assertFalse(guion.contains("alert"))
        assertTrue(guion.contains("'4901'"))
    }

    @Test
    fun `la pagina es la consulta publica oficial`() {
        assertEquals("https://www.imeicolombia.com.co/", ImeiColombia.URL)
        assertTrue(ImeiColombia.esDeLaPagina("https://www.imeicolombia.com.co/#imei"))
        assertTrue(ImeiColombia.esDeLaPagina("https://imeicolombia.com.co/"))
        assertFalse(ImeiColombia.esDeLaPagina("https://otra.com/imeicolombia.com.co"))
    }
}
