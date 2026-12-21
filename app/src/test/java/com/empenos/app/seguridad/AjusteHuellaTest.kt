package com.empenos.app.seguridad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AjusteHuellaTest {

    @Test
    fun `sin huella guardada en el telefono no se puede prender`() {
        val ajuste = ajusteHuella(activa = false, hayHuella = false)
        assertFalse(ajuste.prendido)
        assertFalse(ajuste.sePuedeTocar)
        assertEquals("Primero guarda una huella en los ajustes del teléfono", ajuste.detalle)
    }

    @Test
    fun `con huella en el telefono y apagada se puede prender`() {
        val ajuste = ajusteHuella(activa = false, hayHuella = true)
        assertFalse(ajuste.prendido)
        assertTrue(ajuste.sePuedeTocar)
        assertEquals("Abre la app con tu huella en vez de la contraseña", ajuste.detalle)
    }

    @Test
    fun `prendida se ve prendida y se puede apagar`() {
        val ajuste = ajusteHuella(activa = true, hayHuella = true)
        assertTrue(ajuste.prendido)
        assertTrue(ajuste.sePuedeTocar)
        assertEquals("La app se abre con tu huella. La contraseña sigue sirviendo", ajuste.detalle)
    }

    @Test
    fun `si borraron las huellas del telefono se ve apagada`() {
        val ajuste = ajusteHuella(activa = true, hayHuella = false)
        assertFalse(ajuste.prendido)
        assertFalse(ajuste.sePuedeTocar)
        assertEquals("Primero guarda una huella en los ajustes del teléfono", ajuste.detalle)
    }
}
