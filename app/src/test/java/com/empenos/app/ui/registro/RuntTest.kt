package com.empenos.app.ui.registro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RuntTest {
    @Test
    fun `el guion escribe placa y cedula limpias, sin nada que rompa el JavaScript`() {
        val guion = Runt.guionLlenar("abc-12d'", "1.234'567")
        assertTrue(guion.contains("'ABC12D'"))
        assertTrue(guion.contains("'1234567'"))
        assertFalse(guion.contains("12d'"))
    }

    @Test
    fun `solo se navega dentro del RUNT`() {
        assertTrue(Runt.esDeLaPagina("https://portalpublico.runt.gov.co/#/consulta-vehiculo"))
        assertTrue(Runt.esDeLaPagina("https://www.runt.gov.co/consultaCiudadana/"))
        assertFalse(Runt.esDeLaPagina("https://runt.gov.co.ejemplo.com/"))
        assertFalse(Runt.esDeLaPagina("https://www.google.com/"))
    }

    @Test
    fun `si la pagina queda en blanco la recarga una sola vez`() {
        val guion = Runt.guionLlenar("ABC12D", "1")
        assertTrue(guion.contains("location.reload()"))
        assertTrue(guion.contains("sessionStorage"))
    }
}
