package com.empenos.app.compartir

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class TextosCuentaTest {

    @Test
    fun `el celular lleva solo los ultimos 4 digitos del IMEI`() {
        assertEquals(
            "Xiaomi Redmi Note 13 · IMEI ••••7518",
            lineaArticulo("CELULAR", "Xiaomi", "Redmi Note 13", "490154203237518", null),
        )
    }

    @Test
    fun `la moto lleva la placa`() {
        assertEquals("Honda CB 190 · Placa ABC12D", lineaArticulo("MOTO", "Honda", "CB 190", null, "ABC12D"))
    }

    @Test
    fun `sin IMEI ni placa ni modelo queda solo lo que hay`() {
        assertEquals("GW Zeus", lineaArticulo("BICICLETA", "GW", "Zeus", null, null))
        assertEquals("Samsung", lineaArticulo("CELULAR", "Samsung", " ", null, null))
        assertEquals("Yamaha", lineaArticulo("MOTO", "Yamaha", "", null, null))
    }

    @Test
    fun `fechas en español`() {
        assertEquals("13 de marzo de 2026", fechaLarga(LocalDate.of(2026, 3, 13)))
        assertEquals("13 abr", fechaCorta(LocalDate.of(2026, 4, 13)))
        assertEquals("1 sept", fechaCorta(LocalDate.of(2026, 9, 1)))
    }

    @Test
    fun `numero de WhatsApp con el 57 de Colombia`() {
        assertEquals("573001234567", numeroWhatsApp("3001234567"))
        assertEquals("573001234567", numeroWhatsApp("+57 300 123 4567"))
        assertNull(numeroWhatsApp(""))
        assertNull(numeroWhatsApp("30012"))
    }
}
