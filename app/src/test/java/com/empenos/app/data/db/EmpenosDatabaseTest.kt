package com.empenos.app.data.db

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EmpenosDatabaseTest {

    private lateinit var db: EmpenosDatabase

    @Before
    fun crearBase() {
        val contexto = ApplicationProvider.getApplicationContext<Context>()
        db = EmpenosDatabase.crearEnMemoria(contexto)
    }

    @After
    fun cerrarBase() {
        db.close()
    }

    @Test
    fun `busca un articulo por IMEI`() {
        val articulo = articuloDePrueba(imei = "490154203237518")
        db.articuloDao().insertar(articulo)

        val encontrado = db.articuloDao().buscarPorImei("490154203237518")

        assertNotNull(encontrado)
        assertEquals("Samsung", encontrado!!.marca)
    }

    @Test
    fun `devuelve null si el IMEI no existe`() {
        assertNull(db.articuloDao().buscarPorImei("000000000000000"))
    }

    @Test
    fun `la ultima consulta de un IMEI es la mas reciente`() {
        val dao = db.consultaDao()
        dao.insertar(ConsultaImeiEntidad(imei = "490154203237518", estado = "PENDIENTE", fechaHora = 1L, consultadoPor = "Tú", metodoImei = "MANUAL"))
        dao.insertar(ConsultaImeiEntidad(imei = "490154203237518", estado = "LIMPIO", fechaHora = 2L, consultadoPor = "Tú", metodoImei = "MANUAL"))

        val ultima = dao.ultimaPorImei("490154203237518")

        assertEquals("LIMPIO", ultima?.estado)
    }

    @Test
    fun `un empeno anulado no sale en la lista y al editarlo se guardan los cambios`() {
        val clienteId = db.clienteDao().insertar(ClienteEntidad(nombre = "Ana", cedula = "123", telefono = ""))
        val articuloId = db.articuloDao().insertar(articuloDePrueba(imei = "490154203237518"))
        val id = db.empenoDao().insertar(
            EmpenoEntidad(articuloId = articuloId, clienteId = clienteId, monto = 100, fechaInicio = 0, fechaVencimiento = 1, estado = "ACTIVO")
        )
        db.empenoDao().actualizar(db.empenoDao().porId(id)!!.copy(monto = 200))
        db.articuloDao().actualizar(db.articuloDao().porId(articuloId)!!.copy(modelo = "A15"))
        assertEquals(200L, db.listaDao().activos().single().monto)
        assertEquals("A15", db.listaDao().activos().single().modelo)
        assertEquals("Ana", db.clienteDao().porId(clienteId)?.nombre)

        db.empenoDao().cambiarEstado(id, "ANULADO")
        assertEquals(0, db.listaDao().activos().size)
    }

    private fun articuloDePrueba(imei: String) = ArticuloEntidad(
        tipo = "CELULAR",
        marca = "Samsung",
        modelo = "A14",
        imei = imei,
        metodoImei = "ESCANEADO",
        valorAvaluo = 350_000L,
        tipoBloqueo = "PATRON",
        patronCifrado = null,
        patronIv = null,
        creadoEn = 0L,
    )
}
