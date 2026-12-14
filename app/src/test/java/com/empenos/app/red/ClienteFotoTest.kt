package com.empenos.app.red

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress
import java.util.Base64

class ClienteFotoTest {

    private lateinit var servidor: HttpServer
    private lateinit var baseUrl: String
    private var respuesta = """{"marca":"Samsung","modelo":"Galaxy A15"}"""
    private var codigo = 200
    private var cuerpoRecibido = ""
    private val foto = ByteArray(500) { it.toByte() }

    @Before
    fun arrancarServidor() {
        servidor = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        servidor.createContext("/articulo/identificar") { exchange ->
            cuerpoRecibido = exchange.requestBody.bufferedReader().use { it.readText() }
            val bytes = respuesta.toByteArray()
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
    fun `envia la foto en base64 y el tipo`() = runBlocking {
        ClienteFoto(baseUrl).identificar(foto, "MOTO")
        val esperado = """{"tipo":"MOTO","imagen":"${Base64.getEncoder().encodeToString(foto)}"}"""
        assertEquals(esperado, cuerpoRecibido)
    }

    @Test
    fun `devuelve la marca y el modelo leidos`() = runBlocking {
        assertEquals(ResultadoFoto.Leido("Samsung", "Galaxy A15"), ClienteFoto(baseUrl).identificar(foto, "CELULAR"))
    }

    @Test
    fun `entiende comillas y tildes escapadas`() = runBlocking {
        respuesta = """{"marca":"Bajaj","modelo":"Pulsar \"NS\" 200 é"}"""
        assertEquals(ResultadoFoto.Leido("Bajaj", "Pulsar \"NS\" 200 é"), ClienteFoto(baseUrl).identificar(foto, "MOTO"))
    }

    @Test
    fun `si el servidor no tiene IA devuelve no leido`() = runBlocking {
        codigo = 503
        respuesta = """{"error":"apagada"}"""
        assertTrue(ClienteFoto(baseUrl).identificar(foto, "CELULAR") is ResultadoFoto.NoLeido)
    }

    @Test
    fun `sin conexion devuelve no leido y no lanza error`() = runBlocking {
        assertTrue(ClienteFoto("http://127.0.0.1:1/").identificar(foto, "CELULAR") is ResultadoFoto.NoLeido)
    }

    @Test
    fun `reduce la foto a 1024 de lado mayor sin deformarla`() {
        assertEquals(1024 to 768, tamanoReducido(4000, 3000))
        assertEquals(576 to 1024, tamanoReducido(2250, 4000))
        assertEquals(800 to 600, tamanoReducido(800, 600))
    }
}
