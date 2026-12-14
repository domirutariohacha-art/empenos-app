package com.empenos.app.seguridad

import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class PatronCifrado(val datos: ByteArray, val iv: ByteArray)

sealed interface ResultadoPatron {
    data class Valido(val patron: String) : ResultadoPatron
    data class Invalido(val motivo: String) : ResultadoPatron
}

/**
 * Cifra y descifra el patrón de desbloqueo con AES-GCM.
 * La clave se recibe desde fuera: en el teléfono viene del Android Keystore,
 * así la clave nunca sale de ahí y esta clase se puede probar en la JVM.
 */
class AlmacenPatron(private val clave: SecretKey) {

    fun cifrar(patron: String): PatronCifrado {
        require(validar(patron) is ResultadoPatron.Valido) { "patrón inválido" }
        return cifrarTexto(patron)
    }

    /** Cifra cualquier texto: la clave del teléfono (patrón, PIN o contraseña) ya validada. */
    fun cifrarTexto(texto: String): PatronCifrado {
        val cipher = Cipher.getInstance(TRANSFORMACION)
        cipher.init(Cipher.ENCRYPT_MODE, clave)
        return PatronCifrado(cipher.doFinal(texto.toByteArray(Charsets.UTF_8)), cipher.iv)
    }

    fun descifrar(cifrado: PatronCifrado): String {
        val cipher = Cipher.getInstance(TRANSFORMACION)
        cipher.init(Cipher.DECRYPT_MODE, clave, GCMParameterSpec(TAMANO_TAG_BITS, cifrado.iv))
        return String(cipher.doFinal(cifrado.datos), Charsets.UTF_8)
    }

    companion object {
        private const val TRANSFORMACION = "AES/GCM/NoPadding"
        private const val TAMANO_TAG_BITS = 128

        /** Un patrón de Android: entre 4 y 9 puntos, dígitos 0 a 8, sin repetir. */
        fun validar(patron: String): ResultadoPatron = when {
            patron.length !in 4..9 -> ResultadoPatron.Invalido("El patrón debe tener entre 4 y 9 puntos")
            patron.any { it !in '0'..'8' } -> ResultadoPatron.Invalido("Los puntos deben ser dígitos del 0 al 8")
            patron.toSet().size != patron.length -> ResultadoPatron.Invalido("Un punto no puede repetirse")
            else -> ResultadoPatron.Valido(patron)
        }
    }
}
