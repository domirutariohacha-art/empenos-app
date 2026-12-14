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
    fun `el archivo de la app carga y trae su licencia`() {
        val archivo = File("src/main/assets/tac_osmocom.tsv")
        assertEquals(true, archivo.readText().startsWith("# Osmocom TAC database"))
        val real = archivo.reader().use { BaseTac.leer(it) }
        assertEquals(true, real.tamano > 20_000)
        assertEquals(ModeloTac("Xiaomi", "Redmi 9A"), real.buscar("86751306"))
    }
}
