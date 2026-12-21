package com.empenos.app.copia

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.empenos.app.data.db.ArticuloEntidad
import com.empenos.app.data.db.EmpenosDatabase
import com.empenos.app.data.db.FotoEntidad
import com.empenos.app.data.db.MovimientoPrestamoEntidad
import com.empenos.app.data.db.PrestamoEntidad
import com.empenos.app.seguridad.AlmacenPatron
import java.io.File
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PaqueteCopiaTest {

    private val contexto = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var db: EmpenosDatabase
    private val almacen = AlmacenPatron(SecretKeySpec(ByteArray(32) { 7 }, "AES"))

    @Before
    fun abrir() {
        db = EmpenosDatabase.crearEnMemoria(contexto)
    }

    @After
    fun cerrar() = db.close()

    private fun celular(clave: String?) = ArticuloEntidad(
        tipo = "CELULAR", marca = "Samsung", modelo = "A15", imei = null, metodoImei = "MANUAL", valorAvaluo = 300_000,
        tipoBloqueo = if (clave == null) "NINGUNO" else "PIN",
        patronCifrado = clave?.let { almacen.cifrarTexto(it).datos }, patronIv = null, creadoEn = 1_000,
    ).let { a -> if (clave == null) a else almacen.cifrarTexto(clave).let { c -> a.copy(patronCifrado = c.datos, patronIv = c.iv) } }

    @Test
    fun `armar y abrir devuelve lo mismo`() {
        val p = Paquete(
            base = byteArrayOf(1, 2, 3, 4),
            claves = listOf(ClaveExportada(5, "1234"), ClaveExportada(9, "a=b:c\nd")),
            ajustes = mapOf("tasa" to "20", "raro" to "ñ = sí"),
            archivos = listOf("f1.jpg", "firma-x.png"),
        )
        val abierto = PaqueteCopia.abrir(PaqueteCopia.armar(p))
        assertArrayEquals(p.base, abierto.base)
        assertEquals(p.claves, abierto.claves)
        assertEquals(p.ajustes, abierto.ajustes)
        assertEquals(p.archivos, abierto.archivos)
    }

    @Test
    fun `abrir algo que no es zip lanza CopiaDanada`() {
        assertThrows(CopiaDanada::class.java) { PaqueteCopia.abrir("no soy un zip".toByteArray()) }
    }

    @Test
    fun `la foto de la base trae los empenos y prestamos guardados`() = runBlocking {
        db.articuloDao().insertar(celular("1234"))
        db.prestamoDao().crear(
            PrestamoEntidad(lado = "ME_DEBEN", nombre = "Juan Pérez", monto = 100_000, tasa = 10, fechaInicio = 1, fechaVencimiento = 2),
            MovimientoPrestamoEntidad(prestamoId = 0, tipo = "PRESTAMO", valor = 100_000, fecha = 1),
        )
        val destino = File(contexto.cacheDir, "foto-base.db").also { it.delete() }
        fotoDeLaBase(db, destino)
        SQLiteDatabase.openDatabase(destino.path, null, SQLiteDatabase.OPEN_READONLY).use { leida ->
            leida.rawQuery("SELECT COUNT(*) FROM articulos", null).use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
            leida.rawQuery("SELECT nombre FROM prestamos", null).use { it.moveToFirst(); assertEquals("Juan Pérez", it.getString(0)) }
        }
    }

    @Test
    fun `clavesDe saca las claves descifradas de la foto de la base`() = runBlocking {
        val conClave = db.articuloDao().insertar(celular("1234"))
        db.articuloDao().insertar(celular(null))
        val destino = File(contexto.cacheDir, "foto-claves.db").also { it.delete() }
        fotoDeLaBase(db, destino)
        assertEquals(listOf(ClaveExportada(conClave, "1234")), clavesDe(destino, almacen))
    }

    @Test
    fun `archivosEnUso suma fotos, firma y foto del prestamo`() {
        val articulo = db.articuloDao().insertar(celular(null))
        db.fotoDao().insertar(FotoEntidad(articuloId = articulo, archivo = "f1.jpg", fecha = 1))
        db.prestamoDao().crear(
            PrestamoEntidad(lado = "ME_DEBEN", nombre = "Ana", monto = 1, tasa = 10, fechaInicio = 1, fechaVencimiento = 2, foto = "p1.jpg", firma = "firma-1.png"),
            MovimientoPrestamoEntidad(prestamoId = 0, tipo = "PRESTAMO", valor = 1, fecha = 1),
        )
        assertEquals(listOf("f1.jpg", "firma-1.png", "p1.jpg"), archivosEnUso(db))
    }
}
