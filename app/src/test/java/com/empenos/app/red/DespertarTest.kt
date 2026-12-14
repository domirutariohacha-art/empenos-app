package com.empenos.app.red

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.InetSocketAddress

class DespertarTest {
    @Test
    fun `saluda al servidor y dice si respondio`() = runBlocking {
        val servidor = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        var saludos = 0
        servidor.createContext("/") { e ->
            saludos++
            val b = """{"ok":true}""".toByteArray()
            e.sendResponseHeaders(200, b.size.toLong()); e.responseBody.use { it.write(b) }
        }
        servidor.start()
        try {
            assertEquals(true, despertarServidor("http://127.0.0.1:${servidor.address.port}/"))
            assertEquals(1, saludos)
        } finally {
            servidor.stop(0)
        }
    }

    @Test
    fun `si no hay servidor no falla`() = runBlocking {
        assertEquals(false, despertarServidor("http://127.0.0.1:1/", tiempoLimiteMs = 2_000))
    }
}
