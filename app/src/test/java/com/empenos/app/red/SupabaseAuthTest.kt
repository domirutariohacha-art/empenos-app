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

    @Test
    fun `leerRespuesta saca el refresh token`() {
        val respuesta = leerRespuesta(
            200,
            """{"access_token":"x","refresh_token":"r-1","user":{"id":"u-1","email":"ana@gmail.com"}}""",
        )
        assertEquals(ResultadoGoogle.Verificada("u-1", "ana@gmail.com", "r-1"), respuesta)
    }

    @Test
    fun `leerSesion con 200 da Lista con los dos tokens`() {
        assertEquals(
            RespuestaSesion.Lista("a-2", "r-2"),
            leerSesion(200, """{"access_token":"a-2","token_type":"bearer","refresh_token":"r-2","user":{"id":"u"}}"""),
        )
    }

    @Test
    fun `leerSesion con invalid_grant es Vencida`() {
        assertEquals(RespuestaSesion.Vencida, leerSesion(400, """{"error":"invalid_grant","error_description":"Invalid Refresh Token: Already Used"}"""))
        assertEquals(RespuestaSesion.Vencida, leerSesion(400, """{"code":400,"error_code":"refresh_token_not_found","msg":"Invalid Refresh Token"}"""))
        assertEquals(RespuestaSesion.Vencida, leerSesion(401, """{"msg":"x"}"""))
    }

    @Test
    fun `leerSesion con otro error da Error`() {
        assertTrue(leerSesion(500, "") is RespuestaSesion.Error)
        assertTrue(leerSesion(200, """{"user":{}}""") is RespuestaSesion.Error)
    }

    @Test
    fun `el cuerpo del refresco lleva el refresh token`() {
        assertEquals("""{"refresh_token":"r-\"1"}""", cuerpoRefresco("r-\"1"))
    }
}
