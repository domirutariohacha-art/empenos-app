package com.empenos.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PrestamoTest {

    private val inicio = LocalDate.of(2026, 1, 10)
    private fun mov(tipo: String, valor: Long, fecha: LocalDate) = MovPrestamo(tipo, valor, fecha)
    private val prestamo = mov("PRESTAMO", 1_000_000, inicio)
    private val mas = mov("PRESTAMO_MAS", 200_000, LocalDate.of(2026, 1, 15))

    private fun total(movs: List<MovPrestamo>, tasa: Int, hoy: LocalDate) = deudaPrestamo(tramosDe(movs), tasa, hoy).total

    @Test
    fun `sin pagos es igual a un empeno`() {
        val hoy = LocalDate.of(2026, 4, 10)
        assertEquals(deuda(1_000_000, 10, inicio, hoy).total, total(listOf(prestamo), 10, hoy))
        assertEquals(1_300_000L, total(listOf(prestamo), 10, hoy))
        val e = estadoDePrestamo(listOf(prestamo), 10, hoy)
        assertEquals(3, e.filas.count { it.tipo == TipoFila.MES })
        assertEquals(1_300_000L, e.filas.last().acumulado)
        assertEquals(1_300_000L, e.debeHoy)
        assertEquals(3, e.meses)
    }

    @Test
    fun `prestar mas corre desde su dia`() {
        val hoy = LocalDate.of(2026, 2, 12)
        // Dos meses del millón (200.000) y uno de los 200.000 (20.000).
        assertEquals(1_420_000L, total(listOf(prestamo, mas), 10, hoy))
        val e = estadoDePrestamo(listOf(prestamo, mas), 10, hoy)
        assertEquals(1_420_000L, e.filas.last().acumulado)
        assertEquals(1_420_000L, e.debeHoy)
        assertEquals(200_000L, e.filas.single { it.tipo == TipoFila.PRESTAMO_MAS }.valor)
        assertEquals(2, e.meses)
    }

    @Test
    fun `pagar intereses junta los tramos`() {
        val pago = LocalDate.of(2026, 2, 12)
        val movs = listOf(prestamo, mas, mov("INTERES", 220_000, pago))
        assertEquals(listOf(Tramo(1_200_000, pago)), tramosDe(movs))
        val hoy = LocalDate.of(2026, 2, 20)
        assertEquals(1_320_000L, total(movs, 10, hoy))
        val e = estadoDePrestamo(movs, 10, hoy)
        assertEquals(1_320_000L, e.filas.last().acumulado)
        assertEquals(220_000L, e.pagosRecibidos)
    }

    @Test
    fun `abonar baja el capital`() {
        val pago = LocalDate.of(2026, 2, 10)
        val movs = listOf(prestamo, mov("INTERES", 100_000, pago), mov("ABONO", 400_000, pago))
        val hoy = LocalDate.of(2026, 2, 11)
        assertEquals(660_000L, total(movs, 10, hoy))
        val e = estadoDePrestamo(movs, 10, hoy)
        assertEquals(600_000L, e.capitalHoy)
        assertEquals(660_000L, e.filas.last().acumulado)
        assertTrue(e.filas.all { it.acumulado >= 0 })
    }

    @Test
    fun `pagar todo deja en cero`() {
        val pago = LocalDate.of(2026, 2, 10)
        val movs = listOf(prestamo, mov("INTERES", 100_000, pago), mov("PAGO_CAPITAL", 1_000_000, pago))
        assertTrue(tramosDe(movs).isEmpty())
        assertEquals(0L, total(movs, 10, pago))
    }

    @Test
    fun `prestar mas el mismo dia del prestamo`() {
        val movs = listOf(mov("PRESTAMO", 500_000, inicio), mov("PRESTAMO_MAS", 100_000, inicio))
        assertEquals(660_000L, total(movs, 10, inicio))
        assertEquals(660_000L, estadoDePrestamo(movs, 10, inicio).filas.last().acumulado)
    }

    @Test
    fun `prestar mas el mismo dia de un pago`() {
        val pago = LocalDate.of(2026, 2, 10)
        val movs = listOf(prestamo, mov("INTERES", 100_000, pago), mov("PRESTAMO_MAS", 300_000, pago))
        val hoy = LocalDate.of(2026, 3, 1)
        assertEquals(1_430_000L, total(movs, 10, hoy))
        assertEquals(1_430_000L, estadoDePrestamo(movs, 10, hoy).filas.last().acumulado)
    }

    @Test
    fun `tasa cero`() {
        val hoy = LocalDate.of(2026, 5, 1)
        assertEquals(1_200_000L, total(listOf(prestamo, mas), 0, hoy))
        assertEquals(1_200_000L, estadoDePrestamo(listOf(prestamo, mas), 0, hoy).debeHoy)
    }

    @Test
    fun `pagar, prestar mas y pagar otra vez el mismo dia cuadra con el debe hoy`() {
        val d = LocalDate.of(2026, 2, 10)
        val movs = listOf(
            prestamo,
            mov("INTERES", 100_000, d),
            mov("PRESTAMO_MAS", 300_000, d),
            mov("INTERES", 130_000, d),
            mov("ABONO", 200_000, d),
        )
        val e = estadoDePrestamo(movs, 10, d)
        assertEquals(total(movs, 10, d), e.debeHoy)
        assertEquals(e.debeHoy, e.filas.last().acumulado)
    }

    /** Muchas historias al azar, armadas como las arma la app: el estado de cuenta siempre da lo mismo que Debe hoy. */
    @Test
    fun `el estado de cuenta siempre cuadra con el debe hoy`() {
        val azar = java.util.Random(7)
        repeat(300) {
            val tasa = listOf(0, 5, 10, 20)[azar.nextInt(4)]
            var dia = inicio
            val movs = mutableListOf(mov("PRESTAMO", 100_000L * (1 + azar.nextInt(20)), dia))
            repeat(azar.nextInt(8)) {
                dia = dia.plusDays(listOf(0L, 0L, 3L, 20L, 45L)[azar.nextInt(5)])
                val debe = deudaPrestamo(tramosDe(movs), tasa, dia)
                when (azar.nextInt(3)) {
                    0 -> if (debe.interes > 0) movs += mov("INTERES", debe.interes, dia)
                    1 -> if (debe.capital > 1) {
                        if (debe.interes > 0) movs += mov("INTERES", debe.interes, dia)
                        movs += mov("ABONO", 1 + azar.nextInt((debe.capital - 1).toInt()).toLong(), dia)
                    }
                    else -> movs += mov("PRESTAMO_MAS", 50_000L * (1 + azar.nextInt(10)), dia)
                }
            }
            val hoy = dia.plusDays(azar.nextInt(90).toLong())
            val e = estadoDePrestamo(movs, tasa, hoy)
            val esperado = total(movs, tasa, hoy)
            assertEquals("historia $movs tasa $tasa hoy $hoy", esperado, e.debeHoy)
            assertEquals("historia $movs tasa $tasa hoy $hoy", esperado, e.filas.last().acumulado)
        }
    }
}
