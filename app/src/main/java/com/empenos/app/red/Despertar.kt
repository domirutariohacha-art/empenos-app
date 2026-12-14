package com.empenos.app.red

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * El servidor gratis se duerme si nadie lo usa un rato. Al abrir la app se le manda un saludo
 * para que, cuando haga falta preguntar o leer una foto, ya esté despierto. Si falla, no pasa nada.
 */
suspend fun despertarServidor(baseUrl: String, tiempoLimiteMs: Int = 90_000): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val conexion = URL(baseUrl).openConnection() as HttpURLConnection
        try {
            conexion.connectTimeout = tiempoLimiteMs
            conexion.readTimeout = tiempoLimiteMs
            conexion.responseCode == 200
        } finally {
            conexion.disconnect()
        }
    }.getOrDefault(false)
}
