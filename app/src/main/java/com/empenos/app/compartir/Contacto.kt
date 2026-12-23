package com.empenos.app.compartir

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Abre el chat del cliente en WhatsApp con el mensaje ya escrito (o los mensajes de texto si no hay WhatsApp).
 * No envía nada: la persona lo revisa y lo manda. Null si el celular no tiene 10 dígitos.
 */
fun intentEscribir(contexto: Context, telefono: String, mensaje: String): Intent? {
    val numero = numeroWhatsApp(telefono) ?: return null
    val whatsapp = whatsappInstalado(contexto)
        ?: return Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${numero.drop(2)}")).putExtra("sms_body", mensaje)
    val chat = Uri.Builder().scheme("https").authority("wa.me").appendPath(numero).appendQueryParameter("text", mensaje).build()
    return Intent(Intent.ACTION_VIEW, chat).setPackage(whatsapp)
}

/** Abre el marcador con el número puesto; la persona decide si llama. Así no hace falta ningún permiso. */
fun intentLlamar(telefono: String): Intent =
    Intent(Intent.ACTION_DIAL, Uri.parse("tel:${telefono.filter(Char::isDigit)}"))

/** Lo que queda en el campo del celular: solo dígitos, sin el +57 si pegaron el número completo. */
fun limpiarCelular(texto: String): String {
    val digitos = texto.filter(Char::isDigit)
    return (if (digitos.length > 10 && digitos.startsWith("57")) digitos.drop(2) else digitos).take(10)
}
