package com.empenos.app.seguridad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CuentaLocalTest {

    private val prefs = PrefsMemoria()
    private var ahora = 1_000_000L
    private fun cuenta() = CuentaLocal(prefs, reloj = { ahora }, iteraciones = 1000)
    private fun c(texto: String) = texto.toCharArray()

    private fun creada(): CuentaLocal = cuenta().also { it.crear("Juan", c("secreta1"), c("secreta1")) }

    @Test
    fun `sin cuenta no existe y despues de crear si`() {
        val cuenta = cuenta()
        assertFalse(cuenta.existe())
        assertNull(cuenta.usuario())
        assertEquals(ResultadoCrear.Lista, cuenta.crear("  Juan ", c("secreta1"), c("secreta1")))
        assertTrue(cuenta.existe())
        assertEquals("Juan", cuenta.usuario())
    }

    @Test
    fun `crear rechaza usuario vacio, clave corta y claves distintas`() {
        val cuenta = cuenta()
        assertEquals(ResultadoCrear.Error("Escribe un usuario"), cuenta.crear("  ", c("secreta1"), c("secreta1")))
        assertEquals(ResultadoCrear.Error("La contraseña debe tener al menos 6 caracteres"), cuenta.crear("Juan", c("12345"), c("12345")))
        assertEquals(ResultadoCrear.Error("Las contraseñas no coinciden"), cuenta.crear("Juan", c("secreta1"), c("secreta2")))
        assertFalse(cuenta.existe())
    }

    @Test
    fun `entra con el usuario sin importar mayusculas ni espacios`() {
        assertEquals(ResultadoEntrada.Adentro, creada().entrar(" juan ", c("secreta1")))
    }

    @Test
    fun `clave mala da Incorrecto`() {
        assertEquals(ResultadoEntrada.Incorrecto, creada().entrar("Juan", c("otra1234")))
        assertEquals(ResultadoEntrada.Incorrecto, creada().entrar("Pedro", c("secreta1")))
    }

    @Test
    fun `al quinto fallo hay que esperar 30 segundos`() {
        val cuenta = creada()
        repeat(5) { assertEquals(ResultadoEntrada.Incorrecto, cuenta.entrar("Juan", c("mala123"))) }
        assertEquals(ResultadoEntrada.Espera(30), cuenta.entrar("Juan", c("secreta1")))
        ahora += 30_000
        assertEquals(ResultadoEntrada.Adentro, cuenta.entrar("Juan", c("secreta1")))
    }

    @Test
    fun `la espera sigue si se crea otra CuentaLocal con las mismas preferencias`() {
        val cuenta = creada()
        repeat(5) { cuenta.entrar("Juan", c("mala123")) }
        ahora += 10_000
        assertEquals(ResultadoEntrada.Espera(20), cuenta().entrar("Juan", c("secreta1")))
    }

    @Test
    fun `si el reloj se atrasa la espera no pasa de 30 segundos`() {
        val cuenta = creada()
        repeat(5) { cuenta.entrar("Juan", c("mala123")) }
        ahora -= 3_600_000
        val resultado = cuenta.entrar("Juan", c("secreta1"))
        assertTrue(resultado is ResultadoEntrada.Espera && resultado.segundos <= 30)
        ahora += 30_000
        assertEquals(ResultadoEntrada.Adentro, cuenta.entrar("Juan", c("secreta1")))
    }

    @Test
    fun `entrar bien reinicia los fallos`() {
        val cuenta = creada()
        repeat(4) { cuenta.entrar("Juan", c("mala123")) }
        assertEquals(ResultadoEntrada.Adentro, cuenta.entrar("Juan", c("secreta1")))
        repeat(4) { assertEquals(ResultadoEntrada.Incorrecto, cuenta.entrar("Juan", c("mala123"))) }
    }

    @Test
    fun `no guarda la clave en texto`() {
        creada()
        assertTrue(prefs.datos.values.none { it.toString().contains("secreta1") })
    }

    @Test
    fun `huellaActiva y huellaOfrecida se guardan`() {
        val cuenta = creada()
        assertFalse(cuenta.huellaActiva)
        assertFalse(cuenta.huellaOfrecida)
        cuenta.huellaActiva = true
        cuenta.huellaOfrecida = true
        assertTrue(cuenta().huellaActiva)
        assertTrue(cuenta().huellaOfrecida)
        cuenta.huellaActiva = false
        assertFalse(cuenta().huellaActiva)
    }

    @Test
    fun `el aviso de no cerrarse sola se guarda como ofrecido`() {
        val cuenta = creada()
        assertFalse(cuenta.segundoPlanoOfrecido)
        cuenta.segundoPlanoOfrecido = true
        assertTrue(cuenta().segundoPlanoOfrecido)
    }

    @Test
    fun `no se puede crear otro usuario encima del que ya existe`() {
        val cuenta = creada()
        assertEquals(ResultadoCrear.Error("Ya hay un usuario creado"), cuenta.crear("Otro", c("otra1234"), c("otra1234")))
        assertEquals(ResultadoEntrada.Adentro, cuenta.entrar("Juan", c("secreta1")))
    }

    @Test
    fun `si las huellas cambian se apaga la huella y se vuelve a ofrecer`() {
        val cuenta = creada()
        cuenta.huellaActiva = true
        cuenta.huellaOfrecida = true
        cuenta.olvidarHuella()
        assertFalse(cuenta.huellaActiva)
        assertFalse(cuenta.huellaOfrecida)
    }

    @Test
    fun `debeBloquear tras mas de 5 minutos fuera`() {
        assertFalse(debeBloquear(null, 999_999))
        assertFalse(debeBloquear(0, 300_000))
        assertTrue(debeBloquear(0, 300_001))
    }

    @Test
    fun `cambiar la clave deja entrar con la nueva y no con la vieja`() {
        val cuenta = creada()
        assertEquals(ResultadoCrear.Lista, cuenta.cambiarClave(c("nueva123"), c("nueva123")))
        assertEquals(ResultadoEntrada.Incorrecto, cuenta.entrar("Juan", c("secreta1")))
        assertEquals(ResultadoEntrada.Adentro, cuenta.entrar("Juan", c("nueva123")))
    }

    @Test
    fun `cambiar la clave borra la espera por intentos`() {
        val cuenta = creada()
        repeat(5) { cuenta.entrar("Juan", c("mala")) }
        assertTrue(cuenta.entrar("Juan", c("secreta1")) is ResultadoEntrada.Espera)
        cuenta.cambiarClave(c("nueva123"), c("nueva123"))
        assertEquals(ResultadoEntrada.Adentro, cuenta.entrar("Juan", c("nueva123")))
    }

    @Test
    fun `cambiar la clave valida largo y que coincidan`() {
        val cuenta = creada()
        assertEquals(ResultadoCrear.Error("La contraseña debe tener al menos 6 caracteres"), cuenta.cambiarClave(c("123"), c("123")))
        assertEquals(ResultadoCrear.Error("Las contraseñas no coinciden"), cuenta.cambiarClave(c("nueva123"), c("nueva124")))
        assertEquals(ResultadoEntrada.Adentro, cuenta.entrar("Juan", c("secreta1")))
    }

    @Test
    fun `sin usuario no se puede cambiar la clave`() {
        assertTrue(cuenta().cambiarClave(c("nueva123"), c("nueva123")) is ResultadoCrear.Error)
    }

    @Test
    fun `vincular guarda id y correo`() {
        val cuenta = creada()
        assertNull(cuenta.googleId())
        cuenta.vincularGoogle("u-1", "ana@gmail.com")
        assertEquals("u-1", cuenta.googleId())
        assertEquals("ana@gmail.com", cuenta.correoGoogle())
    }

    @Test
    fun `crear, cambiar y entrar avisan la contrasena para activar la copia`() {
        val vistas = mutableListOf<Pair<String, Boolean>>()
        val c = CuentaLocal(PrefsMemoria(), iteraciones = 1000, alConocerClave = { clave, nueva -> vistas += String(clave) to nueva })
        c.crear("Juan", "secreta1".toCharArray(), "secreta1".toCharArray())
        c.entrar("Juan", "mala1234".toCharArray())
        c.entrar("juan", "secreta1".toCharArray())
        c.cambiarClave("nueva123".toCharArray(), "nueva123".toCharArray())
        c.cambiarClave("corta".toCharArray(), "corta".toCharArray())
        assertEquals(listOf("secreta1" to true, "secreta1" to false, "nueva123" to true), vistas)
    }
}
