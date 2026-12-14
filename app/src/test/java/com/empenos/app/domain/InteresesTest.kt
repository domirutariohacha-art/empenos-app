package com.empenos.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class InteresesTest {

    private val inicio = LocalDate.of(2026, 12, 13)

    @Test
    fun `mes empezado, mes cobrado, minimo uno`() {
        assertEquals(1, mesesCobrados(inicio, inicio))
        assertEquals(1, mesesCobrados(inicio, inicio.plusDays(5)))
        assertEquals(1, mesesCobrados(inicio, LocalDate.of(2027, 1, 13)))
        assertEquals(2, mesesCobrados(inicio, LocalDate.of(2027, 1, 14)))
        assertEquals(2, mesesCobrados(inicio, LocalDate.of(2027, 1, 23)))
        assertEquals(3, mesesCobrados(inicio, LocalDate.of(2027, 2, 14)))
    }

    @Test
    fun `fin de mes sigue el calendario`() {
        val enero31 = LocalDate.of(2027, 1, 31)
        assertEquals(1, mesesCobrados(enero31, LocalDate.of(2027, 2, 28)))
        assertEquals(2, mesesCobrados(enero31, LocalDate.of(2027, 3, 1)))
    }

    @Test
    fun `los ejemplos del local`() {
        // 100.000 al 20 %: a los 5 o a los 30 días debe 120.000; al mes y 10 días, 140.000.
        assertEquals(120_000, deuda(100_000, 20, inicio, inicio.plusDays(5)).total)
        assertEquals(120_000, deuda(100_000, 20, inicio, inicio.plusDays(30)).total)
        val mesYDiez = deuda(100_000, 20, inicio, inicio.plusMonths(1).plusDays(10))
        assertEquals(40_000, mesYDiez.interes)
        assertEquals(140_000, mesYDiez.total)
        assertEquals(2, mesYDiez.meses)
    }

    @Test
    fun `el interes se redondea al peso`() {
        // 33.333 × 15 % = 4.999,95 → 5.000
        assertEquals(5_000, deuda(33_333, 15, inicio, inicio).interes)
    }

    @Test
    fun `cuenta el tiempo que lleva en palabras`() {
        assertEquals("0 días", tiempoQueLleva(inicio, inicio))
        assertEquals("1 día", tiempoQueLleva(inicio, inicio.plusDays(1)))
        assertEquals("20 días", tiempoQueLleva(inicio, inicio.plusDays(20)))
        assertEquals("1 mes", tiempoQueLleva(inicio, inicio.plusMonths(1)))
        assertEquals("1 mes y 10 días", tiempoQueLleva(inicio, inicio.plusMonths(1).plusDays(10)))
        assertEquals("2 meses y 1 día", tiempoQueLleva(inicio, inicio.plusMonths(2).plusDays(1)))
    }

    @Test
    fun `pasa a venta solo despues de los dias de espera`() {
        val vence = LocalDate.of(2027, 1, 12)
        assertFalse(puedePasarAVenta(vence, vence.plusDays(30), diasEspera = 30))
        assertTrue(puedePasarAVenta(vence, vence.plusDays(31), diasEspera = 30))
        assertTrue(puedePasarAVenta(vence, vence.plusDays(1), diasEspera = 0))
    }
}
