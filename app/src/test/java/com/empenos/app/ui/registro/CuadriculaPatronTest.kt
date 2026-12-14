package com.empenos.app.ui.registro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CuadriculaPatronTest {

    @Test
    fun `al saltar sobre un punto libre se agrega el del medio, como en Android`() {
        assertEquals(listOf(0, 1, 2), agregarPunto(listOf(0), 2))
        assertEquals(listOf(0, 4, 8), agregarPunto(listOf(0), 8))
        assertEquals(listOf(6, 3, 0), agregarPunto(listOf(6), 0))
    }

    @Test
    fun `si el punto del medio ya se uso, no se repite`() {
        assertEquals(listOf(1, 0, 2), agregarPunto(listOf(1, 0), 2))
    }

    @Test
    fun `un punto ya usado no se vuelve a agregar`() {
        assertEquals(listOf(0, 1), agregarPunto(listOf(0, 1), 0))
    }

    @Test
    fun `entre vecinos o en diagonal corta no hay punto en medio`() {
        assertEquals(listOf(0, 5), agregarPunto(listOf(0), 5))
        assertEquals(listOf(4, 2), agregarPunto(listOf(4), 2))
    }

    @Test
    fun `reconoce el punto tocado solo cerca del centro`() {
        // Cuadrícula de 300 de lado: centros en 50, 150 y 250.
        assertEquals(0, puntoTocado(52f, 48f, 300f))
        assertEquals(4, puntoTocado(150f, 160f, 300f))
        assertEquals(8, puntoTocado(240f, 255f, 300f))
        assertNull(puntoTocado(100f, 100f, 300f))
    }
}
