package com.empenos.app.copia

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.empenos.app.data.db.ArticuloEntidad
import com.empenos.app.data.db.ClienteEntidad
import com.empenos.app.data.db.EmpenoEntidad
import com.empenos.app.data.db.EmpenosDatabase
import com.empenos.app.seguridad.AlmacenPatron
import com.empenos.app.seguridad.PatronCifrado
import java.io.File
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RecuperarTest {

    private val contexto = ApplicationProvider.getApplicationContext<Context>()
    private val viejo = AlmacenPatron(SecretKeySpec(ByteArray(32) { 1 }, "AES"))
    private val nuevo = AlmacenPatron(SecretKeySpec(ByteArray(32) { 2 }, "AES"))

    private suspend fun paqueteConUnCelular(): Paquete = withContext(Dispatchers.IO) {
        val db = EmpenosDatabase.crear(contexto)
        val c = viejo.cifrarTexto("1234")
        val articulo = db.articuloDao().insertar(
            ArticuloEntidad(
                tipo = "CELULAR", marca = "Samsung", modelo = "A15", imei = null, metodoImei = "MANUAL", valorAvaluo = 1,
                tipoBloqueo = "PIN", patronCifrado = c.datos, patronIv = c.iv, creadoEn = 1,
            ),
        )
        val cliente = db.clienteDao().insertar(ClienteEntidad(nombre = "Juan", cedula = "1", telefono = "3"))
        db.empenoDao().insertar(EmpenoEntidad(articuloId = articulo, clienteId = cliente, monto = 1, fechaInicio = 1, fechaVencimiento = 2, estado = "ACTIVO"))
        val foto = File(contexto.cacheDir, "foto.db")
        fotoDeLaBase(db, foto)
        db.close()
        val p = Paquete(foto.readBytes(), clavesDe(foto, viejo), mapOf("tasa" to "n:15"), emptyList())
        // El teléfono nuevo: base vacía.
        contexto.deleteDatabase("empenos.db")
        EmpenosDatabase.crear(contexto).also { it.articuloDao().porId(1) }.close()
        p
    }

    @Test
    fun `contar los datos de una base`() = runBlocking {
        val p = paqueteConUnCelular()
        val archivo = File(contexto.cacheDir, "contar.db").also { it.writeBytes(p.base) }
        assertEquals(1 to 0, contarDatos(archivo))
        assertEquals(0 to 0, contarDatos(contexto.getDatabasePath("empenos.db")))
        assertEquals(0 to 0, contarDatos(File(contexto.cacheDir, "no-existe.db")))
    }

    @Test
    fun `aplicar el paquete deja los datos y las claves de la copia`() = runBlocking {
        val p = paqueteConUnCelular()
        var reinicio = false
        aplicarPaquete(contexto, p, nuevo, cerrarBase = {}, reiniciar = { reinicio = true })
        val db = EmpenosDatabase.crear(contexto)
        val articulo = withContext(Dispatchers.IO) { db.articuloDao().porId(1)!! }
        assertEquals("1234", nuevo.descifrar(PatronCifrado(articulo.patronCifrado!!, articulo.patronIv!!)))
        assertEquals(1 to 0, contarDatos(contexto.getDatabasePath("empenos.db")))
        db.close()
        assertEquals(15L, contexto.getSharedPreferences("ajustes", Context.MODE_PRIVATE).getLong("tasa", 0))
        assertEquals(true, reinicio)
    }

    @Test
    fun `una copia de una version mas nueva de la app no se aplica`() = runBlocking {
        val p = paqueteConUnCelular()
        val archivo = File(contexto.cacheDir, "nueva.db").also { it.writeBytes(p.base) }
        android.database.sqlite.SQLiteDatabase.openDatabase(archivo.path, null, 0).use { it.version = 99 }
        val masNueva = Paquete(archivo.readBytes(), p.claves, p.ajustes, p.archivos)
        assertThrows(CopiaDanada::class.java) {
            runBlocking { aplicarPaquete(contexto, masNueva, nuevo, cerrarBase = {}, reiniciar = {}) }
        }
        assertEquals(0 to 0, contarDatos(contexto.getDatabasePath("empenos.db")))
    }

    @Test
    fun `un telefono con solo clientes tiene datos`() = runBlocking {
        paqueteConUnCelular()
        val ruta = contexto.getDatabasePath("empenos.db")
        assertEquals(false, tieneDatos(ruta))
        val db = EmpenosDatabase.crear(contexto)
        withContext(Dispatchers.IO) { db.clienteDao().insertar(ClienteEntidad(nombre = "Ana", cedula = "2", telefono = "3")) }
        db.close()
        assertEquals(0 to 0, contarDatos(ruta))
        assertEquals(true, tieneDatos(ruta))
        assertEquals(false, tieneDatos(File(contexto.cacheDir, "no-existe.db")))
    }
}
