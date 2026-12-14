package com.empenos.app.fotos

import java.io.File
import java.util.UUID

/** Lado mayor de las fotos guardadas: se ven los detalles y pesan unos 200-400 KB. */
const val LADO_FOTO = 1600

/** Máximo de fotos por artículo. */
const val MAXIMO_FOTOS = 8

/** Medida reducida para que el lado mayor sea [lado], sin agrandar fotos más pequeñas. */
fun medidaReducida(ancho: Int, alto: Int, lado: Int = LADO_FOTO): Pair<Int, Int> {
    val mayor = maxOf(ancho, alto)
    if (mayor <= lado) return ancho to alto
    val factor = lado.toDouble() / mayor
    return Math.round(ancho * factor).toInt() to Math.round(alto * factor).toInt()
}

/**
 * Las fotos de los artículos en la carpeta privada de la app (no salen en la galería).
 * La base solo guarda el nombre del archivo.
 */
class AlmacenFotos(private val carpeta: File) {

    fun archivo(nombre: String): File = File(carpeta, nombre)

    fun guardarJpeg(bytes: ByteArray): String {
        carpeta.mkdirs()
        val nombre = "${UUID.randomUUID()}.jpg"
        archivo(nombre).writeBytes(bytes)
        return nombre
    }

    fun borrar(nombre: String) {
        archivo(nombre).delete()
    }

    /** Borra fotos que quedaron sin empeño (formulario abandonado), salvo las tomadas hace poco. */
    fun limpiarHuerfanas(enUso: Set<String>, antesDe: Long) {
        carpeta.listFiles()?.forEach { f ->
            if (f.isFile && f.name !in enUso && f.lastModified() < antesDe) f.delete()
        }
    }
}
