package com.empenos.app.red

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SupabaseAuthTest {

    @Test
    fun `el cuerpo lleva provider google, el token y el nonce`() {
        val cuerpo = cuerpoIdToken("abc", "n1")
        assertTrue(cuerpo.contains("\"provider\":\"google\""))
        assertTrue(cuerpo.contains("\"id_token\":\"abc\""))
        assertTrue(cuerpo.contains("\"nonce\":\"n1\""))
    }

    @Test
    fun `las comillas y barras del token van escapadas`() {
        val cuerpo = cuerpoIdToken("a\"b\\c", "n")
        assertTrue(cuerpo.contains("\"id_token\":\"a\\\"b\\\\c\""))
    }

    @Test
    fun `200 con usuario da Verificada`() {
        val respuesta = leerRespuesta(
            200,
            """{"access_token":"x","user":{"id":"u-1","aud":"authenticated","email":"ana@gmail.com"}}""",
        )
        assertEquals(ResultadoGoogle.Verificada("u-1", "ana@gmail.com"), respuesta)
    }

    @Test
    fun `400 da Rechazada con el mensaje de Supabase`() {
        val respuesta = leerRespuesta(400, """{"error_code":"bad_jwt","msg":"Bad ID token"}""")
        assertTrue(respuesta is ResultadoGoogle.Rechazada)
        assertTrue((respuesta as ResultadoGoogle.Rechazada).motivo.contains("Bad ID token"))
    }

    @Test
    fun `200 sin user da Rechazada`() {
        assertTrue(leerRespuesta(200, """{"access_token":"x"}""") is ResultadoGoogle.Rechazada)
    }

    @Test
    fun `el mensaje de error se lee sin las barras del JSON`() {
        val respuesta = leerRespuesta(400, """{"msg":"Provider (issuer \"https://accounts.google.com\") is not enabled"}""")
        assertEquals(ResultadoGoogle.Rechazada("Provider (issuer \"https://accounts.google.com\") is not enabled"), respuesta)
    }
}
