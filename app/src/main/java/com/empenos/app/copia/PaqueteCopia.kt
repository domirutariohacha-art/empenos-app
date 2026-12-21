package com.empenos.app.copia

import android.database.sqlite.SQLiteDatabase
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import com.empenos.app.data.db.EmpenosDatabase
import com.empenos.app.seguridad.AlmacenPatron
import com.empenos.app.seguridad.PatronCifrado
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.Properties
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** La clave de un teléfono empeñado, ya descifrada. Viaja solo dentro de la copia cifrada. */
data class ClaveExportada(val articuloId: Long, val texto: String)

/** Todo lo que lleva una copia, menos las fotos (que van aparte, una por una). */
class Paquete(
    val base: ByteArray,
    val claves: List<ClaveExportada>,
    val ajustes: Map<String, String>,
    /** Los nombres de las fotos y firmas que usa esta base. */
    val archivos: List<String>,
)

/** Arma y abre el zip de la copia: base.db, claves, ajustes y archivos. */
object PaqueteCopia {
    private const val BASE = "base.db"
    private const val CLAVES = "claves.properties"
    private const val AJUSTES = "ajustes.properties"
    private const val ARCHIVOS = "archivos.txt"

    fun armar(p: Paquete): ByteArray {
        val salida = ByteArrayOutputStream()
        ZipOutputStream(salida).use { zip ->
            fun poner(nombre: String, datos: ByteArray) {
                zip.putNextEntry(ZipEntry(nombre))
                zip.write(datos)
                zip.closeEntry()
            }
            poner(BASE, p.base)
            poner(CLAVES, propiedades(p.claves.associate { it.articuloId.toString() to it.texto }))
            poner(AJUSTES, propiedades(p.ajustes))
            poner(ARCHIVOS, p.archivos.joinToString("\n").toByteArray())
        }
        return salida.toByteArray()
    }

    fun abrir(bytes: ByteArray): Paquete {
        val partes = HashMap<String, ByteArray>()
        try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                while (true) {
                    val entrada = zip.nextEntry ?: break
                    partes[entrada.name] = zip.readBytes()
                }
            }
        } catch (e: IOException) {
            throw CopiaDanada("La copia no se puede abrir")
        }
        val base = partes[BASE] ?: throw CopiaDanada("A la copia le falta la base de datos")
        val claves = leerPropiedades(partes[CLAVES]).mapNotNull { (id, texto) -> id.toLongOrNull()?.let { ClaveExportada(it, texto) } }
        return Paquete(
            base = base,
            claves = claves.sortedBy { it.articuloId },
            ajustes = leerPropiedades(partes[AJUSTES]),
            archivos = partes[ARCHIVOS]?.let { String(it) }?.split("\n")?.filter { it.isNotBlank() }.orEmpty(),
        )
    }

    private fun propiedades(mapa: Map<String, String>): ByteArray {
        val p = Properties()
        mapa.forEach { (k, v) -> p.setProperty(k, v) }
        return ByteArrayOutputStream().also { p.store(it, null) }.toByteArray()
    }

    private fun leerPropiedades(datos: ByteArray?): Map<String, String> {
        if (datos == null) return emptyMap()
        val p = Properties()
        p.load(ByteArrayInputStream(datos))
        return p.stringPropertyNames().associateWith { p.getProperty(it) }
    }
}

/** Una copia completa y consistente de la base en [destino] (VACUUM INTO), sin cerrar la app. */
suspend fun fotoDeLaBase(db: EmpenosDatabase, destino: File) {
    destino.delete()
    val ruta = destino.absolutePath.replace("'", "''")
    db.useWriterConnection { it.executeSQL("VACUUM INTO '$ruta'") }
}

/** Las claves de los teléfonos de [base], descifradas con el Keystore de este teléfono. Las que no abren se saltan. */
fun clavesDe(base: File, almacen: AlmacenPatron): List<ClaveExportada> =
    SQLiteDatabase.openDatabase(base.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
        db.rawQuery("SELECT id, patronCifrado, patronIv FROM articulos WHERE patronCifrado IS NOT NULL AND patronIv IS NOT NULL ORDER BY id", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val texto = try {
                        almacen.descifrar(PatronCifrado(c.getBlob(1), c.getBlob(2)))
                    } catch (e: Exception) {
                        null
                    }
                    if (texto != null) add(ClaveExportada(c.getLong(0), texto))
                }
            }
        }
    }

/** Las fotos y firmas que usa la base hoy, sin repetir y en orden. */
fun archivosEnUso(db: EmpenosDatabase): List<String> =
    (db.fotoDao().archivos() + db.prestamoDao().archivos()).distinct().sorted()
