package com.empenos.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CambioImeiTest {

    private val samsung = ModeloTac("Samsung", "Galaxy A15", "base moderna")
    private val tecno = ModeloTac("Tecno", "CM8", "base moderna")

    @Test
    fun `avisa cuando el IMEI es de otra marca`() {
        assertEquals(
            "Ojo: este IMEI es de un Samsung Galaxy A15, no de un Tecno. Revisa que no le hayan cambiado el IMEI.",
            avisoCambioImei("Tecno", samsung),
        )
    }

    @Test
    fun `no avisa si la marca coincide aunque se escriba distinto`() {
        assertNull(avisoCambioImei("TECNO", tecno))
        assertNull(avisoCambioImei(" tecno ", tecno))
    }

    @Test
    fun `no avisa por el modelo, que el IMEI suele traer como codigo`() {
        // La foto dice "Camon 40 5G" y la base dice "CM8": es el mismo teléfono.
        assertNull(avisoCambioImei("Tecno", tecno))
    }

    @Test
    fun `Redmi y Poco son de Xiaomi, y Honor sale como Huawei en IMEI viejos`() {
        assertNull(avisoCambioImei("Redmi", ModeloTac("Xiaomi", "23124RA7EO")))
        assertNull(avisoCambioImei("Poco", ModeloTac("Xiaomi", "X6 Pro")))
        assertNull(avisoCambioImei("Xiaomi", ModeloTac("Redmi", "Note 13")))
        assertNull(avisoCambioImei("Honor", ModeloTac("Huawei", "JSN-L23")))
    }

    @Test
    fun `sin marca escrita o sin dato del IMEI no hay aviso`() {
        assertNull(avisoCambioImei("", samsung))
        assertNull(avisoCambioImei("Tecno", null))
        assertNull(avisoCambioImei("Tecno", ModeloTac("", "")))
    }
}
