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
class FotoDaoTest {

    private lateinit var db: EmpenosDatabase

    @Before
    fun crearBase() {
        db = EmpenosDatabase.crearEnMemoria(ApplicationProvider.getApplicationContext<Context>())
    }

    @After
    fun cerrarBase() = db.close()

    @Test
    fun `poner portada deja una sola`() {
        val dao = db.fotoDao()
        val primera = dao.insertar(FotoEntidad(articuloId = 1, archivo = "a.jpg", fecha = 1, portada = true))
        val segunda = dao.insertar(FotoEntidad(articuloId = 1, archivo = "b.jpg", fecha = 2))
        dao.insertar(FotoEntidad(articuloId = 2, archivo = "c.jpg", fecha = 3, portada = true))

        dao.ponerPortada(articuloId = 1, fotoId = segunda)

        val fotos = dao.deArticulo(1)
        assertEquals(listOf(segunda), fotos.filter { it.portada }.map { it.id })
        assertEquals(primera, fotos.last().id)
        assertEquals(2, dao.portadas().size)
    }

    @Test
    fun `deArticulo trae la portada primero y luego por fecha`() {
        val dao = db.fotoDao()
        dao.insertar(FotoEntidad(articuloId = 1, archivo = "a.jpg", fecha = 1))
        dao.insertar(FotoEntidad(articuloId = 1, archivo = "b.jpg", fecha = 2))
        dao.insertar(FotoEntidad(articuloId = 1, archivo = "c.jpg", fecha = 3, portada = true))
        assertEquals(listOf("c.jpg", "a.jpg", "b.jpg"), dao.deArticulo(1).map { it.archivo })
    }

    @Test
    fun `la imagen de referencia del modelo cuenta como archivo en uso`() {
        db.fotoDao().insertar(FotoEntidad(articuloId = 1, archivo = "a.jpg", fecha = 1))
        db.articuloDao().insertar(
            ArticuloEntidad(
                tipo = "CELULAR", marca = "Tecno", modelo = "Camon 40 Pro", imei = "352629450101886",
                metodoImei = "MANUAL", valorAvaluo = 1, tipoBloqueo = "NINGUNO", patronCifrado = null,
                patronIv = null, creadoEn = 1, imagenReferencia = "modelo.jpg",
            ),
        )
        assertEquals(setOf("a.jpg", "modelo.jpg"), db.fotoDao().archivos().toSet())
    }
}
