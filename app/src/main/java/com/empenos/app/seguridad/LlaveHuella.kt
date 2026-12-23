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
 * Llave del Android Keystore que solo se puede usar con una huella (y desde Android 11 también con el patrón
 * del teléfono). En Android 10, si cambian las huellas, Android la invalida y se pide la contraseña.
 * Desde Android 11 la llave queda atada al bloqueo del teléfono: agregar una huella (que exige el patrón)
 * no la invalida, porque quien sabe el patrón ya puede entrar.
 */
object LlaveHuella {
    /** La de antes, solo con huella. Se sigue usando en Android 10. */
    const val ALIAS_SOLO_HUELLA = "empenos_huella"
    const val ALIAS_CON_PATRON = "empenos_desbloqueo"
    val ALIAS: String get() = if (sirvePatron()) ALIAS_CON_PATRON else ALIAS_SOLO_HUELLA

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

    /** Borra la llave vieja que solo abría con huella, cuando ya hay una que acepta el patrón. */
    private fun borrarVieja(almacen: KeyStore) {
        if (ALIAS != ALIAS_SOLO_HUELLA && almacen.containsAlias(ALIAS_SOLO_HUELLA)) almacen.deleteEntry(ALIAS_SOLO_HUELLA)
    }

    private fun almacen(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun llave(): SecretKey {
        val almacen = almacen()
        (almacen.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        borrarVieja(almacen)
        val constructor = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            constructor.setUserAuthenticationParameters(
                0, KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL,
            )
        }
        val generador = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generador.init(constructor.build())
        return generador.generateKey()
    }
}
