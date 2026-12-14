package com.empenos.app.red

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress

class ClientePreguntasTest {

    private lateinit var servidor: HttpServer
    private lateinit var baseUrl: String
    private var respuesta = """{"respuesta":"Trae 8 GB de RAM.","fuente":{"titulo":"Tecno Camon 40 Pro","url":"https://www.gsmarena.com/tecno_camon_40_pro_5g-13695.php","sitio":"GSMArena"}}"""
    private var codigo = 200
    private var cuerpoRecibido = ""
    private var claveRecibida: String? = null

    @Before
    fun arrancarServidor() {
        servidor = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        servidor.createContext("/telefono/preguntar") { exchange ->
            claveRecibida = exchange.requestHeaders.getFirst("X-Clave-App")
            cuerpoRecibido = exchange.requestBody.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val bytes = respuesta.toByteArray(Charsets.UTF_8)
            exchange.sendResponseHeaders(codigo, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        servidor.start()
        baseUrl = "http://127.0.0.1:${servidor.address.port}/"
    }

    @After
    fun detenerServidor() = servidor.stop(0)

    @Test
    fun `envia marca, modelo y pregunta en JSON aunque tengan comillas y tildes`() = runBlocking {
        ClientePreguntas(baseUrl).preguntar("Tecno", "Camon 40 \"Pro\"", "¿Cuánta RAM?\nY memoria")
        assertEquals("""{"marca":"Tecno","modelo":"Camon 40 \"Pro\"","pregunta":"¿Cuánta RAM?\nY memoria"}""", cuerpoRecibido)
    }

    @Test
    fun `manda la clave de la app solo si la tiene`() = runBlocking {
        ClientePreguntas(baseUrl, "clave-de-la-app-de-prueba").preguntar("Tecno", "Spark", "¿RAM?")
        assertEquals("clave-de-la-app-de-prueba", claveRecibida)
        ClientePreguntas(baseUrl).preguntar("Tecno", "Spark", "¿RAM?")
        assertEquals(null, claveRecibida)
    }

    @Test
    fun `devuelve la respuesta con la fuente`() = runBlocking {
        assertEquals(
            ResultadoPregunta.Respondida(
                "Trae 8 GB de RAM.",
                titulo = "Tecno Camon 40 Pro",
                url = "https://www.gsmarena.com/tecno_camon_40_pro_5g-13695.php",
            ),
            ClientePreguntas(baseUrl).preguntar("Tecno", "Camon 40 Pro", "¿RAM?"),
        )
    }

    @Test
    fun `si GSMArena no tiene el modelo muestra el mensaje del servidor`() = runBlocking {
        codigo = 404
        respuesta = """{"error":"GSMArena no tiene la ficha de ese modelo. Revisa la marca y el modelo."}"""
        assertEquals(
            ResultadoPregunta.NoRespondida("GSMArena no tiene la ficha de ese modelo. Revisa la marca y el modelo."),
            ClientePreguntas(baseUrl).preguntar("Tecno", "Nada", "¿RAM?"),
        )
    }

    @Test
    fun `apagado en el servidor o sin conexion no lanza error`() = runBlocking {
        codigo = 503
        respuesta = """{"error":"x"}"""
        assertEquals(
            ResultadoPregunta.NoRespondida("Las preguntas no están activadas en el servidor"),
            ClientePreguntas(baseUrl).preguntar("Tecno", "Camon 40 Pro", "¿RAM?"),
        )
        assertEquals(
            ResultadoPregunta.NoRespondida("Sin conexión con el servidor"),
            ClientePreguntas("http://127.0.0.1:1/").preguntar("Tecno", "Camon 40 Pro", "¿RAM?"),
        )
    }
}
