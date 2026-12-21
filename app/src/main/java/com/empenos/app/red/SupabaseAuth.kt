package com.empenos.app.red

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

sealed interface ResultadoGoogle {
    /** [refresco]: el refresh token de la sesión, para la copia de seguridad. */
    data class Verificada(val id: String, val correo: String, val refresco: String? = null) : ResultadoGoogle
    data object SinInternet : ResultadoGoogle
    data class Rechazada(val motivo: String) : ResultadoGoogle
}

/** Lo que responde Supabase al pedir un token nuevo con el refresh token. */
sealed interface RespuestaSesion {
    data class Lista(val acceso: String, val refresco: String) : RespuestaSesion
    /** La sesión ya no sirve: hay que volver a vincular Google. */
    data object Vencida : RespuestaSesion
    data object SinInternet : RespuestaSesion
    data class Error(val motivo: String) : RespuestaSesion
}

/** Confirma con Supabase que un ID token de Google es de verdad y devuelve de qué cuenta es. */
fun interface VerificadorGoogle {
    suspend fun verificar(idToken: String, nonce: String): ResultadoGoogle
}

/**
 * Supabase Auth por REST: POST {url}/auth/v1/token?grant_type=id_token.
 * Solo usa la clave publicable; la secreta nunca va en la app.
 */
class SupabaseAuth(
    private val url: String,
    private val clave: String,
    private val tiempoLimiteMs: Int = 10_000,
) : VerificadorGoogle {

    override suspend fun verificar(idToken: String, nonce: String): ResultadoGoogle = withContext(Dispatchers.IO) {
        try {
            val conexion = URL("${url.trimEnd('/')}/auth/v1/token?grant_type=id_token").openConnection() as HttpURLConnection
            try {
                conexion.requestMethod = "POST"
                conexion.doOutput = true
                conexion.connectTimeout = tiempoLimiteMs
                conexion.readTimeout = tiempoLimiteMs
                conexion.setRequestProperty("apikey", clave)
                conexion.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conexion.outputStream.use { it.write(cuerpoIdToken(idToken, nonce).toByteArray(Charsets.UTF_8)) }
                val codigo = conexion.responseCode
                val flujo = if (codigo in 200..299) conexion.inputStream else conexion.errorStream
                val cuerpo = flujo?.bufferedReader()?.use { it.readText() }.orEmpty()
                leerRespuesta(codigo, cuerpo)
            } finally {
                conexion.disconnect()
            }
        } catch (e: IOException) {
            ResultadoGoogle.SinInternet
        }
    }

    /** POST {url}/auth/v1/token?grant_type=refresh_token: un token de acceso nuevo para hablar con el servidor. */
    suspend fun refrescar(refresco: String): RespuestaSesion = withContext(Dispatchers.IO) {
        try {
            val conexion = URL("${url.trimEnd('/')}/auth/v1/token?grant_type=refresh_token").openConnection() as HttpURLConnection
            try {
                conexion.requestMethod = "POST"
                conexion.doOutput = true
                conexion.connectTimeout = tiempoLimiteMs
                conexion.readTimeout = tiempoLimiteMs
                conexion.setRequestProperty("apikey", clave)
                conexion.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conexion.outputStream.use { it.write(cuerpoRefresco(refresco).toByteArray(Charsets.UTF_8)) }
                val codigo = conexion.responseCode
                val flujo = if (codigo in 200..299) conexion.inputStream else conexion.errorStream
                leerSesion(codigo, flujo?.bufferedReader()?.use { it.readText() }.orEmpty())
            } finally {
                conexion.disconnect()
            }
        } catch (e: IOException) {
            RespuestaSesion.SinInternet
        }
    }
}

internal fun cuerpoRefresco(refresco: String): String = """{"refresh_token":"${escapar(refresco)}"}"""

internal fun leerSesion(codigo: Int, cuerpo: String): RespuestaSesion {
    if (codigo in 200..299) {
        val acceso = campo(cuerpo, "access_token")
        val refresco = campo(cuerpo, "refresh_token")
        return if (acceso.isNullOrBlank() || refresco.isNullOrBlank()) RespuestaSesion.Error("Supabase no devolvió la sesión")
        else RespuestaSesion.Lista(acceso, refresco)
    }
    val vencida = codigo == 401 || (codigo == 400 && listOf("invalid_grant", "refresh_token_not_found", "refresh_token_already_used").any { cuerpo.contains(it) })
    return if (vencida) RespuestaSesion.Vencida else RespuestaSesion.Error("Supabase respondió $codigo")
}

internal fun cuerpoIdToken(idToken: String, nonce: String): String =
    """{"provider":"google","id_token":"${escapar(idToken)}","nonce":"${escapar(nonce)}"}"""

/** Lee la respuesta sin org.json (no está en las pruebas de JVM): el id y el correo van dentro de "user". */
internal fun leerRespuesta(codigo: Int, cuerpo: String): ResultadoGoogle {
    if (codigo !in 200..299) {
        val mensaje = listOf("msg", "error_description", "message", "error")
            .firstNotNullOfOrNull { campo(cuerpo, it) }
        return ResultadoGoogle.Rechazada(mensaje ?: "Supabase respondió $codigo")
    }
    val usuario = cuerpo.indexOf("\"user\"").takeIf { it >= 0 }?.let { cuerpo.substring(it) }
        ?: return ResultadoGoogle.Rechazada("Supabase no devolvió el usuario")
    val id = campo(usuario, "id")
    val correo = campo(usuario, "email")
    if (id.isNullOrBlank() || correo.isNullOrBlank()) return ResultadoGoogle.Rechazada("Supabase no devolvió el usuario")
    return ResultadoGoogle.Verificada(id, correo, campo(cuerpo, "refresh_token")?.takeIf { it.isNotBlank() })
}

private fun campo(json: String, nombre: String): String? =
    Regex("\"$nombre\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(json)?.groupValues?.get(1)?.let(::desescapar)

/** Quita los escapes simples del JSON: \" \\ \/ \n. */
private fun desescapar(texto: String): String =
    Regex("\\\\(.)").replace(texto) { m ->
        when (val c = m.groupValues[1]) {
            "n" -> "\n"
            "r" -> "\r"
            "t" -> "\t"
            else -> c
        }
    }

private fun escapar(texto: String): String = buildString {
    texto.forEach { c ->
        when (c) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            else -> append(c)
        }
    }
}
