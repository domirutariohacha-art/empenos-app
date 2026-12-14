package com.empenos.app.red

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

sealed interface ResultadoPregunta {
    /** Respuesta de la IA y la página de GSMArena de donde salió (se muestra siempre como fuente). */
    data class Respondida(val respuesta: String, val titulo: String, val url: String) : ResultadoPregunta
    data class NoRespondida(val motivo: String) : ResultadoPregunta
}

/** Preguntar sobre un teléfono. Se separa para poder probar las pantallas sin servidor. */
fun interface PreguntasTelefono {
    suspend fun preguntar(marca: String, modelo: String, pregunta: String): ResultadoPregunta
}

/**
 * POST {baseUrl}telefono/preguntar con {"marca", "modelo", "pregunta"}. El servidor busca la ficha
 * en GSMArena (pagada por TollBit) y la IA responde. Ningún dato del cliente viaja.
 */
class ClientePreguntas(
    private val baseUrl: String,
    /** Clave de la app para el servidor en internet; vacía cuando el servidor está en el computador. */
    private val claveApp: String = "",
    private val tiempoLimiteMs: Int = 90_000,
) : PreguntasTelefono {
    override suspend fun preguntar(marca: String, modelo: String, pregunta: String): ResultadoPregunta =
        withContext(Dispatchers.IO) {
            try {
                val conexion = URL("${baseUrl}telefono/preguntar").openConnection() as HttpURLConnection
                try {
                    conexion.requestMethod = "POST"
                    conexion.doOutput = true
                    conexion.connectTimeout = 8_000
                    conexion.readTimeout = tiempoLimiteMs
                    conexion.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    if (claveApp.isNotBlank()) conexion.setRequestProperty("X-Clave-App", claveApp)
                    val cuerpo = """{"marca":${textoJson(marca)},"modelo":${textoJson(modelo)},"pregunta":${textoJson(pregunta)}}"""
                    conexion.outputStream.use { it.write(cuerpo.toByteArray(Charsets.UTF_8)) }

                    val codigo = conexion.responseCode
                    val texto = (if (codigo in 200..299) conexion.inputStream else conexion.errorStream)
                        ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                    when {
                        codigo == HttpURLConnection.HTTP_OK -> {
                            val respuesta = campoJson(texto, "respuesta")
                            if (respuesta.isBlank()) ResultadoPregunta.NoRespondida("La IA no respondió")
                            else ResultadoPregunta.Respondida(respuesta, campoJson(texto, "titulo"), campoJson(texto, "url"))
                        }
                        codigo == HttpURLConnection.HTTP_UNAVAILABLE ->
                            ResultadoPregunta.NoRespondida("Las preguntas no están activadas en el servidor")
                        else -> ResultadoPregunta.NoRespondida(
                            campoJson(texto, "error").ifBlank { "El servidor respondió $codigo" },
                        )
                    }
                } finally {
                    conexion.disconnect()
                }
            } catch (e: IOException) {
                ResultadoPregunta.NoRespondida("Sin conexión con el servidor")
            }
        }
}
