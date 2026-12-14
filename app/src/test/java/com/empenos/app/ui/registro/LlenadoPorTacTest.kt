package com.empenos.app.ui.registro

import com.empenos.app.domain.ModeloTac
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LlenadoPorTacTest {

    private val tecno = ModeloTac("Tecno", "Camon 40 Pro 5G")
    private val redmi = ModeloTac("Xiaomi", "Redmi A3")

    @Test
    fun `con los campos vacios llena con el modelo del imei`() {
        val llenado = llenarPorTac(tecno, marca = "", modelo = "", llenadoPorImei = false, tacLlenado = null, tac = "35262945")
        assertEquals(Llenado("Tecno", "Camon 40 Pro 5G", porImei = true, tac = "35262945"), llenado)
    }

    @Test
    fun `lo que escribio la persona no se toca`() {
        assertNull(llenarPorTac(redmi, marca = "Tecno", modelo = "", llenadoPorImei = false, tacLlenado = null, tac = "86572307"))
    }

    @Test
    fun `los datos de imei info se cambian al poner el imei de otro telefono`() {
        // Se usó imei.info con el Tecno y luego se escribe el IMEI de un Redmi.
        val llenado = llenarPorTac(redmi, marca = "Tecno", modelo = "Camon 40 Pro", llenadoPorImei = true, tacLlenado = "35262945", tac = "86572307")
        assertEquals(Llenado("Xiaomi", "Redmi A3", porImei = true, tac = "86572307"), llenado)
    }

    @Test
    fun `los datos de imei info se quitan si el imei nuevo no se conoce`() {
        val llenado = llenarPorTac(null, marca = "Tecno", modelo = "Camon 40 Pro", llenadoPorImei = true, tacLlenado = "35262945", tac = "99999999")
        assertEquals(Llenado("", "", porImei = false, tac = null), llenado)
    }

    @Test
    fun `con el mismo imei no se pisan los datos de imei info`() {
        // imei.info dice "Camon 40 Pro" y la base TAC "Camon 40 Pro 5G": se queda lo de imei.info.
        assertNull(llenarPorTac(tecno, marca = "Tecno", modelo = "Camon 40 Pro", llenadoPorImei = true, tacLlenado = "35262945", tac = "35262945"))
    }
}
