package com.empenos.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FichaTecnicaTest {

    @Test
    fun `se guarda y se lee igual`() {
        val ficha = listOf("Chipset" to "Mediatek Dimensity 7300", "Pantalla" to "AMOLED 6.78")
        assertEquals(ficha, leerFichaTecnica(escribirFichaTecnica(ficha)))
    }

    @Test
    fun `sin ficha no se guarda nada`() {
        assertNull(escribirFichaTecnica(emptyList()))
        assertEquals(emptyList<Pair<String, String>>(), leerFichaTecnica(null))
        assertEquals(emptyList<Pair<String, String>>(), leerFichaTecnica(""))
    }

    @Test
    fun `los saltos de linea y tabuladores de la pagina no la danan`() {
        val ficha = listOf("Pan\ttalla" to "AMOLED\n6.78")
        assertEquals(listOf("Pan talla" to "AMOLED 6.78"), leerFichaTecnica(escribirFichaTecnica(ficha)))
    }
}
