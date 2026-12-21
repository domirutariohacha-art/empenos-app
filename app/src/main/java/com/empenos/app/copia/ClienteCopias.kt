package com.empenos.app.copia

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** No hubo conexión con el servidor. */
class SinConexion : IOException("Sin conexión con el servidor")

/** El servidor no reconoció la sesión de Google. */
class SesionVencida : Exception("Vuelve a vincular Google")

/** El servidor respondió con un error que no es de conexión. */
class FalloServidor(motivo: String) : Exception(motivo)

/** Lo que el servidor tiene guardado de este usuario. [bases] va de la más nueva a la más vieja. */
data class EstadoServidor(val bases: List<String>, val archivos: Set<String>, val llaves: Set<String>, val espacio: Long)

/** Las rutas /copias del servidor propio (ver servidor/src/copias.ts). */
interface ServidorCopias {
    suspend fun estado(token: String): EstadoServidor
    suspend fun subirLlave(token: String, id: String, texto: String)
    suspend fun bajarLlave(token: String, id: String): String?
    suspend fun subirArchivo(token: String, nombre: String, datos: ByteArray)
    suspend fun bajarArchivo(token: String, nombre: String): ByteArray?
    suspend fun subirLista(token: String, base: String, nombres: List<String>)
    suspend fun subirBase(token: String, nombre: String, datos: ByteArray)
    suspend fun bajarBase(token: String, nombre: String): ByteArray?
}

class ClienteCopias(private val baseUrl: String, private val claveApp: String) : ServidorCopias {

    override suspend fun estado(token: String): EstadoServidor =
        leerEstado(String(pedir("GET", "copias", token) ?: throw FalloServidor("El servidor no respondió"), Charsets.UTF_8))

    override suspend fun subirLlave(token: String, id: String, texto: String) {
        pedir("PUT", "copias/llave/$id", token, texto.toByteArray())
    }

    override suspend fun bajarLlave(token: String, id: String): String? =
        pedir("GET", "copias/llave/$id", token)?.let { String(it, Charsets.UTF_8) }

    override suspend fun subirArchivo(token: String, nombre: String, datos: ByteArray) {
        pedir("PUT", "copias/archivo/$nombre", token, datos)
    }

    override suspend fun bajarArchivo(token: String, nombre: String): ByteArray? = pedir("GET", "copias/archivo/$nombre", token)

    override suspend fun subirLista(token: String, base: String, nombres: List<String>) {
        val json = nombres.joinToString(",", "[", "]") { "\"" + it.replace("\\", "\\\\").replace("\"", "\\\"") + "\"" }
        pedir("PUT", "copias/lista/$base", token, json.toByteArray())
    }

    override suspend fun subirBase(token: String, nombre: String, datos: ByteArray) {
        pedir("PUT", "copias/base/$nombre", token, datos)
    }

    override suspend fun bajarBase(token: String, nombre: String): ByteArray? = pedir("GET", "copias/base/$nombre", token)

    /** null si el servidor dice 404. */
    private suspend fun pedir(metodo: String, ruta: String, token: String, cuerpo: ByteArray? = null): ByteArray? =
        withContext(Dispatchers.IO) {
            try {
                val conexion = URL(baseUrl.trimEnd('/') + "/" + ruta).openConnection() as HttpURLConnection
                try {
                    conexion.requestMethod = metodo
                    conexion.connectTimeout = 15_000
                    // El servidor gratis puede estar dormido: tarda hasta un minuto en despertar.
                    conexion.readTimeout = 90_000
                    conexion.setRequestProperty("X-Clave-App", claveApp)
                    conexion.setRequestProperty("Authorization", "Bearer $token")
                    if (cuerpo != null) {
                        conexion.doOutput = true
                        conexion.setFixedLengthStreamingMode(cuerpo.size)
                        conexion.setRequestProperty("Content-Type", "application/octet-stream")
                        conexion.outputStream.use { it.write(cuerpo) }
                    }
                    when (val codigo = conexion.responseCode) {
                        in 200..299 -> conexion.inputStream.use { it.readBytes() }
                        404 -> null
                        else -> throw errorDe(codigo, conexion.errorStream?.use { String(it.readBytes(), Charsets.UTF_8) }.orEmpty())
                    }
                } finally {
                    conexion.disconnect()
                }
            } catch (e: SinConexion) {
                throw e
            } catch (e: IOException) {
                // Sin internet, servidor dormido que no despertó a tiempo o conexión cortada a mitad.
                throw SinConexion()
            }
        }
}

/**
 * El error que corresponde a una respuesta del servidor. Un 401 por la clave de la app no es culpa de Google:
 * solo "Vuelve a vincular Google" hace olvidar la sesión.
 */
internal fun errorDe(codigo: Int, cuerpo: String): Exception = when {
    codigo == 401 && cuerpo.contains("Vuelve a vincular Google") -> SesionVencida()
    codigo == 401 -> FalloServidor("Esta app no está autorizada en el servidor")
    codigo == 413 -> FalloServidor("El archivo es muy grande para el servidor")
    else -> FalloServidor("El servidor respondió $codigo")
}

/** Lee la respuesta de GET /copias sin org.json (no está en las pruebas de JVM). */
internal fun leerEstado(texto: String): EstadoServidor {
    val bases = Regex("\"nombre\"\\s*:\\s*\"(\\d{8}-\\d{6}-[0-9a-f]{12})\"").findAll(texto).map { it.groupValues[1] }.toList()
    val archivos = Regex("\"archivos\"\\s*:\\s*\\[([^\\]]*)]").find(texto)?.groupValues?.get(1)
        ?.let { lista -> Regex("\"([^\"]*)\"").findAll(lista).map { it.groupValues[1] }.toSet() }.orEmpty()
    val llaves = Regex("\"llaves\"\\s*:\\s*\\[([^\\]]*)]").find(texto)?.groupValues?.get(1)
        ?.let { lista -> Regex("\"([0-9a-f]{12})\"").findAll(lista).map { it.groupValues[1] }.toSet() }.orEmpty()
    val espacio = Regex("\"espacio\"\\s*:\\s*(\\d+)").find(texto)?.groupValues?.get(1)?.toLongOrNull() ?: 0
    return EstadoServidor(bases, archivos, llaves, espacio)
}
