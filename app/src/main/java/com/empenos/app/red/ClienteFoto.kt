package com.empenos.app.red

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64
import kotlin.math.max
import kotlin.math.roundToInt

sealed interface ResultadoFoto {
    /** Lo que se leyó en la foto. Cualquiera de los dos puede venir vacío. */
    data class Leido(val marca: String, val modelo: String) : ResultadoFoto
    data class NoLeido(val motivo: String) : ResultadoFoto
}

/** Lo que el registro necesita para leer una foto. Se separa para poder probarlo sin servidor. */
fun interface LecturaFoto {
    suspend fun identificar(jpeg: ByteArray, tipo: String): ResultadoFoto
}

/**
 * Manda la foto del artículo al servidor propio: POST {baseUrl}articulo/identificar
 * con {"tipo": "...", "imagen": base64}. El servidor le pregunta a la IA y responde
 * {"marca": "...", "modelo": "..."}. Solo viaja la foto y el tipo, ningún dato del cliente.
 */
class ClienteFoto(
    private val baseUrl: String,
    /** Clave de la app para el servidor en internet; vacía cuando el servidor está en el computador. */
    private val claveApp: String = "",
    private val tiempoLimiteMs: Int = 40_000,
) : LecturaFoto {
    override suspend fun identificar(jpeg: ByteArray, tipo: String): ResultadoFoto = withContext(Dispatchers.IO) {
        try {
            val conexion = URL("${baseUrl}articulo/identificar").openConnection() as HttpURLConnection
            try {
                conexion.requestMethod = "POST"
                conexion.doOutput = true
                conexion.connectTimeout = 8_000
                conexion.readTimeout = tiempoLimiteMs
                conexion.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                if (claveApp.isNotBlank()) conexion.setRequestProperty("X-Clave-App", claveApp)
                val imagen = Base64.getEncoder().encodeToString(jpeg)
                conexion.outputStream.use { it.write("""{"tipo":"$tipo","imagen":"$imagen"}""".toByteArray(Charsets.UTF_8)) }

                when (conexion.responseCode) {
                    HttpURLConnection.HTTP_OK -> {
                        val cuerpo = conexion.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                        ResultadoFoto.Leido(campoJson(cuerpo, "marca"), campoJson(cuerpo, "modelo"))
                    }
                    HttpURLConnection.HTTP_UNAVAILABLE -> ResultadoFoto.NoLeido("La lectura de fotos no está activada")
                    else -> ResultadoFoto.NoLeido("El servidor respondió ${conexion.responseCode}")
                }
            } finally {
                conexion.disconnect()
            }
        } catch (e: IOException) {
            ResultadoFoto.NoLeido("Sin conexión")
        }
    }
}

/** Tamaño para mandar la foto: el lado mayor queda en [maximo] y no se deforma. */
fun tamanoReducido(ancho: Int, alto: Int, maximo: Int = 1024): Pair<Int, Int> {
    val mayor = max(ancho, alto)
    if (mayor <= maximo) return ancho to alto
    val escala = maximo.toDouble() / mayor
    return (ancho * escala).roundToInt() to (alto * escala).roundToInt()
}
