package com.empenos.app.actualizacion

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.net.InetSocketAddress
import java.security.MessageDigest

class ActualizacionTest {

    @get:Rule
    val carpeta = TemporaryFolder()

    private lateinit var servidor: HttpServer
    private lateinit var baseUrl: String
    private var codigo = 200
    private var claveRecibida: String? = null
    private val apk = ByteArray(300_000) { (it % 251).toByte() }
    private val hashApk = MessageDigest.getInstance("SHA-256").digest(apk).joinToString("") { "%02x".format(it) }
    private lateinit var respuesta: String

    @Before
    fun arrancar() {
        servidor = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        servidor.createContext("/app/version") { ex ->
            claveRecibida = ex.requestHeaders.getFirst("X-Clave-App")
            val bytes = respuesta.toByteArray(Charsets.UTF_8)
            ex.sendResponseHeaders(codigo, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        servidor.createContext("/apk") { ex ->
            ex.sendResponseHeaders(200, apk.size.toLong())
            ex.responseBody.use { it.write(apk) }
        }
        servidor.start()
        baseUrl = "http://127.0.0.1:${servidor.address.port}/"
        respuesta = """{"versionCode":7,"versionName":"1.7","sha256":"$hashApk","tamano":${apk.size},"notas":"Placas de Venezuela","url":"${baseUrl}apk?token=x"}"""
    }

    @After
    fun detener() = servidor.stop(0)

    private fun version(sha: String = hashApk, tamano: Long = apk.size.toLong()) =
        VersionServidor(7, "1.7", sha, tamano, "Placas de Venezuela", "${baseUrl}apk?token=x")

    @Test
    fun `avisa cuando el servidor tiene una version mas nueva`() = runBlocking {
        assertEquals(BusquedaVersion.Nueva(version()), ClienteVersion(baseUrl, "clave-app").buscar(versionActual = 6))
        assertEquals("clave-app", claveRecibida)
    }

    @Test
    fun `no avisa si ya tiene esa version o una mas nueva`() = runBlocking {
        assertEquals(BusquedaVersion.AlDia, ClienteVersion(baseUrl).buscar(versionActual = 7))
        assertEquals(BusquedaVersion.AlDia, ClienteVersion(baseUrl).buscar(versionActual = 9))
    }

    @Test
    fun `sin versiones publicadas esta al dia`() = runBlocking {
        codigo = 404
        respuesta = """{"error":"Todavía no hay versiones publicadas"}"""
        assertEquals(BusquedaVersion.AlDia, ClienteVersion(baseUrl).buscar(versionActual = 1))
    }

    @Test
    fun `explica cuando no se pudo revisar`() = runBlocking {
        codigo = 503
        respuesta = """{"error":"Las actualizaciones no están activadas en el servidor"}"""
        assertEquals(
            BusquedaVersion.Fallo("Las actualizaciones no están activadas en el servidor"),
            ClienteVersion(baseUrl).buscar(versionActual = 1),
        )
        servidor.stop(0)
        assertEquals(BusquedaVersion.Fallo("Sin conexión con el servidor"), ClienteVersion(baseUrl).buscar(versionActual = 1))
    }

    @Test
    fun `descarga el apk, avisa el avance y revisa que llego completo`() = runBlocking {
        val avances = mutableListOf<Float>()
        val r = Descargador().bajar(version(), carpeta.root) { avances += it }
        assertTrue(r is Descarga.Lista)
        assertTrue((r as Descarga.Lista).archivo.readBytes().contentEquals(apk))
        assertEquals(1f, avances.last())
    }

    @Test
    fun `rechaza y borra un apk que no coincide`() = runBlocking {
        val r = Descargador().bajar(version(sha = "0".repeat(64)), carpeta.root) {}
        assertEquals(Descarga.Fallo("El archivo llegó dañado. Intenta otra vez."), r)
        assertFalse(carpeta.root.listFiles()!!.any { it.name.endsWith(".apk") })
    }
}
