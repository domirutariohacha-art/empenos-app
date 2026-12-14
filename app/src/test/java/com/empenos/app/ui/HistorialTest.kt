package com.empenos.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HistorialTest {

    @Test
    fun `al cambiar de pestana se recuerda la anterior`() {
        assertEquals(listOf("REGISTRO"), irA(emptyList(), actual = "REGISTRO", nueva = "LISTA"))
    }

    @Test
    fun `tocar la misma pestana no cambia el historial`() {
        assertEquals(listOf("A"), irA(listOf("A"), actual = "B", nueva = "B"))
    }

    @Test
    fun `una pestana no se repite en el historial`() {
        // A -> B -> A -> B: atrás desde B vuelve a A una sola vez, no da vueltas.
        var h = irA(emptyList(), "A", "B")
        h = irA(h, "B", "A")
        h = irA(h, "A", "B")
        assertEquals(listOf("A"), h)
    }

    @Test
    fun `atras vuelve a la pestana anterior`() {
        assertEquals(Volver(historial = listOf("A"), pantalla = "B"), volver(listOf("A", "B")))
    }

    @Test
    fun `sin historial no hay a donde volver`() {
        assertNull(volver(emptyList<String>()))
    }
}
