package com.empenos.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarcasTest {

    @Test
    fun `sugiere marcas del tipo que empiezan por lo escrito`() {
        val sugerencias = sugerirMarcas("CELULAR", "sa", usadas = emptyList())
        assertEquals("Samsung", sugerencias.first())
    }

    @Test
    fun `no mezcla marcas de otro tipo`() {
        val sugerencias = sugerirMarcas("MOTO", "", usadas = emptyList())
        assertTrue("Yamaha" in sugerencias)
        assertTrue("Samsung" !in sugerencias)
    }

    @Test
    fun `las marcas ya usadas salen primero`() {
        val sugerencias = sugerirMarcas("MOTO", "", usadas = listOf("Suzuki"))
        assertEquals("Suzuki", sugerencias.first())
    }

    @Test
    fun `sin escribir nada no sugiere palabras usadas que no son marcas conocidas`() {
        val sugerencias = sugerirMarcas("CELULAR", "", usadas = listOf("tecnología", "Tecno"))
        assertEquals("Tecno", sugerencias.first())
        assertTrue("tecnología" !in sugerencias)
    }

    @Test
    fun `una marca usada fuera del catalogo sale cuando se empieza a escribir`() {
        assertEquals("Ñapa Bikes", sugerirMarcas("BICICLETA", "ña", usadas = listOf("Ñapa Bikes")).first())
    }

    @Test
    fun `ignora mayusculas y tildes al buscar`() {
        assertEquals("Huawei", sugerirMarcas("CELULAR", "HUA", usadas = emptyList()).first())
        assertEquals("Ñapa Bikes", sugerirMarcas("BICICLETA", "napa", usadas = listOf("Ñapa Bikes")).first())
    }

    @Test
    fun `no repite una marca usada que ya esta en el catalogo`() {
        val sugerencias = sugerirMarcas("CELULAR", "sam", usadas = listOf("samsung"))
        assertEquals(1, sugerencias.count { it.equals("samsung", ignoreCase = true) })
    }

    @Test
    fun `no sugiere nada si lo escrito ya es la marca exacta`() {
        assertTrue(sugerirMarcas("CELULAR", "Samsung", usadas = emptyList()).isEmpty())
    }

    @Test
    fun `muestra maximo cinco sugerencias`() {
        assertTrue(sugerirMarcas("CELULAR", "", usadas = emptyList()).size <= 5)
    }

    @Test
    fun `corrige la marca conocida a como se escribe`() {
        assertEquals("Samsung", normalizarMarca(" samsung ", "CELULAR", usadas = emptyList()))
        assertEquals("AKT", normalizarMarca("akt", "MOTO", usadas = emptyList()))
    }

    @Test
    fun `una marca nueva queda con mayuscula inicial y sin espacios de mas`() {
        assertEquals("Gw Lynx", normalizarMarca("  gw   lynx ", "BICICLETA", usadas = emptyList()))
    }

    @Test
    fun `respeta como se escribio antes una marca ya usada`() {
        assertEquals("BMX Pro", normalizarMarca("bmx pro", "BICICLETA", usadas = listOf("BMX Pro")))
    }
}
