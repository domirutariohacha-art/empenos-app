package com.empenos.app.domain

import com.empenos.app.data.db.MovimientoEntidad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class EstadoCuentaTest {

    private val inicio = LocalDate.of(2026, 3, 13)
    private val zona = ZoneId.of("America/Bogota")

    @Test
    fun `el ejemplo del documento da 9 meses y 5600000`() {
        val e = estadoDeCuenta(2_000_000, 20, inicio, emptyList(), LocalDate.of(2026, 12, 13))
        assertEquals(9, e.meses)
        assertTrue(e.filas.all { it.tipo == TipoFila.MES && it.valor == 400_000L })
        assertEquals(LocalDate.of(2026, 4, 13), e.filas.first().fecha)
        assertEquals(1, e.filas.first().numero)
        assertEquals(5_600_000L, e.filas.last().acumulado)
        assertEquals(5_600_000L, e.debeHoy)
        assertEquals(0L, e.pagosRecibidos)
    }

    @Test
    fun `el mismo dia que empieza ya cuenta un mes`() {
        val e = estadoDeCuenta(2_000_000, 20, inicio, emptyList(), inicio)
        assertEquals(1, e.meses)
        assertEquals(2_400_000L, e.debeHoy)
    }

    @Test
    fun `pagar intereses baja el acumulado y empieza otro periodo`() {
        val pago = LocalDate.of(2026, 5, 13)
        val hoy = LocalDate.of(2026, 6, 14)
        val e = estadoDeCuenta(2_000_000, 20, inicio, listOf(Pago(pago, TipoFila.PAGO_INTERES, 800_000)), hoy)
        assertEquals(
            listOf(TipoFila.MES, TipoFila.MES, TipoFila.PAGO_INTERES, TipoFila.MES, TipoFila.MES),
            e.filas.map { it.tipo },
        )
        assertEquals(2_000_000L, e.filas[2].acumulado)
        assertEquals(listOf(1, 2, null, 3, 4), e.filas.map { it.numero })
        assertEquals(deuda(2_000_000, 20, pago, hoy).total, e.debeHoy)
        assertEquals(800_000L, e.pagosRecibidos)
    }

    @Test
    fun `un abono baja el capital desde ese dia`() {
        val pago = LocalDate.of(2026, 5, 13)
        val e = estadoDeCuenta(
            2_000_000, 20, inicio,
            listOf(Pago(pago, TipoFila.PAGO_INTERES, 800_000), Pago(pago, TipoFila.ABONO, 500_000)),
            LocalDate.of(2026, 6, 13),
        )
        assertEquals(1_500_000L, e.capitalHoy)
        assertEquals(300_000L, e.filas.last { it.tipo == TipoFila.MES }.valor)
        assertEquals(1_800_000L, e.debeHoy)
        assertEquals(1_300_000L, e.pagosRecibidos)
        assertTrue(e.filas.all { it.acumulado >= 0 })
    }

    @Test
    fun `tasa cero solo debe el capital`() {
        val e = estadoDeCuenta(2_000_000, 0, inicio, emptyList(), LocalDate.of(2026, 6, 1))
        assertEquals(2_000_000L, e.debeHoy)
        assertTrue(e.filas.all { it.valor == 0L })
    }

    @Test
    fun `los intereses de un periodo suman lo mismo que cobra la app`() {
        // 333.333 al 7 %: con redondeo por fila podría no cuadrar con el total.
        val hoy = LocalDate.of(2026, 9, 20)
        val e = estadoDeCuenta(333_333, 7, inicio, emptyList(), hoy)
        assertEquals(deuda(333_333, 7, inicio, hoy).total, e.debeHoy)
        assertEquals(e.debeHoy, e.filas.last().acumulado)
    }

    @Test
    fun `los movimientos se vuelven pagos`() {
        fun milis(f: LocalDate) = f.atTime(15, 30).atZone(zona).toInstant().toEpochMilli()
        val pagos = pagosDeMovimientos(
            listOf(
                MovimientoEntidad(empenoId = 1, tipo = "PRESTAMO", valor = 2_000_000, fecha = milis(inicio)),
                MovimientoEntidad(empenoId = 1, tipo = "INTERES", valor = 800_000, fecha = milis(LocalDate.of(2026, 5, 13))),
                MovimientoEntidad(empenoId = 1, tipo = "ABONO", valor = 500_000, fecha = milis(LocalDate.of(2026, 5, 13))),
            ),
            zona,
        )
        assertEquals(
            listOf(
                Pago(LocalDate.of(2026, 5, 13), TipoFila.PAGO_INTERES, 800_000),
                Pago(LocalDate.of(2026, 5, 13), TipoFila.ABONO, 500_000),
            ),
            pagos,
        )
    }

    @Test
    fun `si los pagos no cuadran con el empeno se usa solo el periodo actual`() {
        // Corrigieron el monto después de pagar: el historial ya no lleva a lo que cobra la app.
        val hoy = LocalDate.of(2026, 6, 14)
        val periodo = LocalDate.of(2026, 5, 13)
        val e = cuentaDelEmpeno(
            monto = 3_000_000, capital = 2_000_000, tasa = 20, inicio = inicio, inicioPeriodo = periodo,
            pagos = listOf(Pago(periodo, TipoFila.PAGO_INTERES, 800_000)), hoy = hoy,
        )
        assertEquals(deuda(2_000_000, 20, periodo, hoy).total, e.debeHoy)
        assertEquals(periodo, e.inicio)
    }

    @Test
    fun `si los pagos cuadran se muestra toda la historia`() {
        val hoy = LocalDate.of(2026, 6, 14)
        val periodo = LocalDate.of(2026, 5, 13)
        val e = cuentaDelEmpeno(
            monto = 2_000_000, capital = 2_000_000, tasa = 20, inicio = inicio, inicioPeriodo = periodo,
            pagos = listOf(Pago(periodo, TipoFila.PAGO_INTERES, 800_000)), hoy = hoy,
        )
        assertEquals(inicio, e.inicio)
        assertEquals(deuda(2_000_000, 20, periodo, hoy).total, e.debeHoy)
    }
}
