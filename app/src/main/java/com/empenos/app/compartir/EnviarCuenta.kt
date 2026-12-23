package com.empenos.app.compartir

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

private val WHATSAPP = listOf("com.whatsapp", "com.whatsapp.w4b")

/**
 * El envío del estado de cuenta: directo a WhatsApp (al chat del cliente si su celular sirve)
 * o, si no hay WhatsApp, al menú de compartir de Android. Con fotos van todas juntas.
 */
fun intentCuenta(contexto: Context, documento: Uri, tipoMime: String, fotos: List<Uri>, telefono: String): Intent {
    val todos = listOf(documento) + fotos
    val intent = if (fotos.isEmpty()) {
        Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, documento).setType(tipoMime)
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE)
            .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(todos))
            .setType(if (tipoMime.startsWith("image/")) "image/*" else "*/*")
    }
    // El permiso de lectura viaja con el ClipData; sin él, algunos teléfonos no dejan abrir los archivos.
    intent.clipData = ClipData.newRawUri(null, documento).apply { fotos.forEach { addItem(ClipData.Item(it)) } }
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    val whatsapp = whatsappInstalado(contexto)
        ?: return Intent.createChooser(intent, "Enviar estado de cuenta")
    intent.setPackage(whatsapp)
    numeroWhatsApp(telefono)?.let { intent.putExtra("jid", "$it@s.whatsapp.net") }
    return intent
}

/** El WhatsApp que tenga el teléfono (el normal primero, luego el Business), o null. */
internal fun whatsappInstalado(contexto: Context): String? = WHATSAPP.firstOrNull { instalado(contexto, it) }

private fun instalado(contexto: Context, paquete: String): Boolean =
    try {
        contexto.packageManager.getPackageInfo(paquete, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
