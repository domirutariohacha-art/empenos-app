package com.empenos.app.ui.registro

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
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
        // Quién lee la foto. El ojo de NVIDIA va a color, como excepción del manual (igual que Excel y PDF).
        Row(
            modifier = Modifier.padding(start = 34.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(LogoNvidia, contentDescription = null, modifier = Modifier.width(20.dp).height(13.dp))
            Spacer(Modifier.width(6.dp))
            Text("Con IA de NVIDIA", style = MaterialTheme.typography.bodySmall, color = Marca.Suave)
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

/** Ojo de NVIDIA (sin la palabra), tomado del logo oficial en SVG. Verde #77B900, sin cambiar. */
internal val LogoNvidia: ImageVector by lazy {
    ImageVector.Builder(
        name = "logo_nvidia",
        defaultWidth = 20.dp,
        defaultHeight = 13.dp,
        viewportWidth = 248.9f,
        viewportHeight = 163.7f,
    ).addGroup(translationX = -56.78f, translationY = -31.512f)
        .addPath(
            pathData = addPathNodes(
                "M82.211 102.414s22.504-33.203 67.437-36.638V53.73c-49.769 3.997-92.867 46.149-92.867 46.149s24.41 70.564 92.867 77.026v-12.804c-50.237-6.32-67.437-61.687-67.437-61.687zm67.437 36.223v11.727c-37.968-6.77-48.507-46.237-48.507-46.237s18.23-20.195 48.507-23.47v12.867c-.023 0-.039-.007-.058-.007-15.891-1.907-28.305 12.938-28.305 12.938s6.958 24.99 28.363 32.182m0-107.125V53.73c1.461-.112 2.922-.207 4.391-.257 56.582-1.907 93.449 46.406 93.449 46.406s-42.343 51.488-86.457 51.488c-4.043 0-7.828-.375-11.383-1.005v13.739a75.04 75.04 0 0 0 9.481.612c41.051 0 70.738-20.965 99.484-45.778 4.766 3.817 24.278 13.103 28.289 17.167-27.332 22.884-91.031 41.33-127.144 41.33-3.481 0-6.824-.211-10.11-.528v19.306H305.68V31.512H149.648zm0 49.144V65.777c1.446-.101 2.903-.179 4.391-.226 40.688-1.278 67.382 34.965 67.382 34.965s-28.832 40.042-59.746 40.042c-4.449 0-8.438-.715-12.028-1.922V93.523c15.84 1.914 19.028 8.911 28.551 24.786l21.181-17.859s-15.461-20.277-41.524-20.277c-2.834-.001-5.545.198-8.207.483"
            ),
            fill = SolidColor(Color(0xFF77B900)),
        )
        .clearGroup()
        .build()
}