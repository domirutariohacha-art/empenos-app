package com.empenos.app.ui.fotos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.empenos.app.fotos.AlmacenFotos
import com.empenos.app.fotos.medidaReducida
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

/** La carpeta privada de las fotos de los artículos. */
fun almacenFotos(contexto: Context) = AlmacenFotos(File(contexto.filesDir, "fotos"))

/** Abre una foto (cámara o galería), la deja derecha y de 1600 px, y la devuelve en JPEG 85. Null si no se pudo. */
fun reducirFoto(contexto: Context, uri: Uri): ByteArray? = try {
    val fuente = ImageDecoder.createSource(contexto.contentResolver, uri)
    val imagen = ImageDecoder.decodeBitmap(fuente) { decodificador, info, _ ->
        val (ancho, alto) = medidaReducida(info.size.width, info.size.height)
        decodificador.setTargetSize(ancho, alto)
        decodificador.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
    ByteArrayOutputStream().use { salida ->
        imagen.compress(Bitmap.CompressFormat.JPEG, 85, salida)
        imagen.recycle()
        salida.toByteArray()
    }
} catch (e: Exception) {
    null
}

/** Fotos ya abiertas, por archivo y tamaño, para no volver a leerlas del disco al desplazar la lista. */
private object CacheFotos : LruCache<String, ImageBitmap>((Runtime.getRuntime().maxMemory() / 8 / 1024).toInt()) {
    override fun sizeOf(clave: String, valor: ImageBitmap) = valor.width * valor.height * 4 / 1024
}

/** Abre [archivo] reducida a [lado] px de lado mayor; el valor es null mientras carga o si no se pudo abrir. */
@Composable
fun imagenDeArchivo(archivo: File, lado: Int): State<ImageBitmap?> {
    val clave = "${archivo.path}@$lado"
    return produceState(CacheFotos.get(clave), clave) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            try {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(archivo)) { decodificador, info, _ ->
                    val (ancho, alto) = medidaReducida(info.size.width, info.size.height, lado)
                    decodificador.setTargetSize(ancho, alto)
                }.asImageBitmap().also { CacheFotos.put(clave, it) }
            } catch (e: Exception) {
                null
            }
        }
    }
}

/** Pasa a JPEG una imagen descargada (JPEG, PNG o WebP); null si no es una imagen. */
fun imagenAJpeg(datos: ByteArray): ByteArray? = runCatching {
    val bitmap = android.graphics.BitmapFactory.decodeByteArray(datos, 0, datos.size) ?: return null
    ByteArrayOutputStream().use { salida ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, salida)
        salida.toByteArray()
    }
}.getOrNull()
