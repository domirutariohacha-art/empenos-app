package com.empenos.app.copia

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class TextosCopiaTest {

    private val zona = ZoneId.of("America/Bogota")
    private fun momento(dia: Int, hora: Int, minuto: Int, mes: Int = 12) =
        LocalDateTime.of(2026, mes, dia, hora, minuto).atZone(zona).toInstant().toEpochMilli()
    private val ahora = momento(21, 10, 0)

    @Test
    fun `textos de la ultima copia`() {
        assertEquals("Nunca", textoUltimaCopia(null, ahora, zona))
        assertEquals("Hoy 2:14 a. m.", textoUltimaCopia(momento(21, 2, 14), ahora, zona))
        assertEquals("Ayer 9:05 p. m.", textoUltimaCopia(momento(20, 21, 5), ahora, zona))
        assertEquals("Hoy 12:00 p. m.", textoUltimaCopia(momento(21, 12, 0), ahora, zona))
        assertEquals("18 dic. 2026", textoUltimaCopia(momento(18, 9, 0), ahora, zona))
        assertEquals("3 ene. 2026", textoUltimaCopia(LocalDateTime.of(2026, 1, 3, 8, 0).atZone(zona).toInstant().toEpochMilli(), ahora, zona))
    }

    @Test
    fun `textoEspacio`() {
        assertEquals("0 KB", textoEspacio(0))
        assertEquals("1 KB", textoEspacio(300))
        assertEquals("850 KB", textoEspacio(850_000))
        assertEquals("12,4 MB", textoEspacio(12_400_000))
        assertEquals("1,0 MB", textoEspacio(1_000_000))
    }

    @Test
    fun `fecha de una copia por su nombre`() {
        assertEquals("20 dic. 2026", textoNombreCopia("20261220-021405"))
        assertEquals("1 ene. 2027", textoNombreCopia("20270101-000000"))
        assertEquals("una fecha que no se entiende", textoNombreCopia("basura"))
    }
}
