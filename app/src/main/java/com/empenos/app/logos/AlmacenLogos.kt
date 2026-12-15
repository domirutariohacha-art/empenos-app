package com.empenos.app.logos

import java.io.File
import java.text.Normalizer

/**
 * Logos que el usuario le pone a las marcas que la app no trae (una imagen PNG por marca).
 * "Empire Keeway", "empire keeway" y "EMPIRE-KEEWAY" son la misma marca y comparten logo.
 * El archivo se llama como la marca sin espacios ni tildes ("empirekeeway.png"): ese mismo nombre
 * se usa en la nube para que todos los teléfonos lo reconozcan.
 */
class AlmacenLogos(private val carpeta: File) {

    fun archivo(marca: String): File? = nombreDe(marca)?.let { archivoPorNombre(it) }

    fun tiene(marca: String): Boolean = archivo(marca) != null

    fun guardar(marca: String, png: ByteArray) {
        nombreDe(marca)?.let { guardarPorNombre(it, png) }
    }

    fun quitar(marca: String) {
        nombreDe(marca)?.let { quitarPorNombre(it) }
    }

    /** Los nombres de archivo de todos los logos guardados aquí. */
    fun nombres(): Set<String> =
        carpeta.listFiles { f -> f.isFile && f.name.endsWith(".png") }?.map { it.name }?.toSet().orEmpty()

    fun archivoPorNombre(nombre: String): File? = File(carpeta, nombre).takeIf { it.isFile }

    fun guardarPorNombre(nombre: String, png: ByteArray) {
        carpeta.mkdirs()
        val destino = File(carpeta, nombre)
        // Se escribe aparte y se cambia al final: si se corta, queda el logo anterior entero.
        val temporal = File(carpeta, "$nombre.tmp")
        temporal.writeBytes(png)
        if (!temporal.renameTo(destino)) {
            destino.delete()
            temporal.renameTo(destino)
        }
    }

    fun quitarPorNombre(nombre: String) {
        File(carpeta, nombre).delete()
    }

    companion object {
        /** "Empire Keeway" → "empirekeeway.png"; null si no queda nada. */
        fun nombreDe(marca: String): String? {
            val limpio = Normalizer.normalize(marca.trim().lowercase(), Normalizer.Form.NFD)
                .replace(Regex("[^a-z0-9]"), "")
                .take(60)
            return if (limpio.isEmpty()) null else "$limpio.png"
        }
    }
}
