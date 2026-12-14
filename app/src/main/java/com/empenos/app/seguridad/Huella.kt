package com.empenos.app.seguridad

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/** True si el teléfono tiene lector y al menos una huella guardada. */
fun puedeUsarHuella(contexto: Context): Boolean =
    BiometricManager.from(contexto).canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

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
                    codigo == BiometricPrompt.ERROR_CANCELED
                if (cancelado) alCancelar() else alFallar(texto.toString())
            }
        },
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(titulo)
        .setNegativeButtonText("Usar contraseña")
        .setAllowedAuthenticators(BIOMETRIC_STRONG)
        .build()
    ventana.authenticate(info, BiometricPrompt.CryptoObject(cifrador))
}
