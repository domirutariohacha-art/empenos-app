package com.empenos.app.seguridad

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Llave del Android Keystore que solo se puede usar con una huella.
 * Si cambian las huellas del teléfono, Android la invalida: así nadie agrega su dedo y entra.
 */
object LlaveHuella {
    const val ALIAS = "empenos_huella"

    /** Cifrador listo para la huella, o null si la llave quedó invalidada (la borra para empezar de nuevo). */
    fun cifrador(): Cipher? {
        val cifrador = Cipher.getInstance("AES/GCM/NoPadding")
        return try {
            cifrador.init(Cipher.ENCRYPT_MODE, llave())
            cifrador
        } catch (e: KeyPermanentlyInvalidatedException) {
            borrar()
            null
        }
    }

    fun borrar() {
        almacen().deleteEntry(ALIAS)
    }

    private fun almacen(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun llave(): SecretKey {
        (almacen().getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val constructor = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            constructor.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        }
        val generador = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generador.init(constructor.build())
        return generador.generateKey()
    }
}
