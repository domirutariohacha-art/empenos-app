package com.empenos.app.seguridad

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Cifrado de la contraseña con PBKDF2 (igual que en DomiRuta).
 * Nunca se guarda la contraseña: se guarda una sal al azar y el resultado de mezclar
 * la contraseña con esa sal muchas veces. Para revisar un ingreso se repite la mezcla y se compara.
 */
object Contrasena {
    const val ITERACIONES = 210_000
    private const val BYTES_SAL = 16
    private const val BITS_HASH = 256
    private val azar = SecureRandom()

    fun crearSal(): ByteArray = ByteArray(BYTES_SAL).also { azar.nextBytes(it) }

    fun hash(clave: CharArray, sal: ByteArray, iteraciones: Int = ITERACIONES): ByteArray {
        val spec = PBEKeySpec(clave, sal, iteraciones, BITS_HASH)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    /** Compara en tiempo constante, para no dar pistas por lo que tarda. */
    fun coincide(clave: CharArray, sal: ByteArray, iteraciones: Int, esperado: ByteArray): Boolean =
        MessageDigest.isEqual(hash(clave, sal, iteraciones), esperado)
}
