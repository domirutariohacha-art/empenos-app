package com.empenos.app.seguridad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AjustesCobroTest {

    private class Mapa : Preferencias {
        val datos = mutableMapOf<String, Any>()
        override fun texto(clave: String) = datos[clave] as String?
        override fun numero(clave: String) = datos[clave] as Long?
        override fun ponerTexto(clave: String, valor: String?) { if (valor == null) datos.remove(clave) else datos[clave] = valor }
        override fun ponerNumero(clave: String, valor: Long?) { if (valor == null) datos.remove(clave) else datos[clave] = valor }
    }

    @Test
    fun `sin tocar nada son 20 por ciento y 30 dias de espera`() {
        val ajustes = AjustesCobro(Mapa())
        assertEquals(20, ajustes.tasa)
        assertEquals(30, ajustes.diasEspera)
    }

    @Test
    fun `guarda lo que pone el dueno`() {
        val prefs = Mapa()
        assertNull(AjustesCobro(prefs).guardar(tasa = 15, diasEspera = 45))
        assertEquals(15, AjustesCobro(prefs).tasa)
        assertEquals(45, AjustesCobro(prefs).diasEspera)
    }

    @Test
    fun `no acepta valores sin sentido`() {
        val ajustes = AjustesCobro(Mapa())
        assertEquals("La tasa va de 1 a 100 %", ajustes.guardar(tasa = 0, diasEspera = 30))
        assertEquals("La tasa va de 1 a 100 %", ajustes.guardar(tasa = 101, diasEspera = 30))
        assertEquals("Los días de espera van de 0 a 365", ajustes.guardar(tasa = 20, diasEspera = 400))
        assertEquals(20, ajustes.tasa)
    }
}
