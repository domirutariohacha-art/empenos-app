package com.empenos.app.logos

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Los logos compartidos en el servidor: GET {baseUrl}logos, PUT y DELETE {baseUrl}logos/<nombre>.png.
 * Se llama desde un hilo de fondo. Sin internet devuelve null o false y no lanza nada.
 */
class ClienteLogos(private val baseUrl: String, private val claveApp: String) : RemotoLogos {

    override fun listar(): List<LogoRemoto>? = pedir("GET", "${baseUrl}logos") { conexion ->
        val texto = conexion.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val lista = JSONObject(texto).getJSONArray("logos")
        (0 until lista.length()).map { i ->
            val logo = lista.getJSONObject(i)
            LogoRemoto(logo.getString("nombre"), logo.getString("version"), logo.getString("url"))
        }.filter { it.nombre.matches(NOMBRE) }
    }

    override fun bajar(url: String): ByteArray? = pedir("GET", url, conClave = false) { conexion ->
        conexion.inputStream.use { it.readBytes() }
    }

    override fun subir(nombre: String, png: ByteArray): Boolean = pedir("PUT", "${baseUrl}logos/$nombre", cuerpo = png) { true } ?: false

    override fun borrar(nombre: String): Boolean = pedir("DELETE", "${baseUrl}logos/$nombre") { true } ?: false

    private fun <T> pedir(
        metodo: String,
        direccion: String,
        conClave: Boolean = true,
        cuerpo: ByteArray? = null,
        leer: (HttpURLConnection) -> T,
    ): T? = try {
        val conexion = URL(direccion).openConnection() as HttpURLConnection
        try {
            conexion.requestMethod = metodo
            conexion.connectTimeout = 8_000
            // El servidor gratis puede estar dormido: tarda hasta un minuto en despertar.
            conexion.readTimeout = 90_000
            if (conClave && claveApp.isNotBlank()) conexion.setRequestProperty("X-Clave-App", claveApp)
            if (cuerpo != null) {
                conexion.doOutput = true
                conexion.setRequestProperty("Content-Type", "image/png")
                conexion.setFixedLengthStreamingMode(cuerpo.size)
                conexion.outputStream.use { it.write(cuerpo) }
            }
            if (conexion.responseCode in 200..299) leer(conexion) else null
        } finally {
            conexion.disconnect()
        }
    } catch (e: IOException) {
        null
    } catch (e: org.json.JSONException) {
        null
    }

    private companion object {
        val NOMBRE = Regex("[a-z0-9]{1,60}\\.png")
    }
}
