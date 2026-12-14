package com.empenos.app.red

import com.empenos.app.domain.Imei
import com.empenos.app.domain.ResultadoImei
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Consulta el IMEI en el servidor propio: POST {baseUrl}imei/consulta con {"imei": "..."}.
 * El servidor responde {"estado": "LIMPIO" | "ROBADO" | "BLOQUEADO_MORA"}.
 * La clave del proveedor nunca sale del servidor. baseUrl debe terminar en "/".
 */
class ClienteImei(
    private val baseUrl: String,
    /** Clave de la app para el servidor en internet; vacía cuando el servidor está en el computador. */
    private val claveApp: String = "",
    private val tiempoLimiteMs: Int = 8_000
) : ConsultaImeiRemota {
    override suspend fun consultar(imei: String): EstadoImei = withContext(Dispatchers.IO) {
        val validado = Imei.validar(imei)
        if (validado !is ResultadoImei.Valido) {
            return@withContext EstadoImei.Pendiente("IMEI inválido")
        }
        try {
            val conexion = URL("${baseUrl}imei/consulta").openConnection() as HttpURLConnection
            try {
                conexion.requestMethod = "POST"
                conexion.doOutput = true
                conexion.connectTimeout = tiempoLimiteMs
                conexion.readTimeout = tiempoLimiteMs
                conexion.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                if (claveApp.isNotBlank()) conexion.setRequestProperty("X-Clave-App", claveApp)
                conexion.outputStream.use { it.write("""{"imei":"${validado.imei}"}""".toByteArray(Charsets.UTF_8)) }

                if (conexion.responseCode != HttpURLConnection.HTTP_OK) {
                    return@withContext EstadoImei.Pendiente("El servidor respondió ${conexion.responseCode}")
                }
                val cuerpo = conexion.inputStream.bufferedReader().use { it.readText() }
                when (extraerEstado(cuerpo)) {
                    "LIMPIO" -> EstadoImei.Limpio
                    "ROBADO" -> EstadoImei.Robado
                    "BLOQUEADO_MORA" -> EstadoImei.BloqueadoPorMora
                    else -> EstadoImei.Pendiente("Respuesta desconocida del servidor")
                }
            } finally {
                conexion.disconnect()
            }
        } catch (e: IOException) {
            EstadoImei.Pendiente("Sin conexión: ${e.message}")
        }
    }

    /** Extrae el valor de "estado" sin depender de org.json, que no está disponible en pruebas de JVM. */
    private fun extraerEstado(cuerpo: String): String? =
        Regex("\"estado\"\\s*:\\s*\"([A-Z_]+)\"").find(cuerpo)?.groupValues?.get(1)
}
