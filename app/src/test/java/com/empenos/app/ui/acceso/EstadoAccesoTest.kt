package com.empenos.app.ui.acceso

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EstadoAccesoTest {

    private var ahora = 1_000_000L
    private val estado = EstadoAcceso(reloj = { ahora })

    @Test
    fun `empieza bloqueada y entro la abre`() {
        assertFalse(estado.abierta)
        estado.entro()
        assertTrue(estado.abierta)
    }

    @Test
    fun `volver antes de 5 minutos no bloquea`() {
        estado.entro()
        estado.alIrAlFondo()
        ahora += 299_000
        estado.alVolver()
        assertTrue(estado.abierta)
    }

    @Test
    fun `volver despues de 5 minutos bloquea`() {
        estado.entro()
        estado.alIrAlFondo()
        ahora += 300_001
        estado.alVolver()
        assertFalse(estado.abierta)
    }

    @Test
    fun `bloquear la cierra al instante`() {
        estado.entro()
        estado.bloquear()
        assertFalse(estado.abierta)
    }

    @Test
    fun `volver sin haber salido no bloquea`() {
        estado.entro()
        ahora += 3_600_000
        estado.alVolver()
        assertTrue(estado.abierta)
    }

    @Test
    fun `una salida vieja no cuenta en la siguiente vuelta`() {
        estado.entro()
        estado.alIrAlFondo()
        ahora += 1_000
        estado.alVolver()
        ahora += 600_000
        estado.alVolver()
        assertTrue(estado.abierta)
    }

    @Test
    fun `el permiso de nueva clave se pierde al irse mas de 5 minutos`() {
        estado.permitirNuevaClave()
        assertTrue(estado.nuevaClavePermitida)
        estado.alIrAlFondo()
        ahora += 300_001
        estado.alVolver()
        assertFalse(estado.nuevaClavePermitida)
    }

    @Test
    fun `el permiso de nueva clave termina al entrar o al bloquear`() {
        estado.permitirNuevaClave()
        estado.entro()
        assertFalse(estado.nuevaClavePermitida)
        estado.permitirNuevaClave()
        estado.bloquear()
        assertFalse(estado.nuevaClavePermitida)
    }

    @Test
    fun `la oferta de vincular se pierde al bloquear o al irse mas de 5 minutos`() {
        estado.pedirVinculo()
        assertTrue(estado.pidiendoVinculo)
        estado.bloquear()
        assertFalse(estado.pidiendoVinculo)
        estado.pedirVinculo()
        estado.alIrAlFondo()
        ahora += 300_001
        estado.alVolver()
        assertFalse(estado.pidiendoVinculo)
        estado.pedirVinculo()
        estado.entro()
        assertFalse(estado.pidiendoVinculo)
    }
}
