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

    @Test
    fun `el resumen dice procesador, pantalla, bateria y ano`() {
        val ficha = listOf(
            "Tipo de dispositivo" to "Smartphone",
            "Lanzado" to "03 2025",
            "Chipset" to "Mediatek Dimensity 7300",
            "Batería" to "Li-Po, 5200 mah",
            "Pantalla" to "AMOLED 74.6 x 164.4px (6.78)",
        )
        assertEquals("Mediatek Dimensity 7300 · AMOLED 6.78\" · 5200 mAh · 2025", resumenFichaTecnica(ficha))
    }

    @Test
    fun `el resumen usa lo que haya, tal como viene si no lo entiende`() {
        assertEquals("Snapdragon 680 · LCD grande", resumenFichaTecnica(listOf("Chipset" to "Snapdragon 680", "Pantalla" to "LCD grande")))
        assertEquals("", resumenFichaTecnica(emptyList()))
    }
}
