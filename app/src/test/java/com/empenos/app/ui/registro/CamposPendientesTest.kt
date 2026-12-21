package com.empenos.app.ui.registro

import com.empenos.app.ui.registro.CampoRegistro.AVALUO
import com.empenos.app.ui.registro.CampoRegistro.CLAVE
import com.empenos.app.ui.registro.CampoRegistro.IMEI
import com.empenos.app.ui.registro.CampoRegistro.MARCA
import com.empenos.app.ui.registro.CampoRegistro.MONTO
import com.empenos.app.ui.registro.CampoRegistro.NOMBRE
import com.empenos.app.ui.registro.CampoRegistro.PLACA
import com.empenos.app.ui.registro.CampoRegistro.REPETIR_IMEI
import com.empenos.app.ui.registro.CampoRegistro.VENCE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CamposPendientesTest {

    private val celularCompleto = FormularioRegistro(
        esCelular = true, esMoto = false, marca = "Samsung", problemaPlaca = null,
        imei = "490154203237518", imeiRepetido = "490154203237518", escaneado = false, problemaClave = null,
        avaluo = "400000", nombre = "Ana", monto = "250000", fechasBien = true,
    )

    @Test
    fun `un celular completo no tiene nada pendiente`() {
        assertEquals(emptyList<CampoRegistro>(), camposPendientes(celularCompleto))
    }

    @Test
    fun `la cedula no se pide`() {
        // FormularioRegistro ni siquiera la recibe: nunca puede quedar pendiente.
        assertEquals(emptyList<CampoRegistro>(), camposPendientes(celularCompleto))
    }

    @Test
    fun `salen en el orden en que se ven en la pantalla`() {
        val vacio = celularCompleto.copy(marca = "", imei = "", imeiRepetido = "", avaluo = "", nombre = "", monto = "", fechasBien = false)
        assertEquals(listOf(MARCA, IMEI, AVALUO, NOMBRE, MONTO, VENCE), camposPendientes(vacio))
    }

    @Test
    fun `una clave mal puesta tambien cuenta como pendiente`() {
        assertEquals(listOf(CLAVE), camposPendientes(celularCompleto.copy(problemaClave = "Dibuja al menos 4 puntos")))
    }

    @Test
    fun `el IMEI repetido distinto cuenta, pero no si se escaneo`() {
        val distinto = celularCompleto.copy(imeiRepetido = "490154203237519")
        assertEquals(listOf(REPETIR_IMEI), camposPendientes(distinto))
        assertEquals(emptyList<CampoRegistro>(), camposPendientes(distinto.copy(escaneado = true)))
    }

    @Test
    fun `en una moto la placa mala cuenta y el IMEI y la clave no`() {
        val moto = celularCompleto.copy(esCelular = false, esMoto = true, imei = "", imeiRepetido = "", problemaClave = "x", problemaPlaca = "Falta la placa de la moto")
        assertEquals(listOf(PLACA), camposPendientes(moto))
    }

    @Test
    fun `el mensaje dice cuales campos faltan`() {
        assertNull(mensajePendientes(emptyList()))
        assertEquals("Falta llenar o corregir: Nombre completo.", mensajePendientes(listOf(NOMBRE)))
        assertEquals("Falta llenar o corregir: Marca y Avalúo.", mensajePendientes(listOf(MARCA, AVALUO)))
        assertEquals(
            "Falta llenar o corregir: IMEI, Clave del teléfono y Monto prestado.",
            mensajePendientes(listOf(IMEI, CLAVE, MONTO)),
        )
    }
}
