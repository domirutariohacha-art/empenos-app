package com.empenos.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class BaseTacTest {

    private val texto = """
        # Osmocom TAC database
        # Licencia CC-BY-SA
        86751306	Xiaomi	Redmi 9A
        35104463	Apple	iPhone 13
        01020100	Siemens
        malo	X	Y
    """.trimIndent()

    private val base = BaseTac.leer(texto.reader())

    // Formato compacto: cada modelo una vez (@), y los TAC apuntan a su número.
    private val compacta = BaseTac.leer(
        """
        # TAC database (c) 2026
        @Tecno	Camon 40 Pro 5G
        @Samsung	Galaxy A15 5G
        35770228	0
        35702733	0
        35988227	1
        35000000	7
        """.trimIndent().reader(),
        fuente = "base moderna",
    )

    @Test
    fun `reconoce el modelo por los primeros 8 digitos del IMEI`() {
        assertEquals(ModeloTac("Xiaomi", "Redmi 9A"), base.buscar("867513061234567"))
    }

    @Test
    fun `basta con tener los 8 digitos aunque el IMEI este incompleto`() {
        assertEquals(ModeloTac("Apple", "iPhone 13"), base.buscar("35104463"))
    }

    @Test
    fun `con menos de 8 digitos o un TAC desconocido no hay resultado`() {
        assertNull(base.buscar("8675130"))
        assertNull(base.buscar("99999999123456"))
    }

    @Test
    fun `acepta un TAC sin modelo y salta lineas malas y comentarios`() {
        assertEquals(ModeloTac("Siemens", ""), base.buscar("010201001111111"))
        assertEquals(3, base.tamano)
    }

    @Test
    fun `lee el formato compacto y dice de que base salio`() {
        assertEquals(ModeloTac("Tecno", "Camon 40 Pro 5G", "base moderna"), compacta.buscar("357027331234567"))
        assertEquals(ModeloTac("Samsung", "Galaxy A15 5G", "base moderna"), compacta.buscar("35988227"))
        assertNull(compacta.buscar("35000000")) // apunta a un modelo que no existe
        assertEquals(3, compacta.tamano)
    }

    @Test
    fun `busca primero en la primera base y si no esta en la siguiente`() {
        val ambas = BasesTac(listOf(compacta, base))
        assertEquals("Tecno", ambas.buscar("35770228")?.marca)
        assertEquals("Xiaomi", ambas.buscar("86751306")?.marca)
        assertNull(ambas.buscar("11111111"))
    }

    @Test
    fun `los archivos de la app cargan y traen su licencia`() {
        val osmocom = File("src/main/assets/${BaseTac.ARCHIVO_OSMOCOM}")
        assertEquals(true, osmocom.readText().startsWith("# Osmocom TAC database"))
        val viejos = osmocom.reader().use { BaseTac.leer(it) }
        assertEquals(true, viejos.tamano > 20_000)
        assertEquals(ModeloTac("Xiaomi", "Redmi 9A"), viejos.buscar("86751306"))

        val moderna = File("src/main/assets/${BaseTac.ARCHIVO_MODERNA}")
        assertEquals(true, moderna.readText().startsWith("# TAC database (c) 2026 Moaz Ebrahem"))
        val nuevos = moderna.reader().use { BaseTac.leer(it) }
        assertEquals(true, nuevos.tamano > 270_000)
        assertEquals(ModeloTac("Tecno", "Camon 40 Pro 5G"), nuevos.buscar("35770228"))
    }
}
