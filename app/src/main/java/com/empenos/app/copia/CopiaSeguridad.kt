package com.empenos.app.copia

import com.empenos.app.red.RespuestaSesion
import com.empenos.app.seguridad.Contrasena
import com.empenos.app.seguridad.Preferencias
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Base64
import kotlin.coroutines.cancellation.CancellationException

sealed interface ResultadoCopia {
    data class Hecha(val fecha: Long, val archivosNuevos: Int, val espacio: Long) : ResultadoCopia
    data object SinGoogle : ResultadoCopia
    data object SesionVencida : ResultadoCopia
    data object FaltaContrasena : ResultadoCopia
    /** En el servidor hay una copia hecha con otra llave (otro teléfono o antes de reinstalar): no se pisa sin preguntar. */
    data object HayOtraCopia : ResultadoCopia
    data object SinInternet : ResultadoCopia
    data class Error(val motivo: String) : ResultadoCopia
}

/** El id de la llave va al final del nombre de cada base: 20261220-021405-ab12cd34ef56. */
fun idDeBase(nombre: String): String = nombre.takeLast(12)

sealed interface ResultadoBajar {
    /** [llave] es la llave de la copia: el teléfono la sigue usando después de recuperar. */
    class Recuperada(val paquete: Paquete, val llave: ByteArray, val archivosFaltantes: Int) : ResultadoBajar
    data object ContrasenaErrada : ResultadoBajar
    data object NoHayCopia : ResultadoBajar
    data object SinGoogle : ResultadoBajar
    data object SinInternet : ResultadoBajar
    data class Error(val motivo: String) : ResultadoBajar
}

/**
 * La llave de la copia. Se crea una sola vez, al azar, y vive en el teléfono envuelta con el Keystore.
 * Para el servidor se envuelve con la contraseña: queda "pendiente" hasta que se sube.
 */
class LlavesCopia(
    private val guarda: GuardaSecreto,
    private val prefs: Preferencias,
    private val iteraciones: Int = Contrasena.ITERACIONES,
) {
    fun llave(): ByteArray {
        guarda.leer()?.let { return Base64.getDecoder().decode(it) }
        val nueva = CifradoCopia.nuevaLlave()
        guarda.guardar(Base64.getEncoder().encodeToString(nueva))
        // Una llave nueva todavía no está en el servidor: hace falta la contraseña para envolverla.
        prefs.ponerNumero(ACTIVA, null)
        prefs.ponerTexto(PENDIENTE, null)
        return nueva
    }

    /** Al crear la cuenta, al entrar con la contraseña o al cambiarla. */
    fun envolverCon(clave: CharArray) {
        val envuelta = CifradoCopia.envolver(llave(), clave, iteraciones)
        prefs.ponerTexto(PENDIENTE, envuelta.aTexto())
        prefs.ponerNumero(ACTIVA, 1)
    }

    fun activa(): Boolean = guarda.leer() != null && prefs.numero(ACTIVA) == 1L

    fun pendiente(): LlaveEnvuelta? = prefs.texto(PENDIENTE)?.let {
        try {
            LlaveEnvuelta.deTexto(it)
        } catch (e: CopiaDanada) {
            null
        }
    }

    fun subida() = prefs.ponerTexto(PENDIENTE, null)

    /** El servidor perdió la llave y no hay una pendiente: hay que volver a escribir la contraseña. */
    fun desactivar() = prefs.ponerNumero(ACTIVA, null)

    /** La última copia que subió este teléfono: si en el servidor aparece una más nueva, la subió otro. */
    fun ultimaBase(): String? = prefs.texto(ULTIMA_BASE)

    fun anotarBase(nombre: String) = prefs.ponerTexto(ULTIMA_BASE, nombre)

    /** Después de recuperar: se sigue con la llave de la copia, pero hay que envolverla con la contraseña de este teléfono. */
    fun usar(llave: ByteArray) {
        guarda.guardar(Base64.getEncoder().encodeToString(llave))
        prefs.ponerTexto(ULTIMA_BASE, null) // desde aquí las copias las hace este teléfono
        prefs.ponerNumero(ACTIVA, null)
        prefs.ponerTexto(PENDIENTE, null)
    }

    /** Va delante del nombre de cada foto en el servidor: si la llave cambia, las fotos se vuelven a subir. */
    fun id(): String = CifradoCopia.id(llave())

    private companion object {
        const val ACTIVA = "copiaLlaveActiva"
        const val PENDIENTE = "copiaLlavePendiente"
        const val ULTIMA_BASE = "copiaUltimaBase"
    }
}

/**
 * Hace la copia y la recupera. Todo se cifra aquí antes de salir del teléfono:
 * el servidor solo ve bytes al azar, nombres de fotos y fechas.
 */
class CopiaSeguridad(
    private val servidor: ServidorCopias,
    private val sesion: SesionCopia,
    private val llaves: LlavesCopia,
    private val armarPaquete: suspend () -> Paquete,
    private val leerArchivo: (String) -> ByteArray?,
    private val ahora: () -> Long = System::currentTimeMillis,
    private val zona: ZoneId = ZoneId.systemDefault(),
) {
    /** [reemplazar]: el dueño eligió empezar de cero aunque en el servidor haya una copia con otra llave. */
    suspend fun hacer(reemplazar: Boolean = false): ResultadoCopia {
        if (!sesion.hay()) return ResultadoCopia.SinGoogle
        if (!llaves.activa()) return ResultadoCopia.FaltaContrasena
        val token = when (val t = sesion.tokenAcceso()) {
            is RespuestaSesion.Lista -> t.acceso
            RespuestaSesion.Vencida -> return ResultadoCopia.SesionVencida
            RespuestaSesion.SinInternet -> return ResultadoCopia.SinInternet
            is RespuestaSesion.Error -> return ResultadoCopia.Error(t.motivo)
        }
        return try {
            val estado = servidor.estado(token)
            val llave = llaves.llave()
            val id = CifradoCopia.id(llave)
            val pendiente = llaves.pendiente()
            if (!reemplazar) {
                // Una llave que ninguna copia del servidor usa sería de otro teléfono o de antes de reinstalar.
                if (pendiente != null && estado.bases.isNotEmpty() && estado.bases.none { idDeBase(it) == id }) {
                    return ResultadoCopia.HayOtraCopia
                }
                // Otro teléfono con esta misma llave (el que recuperó la copia) ya subió una más nueva que la última de aquí.
                val mia = llaves.ultimaBase()
                val nueva = estado.bases.firstOrNull()
                if (mia != null && nueva != null && nueva > mia && nueva != mia) return ResultadoCopia.HayOtraCopia
            }
            if (pendiente != null) {
                servidor.subirLlave(token, pendiente.id, pendiente.aTexto())
                llaves.subida()
            } else if (id !in estado.llaves) {
                llaves.desactivar()
                return ResultadoCopia.FaltaContrasena
            }
            val paquete = armarPaquete()
            val usados = mutableListOf<String>()
            var nuevos = 0
            var subido = 0L
            for (nombre in paquete.archivos) {
                val enServidor = "$id.$nombre"
                if (enServidor !in estado.archivos) {
                    val datos = leerArchivo(nombre) ?: continue
                    val cifrado = CifradoCopia.cifrar(llave, datos)
                    servidor.subirArchivo(token, enServidor, cifrado)
                    nuevos++
                    subido += cifrado.size
                }
                usados += enServidor
            }
            val fecha = ahora()
            val nombreBase = FORMATO.format(Instant.ofEpochMilli(fecha).atZone(zona)) + "-" + id
            servidor.subirLista(token, nombreBase, usados)
            val base = CifradoCopia.cifrar(llave, PaqueteCopia.armar(paquete))
            servidor.subirBase(token, nombreBase, base)
            llaves.anotarBase(nombreBase)
            ResultadoCopia.Hecha(fecha, nuevos, estado.espacio + subido + base.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: SinConexion) {
            ResultadoCopia.SinInternet
        } catch (e: SesionVencida) {
            sesion.olvidar()
            ResultadoCopia.SesionVencida
        } catch (e: Exception) {
            ResultadoCopia.Error(e.message ?: "No se pudo hacer la copia")
        }
    }

    /** Lo que hay en el servidor, para ofrecer recuperar. null si no se puede saber. */
    suspend fun estado(): EstadoServidor? {
        val token = (sesion.tokenAcceso() as? RespuestaSesion.Lista)?.acceso ?: return null
        return try {
            servidor.estado(token)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Baja la copia más nueva que abra con [clave] y guarda sus fotos con [guardarArchivo]. No toca la base.
     * Cada base dice con qué llave se cifró; la contraseña abre la llave de la última vez que se envolvió.
     */
    suspend fun bajar(clave: CharArray, guardarArchivo: (String, ByteArray) -> Unit): ResultadoBajar {
        if (!sesion.hay()) return ResultadoBajar.SinGoogle
        val token = when (val t = sesion.tokenAcceso()) {
            is RespuestaSesion.Lista -> t.acceso
            RespuestaSesion.Vencida -> return ResultadoBajar.SinGoogle
            RespuestaSesion.SinInternet -> return ResultadoBajar.SinInternet
            is RespuestaSesion.Error -> return ResultadoBajar.Error(t.motivo)
        }
        return try {
            val estado = servidor.estado(token)
            if (estado.bases.isEmpty()) return ResultadoBajar.NoHayCopia
            val abiertas = HashMap<String, ByteArray?>()
            var contrasenaErrada = false
            var encontrada: Pair<Paquete, ByteArray>? = null
            for (nombre in estado.bases) {
                val id = idDeBase(nombre)
                val llave = abiertas.getOrPut(id) {
                    val envuelta = servidor.bajarLlave(token, id)?.let {
                        try {
                            LlaveEnvuelta.deTexto(it)
                        } catch (e: CopiaDanada) {
                            null
                        }
                    }
                    envuelta?.let { CifradoCopia.desenvolver(it, clave) ?: run { contrasenaErrada = true; null } }
                } ?: continue
                val datos = servidor.bajarBase(token, nombre) ?: continue
                val paquete = try {
                    PaqueteCopia.abrir(CifradoCopia.descifrar(llave, datos))
                } catch (e: CopiaDanada) {
                    continue // dañada: se prueba con la siguiente
                }
                encontrada = paquete to llave
                break
            }
            val (paquete, llave) = encontrada
                ?: return if (contrasenaErrada) ResultadoBajar.ContrasenaErrada else ResultadoBajar.Error("La copia está dañada y no se puede abrir")
            val id = CifradoCopia.id(llave)
            var faltan = 0
            for (nombre in paquete.archivos) {
                val datos = servidor.bajarArchivo(token, "$id.$nombre")
                val claro = datos?.let {
                    try {
                        CifradoCopia.descifrar(llave, it)
                    } catch (e: CopiaDanada) {
                        null
                    }
                }
                if (claro == null) faltan++ else guardarArchivo(nombre, claro)
            }
            ResultadoBajar.Recuperada(paquete, llave, faltan)
        } catch (e: CancellationException) {
            throw e
        } catch (e: SinConexion) {
            ResultadoBajar.SinInternet
        } catch (e: SesionVencida) {
            sesion.olvidar()
            ResultadoBajar.SinGoogle
        } catch (e: CopiaDanada) {
            ResultadoBajar.Error(e.message ?: "La copia está dañada")
        } catch (e: Exception) {
            ResultadoBajar.Error(e.message ?: "No se pudo recuperar la copia")
        }
    }


    private companion object {
        val FORMATO: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
    }
}
