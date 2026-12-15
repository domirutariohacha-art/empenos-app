package com.empenos.app.actualizacion

import com.empenos.app.red.campoJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** La última versión publicada, como la da el servidor. La url vence en unos minutos. */
data class VersionServidor(
    val versionCode: Int,
    val versionName: String,
    val sha256: String,
    val tamano: Long,
    val notas: String,
    val url: String,
)

sealed interface BusquedaVersion {
    data class Nueva(val version: VersionServidor) : BusquedaVersion
    data object AlDia : BusquedaVersion
    data class Fallo(val motivo: String) : BusquedaVersion
}

/** GET {baseUrl}app/version: pregunta al servidor si hay una versión más nueva que la instalada. */
class ClienteVersion(private val baseUrl: String, private val claveApp: String = "") {
    suspend fun buscar(versionActual: Int): BusquedaVersion = withContext(Dispatchers.IO) {
        try {
            val conexion = URL("${baseUrl}app/version").openConnection() as HttpURLConnection
            try {
                conexion.connectTimeout = 8_000
                // El servidor gratis puede estar dormido: tarda hasta un minuto en despertar.
                conexion.readTimeout = 90_000
                if (claveApp.isNotBlank()) conexion.setRequestProperty("X-Clave-App", claveApp)
                val codigo = conexion.responseCode
                val texto = (if (codigo in 200..299) conexion.inputStream else conexion.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                when (codigo) {
                    HttpURLConnection.HTTP_OK -> {
                        val v = leer(texto) ?: return@withContext BusquedaVersion.Fallo("El servidor dio una versión que no se entiende")
                        if (v.versionCode > versionActual) BusquedaVersion.Nueva(v) else BusquedaVersion.AlDia
                    }
                    HttpURLConnection.HTTP_NOT_FOUND -> BusquedaVersion.AlDia
                    else -> BusquedaVersion.Fallo(campoJson(texto, "error").ifBlank { "El servidor respondió $codigo" })
                }
            } finally {
                conexion.disconnect()
            }
        } catch (e: IOException) {
            BusquedaVersion.Fallo("Sin conexión con el servidor")
        }
    }

    private fun leer(texto: String): VersionServidor? {
        fun numero(nombre: String) = Regex("\"$nombre\"\\s*:\\s*(\\d+)").find(texto)?.groupValues?.get(1)?.toLongOrNull()
        val codigo = numero("versionCode")?.toInt() ?: return null
        val tamano = numero("tamano") ?: return null
        val sha = campoJson(texto, "sha256").takeIf { it.matches(Regex("[0-9a-f]{64}")) } ?: return null
        val url = campoJson(texto, "url").takeIf { it.startsWith("https://") || it.startsWith("http://") } ?: return null
        return VersionServidor(codigo, campoJson(texto, "versionName"), sha, tamano, campoJson(texto, "notas"), url)
    }
}

sealed interface Descarga {
    data class Lista(val archivo: File) : Descarga
    data class Fallo(val motivo: String) : Descarga
}

/** Baja el APK a una carpeta de la app y revisa que sea exactamente el publicado (tamaño y SHA-256). */
class Descargador {
    suspend fun bajar(version: VersionServidor, carpeta: File, alAvanzar: (Float) -> Unit): Descarga =
        withContext(Dispatchers.IO) {
            carpeta.mkdirs()
            // Solo se guarda la última: los APK viejos se borran para no llenar el teléfono.
            carpeta.listFiles()?.filter { it.name.endsWith(".apk") }?.forEach { it.delete() }
            val archivo = File(carpeta, "empenos-${version.versionCode}.apk")
            try {
                val conexion = URL(version.url).openConnection() as HttpURLConnection
                try {
                    conexion.connectTimeout = 15_000
                    conexion.readTimeout = 60_000
                    if (conexion.responseCode != HttpURLConnection.HTTP_OK) {
                        return@withContext Descarga.Fallo("No se pudo bajar la versión nueva (${conexion.responseCode})")
                    }
                    val resumen = MessageDigest.getInstance("SHA-256")
                    var bajados = 0L
                    conexion.inputStream.use { entrada ->
                        archivo.outputStream().use { salida ->
                            val trozo = ByteArray(64 * 1024)
                            while (true) {
                                val n = entrada.read(trozo)
                                if (n < 0) break
                                salida.write(trozo, 0, n)
                                resumen.update(trozo, 0, n)
                                bajados += n
                                if (version.tamano > 0) alAvanzar((bajados.toFloat() / version.tamano).coerceAtMost(1f))
                            }
                        }
                    }
                    val sha = resumen.digest().joinToString("") { "%02x".format(it) }
                    if (bajados != version.tamano || sha != version.sha256) {
                        archivo.delete()
                        return@withContext Descarga.Fallo("El archivo llegó dañado. Intenta otra vez.")
                    }
                    alAvanzar(1f)
                    Descarga.Lista(archivo)
                } finally {
                    conexion.disconnect()
                }
            } catch (e: IOException) {
                archivo.delete()
                Descarga.Fallo("Se cortó la descarga. Revisa el internet e intenta otra vez.")
            }
        }
}
