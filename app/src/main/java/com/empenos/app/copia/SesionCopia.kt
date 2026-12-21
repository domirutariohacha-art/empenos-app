package com.empenos.app.copia

import com.empenos.app.red.RespuestaSesion
import com.empenos.app.seguridad.AlmacenPatron
import com.empenos.app.seguridad.PatronCifrado
import com.empenos.app.seguridad.Preferencias
import java.util.Base64
import javax.crypto.SecretKey
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Guarda un texto secreto. En el teléfono va cifrado con el Keystore; en las pruebas, en memoria. */
interface GuardaSecreto {
    fun guardar(texto: String?)
    fun leer(): String?
}

/** Un secreto cifrado con una llave del Keystore y guardado en las preferencias. */
class GuardaKeystore(private val prefs: Preferencias, private val nombre: String, llave: SecretKey) : GuardaSecreto {
    private val almacen = AlmacenPatron(llave)

    override fun guardar(texto: String?) {
        prefs.ponerTexto(
            nombre,
            texto?.let { almacen.cifrarTexto(it) }?.let { "${b64(it.datos)}:${b64(it.iv)}" },
        )
    }

    /** null si no hay o si ya no se puede abrir (por ejemplo, se borró la llave del Keystore). */
    override fun leer(): String? {
        val partes = prefs.texto(nombre)?.split(":") ?: return null
        return try {
            almacen.descifrar(PatronCifrado(Base64.getDecoder().decode(partes[0]), Base64.getDecoder().decode(partes[1])))
        } catch (e: Exception) {
            null
        }
    }

    private fun b64(b: ByteArray) = Base64.getEncoder().encodeToString(b)
}

/**
 * La sesión de Supabase que la copia necesita para que el servidor sepa de quién es.
 * Supabase cambia el refresh token cada vez que se usa, así que siempre se guarda el nuevo.
 */
class SesionCopia(private val guarda: GuardaSecreto, private val refrescar: suspend (String) -> RespuestaSesion) {
    private val candado = Mutex()

    fun guardar(refresco: String) = guarda.guardar(refresco)

    fun hay(): Boolean = guarda.leer() != null

    fun olvidar() = guarda.guardar(null)

    suspend fun tokenAcceso(): RespuestaSesion = candado.withLock {
        val refresco = guarda.leer() ?: return@withLock RespuestaSesion.Vencida
        val r = refrescar(refresco)
        when (r) {
            is RespuestaSesion.Lista -> guarda.guardar(r.refresco)
            RespuestaSesion.Vencida -> olvidar()
            else -> Unit
        }
        r
    }
}
