package com.empenos.app.copia

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.empenos.app.data.db.VERSION_BASE
import com.empenos.app.seguridad.AlmacenPatron
import java.io.File

/** Los ajustes que viajan en la copia: el archivo de preferencias "ajustes" (tasa, días de espera…). */
const val PREFS_AJUSTES = "ajustes"
private const val NOMBRE_BASE = "empenos.db"

/** Las preferencias de [PREFS_AJUSTES] como texto: "n:20" (número), "t:…" (texto), "b:true" (sí o no). */
fun exportarAjustes(contexto: Context): Map<String, String> =
    contexto.getSharedPreferences(PREFS_AJUSTES, Context.MODE_PRIVATE).all.mapNotNull { (clave, valor) ->
        when (valor) {
            is Long -> clave to "n:$valor"
            is Int -> clave to "i:$valor"
            is String -> clave to "t:$valor"
            is Boolean -> clave to "b:$valor"
            else -> null
        }
    }.toMap()

private fun importarAjustes(contexto: Context, ajustes: Map<String, String>) {
    val editor = contexto.getSharedPreferences(PREFS_AJUSTES, Context.MODE_PRIVATE).edit().clear()
    ajustes.forEach { (clave, valor) ->
        val dato = valor.drop(2)
        when (valor.take(2)) {
            "n:" -> dato.toLongOrNull()?.let { editor.putLong(clave, it) }
            "i:" -> dato.toIntOrNull()?.let { editor.putInt(clave, it) }
            "t:" -> editor.putString(clave, dato)
            "b:" -> editor.putBoolean(clave, dato == "true")
        }
    }
    editor.commit()
}

/** Cuántos empeños (sin los anulados) y préstamos tiene una base. (0, 0) si no existe. */
fun contarDatos(archivo: File): Pair<Int, Int> {
    if (!archivo.exists()) return 0 to 0
    return SQLiteDatabase.openDatabase(archivo.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
        fun contar(sql: String) = try {
            db.rawQuery(sql, null).use { if (it.moveToFirst()) it.getInt(0) else 0 }
        } catch (e: Exception) {
            0 // una base vieja sin esa tabla
        }
        contar("SELECT COUNT(*) FROM empenos WHERE estado != 'ANULADO'") to
            contar("SELECT COUNT(*) FROM prestamos WHERE estado != 'ANULADO'")
    }
}

/** Si la base tiene algo que se perdería al recuperar: clientes, empeños (también anulados) o préstamos. */
fun tieneDatos(archivo: File): Boolean {
    if (!archivo.exists()) return false
    return SQLiteDatabase.openDatabase(archivo.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
        listOf("clientes", "empenos", "prestamos").any { tabla ->
            try {
                db.rawQuery("SELECT 1 FROM $tabla LIMIT 1", null).use { it.moveToFirst() }
            } catch (e: Exception) {
                false
            }
        }
    }
}

/**
 * Pone la copia en lugar de la base del teléfono. Las fotos ya se bajaron.
 * Las claves de los teléfonos se vuelven a cifrar con el Keystore de este teléfono ([almacen]).
 * Antes de tocar nada revisa que la copia se pueda abrir con esta versión de la app.
 */
suspend fun aplicarPaquete(
    contexto: Context,
    p: Paquete,
    almacen: AlmacenPatron,
    cerrarBase: () -> Unit,
    reiniciar: () -> Unit,
) {
    val temporal = File(contexto.cacheDir, "recuperada.db")
    temporal.delete()
    temporal.writeBytes(p.base)
    try {
        val version = try {
            SQLiteDatabase.openDatabase(temporal.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.beginTransaction()
                try {
                    for (c in p.claves) {
                        val cifrada = almacen.cifrarTexto(c.texto)
                        db.update(
                            "articulos",
                            ContentValues().apply { put("patronCifrado", cifrada.datos); put("patronIv", cifrada.iv) },
                            "id = ?",
                            arrayOf(c.articuloId.toString()),
                        )
                    }
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
                db.version
            }
        } catch (e: Exception) {
            throw CopiaDanada("La base de la copia no se puede abrir")
        }
        if (version > VERSION_BASE) throw CopiaDanada("Esta copia es de una versión más nueva de la app. Actualiza la app y vuelve a intentar.")
        if (version < 1) throw CopiaDanada("La base de la copia está vacía")

        cerrarBase()
        val destino = contexto.getDatabasePath(NOMBRE_BASE)
        destino.parentFile?.mkdirs()
        File(destino.path + "-wal").delete()
        File(destino.path + "-shm").delete()
        File(destino.path + "-journal").delete()
        if (!temporal.renameTo(destino)) {
            temporal.copyTo(destino, overwrite = true)
        }
        importarAjustes(contexto, p.ajustes)
    } finally {
        temporal.delete()
        File(temporal.path + "-journal").delete()
    }
    reiniciar()
}
