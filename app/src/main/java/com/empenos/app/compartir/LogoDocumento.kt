package com.empenos.app.compartir

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.graphics.PathParser
import com.empenos.app.logos.LogosPropios
import com.empenos.app.ui.tema.IconosMarca
import com.empenos.app.ui.tema.LogosImagen
import com.empenos.app.ui.tema.coloresVisibles

/**
 * El logo de la marca como imagen, para pintarlo en el documento. Mismo orden que en la lista:
 * el logo propio, el del modelo, el de la marca en imagen y, por último, el de trazo. Null si no hay.
 */
fun logoParaDocumento(contexto: Context, marca: String, modelo: String): Bitmap? {
    LogosPropios.imagen(marca)?.let { return it.asAndroidBitmap() }
    (LogosImagen.deModelo(modelo) ?: LogosImagen.deMarca(marca))?.let { recurso ->
        BitmapFactory.decodeResource(contexto.resources, recurso)?.let { return it }
    }
    val logo = IconosMarca.de(marca) ?: return null
    val alto = 120
    val escala = alto / logo.alto
    val imagen = Bitmap.createBitmap((logo.ancho * escala).toInt().coerceAtLeast(1), alto, Bitmap.Config.ARGB_8888)
    val lienzo = Canvas(imagen)
    lienzo.scale(escala, escala)
    lienzo.translate(logo.moverX, logo.moverY)
    val colores = coloresVisibles(logo.partes.map { it.color })
    logo.partes.forEachIndexed { i, parte ->
        val trazo = PathParser.createPathFromPathData(parte.trazo) ?: return@forEachIndexed
        trazo.fillType = if (parte.parImpar) Path.FillType.EVEN_ODD else Path.FillType.WINDING
        lienzo.drawPath(trazo, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colores[i] })
    }
    return imagen
}
