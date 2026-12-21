package com.empenos.app.seguridad

import com.empenos.app.red.ResultadoGoogle
import com.empenos.app.red.VerificadorGoogle
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecuperacionTest {

    private val cuenta = CuentaLocal(PrefsMemoria(), iteraciones = 1000).also {
        it.crear("Juan", "secreta1".toCharArray(), "secreta1".toCharArray())
    }
    private var respuesta: ResultadoGoogle = ResultadoGoogle.Verificada("u-1", "adriana@gmail.com")
    private var llamadas = 0
    private val verificador = VerificadorGoogle { _, _ -> llamadas++; respuesta }
    private fun recuperacion() = Recuperacion(cuenta, verificador)

    @Test
    fun `vincular guarda la cuenta y devuelve el correo`() = runBlocking {
        assertEquals(ResultadoVincular.Vinculada("adriana@gmail.com"), recuperacion().vincular("t", "n"))
        assertEquals("u-1", cuenta.googleId())
    }

    @Test
    fun `recuperar con la misma cuenta da Permitida`() = runBlocking {
        recuperacion().vincular("t", "n")
        assertEquals(ResultadoRecuperar.Permitida, recuperacion().recuperar("t", "n"))
    }

    @Test
    fun `recuperar con otra cuenta da OtraCuenta con el correo oculto y no cambia nada`() = runBlocking {
        recuperacion().vincular("t", "n")
        respuesta = ResultadoGoogle.Verificada("u-2", "otro@gmail.com")
        assertEquals(ResultadoRecuperar.OtraCuenta("a•••na@gmail.com"), recuperacion().recuperar("t", "n"))
        assertEquals("u-1", cuenta.googleId())
    }

    @Test
    fun `recuperar sin cuenta vinculada da SinVincular`() = runBlocking {
        assertEquals(ResultadoRecuperar.SinVincular, recuperacion().recuperar("t", "n"))
        assertEquals(0, llamadas)
    }

    @Test
    fun `sin internet da SinInternet`() = runBlocking {
        respuesta = ResultadoGoogle.SinInternet
        assertEquals(ResultadoVincular.SinInternet, recuperacion().vincular("t", "n"))
        cuenta.vincularGoogle("u-1", "adriana@gmail.com")
        assertEquals(ResultadoRecuperar.SinInternet, recuperacion().recuperar("t", "n"))
    }

    @Test
    fun `Supabase rechaza el token da Error con el motivo`() = runBlocking {
        respuesta = ResultadoGoogle.Rechazada("Bad ID token")
        val vincular = recuperacion().vincular("t", "n")
        assertTrue(vincular is ResultadoVincular.Error && vincular.motivo.contains("Bad ID token"))
        cuenta.vincularGoogle("u-1", "adriana@gmail.com")
        val recuperar = recuperacion().recuperar("t", "n")
        assertTrue(recuperar is ResultadoRecuperar.Error && recuperar.motivo.contains("Bad ID token"))
    }

    @Test
    fun `sin configuracion da Error Google no esta configurado`() = runBlocking {
        val sinConfig = Recuperacion(cuenta, null)
        assertEquals(ResultadoVincular.Error("Google no está configurado en esta app"), sinConfig.vincular("t", "n"))
        cuenta.vincularGoogle("u-1", "adriana@gmail.com")
        assertEquals(ResultadoRecuperar.Error("Google no está configurado en esta app"), sinConfig.recuperar("t", "n"))
    }

    @Test
    fun `ocultar el correo deja ver solo el inicio, el final y el dominio`() {
        assertEquals("t•••18@gmail.com", ocultarCorreo("tecnoventas318@gmail.com"))
        assertEquals("a•••@x.co", ocultarCorreo("ab@x.co"))
        assertEquals("a•••@x.co", ocultarCorreo("abc@x.co"))
    }

    @Test
    fun `mismo correo con otro id en Supabase no deja recuperar y lo explica`() = runBlocking {
        recuperacion().vincular("t", "n")
        respuesta = ResultadoGoogle.Verificada("u-nuevo", "adriana@gmail.com")
        val r = recuperacion().recuperar("t", "n")
        assertTrue(r is ResultadoRecuperar.Error && r.motivo.contains("ya no es válida"))
        assertEquals("u-1", cuenta.googleId())
    }

    @Test
    fun `vincular guarda la sesion para la copia`() = runBlocking {
        val guarda = com.empenos.app.copia.GuardaMemoria()
        val sesion = com.empenos.app.copia.SesionCopia(guarda) { com.empenos.app.red.RespuestaSesion.Vencida }
        respuesta = ResultadoGoogle.Verificada("u-1", "adriana@gmail.com", "r-1")
        Recuperacion(cuenta, verificador, sesion).vincular("t", "n")
        assertEquals("r-1", guarda.leer())
        assertTrue(sesion.hay())
    }
}
