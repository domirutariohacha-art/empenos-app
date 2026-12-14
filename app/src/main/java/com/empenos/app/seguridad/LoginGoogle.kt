package com.empenos.app.seguridad

import android.app.Activity
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import java.security.MessageDigest
import java.util.UUID

sealed interface TokenGoogle {
    data class Listo(val idToken: String, val nonce: String) : TokenGoogle
    data object Cancelado : TokenGoogle
    data class Fallo(val motivo: String) : TokenGoogle
}

/**
 * Muestra el selector de cuentas de Google y devuelve el ID token.
 * A Google se le manda el nonce cifrado (SHA-256) y a Supabase el nonce tal cual, para que no se pueda reusar el token.
 */
suspend fun pedirTokenGoogle(actividad: Activity, webClientId: String): TokenGoogle {
    if (webClientId.isBlank()) return TokenGoogle.Fallo("Google no está configurado en esta app")
    val nonce = UUID.randomUUID().toString()
    // Hoja de cuentas de Google (todas las del teléfono, sin elegir sola). El botón "Acceder con Google"
    // (GetSignInWithGoogleOption) falló en algunos teléfonos con "[16] Account reauth failed".
    val opcion = GetGoogleIdOption.Builder()
        .setServerClientId(webClientId)
        .setFilterByAuthorizedAccounts(false)
        .setAutoSelectEnabled(false)
        .setNonce(sha256(nonce))
        .build()
    val pedido = GetCredentialRequest.Builder().addCredentialOption(opcion).build()
    return try {
        val credencial = CredentialManager.create(actividad).getCredential(actividad, pedido).credential
        if (credencial is CustomCredential && credencial.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            TokenGoogle.Listo(GoogleIdTokenCredential.createFrom(credencial.data).idToken, nonce)
        } else {
            TokenGoogle.Fallo("Google no devolvió una cuenta")
        }
    } catch (e: GetCredentialCancellationException) {
        Log.w("LoginGoogle", "Google cancelado: ${e.message}")
        cancelacion(e.message)
    } catch (e: NoCredentialException) {
        TokenGoogle.Fallo("No hay cuentas de Google en este teléfono")
    } catch (e: GetCredentialException) {
        Log.w("LoginGoogle", "Google falló: ${e.type} ${e.message}")
        TokenGoogle.Fallo("No se pudo abrir Google: ${e.message ?: e.type}")
    } catch (e: GoogleIdTokenParsingException) {
        TokenGoogle.Fallo("Google devolvió una respuesta que no se entiende")
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        // Cualquier otra falla de los servicios de Google no debe cerrar la app.
        Log.w("LoginGoogle", "Google falló", e)
        TokenGoogle.Fallo("No se pudo usar Google: ${e.message ?: e.javaClass.simpleName}")
    }
}

private fun sha256(texto: String): String =
    MessageDigest.getInstance("SHA-256").digest(texto.toByteArray()).joinToString("") { "%02x".format(it) }

/**
 * Google también responde "cancelado" cuando algo falla (por ejemplo "[16] Account reauth failed").
 * Solo se calla si de verdad la persona cerró la ventana.
 */
internal fun cancelacion(motivo: String?): TokenGoogle =
    if (motivo == null || motivo.contains("cancel", ignoreCase = true)) TokenGoogle.Cancelado
    else TokenGoogle.Fallo("Google no devolvió la cuenta: $motivo")
