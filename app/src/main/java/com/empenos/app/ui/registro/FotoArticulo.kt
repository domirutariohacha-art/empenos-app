package com.empenos.app.ui.registro

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.empenos.app.red.tamanoReducido
import com.empenos.app.ui.tema.Iconos
import com.empenos.app.ui.tema.Marca
import java.io.ByteArrayOutputStream

/** Aviso que queda debajo del botón después de leer una foto. */
data class AvisoFoto(val texto: String, val esProblema: Boolean)

/**
 * Abre la foto tomada, la reduce a 1024 px de lado mayor (ya derecha, según cómo se tomó)
 * y la devuelve en JPEG. Así viaja liviana al servidor. Devuelve null si no se pudo abrir.
 */
fun fotoReducida(contexto: Context, uri: Uri): ByteArray? = try {
    val fuente = ImageDecoder.createSource(contexto.contentResolver, uri)
    val imagen = ImageDecoder.decodeBitmap(fuente) { decodificador, info, _ ->
        val (ancho, alto) = tamanoReducido(info.size.width, info.size.height)
        decodificador.setTargetSize(ancho, alto)
        decodificador.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
    ByteArrayOutputStream().use { salida ->
        imagen.compress(Bitmap.CompressFormat.JPEG, 80, salida)
        imagen.recycle()
        salida.toByteArray()
    }
} catch (e: Exception) {
    null
}

/** Botón de texto para llenar marca y modelo con una foto, con su estado debajo. */
@Composable
fun BotonFoto(leyendo: Boolean, aviso: AvisoFoto?, alTocar: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clickable(enabled = !leyendo, role = Role.Button, onClick = alTocar),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (leyendo) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Marca.Azul, strokeWidth = 2.dp)
                Text("Leyendo la foto…", style = MaterialTheme.typography.labelLarge, color = Marca.Suave)
            } else {
                Icon(Iconos.Camara, contentDescription = null, tint = Marca.Azul)
                Text("Llenar marca y modelo con una foto", style = MaterialTheme.typography.labelLarge, color = Marca.Azul)
            }
        }
        aviso?.let {
            Text(
                it.texto,
                style = MaterialTheme.typography.bodySmall,
                color = if (it.esProblema) Marca.AvisoTexto else Marca.Suave,
            )
        }
    }
}
