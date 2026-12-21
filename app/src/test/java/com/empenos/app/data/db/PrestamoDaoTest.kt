package com.empenos.app.data.db

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PrestamoDaoTest {

    private lateinit var db: EmpenosDatabase
    private val dao get() = db.prestamoDao()

    @Before
    fun abrir() {
        db = EmpenosDatabase.crearEnMemoria(ApplicationProvider.getApplicationContext<Context>())
    }

    @After
    fun cerrar() = db.close()

    private fun prestamo(lado: String, nombre: String, estado: String = "ACTIVO") = PrestamoEntidad(
        lado = lado, nombre = nombre, monto = 100_000, tasa = 10, fechaInicio = 1_000, fechaVencimiento = 2_000, estado = estado,
    )

    private fun mov(tipo: String, valor: Long, fecha: Long) =
        MovimientoPrestamoEntidad(prestamoId = 0, tipo = tipo, valor = valor, fecha = fecha)

    @Test
    fun `crear guarda el prestamo y su movimiento inicial`() {
        val id = dao.crear(prestamo("ME_DEBEN", "Juan"), mov("PRESTAMO", 100_000, 1_000))
        assertEquals("Juan", dao.porId(id)?.nombre)
        assertEquals(listOf("PRESTAMO" to id), dao.movimientos(id).map { it.tipo to it.prestamoId })
    }

    @Test
    fun `activos separa los lados y deja fuera los pagados`() {
        dao.crear(prestamo("ME_DEBEN", "Juan"), mov("PRESTAMO", 100_000, 1_000))
        dao.crear(prestamo("YO_DEBO", "Pedro"), mov("PRESTAMO", 100_000, 1_000))
        dao.crear(prestamo("ME_DEBEN", "Ana", estado = "PAGADO"), mov("PRESTAMO", 100_000, 1_000))
        assertEquals(listOf("Juan"), dao.activos("ME_DEBEN").map { it.nombre })
        assertEquals(listOf("Pedro"), dao.activos("YO_DEBO").map { it.nombre })
    }

    @Test
    fun `aplicar guarda los movimientos en orden y actualiza el prestamo`() {
        val id = dao.crear(prestamo("ME_DEBEN", "Juan"), mov("PRESTAMO", 100_000, 1_000))
        val p = dao.porId(id)!!
        dao.aplicar(p.copy(fechaVencimiento = 9_000), listOf(mov("ABONO", 5_000, 3_000).copy(prestamoId = id), mov("INTERES", 10_000, 3_000).copy(prestamoId = id)))
        assertEquals(listOf("PRESTAMO", "ABONO", "INTERES"), dao.movimientos(id).map { it.tipo })
        assertEquals(9_000L, dao.porId(id)?.fechaVencimiento)
    }

    @Test
    fun `archivos trae las fotos y firmas para que no se borren`() {
        dao.crear(prestamo("ME_DEBEN", "Juan").copy(foto = "f1.jpg", firma = "s1.png"), mov("PRESTAMO", 100_000, 1_000))
        dao.crear(prestamo("YO_DEBO", "Pedro"), mov("PRESTAMO", 100_000, 1_000))
        assertEquals(setOf("f1.jpg", "s1.png"), dao.archivos().toSet())
    }
}
