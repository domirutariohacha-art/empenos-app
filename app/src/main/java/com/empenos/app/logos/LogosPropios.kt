package com.empenos.app.logos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Logos propios de las marcas, para toda la app. Al guardar o quitar uno, las pantallas
 * que muestran logos se vuelven a dibujar solas.
 */
object LogosPropios {
    private const val ANCHO_MAXIMO = 480
    private const val ALTO_MAXIMO = 160

    private var almacen: AlmacenLogos? = null
    private var sincronizador: SincronizadorLogos? = null
    private var version by mutableIntStateOf(0)
    private val leidos = HashMap<String, ImageBitmap?>()

    /** Con remoto, los logos se comparten con los demás teléfonos por medio del servidor. */
    fun iniciar(contexto: Context, remoto: RemotoLogos?) {
        if (almacen != null) return
        val logos = AlmacenLogos(File(contexto.filesDir, "logos"))
        almacen = logos
        if (remoto != null) {
            sincronizador = SincronizadorLogos(logos, RegistroLogos(File(contexto.filesDir, "logos-estado.properties")), remoto)
        }
    }

    /**
     * Sube lo que se cambió aquí y baja lo que cambiaron en otros teléfonos.
     * True si se pudo hablar con el servidor; sin internet los cambios quedan pendientes para la próxima.
     */
    suspend fun sincronizar(): Boolean {
        val s = sincronizador ?: return false
        val ok = withContext(Dispatchers.IO) { runCatching { s.sincronizar() }.getOrDefault(false) }
        cambio()
        return ok
    }

    /** La imagen del logo propio de la marca, o null si no le pusieron uno. */
    fun imagen(marca: String): ImageBitmap? {
        version // al cambiar, quien lo lee se vuelve a dibujar
        val archivo = almacen?.archivo(marca) ?: return null
        return leidos.getOrPut(archivo.name) { BitmapFactory.decodeFile(archivo.path)?.asImageBitmap() }
    }

    fun tiene(marca: String): Boolean {
        version
        return almacen?.tiene(marca) == true
    }

    /** Lee la imagen elegida, la achica (un logo no necesita más) y la guarda. False si no se pudo leer. */
    fun guardar(contexto: Context, marca: String, imagen: Uri): Boolean {
        val destino = almacen ?: return false
        val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contexto.contentResolver.openInputStream(imagen)?.use { BitmapFactory.decodeStream(it, null, limites) }
        if (limites.outWidth <= 0 || limites.outHeight <= 0) return false
        var muestra = 1
        while (limites.outWidth / (muestra * 2) >= ANCHO_MAXIMO && limites.outHeight / (muestra * 2) >= ALTO_MAXIMO) muestra *= 2
        val leida = contexto.contentResolver.openInputStream(imagen)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = muestra })
        } ?: return false
        val escala = min(1f, min(ANCHO_MAXIMO.toFloat() / leida.width, ALTO_MAXIMO.toFloat() / leida.height))
        val final = if (escala < 1f) {
            Bitmap.createScaledBitmap(leida, max(1, (leida.width * escala).toInt()), max(1, (leida.height * escala).toInt()), true)
        } else {
            leida
        }
        val png = ByteArrayOutputStream().use { salida ->
            final.compress(Bitmap.CompressFormat.PNG, 100, salida)
            salida.toByteArray()
        }
        destino.guardar(marca, png)
        sincronizador?.marcarGuardado(marca)
        cambio()
        return true
    }

    fun quitar(marca: String) {
        almacen?.quitar(marca)
        sincronizador?.marcarQuitado(marca)
        cambio()
    }

    private fun cambio() {
        leidos.clear()
        version++
    }
}
