package com.empenos.app.copia

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClienteCopiasTest {

    @Test
    fun `leerEstado entiende la respuesta del servidor`() {
        val texto = """{"bases":[{"nombre":"20261220-021405-ab12cd34ef56","tamano":120},{"nombre":"20261219-021400-ab12cd34ef56","tamano":100}],""" +
            """"archivos":["ab12.f1.jpg","ab12.firma-1.png"],"llaves":["ab12cd34ef56","0011223344ff"],"espacio":5400}"""
        assertEquals(
            EstadoServidor(listOf("20261220-021405-ab12cd34ef56", "20261219-021400-ab12cd34ef56"), setOf("ab12.f1.jpg", "ab12.firma-1.png"), setOf("ab12cd34ef56", "0011223344ff"), 5400),
            leerEstado(texto),
        )
    }

    @Test
    fun `leerEstado vacio`() {
        assertEquals(EstadoServidor(emptyList(), emptySet(), emptySet(), 0), leerEstado("""{"bases":[],"archivos":[],"llaves":[],"espacio":0}"""))
    }

    @Test
    fun `un 401 por la clave de la app no se toma como sesion vencida`() {
        assertTrue(errorDe(401, """{"error":"Esta app no está autorizada en el servidor"}""") is FalloServidor)
        assertTrue(errorDe(401, """{"error":"Vuelve a vincular Google"}""") is SesionVencida)
        assertTrue(errorDe(503, "") is FalloServidor)
        assertTrue(errorDe(502, "") is FalloServidor)
    }
}
