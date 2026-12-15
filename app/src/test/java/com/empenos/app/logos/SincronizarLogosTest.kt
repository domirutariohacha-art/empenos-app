package com.empenos.app.logos

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SincronizarLogosTest {
    @get:Rule val carpeta = TemporaryFolder()

    @Test
    fun `plan baja lo nuevo, sube lo pendiente y borra lo que quitaron en otro telefono`() {
        val plan = planLogos(
            locales = setOf("tecno.png", "blu.png", "viejo.png", "propio.png"),
            registro = mapOf("tecno.png" to "v1", "viejo.png" to "v1", "blu.png" to "v1"),
            remotos = mapOf("tecno.png" to "v2", "blu.png" to "v1", "nuevo.png" to "v1", "quitado.png" to "v1"),
            porSubir = emptySet(),
            porBorrar = setOf("quitado.png"),
        )
        assertEquals(setOf("tecno.png", "nuevo.png"), plan.bajar.toSet())
        assertEquals(setOf("propio.png"), plan.subir.toSet()) // estaba solo en este teléfono, de antes de compartir
        assertEquals(setOf("viejo.png"), plan.borrarLocal.toSet())
        assertEquals(setOf("quitado.png"), plan.borrarRemoto.toSet())
    }

    @Test
    fun `un logo cambiado aqui sin internet se sube y no se pisa con el de la nube`() {
        val plan = planLogos(
            locales = setOf("blu.png"),
            registro = mapOf("blu.png" to "v1"),
            remotos = mapOf("blu.png" to "v1"),
            porSubir = setOf("blu.png"),
            porBorrar = emptySet(),
        )
        assertEquals(listOf("blu.png"), plan.subir)
        assertTrue(plan.bajar.isEmpty())
        assertTrue(plan.borrarLocal.isEmpty())
    }

    private class NubeFalsa : RemotoLogos {
        val archivos = HashMap<String, ByteArray>()
        val versiones = HashMap<String, String>()
        var cambios = 0
        var sinInternet = false
        override fun listar(): List<LogoRemoto>? =
            if (sinInternet) null else archivos.keys.map { LogoRemoto(it, versiones.getValue(it), "nube://$it") }
        override fun bajar(url: String): ByteArray? = if (sinInternet) null else archivos[url.removePrefix("nube://")]
        override fun subir(nombre: String, png: ByteArray): Boolean {
            if (sinInternet) return false
            archivos[nombre] = png; versiones[nombre] = "v${++cambios}"; return true
        }
        override fun borrar(nombre: String): Boolean {
            if (sinInternet) return false
            archivos.remove(nombre); versiones.remove(nombre); return true
        }
    }

    private fun telefono(nube: NubeFalsa, nombre: String): Pair<AlmacenLogos, SincronizadorLogos> {
        val logos = AlmacenLogos(carpeta.newFolder(nombre))
        val registro = RegistroLogos(carpeta.root.resolve("$nombre.properties"))
        return logos to SincronizadorLogos(logos, registro, nube)
    }

    @Test
    fun `un logo puesto en un telefono le llega al otro, y al quitarlo se quita en los dos`() = runBlocking {
        val nube = NubeFalsa()
        val (logosA, a) = telefono(nube, "a")
        val (logosB, b) = telefono(nube, "b")

        logosA.guardar("Blu", byteArrayOf(1, 2))
        a.marcarGuardado("Blu")
        assertTrue(a.sincronizar())
        assertTrue(b.sincronizar())
        assertEquals(listOf<Byte>(1, 2), logosB.archivo("Blu")!!.readBytes().toList())

        logosB.quitar("Blu")
        b.marcarQuitado("Blu")
        b.sincronizar()
        a.sincronizar()
        assertFalse(logosA.tiene("Blu"))
        assertTrue(nube.archivos.isEmpty())
    }

    @Test
    fun `sin internet guarda el pendiente y lo sube cuando vuelve`() = runBlocking {
        val nube = NubeFalsa().apply { sinInternet = true }
        val (logosA, a) = telefono(nube, "a")
        logosA.guardar("Blu", byteArrayOf(7))
        a.marcarGuardado("Blu")
        assertFalse(a.sincronizar())
        assertTrue(nube.archivos.isEmpty())
        assertTrue(logosA.tiene("Blu")) // sin internet no se borra nada de aquí

        nube.sinInternet = false
        a.sincronizar()
        assertEquals(listOf<Byte>(7), nube.archivos["blu.png"]!!.toList())
        // Lo que subió este mismo teléfono no se vuelve a bajar ni se borra.
        a.sincronizar()
        assertTrue(logosA.tiene("Blu"))
    }

    @Test
    fun `el pendiente sobrevive si la app se cierra`() = runBlocking {
        val nube = NubeFalsa().apply { sinInternet = true }
        val logos = AlmacenLogos(carpeta.newFolder("c"))
        val archivo = carpeta.root.resolve("c.properties")
        logos.guardar("Blu", byteArrayOf(3))
        SincronizadorLogos(logos, RegistroLogos(archivo), nube).marcarGuardado("Blu")

        nube.sinInternet = false
        SincronizadorLogos(logos, RegistroLogos(archivo), nube).sincronizar()
        assertEquals(listOf<Byte>(3), nube.archivos["blu.png"]!!.toList())
    }
}
