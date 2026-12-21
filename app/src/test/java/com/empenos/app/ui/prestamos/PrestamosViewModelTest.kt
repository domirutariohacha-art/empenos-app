package com.empenos.app.ui.prestamos

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.empenos.app.data.db.EmpenosDatabase
import com.empenos.app.domain.deuda
import com.empenos.app.ui.detalle.ResultadoCobro
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class PrestamosViewModelTest {

    private lateinit var db: EmpenosDatabase
    private val zona = ZoneId.systemDefault()
    private val inicio = LocalDate.of(2026, 1, 10)
    private var hoy = inicio

    private fun vm() = PrestamosViewModel(db.prestamoDao(), ahora = { hoy.atTime(10, 30).atZone(zona).toInstant().toEpochMilli() })

    private fun datos(lado: String = ME_DEBEN, nombre: String = "Juan Pérez", monto: Long = 1_000_000) = DatosPrestamo(
        lado = lado, nombre = nombre, celular = "", monto = monto, tasa = 10, plazoDias = 30,
        inicio = inicio, nota = null, foto = null, firma = null,
    )

    @Before
    fun abrir() {
        db = EmpenosDatabase.crearEnMemoria(ApplicationProvider.getApplicationContext<Context>())
    }

    @After
    fun cerrar() = db.close()

    @Test
    fun `crear guarda el prestamo y su movimiento inicial`() = runBlocking {
        val id = vm().crear(datos())
        val d = vm().cargar(id)!!
        assertEquals("Juan Pérez", d.prestamo.nombre)
        assertEquals(listOf("PRESTAMO"), d.movimientos.map { it.tipo })
        assertEquals(inicio.plusDays(30), d.vence)
        assertEquals(1_100_000L, d.debe.total)
    }

    @Test
    fun `faltan el nombre y el monto`() {
        assertEquals(listOf(CampoPrestamo.NOMBRE, CampoPrestamo.MONTO), camposPrestamo(datos(nombre = "  ", monto = 0)))
        assertTrue(camposPrestamo(datos()).isEmpty())
    }

    @Test
    fun `renovar cobra los intereses y vuelve a vencer en el plazo`() = runBlocking {
        val id = vm().crear(datos())
        hoy = LocalDate.of(2026, 2, 12)
        val debe = vm().cargar(id)!!.debe
        assertTrue(vm().renovar(id, debe.interes) is ResultadoCobro.Hecho)
        val d = vm().cargar(id)!!
        assertEquals(hoy.plusDays(30), d.vence)
        assertEquals(1_100_000L, d.debe.total)
    }

    @Test
    fun `abonar baja el capital`() = runBlocking {
        val id = vm().crear(datos())
        hoy = LocalDate.of(2026, 2, 10)
        assertTrue(vm().abonar(id, 400_000, 100_000) is ResultadoCobro.Hecho)
        assertEquals(660_000L, vm().cargar(id)!!.debe.total)
    }

    @Test
    fun `abonar todo el capital no se acepta`() = runBlocking {
        val id = vm().crear(datos())
        val r = vm().abonar(id, 1_000_000, 100_000)
        assertEquals(ResultadoCobro.Error("Eso es todo lo que debe: usa Pagar y cerrar"), r)
    }

    @Test
    fun `si la cuenta cambio no cobra`() = runBlocking {
        val id = vm().crear(datos())
        assertTrue(vm().renovar(id, 1) is ResultadoCobro.Error)
        assertEquals(listOf("PRESTAMO"), vm().cargar(id)!!.movimientos.map { it.tipo })
    }

    @Test
    fun `prestar mas suma y corre desde ese dia`() = runBlocking {
        val id = vm().crear(datos())
        hoy = LocalDate.of(2026, 1, 15)
        assertTrue(vm().prestarMas(id, 200_000) is ResultadoCobro.Hecho)
        hoy = LocalDate.of(2026, 2, 12)
        assertEquals(1_420_000L, vm().cargar(id)!!.debe.total)
    }

    @Test
    fun `pagar todo lo cierra y sale de la lista`() = runBlocking {
        val id = vm().crear(datos())
        hoy = LocalDate.of(2026, 1, 20)
        assertTrue(vm().pagarTodo(id, 1_100_000) is ResultadoCobro.Hecho)
        assertEquals("PAGADO", vm().cargar(id)!!.prestamo.estado)
        assertTrue(vm().lista(ME_DEBEN).isEmpty())
    }

    @Test
    fun `la lista separa me deben y yo debo y suma el total`() = runBlocking {
        vm().crear(datos(nombre = "Juan"))
        vm().crear(datos(nombre = "Ana", monto = 500_000))
        vm().crear(datos(lado = YO_DEBO, nombre = "Pedro"))
        assertEquals(setOf("Juan", "Ana"), vm().lista(ME_DEBEN).map { it.prestamo.nombre }.toSet())
        assertEquals(listOf("Pedro"), vm().lista(YO_DEBO).map { it.prestamo.nombre })
        assertEquals(1_650_000L, vm().total(ME_DEBEN))
    }

    @Test
    fun `corregir cambia los datos sin tocar la plata`() = runBlocking {
        val id = vm().crear(datos())
        assertTrue(vm().corregir(id, "Juan Carlos Pérez", "3001234567", "por Nequi", null, "firma.png") is ResultadoCobro.Hecho)
        val p = vm().cargar(id)!!.prestamo
        assertEquals("Juan Carlos Pérez", p.nombre)
        assertEquals("firma.png", p.firma)
        assertNull(p.foto)
        assertEquals(1_000_000L, p.monto)
    }

    @Test
    fun `el estado de cuenta cuadra con el debe hoy`() = runBlocking {
        val id = vm().crear(datos())
        hoy = LocalDate.of(2026, 1, 15)
        vm().prestarMas(id, 200_000)
        hoy = LocalDate.of(2026, 3, 1)
        val d = vm().cargar(id)!!
        assertEquals(d.debe.total, vm().estado(d).debeHoy)
        assertEquals(deuda(1_000_000, 10, inicio, hoy).interes + deuda(200_000, 10, LocalDate.of(2026, 1, 15), hoy).interes, d.debe.interes)
    }
}
