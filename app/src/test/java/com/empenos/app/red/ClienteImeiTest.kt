package com.empenos.app.red

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress

class ClienteImeiTest {

    private val imeiValido = "490154203237518"
    private lateinit var servidor: HttpServer
    private lateinit var baseUrl: String
    private var estadoRespondido = "LIMPIO"
    private var codigo = 200
    private var cuerpoRecibido = ""

    @Before
    fun arrancarServidor() {
        servidor = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        servidor.createContext("/imei/consulta") { exchange ->
            cuerpoRecibido = exchange.requestBody.bufferedReader().use { it.readText() }
            val bytes = """{"estado":"$estadoRespondido"}""".toByteArray()
            exchange.sendResponseHeaders(codigo, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        servidor.start()
        baseUrl = "http://127.0.0.1:${servidor.address.port}/"
    }

    @After
    fun detenerServidor() {
        servidor.stop(0)
    }

    @Test
    fun `sin conexion devuelve pendiente y no lanza error`() = runBlocking {
        val cliente = ClienteImei(baseUrl = "http://127.0.0.1:1/")
        assertTrue(cliente.consultar(imeiValido) is EstadoImei.Pendiente)
    }

    @Test
    fun `envia el IMEI en el cuerpo JSON`() = runBlocking {
        ClienteImei(baseUrl).consultar(imeiValido)
        assertEquals("""{"imei":"490154203237518"}""", cuerpoRecibido)
    }

    @Test
    fun `estado LIMPIO devuelve limpio`() = runBlocking {
        estadoRespondido = "LIMPIO"
        assertEquals(EstadoImei.Limpio, ClienteImei(baseUrl).consultar(imeiValido))
    }

    @Test
    fun `estado ROBADO devuelve robado`() = runBlocking {
        estadoRespondido = "ROBADO"
        assertEquals(EstadoImei.Robado, ClienteImei(baseUrl).consultar(imeiValido))
    }

    @Test
    fun `estado BLOQUEADO_MORA devuelve bloqueado por mora`() = runBlocking {
        estadoRespondido = "BLOQUEADO_MORA"
        assertEquals(EstadoImei.BloqueadoPorMora, ClienteImei(baseUrl).consultar(imeiValido))
    }

    @Test
    fun `estado desconocido devuelve pendiente`() = runBlocking {
        estadoRespondido = "QUIZAS"
        assertTrue(ClienteImei(baseUrl).consultar(imeiValido) is EstadoImei.Pendiente)
    }

    @Test
    fun `respuesta sin estado devuelve pendiente`() = runBlocking {
        estadoRespondido = ""
        assertTrue(ClienteImei(baseUrl).consultar(imeiValido) is EstadoImei.Pendiente)
    }

    @Test
    fun `error del servidor devuelve pendiente`() = runBlocking {
        codigo = 500
        assertTrue(ClienteImei(baseUrl).consultar(imeiValido) is EstadoImei.Pendiente)
    }

    @Test
    fun `imei invalido devuelve pendiente sin consultar`() = runBlocking {
        assertTrue(ClienteImei(baseUrl).consultar("123") is EstadoImei.Pendiente)
        assertEquals("", cuerpoRecibido)
    }
}
