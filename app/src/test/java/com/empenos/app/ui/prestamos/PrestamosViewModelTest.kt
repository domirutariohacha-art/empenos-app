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
import org.junit.Assert.assertFalse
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

    @Test
    fun `anular saca el prestamo de la lista y del total y deshacer lo devuelve`() = runBlocking {
        val id = vm().crear(datos())
        vm().crear(datos(nombre = "Ana"))
        assertTrue(vm().anular(id) is ResultadoCobro.Hecho)
        assertEquals(listOf("Ana"), vm().lista(ME_DEBEN).map { it.prestamo.nombre })
        assertEquals(1_100_000L, vm().total(ME_DEBEN))
        assertEquals(listOf("PRESTAMO"), vm().cargar(id)!!.movimientos.map { it.tipo })
        vm().deshacerAnular(id)
        assertEquals(2, vm().lista(ME_DEBEN).size)
        assertEquals(1_100_000L, vm().cargar(id)!!.debe.total)
    }

    @Test
    fun `un prestamo con pagos tambien se anula`() = runBlocking {
        val id = vm().crear(datos())
        hoy = LocalDate.of(2026, 2, 10)
        vm().abonar(id, 100_000, vm().cargar(id)!!.debe.interes)
        assertTrue(vm().anular(id) is ResultadoCobro.Hecho)
        assertTrue(vm().lista(ME_DEBEN).isEmpty())
        assertTrue(vm().renovar(id, 0) is ResultadoCobro.Error)
    }

    @Test
    fun `corregir la plata cambia monto fecha e interes`() = runBlocking {
        val id = vm().crear(datos())
        hoy = LocalDate.of(2026, 6, 10)
        val vieja = LocalDate.of(2026, 1, 10).minusMonths(5)
        assertTrue(puedeCorregirPlata(vm().cargar(id)!!))
        assertTrue(vm().corregirPlata(id, 500_000, vieja, 5, 60) is ResultadoCobro.Hecho)
        val d = vm().cargar(id)!!
        assertEquals(500_000L, d.prestamo.monto)
        assertEquals(5, d.prestamo.tasa)
        assertEquals(vieja.plusDays(60), d.vence)
        assertEquals(listOf(500_000L), d.movimientos.map { it.valor })
        assertEquals(deuda(500_000, 5, vieja, hoy).interes, d.debe.interes)
    }

    @Test
    fun `con pagos la plata no se corrige`() = runBlocking {
        val id = vm().crear(datos())
        vm().prestarMas(id, 50_000)
        assertTrue(!puedeCorregirPlata(vm().cargar(id)!!))
        val r = vm().corregirPlata(id, 2_000_000, inicio, 10, 30)
        assertEquals("Ya tiene pagos: la plata no se cambia, anúlalo y anótalo de nuevo", (r as ResultadoCobro.Error).motivo)
        assertEquals(1_000_000L, vm().cargar(id)!!.prestamo.monto)
    }

    @Test
    fun `corregir la plata revisa monto interes y fecha`() = runBlocking {
        val id = vm().crear(datos())
        assertEquals("Escribe el monto", (vm().corregirPlata(id, 0, inicio, 10, 30) as ResultadoCobro.Error).motivo)
        assertEquals("Máximo 100 %", (vm().corregirPlata(id, 1, inicio, 101, 30) as ResultadoCobro.Error).motivo)
        assertEquals(
            "La fecha no puede ser después de hoy",
            (vm().corregirPlata(id, 1, hoy.plusDays(1), 10, 30) as ResultadoCobro.Error).motivo,
        )
        assertEquals("Máximo 100 %", errorTasa("150"))
        assertNull(errorTasa("100"))
    }

    @Test
    fun `buscar sin tildes por nombre o por celular`() = runBlocking {
        vm().crear(datos(nombre = "José Pérez").copy(celular = "300 123 4567"))
        vm().crear(datos(nombre = "Ana Gómez"))
        val filas = vm().lista(ME_DEBEN)
        assertEquals(listOf("José Pérez"), filtrarPrestamos(filas, "jose perez").map { it.prestamo.nombre })
        assertEquals(listOf("José Pérez"), filtrarPrestamos(filas, "3001234").map { it.prestamo.nombre })
        assertEquals(listOf("Ana Gómez"), filtrarPrestamos(filas, " GOM ").map { it.prestamo.nombre })
        assertEquals(2, filtrarPrestamos(filas, "").size)
    }

    @Test
    fun `corregir solo el nombre no deshace una renovacion al 0 por ciento`() = runBlocking {
        val id = vm().crear(datos().copy(tasa = 0))
        hoy = LocalDate.of(2026, 2, 20)
        assertTrue(vm().renovar(id, 0) is ResultadoCobro.Hecho)
        val vence = vm().cargar(id)!!.vence
        val p = vm().cargar(id)!!.prestamo
        val plata = PlataCorregida(p.monto, inicio, p.tasa, p.plazoDias)
        assertTrue(vm().corregir(id, "Juan C. Pérez", "", null, null, null, plata) is ResultadoCobro.Hecho)
        assertEquals(vence, vm().cargar(id)!!.vence)
        assertEquals("Juan C. Pérez", vm().cargar(id)!!.prestamo.nombre)
    }

    @Test
    fun `si la plata no sirve no se guarda nada`() = runBlocking {
        val id = vm().crear(datos())
        vm().prestarMas(id, 50_000)
        val r = vm().corregir(id, "Otro nombre", "", null, null, null, PlataCorregida(2_000_000, inicio, 10, 30))
        assertTrue(r is ResultadoCobro.Error)
        assertEquals("Juan Pérez", vm().cargar(id)!!.prestamo.nombre)
    }

    @Test
    fun `una deuda vieja se anota con sus abonos en su fecha`() = runBlocking {
        hoy = LocalDate.of(2026, 6, 10)
        val id = vm().crear(datos()) // prestado el 10 de enero
        val marzo = LocalDate.of(2026, 3, 10)
        val interesMarzo = vm().debeEl(vm().cargar(id)!!, marzo).interes
        assertEquals(deuda(1_000_000, 10, inicio, marzo).interes, interesMarzo)
        assertTrue(vm().abonar(id, 200_000, interesMarzo, marzo) is ResultadoCobro.Hecho)
        val d = vm().cargar(id)!!
        assertEquals(listOf(inicio, marzo, marzo), d.movimientos.map { java.time.Instant.ofEpochMilli(it.fecha).atZone(zona).toLocalDate() })
        assertEquals(marzo.plusDays(30), d.vence)
        assertEquals(800_000L, d.debe.capital)
        assertEquals(deuda(800_000, 10, marzo, hoy).interes, d.debe.interes)
        assertEquals(d.debe.total, vm().estado(d).debeHoy)
    }

    @Test
    fun `renovar prestar mas y pagar con fecha vieja`() = runBlocking {
        hoy = LocalDate.of(2026, 6, 10)
        val id = vm().crear(datos())
        val feb = LocalDate.of(2026, 2, 10)
        assertTrue(vm().renovar(id, vm().debeEl(vm().cargar(id)!!, feb).interes, feb) is ResultadoCobro.Hecho)
        assertEquals(feb.plusDays(30), vm().cargar(id)!!.vence)
        val mar = LocalDate.of(2026, 3, 1)
        assertTrue(vm().prestarMas(id, 100_000, mar) is ResultadoCobro.Hecho)
        val abr = LocalDate.of(2026, 4, 1)
        val total = vm().debeEl(vm().cargar(id)!!, abr).total
        assertTrue(vm().pagarTodo(id, total, abr) is ResultadoCobro.Hecho)
        assertEquals("PAGADO", vm().cargar(id)!!.prestamo.estado)
    }

    @Test
    fun `un pago no puede ir antes del ultimo movimiento ni despues de hoy`() = runBlocking {
        hoy = LocalDate.of(2026, 6, 10)
        val id = vm().crear(datos())
        val mayo = LocalDate.of(2026, 5, 10)
        vm().abonar(id, 100_000, vm().debeEl(vm().cargar(id)!!, mayo).interes, mayo)
        val r = vm().abonar(id, 100_000, 0, LocalDate.of(2026, 4, 1))
        assertEquals("La fecha no puede ser antes del último movimiento (10 may 2026)", (r as ResultadoCobro.Error).motivo)
        val f = vm().prestarMas(id, 1, hoy.plusDays(1))
        assertEquals("La fecha no puede ser después de hoy", (f as ResultadoCobro.Error).motivo)
        assertEquals(mayo, vm().primerDiaParaPagar(vm().cargar(id)!!))
    }

    private fun entro(r: ResultadoCobro) = (r as ResultadoCobro.Hecho).entroPlata

    @Test
    fun `cuando me pagan entra plata`() = runBlocking {
        val id = vm().crear(datos())
        hoy = LocalDate.of(2026, 2, 10)
        assertTrue(entro(vm().renovar(id, vm().cargar(id)!!.debe.interes)))
        assertTrue(entro(vm().abonar(id, 400_000, vm().cargar(id)!!.debe.interes)))
        assertTrue(entro(vm().pagarTodo(id, vm().cargar(id)!!.debe.total)))
    }

    @Test
    fun `cuando pago yo o presto mas no entra plata`() = runBlocking {
        val debo = vm().crear(datos().copy(lado = YO_DEBO))
        assertFalse(entro(vm().renovar(debo, vm().cargar(debo)!!.debe.interes)))
        assertFalse(entro(vm().abonar(debo, 400_000, vm().cargar(debo)!!.debe.interes)))
        assertFalse(entro(vm().pagarTodo(debo, vm().cargar(debo)!!.debe.total)))
        val meDeben = vm().crear(datos())
        assertFalse(entro(vm().prestarMas(meDeben, 200_000)))
    }

    @Test
    fun `renovar sin intereses no es plata que entra`() = runBlocking {
        val id = vm().crear(datos().copy(tasa = 0))
        assertFalse(entro(vm().renovar(id, 0)))
    }
}
