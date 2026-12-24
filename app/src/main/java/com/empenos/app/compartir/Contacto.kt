package com.empenos.app.compartir

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone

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

/** Lo que se toma de la agenda: el número va como está guardado, sin limpiar. */
data class ContactoElegido(val nombre: String, val numero: String)

/** Abre los contactos del teléfono para escoger un número. Solo entrega el escogido, por eso no pide permiso. */
fun intentElegirContacto(contexto: Context): Intent =
    Intent(Intent.ACTION_PICK, Phone.CONTENT_URI).setPackage(appDeContactos(contexto))

/**
 * La app de contactos del teléfono. Los administradores de archivos se ofrecen para escoger cualquier cosa,
 * y el teléfono preguntaría cuál usar: se descartan los que también aceptan un tipo inventado.
 */
private fun appDeContactos(contexto: Context): String? {
    fun quienes(tipo: String) = contexto.packageManager.queryIntentActivities(
        Intent(Intent.ACTION_PICK).setDataAndType(Phone.CONTENT_URI, tipo), PackageManager.MATCH_DEFAULT_ONLY,
    ).map { it.activityInfo }
    val paraTodo = quienes("application/x-empenosapp").map { it.packageName }.toSet()
    val candidatas = quienes(Phone.CONTENT_TYPE).filter { it.packageName !in paraTodo }
    // Si hay varias, la que trae el teléfono.
    return (candidatas.firstOrNull { (it.applicationInfo?.flags ?: 0) and ApplicationInfo.FLAG_SYSTEM != 0 } ?: candidatas.firstOrNull())
        ?.packageName
}

/** Lee el contacto escogido. Null si ya no está o si el teléfono no deja leerlo. */
fun leerContacto(contexto: Context, uri: Uri): ContactoElegido? = runCatching {
    contexto.contentResolver.query(uri, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER), null, null, null)?.use { fila ->
        if (fila.moveToFirst()) ContactoElegido(fila.getString(0).orEmpty().trim(), fila.getString(1).orEmpty()) else null
    }
}.getOrNull()

/**
 * El nombre que queda al escoger un contacto. [puesto] es el que puso el contacto anterior: ese sí se cambia;
 * el que escribió la persona se respeta. Un contacto guardado sin nombre trae su número: no sirve de nombre.
 */
fun nombreTrasElegir(actual: String, puesto: String?, contacto: String): String {
    if (actual.isNotBlank() && actual != puesto) return actual
    return if (contacto.any(Char::isLetter)) contacto.trim().take(80) else ""
}

/** El número de un contacto en 10 dígitos. Null si es de otro país o no está completo: recortarlo daría otro número. */
fun celularDeContacto(numero: String): String? {
    val digitos = numero.filter(Char::isDigit)
    val internacional = numero.trim().startsWith("+") || digitos.startsWith("00")
    val conPais = digitos.removePrefix("00")
    if (internacional && !(conPais.length == 12 && conPais.startsWith("57"))) return null
    return numeroWhatsApp(conPais)?.drop(2)
}
