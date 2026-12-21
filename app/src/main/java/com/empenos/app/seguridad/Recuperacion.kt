package com.empenos.app.seguridad

import com.empenos.app.copia.SesionCopia
import com.empenos.app.red.ResultadoGoogle
import com.empenos.app.red.VerificadorGoogle

sealed interface ResultadoVincular {
    data class Vinculada(val correo: String) : ResultadoVincular
    data object SinInternet : ResultadoVincular
    data class Error(val motivo: String) : ResultadoVincular
}

sealed interface ResultadoRecuperar {
    data object Permitida : ResultadoRecuperar
    data class OtraCuenta(val vinculada: String) : ResultadoRecuperar
    data object SinVincular : ResultadoRecuperar
    data object SinInternet : ResultadoRecuperar
    data class Error(val motivo: String) : ResultadoRecuperar
}

/**
 * Vincula una cuenta de Google y, si se olvida la contraseña, confirma que sea la misma cuenta.
 * [verificador] es null si la app no tiene la configuración de Supabase y Google.
 */
class Recuperacion(
    private val cuenta: CuentaLocal,
    private val verificador: VerificadorGoogle?,
    private val sesion: SesionCopia? = null,
) {

    suspend fun vincular(idToken: String, nonce: String): ResultadoVincular {
        val v = verificador ?: return ResultadoVincular.Error(SIN_CONFIGURAR)
        return when (val r = v.verificar(idToken, nonce)) {
            is ResultadoGoogle.Verificada -> {
                cuenta.vincularGoogle(r.id, r.correo)
                r.refresco?.let { sesion?.guardar(it) }
                ResultadoVincular.Vinculada(r.correo)
            }
            ResultadoGoogle.SinInternet -> ResultadoVincular.SinInternet
            is ResultadoGoogle.Rechazada -> ResultadoVincular.Error("Google no confirmó la cuenta: ${r.motivo}")
        }
    }

    suspend fun recuperar(idToken: String, nonce: String): ResultadoRecuperar {
        val vinculada = cuenta.googleId() ?: return ResultadoRecuperar.SinVincular
        val v = verificador ?: return ResultadoRecuperar.Error(SIN_CONFIGURAR)
        return when (val r = v.verificar(idToken, nonce)) {
            is ResultadoGoogle.Verificada -> when {
                r.id == vinculada -> {
                    r.refresco?.let { sesion?.guardar(it) }
                    ResultadoRecuperar.Permitida
                }
                // Mismo correo con otro id: el usuario se borró o se volvió a crear en el servidor.
                r.correo.equals(cuenta.correoGoogle(), ignoreCase = true) -> ResultadoRecuperar.Error(
                    "La vinculación con ${ocultarCorreo(r.correo)} ya no es válida en el servidor. No se puede recuperar así."
                )
                else -> ResultadoRecuperar.OtraCuenta(ocultarCorreo(cuenta.correoGoogle().orEmpty()))
            }
            ResultadoGoogle.SinInternet -> ResultadoRecuperar.SinInternet
            is ResultadoGoogle.Rechazada -> ResultadoRecuperar.Error("Google no confirmó la cuenta: ${r.motivo}")
        }
    }

    private companion object {
        const val SIN_CONFIGURAR = "Google no está configurado en esta app"
    }
}

/** "tecnoventas318@gmail.com" → "t•••18@gmail.com". Con 3 letras o menos antes de la @, solo la primera. */
fun ocultarCorreo(correo: String): String {
    val nombre = correo.substringBefore('@')
    val dominio = correo.substringAfter('@', "")
    val visible = if (nombre.length <= 3) nombre.take(1) + "•••" else nombre.take(1) + "•••" + nombre.takeLast(2)
    return if (dominio.isEmpty()) visible else "$visible@$dominio"
}
