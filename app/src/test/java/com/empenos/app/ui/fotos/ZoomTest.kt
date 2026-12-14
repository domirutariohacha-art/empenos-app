package com.empenos.app.ui.fotos

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Test

class ZoomTest {

    private val pantalla = Size(1000f, 2000f)
    // Foto horizontal 4000x3000: ajustada al ancho queda de 1000x750.
    private val foto = Size(4000f, 3000f)

    @Test
    fun `a escala 1 no hay desplazamiento`() {
        assertEquals(Offset.Zero, limitarDesplazamiento(1f, Offset(300f, -200f), pantalla, foto))
    }

    @Test
    fun `a escala 2 no deja ver mas alla del borde`() {
        // A 2x la foto mide 2000x1500: sobran 500 px a cada lado en ancho y nada en alto (cabe en 2000).
        assertEquals(Offset(500f, 0f), limitarDesplazamiento(2f, Offset(900f, 400f), pantalla, foto))
        assertEquals(Offset(-500f, 0f), limitarDesplazamiento(2f, Offset(-900f, -400f), pantalla, foto))
    }

    @Test
    fun `dentro del limite deja el desplazamiento como esta`() {
        assertEquals(Offset(120f, 0f), limitarDesplazamiento(2f, Offset(120f, 0f), pantalla, foto))
    }

    @Test
    fun `la escala se queda entre 1 y 5`() {
        assertEquals(1f, limitarEscala(0.3f))
        assertEquals(5f, limitarEscala(9f))
        assertEquals(2.5f, limitarEscala(2.5f))
    }
}
