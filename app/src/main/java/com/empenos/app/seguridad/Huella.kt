package com.empenos.app.seguridad

import android.content.Context
import androidx.biometric.BiometricManager
import android.os.Build
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/** Desde Android 11 la llave puede abrirse también con el patrón, PIN o contraseña del teléfono. */
fun sirvePatron(sdk: Int = Build.VERSION.SDK_INT): Boolean = sdk >= Build.VERSION_CODES.R

/** Con qué se puede entrar: la huella y, si el teléfono lo deja, también su patrón. */
fun autenticadores(sdk: Int = Build.VERSION.SDK_INT): Int =
    if (sirvePatron(sdk)) BIOMETRIC_STRONG or DEVICE_CREDENTIAL else BIOMETRIC_STRONG

/** True si el teléfono tiene una huella guardada o (desde Android 11) un patrón, PIN o contraseña. */
fun puedeUsarHuella(contexto: Context): Boolean =
    BiometricManager.from(contexto).canAuthenticate(autenticadores()) == BiometricManager.BIOMETRIC_SUCCESS

/**
 * Muestra la ventana de huella. Si la llave quedó invalidada (cambiaron las huellas) llama a [alInvalidarse].
 * Cancelar o tocar "Usar contraseña" no es un error: no se muestra nada.
 */
fun pedirHuella(
    actividad: FragmentActivity,
    alEntrar: () -> Unit,
    alFallar: (motivo: String) -> Unit,
    alInvalidarse: () -> Unit,
    titulo: String = "Entrar a EmpeñosApp",
    alCancelar: () -> Unit = {},
) {
    val cifrador = try {
        LlaveHuella.cifrador()
    } catch (e: Exception) {
        alFallar("No se pudo usar la huella. Entra con tu contraseña")
        return
    } ?: run { alInvalidarse(); return }

    val ventana = BiometricPrompt(
        actividad,
        ContextCompat.getMainExecutor(actividad),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(resultado: BiometricPrompt.AuthenticationResult) {
                // Usar la llave confirma que de verdad la abrió una huella del teléfono.
                val ok = runCatching { requireNotNull(resultado.cryptoObject?.cipher).doFinal(byteArrayOf(1)) }.isSuccess
                if (ok) alEntrar() else alFallar("No se pudo usar la huella. Entra con tu contraseña")
            }

            override fun onAuthenticationError(codigo: Int, texto: CharSequence) {
                val cancelado = codigo == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    codigo == BiometricPrompt.ERROR_USER_CANCELED ||
                    codigo == BiometricPrompt.ERROR_CANCELED ||
                    codigo == BiometricPrompt.ERROR_TIMEOUT
                if (cancelado) alCancelar() else alFallar(texto.toString())
            }
        },
    )
    // Con el patrón permitido Android pone su propio botón y no deja otro; la contraseña sigue en la pantalla.
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(titulo)
        .apply { if (!sirvePatron()) setNegativeButtonText("Usar contraseña") }
        .setAllowedAuthenticators(autenticadores())
        .build()
    ventana.authenticate(info, BiometricPrompt.CryptoObject(cifrador))
}
