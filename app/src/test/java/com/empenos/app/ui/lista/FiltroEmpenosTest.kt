package com.empenos.app.ui.lista

import com.empenos.app.domain.Alerta
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class FiltroEmpenosTest {

    private fun fila(id: Long, tipo: String, alerta: Alerta) = FilaEmpeno(
        id = id, descripcion = "$tipo X", alerta = alerta, vencimiento = LocalDate.of(2027, 1, 1),
        nombreCliente = "Ana", cedula = "1", imei = null, monto = 1, tipo = tipo,
    )

    private val filas = listOf(
        fila(1, "CELULAR", Alerta.VENCIDO),
        fila(2, "MOTO", Alerta.VENCIDO),
        fila(3, "CELULAR", Alerta.NINGUNA),
        fila(4, "BICICLETA", Alerta.PROXIMO_VENCIMIENTO),
    )

    @Test
    fun `sin filtros muestra todo en el mismo orden`() {
        assertEquals(listOf(1L, 2L, 3L, 4L), filtrarEmpenos(filas, tipo = null, alerta = null).map { it.id })
    }

    @Test
    fun `filtra por tipo`() {
        assertEquals(listOf(1L, 3L), filtrarEmpenos(filas, tipo = "CELULAR", alerta = null).map { it.id })
    }

    @Test
    fun `filtra por estado`() {
        assertEquals(listOf(1L, 2L), filtrarEmpenos(filas, tipo = null, alerta = Alerta.VENCIDO).map { it.id })
    }

    @Test
    fun `combina tipo y estado`() {
        assertEquals(listOf(2L), filtrarEmpenos(filas, tipo = "MOTO", alerta = Alerta.VENCIDO).map { it.id })
    }
}
