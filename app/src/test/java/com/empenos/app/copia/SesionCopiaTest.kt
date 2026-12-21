package com.empenos.app.copia

import com.empenos.app.red.RespuestaSesion
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SesionCopiaTest {

    private val guarda = GuardaMemoria()
    private var respuesta: RespuestaSesion = RespuestaSesion.Lista("a-2", "r-2")
    private val pedidos = mutableListOf<String>()
    private val sesion = SesionCopia(guarda) { pedidos += it; respuesta }

    @Test
    fun `sin sesion guardada no hay y tokenAcceso es Vencida sin llamar a nadie`() = runBlocking {
        assertFalse(sesion.hay())
        assertEquals(RespuestaSesion.Vencida, sesion.tokenAcceso())
        assertTrue(pedidos.isEmpty())
    }

    @Test
    fun `tokenAcceso usa el refresco guardado y guarda el nuevo`() = runBlocking {
        sesion.guardar("r-1")
        assertEquals(RespuestaSesion.Lista("a-2", "r-2"), sesion.tokenAcceso())
        assertEquals(listOf("r-1"), pedidos)
        assertEquals("r-2", guarda.leer())
    }

    @Test
    fun `con Vencida se olvida la sesion`() = runBlocking {
        sesion.guardar("r-1")
        respuesta = RespuestaSesion.Vencida
        assertEquals(RespuestaSesion.Vencida, sesion.tokenAcceso())
        assertFalse(sesion.hay())
        assertNull(guarda.leer())
    }

    @Test
    fun `sin internet no se olvida la sesion`() = runBlocking {
        sesion.guardar("r-1")
        respuesta = RespuestaSesion.SinInternet
        assertEquals(RespuestaSesion.SinInternet, sesion.tokenAcceso())
        assertEquals("r-1", guarda.leer())
    }
}
