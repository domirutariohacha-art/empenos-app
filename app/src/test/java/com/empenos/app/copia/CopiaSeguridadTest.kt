package com.empenos.app.copia

import com.empenos.app.red.RespuestaSesion
import com.empenos.app.seguridad.PrefsMemoria
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** El servidor en memoria: guarda lo que le suben, como el de verdad pero sin podar. */
class ServidorFalso : ServidorCopias {
    val archivos = LinkedHashMap<String, ByteArray>()
    val bases = LinkedHashMap<String, ByteArray>()
    val listas = HashMap<String, List<String>>()
    val llaves = LinkedHashMap<String, String>()
    var sinInternet = false
    var vencida = false
    val tokens = mutableListOf<String>()

    private fun revisar(token: String) {
        tokens += token
        if (sinInternet) throw SinConexion()
        if (vencida) throw SesionVencida()
    }

    /** Todo lo que el servidor recibió, para buscar textos en claro. */
    fun todo(): List<ByteArray> = archivos.values + bases.values + llaves.values.map { it.toByteArray() }

    override suspend fun estado(token: String): EstadoServidor {
        revisar(token)
        return EstadoServidor(bases.keys.sortedDescending(), archivos.keys.toSet(), llaves.keys.toSet(), todo().sumOf { it.size.toLong() })
    }
    override suspend fun subirLlave(token: String, id: String, texto: String) { revisar(token); llaves[id] = texto }
    override suspend fun bajarLlave(token: String, id: String): String? { revisar(token); return llaves[id] }
    override suspend fun subirArchivo(token: String, nombre: String, datos: ByteArray) { revisar(token); archivos[nombre] = datos }
    override suspend fun bajarArchivo(token: String, nombre: String): ByteArray? { revisar(token); return archivos[nombre] }
    override suspend fun subirLista(token: String, base: String, nombres: List<String>) { revisar(token); listas[base] = nombres }
    override suspend fun subirBase(token: String, nombre: String, datos: ByteArray) { revisar(token); bases[nombre] = datos }
    override suspend fun bajarBase(token: String, nombre: String): ByteArray? { revisar(token); return bases[nombre] }
}

class CopiaSeguridadTest {

    private val zona = ZoneId.of("America/Bogota")
    private var ahora = LocalDateTime.of(2026, 12, 20, 2, 14, 5).atZone(zona).toInstant().toEpochMilli()
    private val servidor = ServidorFalso()
    private var sesionResp: RespuestaSesion = RespuestaSesion.Lista("acceso-1", "r-2")
    private val sesion = SesionCopia(GuardaMemoria("r-1")) { sesionResp }
    private val llaves = LlavesCopia(GuardaMemoria(), PrefsMemoria(), iteraciones = 1000)
    private val fotos = mutableMapOf("f1.jpg" to "foto uno".toByteArray(), "firma-1.png" to "firma".toByteArray())
    private var paquete = Paquete(
        base = "base con Juan Pérez".toByteArray(),
        claves = listOf(ClaveExportada(1, "1234")),
        ajustes = mapOf("tasa" to "20"),
        archivos = listOf("f1.jpg", "firma-1.png"),
    )

    private fun copia() = CopiaSeguridad(servidor, sesion, llaves, { paquete }, { fotos[it] }, { ahora }, zona)

    private fun activar(clave: String = "secreta1") = llaves.envolverCon(clave.toCharArray())

    @Test
    fun `sin google no sube nada`() = runBlocking {
        val sinSesion = SesionCopia(GuardaMemoria()) { sesionResp }
        activar()
        val r = CopiaSeguridad(servidor, sinSesion, llaves, { paquete }, { fotos[it] }, { ahora }, zona).hacer()
        assertEquals(ResultadoCopia.SinGoogle, r)
        assertTrue(servidor.tokens.isEmpty())
    }

    @Test
    fun `sin contrasena pide la contrasena`() = runBlocking {
        assertEquals(ResultadoCopia.FaltaContrasena, copia().hacer())
        assertTrue(servidor.tokens.isEmpty())
    }

    @Test
    fun `la primera copia sube llave, archivos, lista y base`() = runBlocking {
        activar()
        val r = copia().hacer()
        assertTrue(r is ResultadoCopia.Hecha)
        assertEquals(2, (r as ResultadoCopia.Hecha).archivosNuevos)
        assertEquals(ahora, r.fecha)
        val id = llaves.id()
        assertEquals(setOf(id), servidor.llaves.keys)
        assertEquals(listOf("20261220-021405-$id"), servidor.bases.keys.toList())
        assertEquals(2, servidor.archivos.size)
        assertEquals(servidor.archivos.keys.toList().sorted(), servidor.listas["20261220-021405-$id"]!!.sorted())
        assertEquals(listOf("acceso-1"), servidor.tokens.distinct())
        assertTrue(llaves.pendiente() == null)
    }

    @Test
    fun `la segunda copia no vuelve a subir los archivos`() = runBlocking {
        activar()
        copia().hacer()
        val primeros = servidor.archivos.toMap()
        ahora += 86_400_000
        val r = copia().hacer() as ResultadoCopia.Hecha
        assertEquals(0, r.archivosNuevos)
        assertEquals(2, servidor.bases.size)
        primeros.forEach { (n, b) -> assertTrue(servidor.archivos[n].contentEquals(b)) }
    }

    @Test
    fun `el servidor solo recibe bytes cifrados`() = runBlocking {
        activar()
        copia().hacer()
        val enClaro = listOf("Juan Pérez", "1234", "foto uno", "firma", "secreta1").map { it.toByteArray() }
        servidor.todo().forEach { subido ->
            enClaro.forEach { texto -> assertFalse("se vio ${String(texto)}", contiene(subido, texto)) }
        }
    }

    @Test
    fun `recuperar con la contrasena devuelve el paquete y los archivos`() = runBlocking {
        activar()
        copia().hacer()
        val nuevo = LlavesCopia(GuardaMemoria(), PrefsMemoria(), iteraciones = 1000)
        val guardados = mutableMapOf<String, ByteArray>()
        val r = CopiaSeguridad(servidor, sesion, nuevo, { error("no se arma") }, { null }, { ahora }, zona)
            .bajar("secreta1".toCharArray()) { n, b -> guardados[n] = b }
        assertTrue(r is ResultadoBajar.Recuperada)
        r as ResultadoBajar.Recuperada
        assertArrayEquals(paquete.base, r.paquete.base)
        assertEquals(paquete.claves, r.paquete.claves)
        assertArrayEquals(llaves.llave(), r.llave)
        assertEquals(0, r.archivosFaltantes)
        assertArrayEquals("foto uno".toByteArray(), guardados["f1.jpg"])
        assertArrayEquals("firma".toByteArray(), guardados["firma-1.png"])
    }

    @Test
    fun `con otra contrasena es ContrasenaErrada y no guarda archivos`() = runBlocking {
        activar()
        copia().hacer()
        val guardados = mutableMapOf<String, ByteArray>()
        val r = copia().bajar("otra1234".toCharArray()) { n, b -> guardados[n] = b }
        assertEquals(ResultadoBajar.ContrasenaErrada, r)
        assertTrue(guardados.isEmpty())
    }

    @Test
    fun `sin copias es NoHayCopia`() = runBlocking {
        assertEquals(ResultadoBajar.NoHayCopia, copia().bajar("secreta1".toCharArray()) { _, _ -> })
    }

    @Test
    fun `cambiar la contrasena deja la llave pendiente y la copia vieja se abre con la nueva`() = runBlocking {
        activar("secreta1")
        copia().hacer()
        val vieja = servidor.bases.keys.first()
        activar("nueva123")
        assertTrue(llaves.pendiente() != null)
        ahora += 60_000
        copia().hacer()
        assertTrue(servidor.bases.containsKey(vieja))
        servidor.bases.keys.filter { it != vieja }.forEach { servidor.bases.remove(it) }
        assertTrue(copia().bajar("nueva123".toCharArray()) { _, _ -> } is ResultadoBajar.Recuperada)
        assertEquals(ResultadoBajar.ContrasenaErrada, copia().bajar("secreta1".toCharArray()) { _, _ -> })
    }

    @Test
    fun `si se pierde la llave del telefono vuelve a pedir la contrasena y sube los archivos con la nueva`() = runBlocking {
        activar()
        copia().hacer()
        val sinLlave = LlavesCopia(GuardaMemoria(), PrefsMemoria(), iteraciones = 1000)
        val otra = CopiaSeguridad(servidor, sesion, sinLlave, { paquete }, { fotos[it] }, { ahora + 60_000 }, zona)
        assertEquals(ResultadoCopia.FaltaContrasena, otra.hacer())
        sinLlave.envolverCon("secreta1".toCharArray())
        assertEquals(ResultadoCopia.HayOtraCopia, otra.hacer())
        assertEquals(2, (otra.hacer(reemplazar = true) as ResultadoCopia.Hecha).archivosNuevos)
        val guardados = mutableMapOf<String, ByteArray>()
        val r = otra.bajar("secreta1".toCharArray()) { n, b -> guardados[n] = b }
        assertTrue(r is ResultadoBajar.Recuperada)
        assertArrayEquals("foto uno".toByteArray(), guardados["f1.jpg"])
    }

    @Test
    fun `un archivo que ya no esta en el telefono se salta`() = runBlocking {
        activar()
        fotos.remove("f1.jpg")
        val r = copia().hacer() as ResultadoCopia.Hecha
        assertEquals(1, r.archivosNuevos)
        assertEquals(1, servidor.listas.values.first().size)
    }

    @Test
    fun `sin internet devuelve SinInternet`() = runBlocking {
        activar()
        servidor.sinInternet = true
        assertEquals(ResultadoCopia.SinInternet, copia().hacer())
        sesionResp = RespuestaSesion.SinInternet
        assertEquals(ResultadoCopia.SinInternet, copia().hacer())
    }

    @Test
    fun `sesion vencida se olvida y lo dice`() = runBlocking {
        activar()
        servidor.vencida = true
        assertEquals(ResultadoCopia.SesionVencida, copia().hacer())
        assertFalse(sesion.hay())
    }

    @Test
    fun `una llave nueva no pisa la copia de otro telefono`() = runBlocking {
        activar()
        copia().hacer()
        val llaveVieja = servidor.llaves.toMap()
        val telefonoNuevo = LlavesCopia(GuardaMemoria(), PrefsMemoria(), iteraciones = 1000)
        telefonoNuevo.envolverCon("otra1234".toCharArray())
        val otra = CopiaSeguridad(servidor, sesion, telefonoNuevo, { paquete }, { fotos[it] }, { ahora + 60_000 }, zona)
        assertEquals(ResultadoCopia.HayOtraCopia, otra.hacer())
        assertEquals(llaveVieja, servidor.llaves.toMap())
        assertEquals(1, servidor.bases.size)
        assertTrue(otra.hacer(reemplazar = true) is ResultadoCopia.Hecha)
        // Empezar de cero no borra la llave vieja: sus copias se pueden abrir hasta que se poden.
        assertEquals(2, servidor.llaves.size)
        llaveVieja.forEach { (id, texto) -> assertEquals(texto, servidor.llaves[id]) }
    }

    @Test
    fun `despues de recuperar la misma llave sigue subiendo copias`() = runBlocking {
        activar()
        copia().hacer()
        val nuevo = LlavesCopia(GuardaMemoria(), PrefsMemoria(), iteraciones = 1000)
        val r = CopiaSeguridad(servidor, sesion, nuevo, { paquete }, { fotos[it] }, { ahora }, zona)
            .bajar("secreta1".toCharArray()) { _, _ -> } as ResultadoBajar.Recuperada
        nuevo.usar(r.llave)
        assertEquals(ResultadoCopia.FaltaContrasena, CopiaSeguridad(servidor, sesion, nuevo, { paquete }, { fotos[it] }, { ahora + 60_000 }, zona).hacer())
        nuevo.envolverCon("clave-del-nuevo".toCharArray())
        val hecha = CopiaSeguridad(servidor, sesion, nuevo, { paquete }, { fotos[it] }, { ahora + 60_000 }, zona).hacer()
        assertEquals(0, (hecha as ResultadoCopia.Hecha).archivosNuevos)
    }

    @Test
    fun `un telefono viejo con la misma llave se detiene si otro ya subio una copia mas nueva`() = runBlocking {
        activar()
        copia().hacer()
        val b = LlavesCopia(GuardaMemoria(), PrefsMemoria(), iteraciones = 1000)
        val recuperada = CopiaSeguridad(servidor, sesion, b, { paquete }, { fotos[it] }, { ahora }, zona)
            .bajar("secreta1".toCharArray()) { _, _ -> } as ResultadoBajar.Recuperada
        b.usar(recuperada.llave)
        b.envolverCon("secreta1".toCharArray())
        val telefonoB = CopiaSeguridad(servidor, sesion, b, { paquete }, { fotos[it] }, { ahora + 3_600_000 }, zona)
        assertTrue(telefonoB.hacer() is ResultadoCopia.Hecha)
        val telefonoA = CopiaSeguridad(servidor, sesion, llaves, { paquete }, { fotos[it] }, { ahora + 86_400_000 }, zona)
        val antes = servidor.bases.size
        assertEquals(ResultadoCopia.HayOtraCopia, telefonoA.hacer())
        assertEquals(antes, servidor.bases.size)
        val telefonoBManana = CopiaSeguridad(servidor, sesion, b, { paquete }, { fotos[it] }, { ahora + 90_000_000 }, zona)
        assertTrue(telefonoBManana.hacer() is ResultadoCopia.Hecha)
    }

    @Test
    fun `si el servidor perdio la llave de este telefono pide la contrasena otra vez`() = runBlocking {
        activar()
        copia().hacer()
        servidor.llaves.clear()
        ahora += 60_000
        assertEquals(ResultadoCopia.FaltaContrasena, copia().hacer())
        assertFalse(llaves.activa())
    }

    private fun contiene(datos: ByteArray, buscado: ByteArray): Boolean =
        (0..datos.size - buscado.size).any { i -> buscado.indices.all { datos[i + it] == buscado[it] } }
}
