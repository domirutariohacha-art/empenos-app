package com.empenos.app.copia

import com.empenos.app.seguridad.Contrasena
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** La copia no se pudo abrir: está dañada o es de otra llave. */
class CopiaDanada(motivo: String) : Exception(motivo)

/**
 * La llave de copia cifrada con una llave que sale de la contraseña. Es lo que se guarda en el servidor.
 * [id] dice qué llave va adentro sin abrirla (ver [CifradoCopia.id]): así un teléfono con otra llave no la pisa.
 */
class LlaveEnvuelta(val id: String, val sal: ByteArray, val iteraciones: Int, val datos: ByteArray) {

    /** "v1:<id>:<sal>:<iteraciones>:<datos>", con sal y datos en base64. */
    fun aTexto(): String = "v1:$id:${b64(sal)}:$iteraciones:${b64(datos)}"

    companion object {
        fun deTexto(texto: String): LlaveEnvuelta {
            val partes = texto.trim().split(":")
            val iteraciones = partes.getOrNull(3)?.toIntOrNull()
            if (partes.size != 5 || partes[0] != "v1" || !partes[1].matches(Regex("[0-9a-f]{12}")) || iteraciones == null || iteraciones < 1) {
                throw CopiaDanada("La llave de la copia no se puede leer")
            }
            return try {
                LlaveEnvuelta(partes[1], Base64.getDecoder().decode(partes[2]), iteraciones, Base64.getDecoder().decode(partes[4]))
            } catch (e: IllegalArgumentException) {
                throw CopiaDanada("La llave de la copia no se puede leer")
            }
        }

        private fun b64(b: ByteArray) = Base64.getEncoder().encodeToString(b)
    }
}

/**
 * Cifrado de la copia con AES-256-GCM. Cada cifrado lleva su propio número al azar (nonce),
 * y la etiqueta de GCM hace que un solo byte cambiado se note al abrirlo.
 * Formato: "EMPC" + versión 1 + nonce de 12 bytes + texto cifrado con la etiqueta.
 */
object CifradoCopia {
    private val MARCA = "EMPC".toByteArray()
    private const val VERSION: Byte = 1
    private const val BYTES_NONCE = 12
    private const val BITS_ETIQUETA = 128
    private val CABECERA = MARCA.size + 1 + BYTES_NONCE
    private val azar = SecureRandom()

    fun nuevaLlave(): ByteArray = ByteArray(32).also { azar.nextBytes(it) }

    fun cifrar(llave: ByteArray, datos: ByteArray): ByteArray {
        val nonce = ByteArray(BYTES_NONCE).also { azar.nextBytes(it) }
        val cifrador = Cipher.getInstance("AES/GCM/NoPadding")
        cifrador.init(Cipher.ENCRYPT_MODE, SecretKeySpec(llave, "AES"), GCMParameterSpec(BITS_ETIQUETA, nonce))
        return MARCA + byteArrayOf(VERSION) + nonce + cifrador.doFinal(datos)
    }

    fun descifrar(llave: ByteArray, datos: ByteArray): ByteArray {
        if (datos.size < CABECERA + BITS_ETIQUETA / 8 ||
            !datos.copyOfRange(0, MARCA.size).contentEquals(MARCA) ||
            datos[MARCA.size] != VERSION
        ) {
            throw CopiaDanada("Esto no es una copia de EmpeñosApp")
        }
        return try {
            val nonce = datos.copyOfRange(MARCA.size + 1, CABECERA)
            val cifrador = Cipher.getInstance("AES/GCM/NoPadding")
            cifrador.init(Cipher.DECRYPT_MODE, SecretKeySpec(llave, "AES"), GCMParameterSpec(BITS_ETIQUETA, nonce))
            cifrador.doFinal(datos, CABECERA, datos.size - CABECERA)
        } catch (e: GeneralSecurityException) {
            throw CopiaDanada("La copia está dañada o es de otra llave")
        }
    }

    fun envolver(llave: ByteArray, clave: CharArray, iteraciones: Int = Contrasena.ITERACIONES): LlaveEnvuelta {
        val sal = Contrasena.crearSal()
        return LlaveEnvuelta(id(llave), sal, iteraciones, cifrar(Contrasena.hash(clave, sal, iteraciones), llave))
    }

    /** 12 letras sacadas del SHA-256 de la llave: la identifican sin dejar adivinarla. */
    fun id(llave: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(llave).take(6).joinToString("") { "%02x".format(it) }

    /** null si la contraseña no es la que envolvió la llave. */
    fun desenvolver(envuelta: LlaveEnvuelta, clave: CharArray): ByteArray? = try {
        descifrar(Contrasena.hash(clave, envuelta.sal, envuelta.iteraciones), envuelta.datos)
    } catch (e: CopiaDanada) {
        null
    }
}
