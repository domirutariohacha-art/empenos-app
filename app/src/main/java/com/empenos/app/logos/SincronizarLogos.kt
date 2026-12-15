package com.empenos.app.logos

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.Properties

/** Un logo guardado en la nube: el nombre del archivo, algo que cambia al cambiarlo, y de dónde bajarlo. */
data class LogoRemoto(val nombre: String, val version: String, val url: String)

/** La nube de logos (el servidor). Null o false cuando no hay internet o el servidor falla. */
interface RemotoLogos {
    fun listar(): List<LogoRemoto>?
    fun bajar(url: String): ByteArray?
    fun subir(nombre: String, png: ByteArray): Boolean
    fun borrar(nombre: String): Boolean
}

data class PlanLogos(
    val bajar: List<String>,
    val subir: List<String>,
    val borrarLocal: List<String>,
    val borrarRemoto: List<String>,
)

/**
 * Qué hacer para que este teléfono y la nube queden iguales.
 * - registro: la versión de cada logo la última vez que este teléfono y la nube coincidieron.
 * - porSubir / porBorrar: cambios hechos aquí que todavía no llegan a la nube (por ejemplo, sin internet).
 * Un logo que estaba sincronizado y ya no está en la nube lo quitaron en otro teléfono: se quita aquí.
 * Uno que solo está aquí y nunca se sincronizó es de antes de compartir: se sube.
 */
fun planLogos(
    locales: Set<String>,
    registro: Map<String, String>,
    remotos: Map<String, String>,
    porSubir: Set<String>,
    porBorrar: Set<String>,
): PlanLogos {
    val subir = locales.filter { it in porSubir || (it !in registro && it !in remotos) }.sorted()
    val bajar = remotos.filter { (nombre, version) ->
        nombre !in porBorrar && nombre !in subir && (nombre !in locales || registro[nombre] != version)
    }.keys.sorted()
    val borrarLocal = locales.filter { it !in remotos && it in registro && it !in porSubir }.sorted()
    val borrarRemoto = porBorrar.filter { it in remotos }.sorted()
    return PlanLogos(bajar, subir, borrarLocal, borrarRemoto)
}

/** Lo que este teléfono sabe de la nube, guardado en un archivo para que sobreviva si se cierra la app. */
class RegistroLogos(private val archivo: File) {
    val versiones = HashMap<String, String>()
    val porSubir = HashSet<String>()
    val porBorrar = HashSet<String>()

    init {
        if (archivo.isFile) {
            val datos = Properties().apply { archivo.inputStream().use { load(it) } }
            datos.stringPropertyNames().forEach { clave ->
                val valor = datos.getProperty(clave)
                when {
                    clave.startsWith("version.") -> versiones[clave.removePrefix("version.")] = valor
                    clave.startsWith("subir.") -> porSubir += clave.removePrefix("subir.")
                    clave.startsWith("borrar.") -> porBorrar += clave.removePrefix("borrar.")
                }
            }
        }
    }

    fun guardar() {
        val datos = Properties()
        versiones.forEach { (n, v) -> datos.setProperty("version.$n", v) }
        porSubir.forEach { datos.setProperty("subir.$it", "1") }
        porBorrar.forEach { datos.setProperty("borrar.$it", "1") }
        archivo.parentFile?.mkdirs()
        val temporal = File(archivo.path + ".tmp")
        temporal.outputStream().use { datos.store(it, null) }
        if (!temporal.renameTo(archivo)) {
            archivo.delete()
            temporal.renameTo(archivo)
        }
    }
}

/** Deja iguales los logos de este teléfono y los de la nube. */
class SincronizadorLogos(
    private val logos: AlmacenLogos,
    private val registro: RegistroLogos,
    private val remoto: RemotoLogos,
) {
    private val candado = Mutex()

    fun marcarGuardado(marca: String) = cambiar(marca) { registro.porSubir += it; registro.porBorrar -= it }

    fun marcarQuitado(marca: String) = cambiar(marca) { registro.porBorrar += it; registro.porSubir -= it }

    private fun cambiar(marca: String, accion: (String) -> Unit) {
        val nombre = AlmacenLogos.nombreDe(marca) ?: return
        synchronized(registro) {
            accion(nombre)
            registro.guardar()
        }
    }

    /** True si se pudo hablar con la nube. Sin internet no cambia nada de lo que hay aquí. */
    suspend fun sincronizar(): Boolean = candado.withLock {
        try {
            var remotos = remoto.listar()?.associateBy { it.nombre } ?: return@withLock false
            val primero = planLogos(logos.nombres(), registro.versiones, remotos.mapValues { it.value.version }, registro.porSubir, registro.porBorrar)

            var huboCambios = false
            primero.borrarRemoto.forEach { nombre ->
                if (remoto.borrar(nombre)) {
                    registro.porBorrar -= nombre
                    registro.versiones -= nombre
                    huboCambios = true
                }
            }
            // Si nadie más lo tenía, el borrado pendiente ya está cumplido.
            registro.porBorrar.filter { it !in remotos }.forEach {
                registro.porBorrar -= it
                registro.versiones -= it
            }
            val subidos = primero.subir.filter { nombre ->
                val png = logos.archivoPorNombre(nombre)?.readBytes() ?: return@filter false
                remoto.subir(nombre, png).also { if (it) registro.porSubir -= nombre }
            }
            if (subidos.isNotEmpty()) huboCambios = true
            if (huboCambios) remotos = remoto.listar()?.associateBy { it.nombre } ?: return@withLock false
            // Lo que este teléfono acaba de subir ya es igual a lo de la nube: no se vuelve a bajar.
            subidos.forEach { nombre -> remotos[nombre]?.let { registro.versiones[nombre] = it.version } }

            val segundo = planLogos(logos.nombres(), registro.versiones, remotos.mapValues { it.value.version }, registro.porSubir, registro.porBorrar)
            segundo.bajar.forEach { nombre ->
                val logo = remotos.getValue(nombre)
                val png = remoto.bajar(logo.url) ?: return@forEach
                logos.guardarPorNombre(nombre, png)
                registro.versiones[nombre] = logo.version
            }
            segundo.borrarLocal.forEach { nombre ->
                logos.quitarPorNombre(nombre)
                registro.versiones -= nombre
            }
            true
        } finally {
            synchronized(registro) { registro.guardar() }
        }
    }
}
