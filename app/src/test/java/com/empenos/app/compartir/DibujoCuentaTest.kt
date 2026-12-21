package com.empenos.app.compartir

import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import com.empenos.app.domain.estadoDeCuenta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DibujoCuentaTest {

    @get:Rule val carpeta = TemporaryFolder()

    private val inicio = LocalDate.of(2026, 3, 13)
    private val dibujo get() = DibujoCuenta(ApplicationProvider.getApplicationContext())

    private fun datos(meses: Long) = DatosDocumento(
        estado = estadoDeCuenta(2_000_000, 20, inicio, emptyList(), inicio.plusMonths(meses)),
        articulo = "Xiaomi Redmi Note 13 · IMEI ••••7518",
        cliente = "Ana Pérez",
        vence = LocalDate.of(2027, 1, 13),
        logoMarca = null,
    )

    @Test
    fun `png de 9 meses mide 1080 de ancho y crece con las filas`() {
        assertTrue(dibujo.alto(datos(20)) > dibujo.alto(datos(9)))
        val png = dibujo.png(datos(9), carpeta.newFile("cuenta.png"))
        val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(png.path, medidas)
        assertEquals(1080, medidas.outWidth)
        assertEquals(dibujo.alto(datos(9)), medidas.outHeight)
    }

    @Test
    fun `pdf se escribe y empieza con PDF`() {
        val pdf = dibujo.pdf(datos(9), carpeta.newFile("cuenta.pdf"))
        assertEquals("%PDF", pdf.readBytes().copyOfRange(0, 4).toString(Charsets.US_ASCII))
    }
}
