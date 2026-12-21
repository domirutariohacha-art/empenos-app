package com.empenos.app.ui.prestamos

import android.graphics.BitmapFactory
import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FirmaTest {

    @get:Rule
    val carpeta = TemporaryFolder()

    @Test
    fun `sin trazos no guarda nada`() {
        val salida = carpeta.root.resolve("firma.png")
        assertNull(guardarFirma(emptyList(), 600, 300, salida))
        // Un toque suelto (un solo punto) tampoco cuenta como firma.
        assertNull(guardarFirma(listOf(listOf(Offset(10f, 10f))), 600, 300, salida))
        assertFalse(salida.exists())
    }

    @Test
    fun `con un trazo guarda un png del tamano pedido`() {
        val salida = carpeta.root.resolve("firma.png")
        val archivo = guardarFirma(listOf(listOf(Offset(10f, 10f), Offset(200f, 120f), Offset(400f, 60f))), 600, 300, salida)
        assertNotNull(archivo)
        val imagen = BitmapFactory.decodeFile(archivo!!.path)
        assertEquals(600, imagen.width)
        assertEquals(300, imagen.height)
    }
}
