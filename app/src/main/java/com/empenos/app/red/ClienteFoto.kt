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
                val imagen = Base64.getEncoder().encodeToString(jpeg)
                conexion.outputStream.use { it.write("""{"tipo":"$tipo","imagen":"$imagen"}""".toByteArray(Charsets.UTF_8)) }

                when (conexion.responseCode) {
                    HttpURLConnection.HTTP_OK -> {
                        val cuerpo = conexion.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                        ResultadoFoto.Leido(campo(cuerpo, "marca"), campo(cuerpo, "modelo"))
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

    /** Saca un texto del JSON sin depender de org.json, que no está en las pruebas de JVM. */
    private fun campo(cuerpo: String, nombre: String): String {
        val crudo = Regex("\"$nombre\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(cuerpo)?.groupValues?.get(1) ?: return ""
        return Regex("\\\\(u[0-9a-fA-F]{4}|.)").replace(crudo) { m ->
            val s = m.groupValues[1]
            when {
                s.length == 5 -> s.substring(1).toInt(16).toChar().toString()
                s == "n" || s == "t" || s == "r" -> " "
                else -> s
            }
        }.trim()
    }
}

/** Tamaño para mandar la foto: el lado mayor queda en [maximo] y no se deforma. */
fun tamanoReducido(ancho: Int, alto: Int, maximo: Int = 1024): Pair<Int, Int> {
    val mayor = max(ancho, alto)
    if (mayor <= maximo) return ancho to alto
    val escala = maximo.toDouble() / mayor
    return (ancho * escala).roundToInt() to (alto * escala).roundToInt()
}
