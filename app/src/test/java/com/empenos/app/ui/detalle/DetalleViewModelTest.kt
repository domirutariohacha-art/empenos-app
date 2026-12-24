package com.empenos.app.ui.detalle

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.empenos.app.data.db.ArticuloEntidad
import com.empenos.app.data.db.ClienteEntidad
import com.empenos.app.data.db.EmpenoEntidad
import com.empenos.app.data.db.EmpenosDatabase
import com.empenos.app.data.db.MovimientoEntidad
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class DetalleViewModelTest {

    private lateinit var db: EmpenosDatabase
    private val zona = ZoneId.systemDefault()
    private val inicio = LocalDate.of(2026, 12, 13)
    private var hoy = inicio
    private var diasEspera = 30
    private var empenoId = 0L

    private fun LocalDate.ms() = atStartOfDay(zona).toInstant().toEpochMilli()

    private fun vm() = DetalleViewModel(
        empenoDao = db.empenoDao(),
        articuloDao = db.articuloDao(),
        clienteDao = db.clienteDao(),
        cobroDao = db.cobroDao(),
        fotoDao = db.fotoDao(),
        diasEspera = { diasEspera },
        ahora = { hoy.atTime(10, 30).atZone(zona).toInstant().toEpochMilli() },
    )

    @Before
    fun crear() {
        db = EmpenosDatabase.crearEnMemoria(ApplicationProvider.getApplicationContext<Context>())
        val clienteId = db.clienteDao().insertar(ClienteEntidad(nombre = "Ana", cedula = "123", telefono = ""))
        val articuloId = db.articuloDao().insertar(
            ArticuloEntidad(
                tipo = "CELULAR", marca = "Samsung", modelo = "A15", imei = "490154203237518",
                metodoImei = "MANUAL", valorAvaluo = 300_000, tipoBloqueo = "PIN",
                patronCifrado = byteArrayOf(1, 2, 3), patronIv = byteArrayOf(4), creadoEn = 0,
            )
        )
        empenoId = db.empenoDao().insertar(
            EmpenoEntidad(
                articuloId = articuloId, clienteId = clienteId, monto = 100_000,
                fechaInicio = inicio.ms(), fechaVencimiento = inicio.plusDays(30).ms(), estado = "ACTIVO",
                tasa = 20, capital = 100_000, inicioPeriodo = inicio.ms(), plazoDias = 30,
            )
        )
        db.cobroDao().insertarMovimiento(MovimientoEntidad(empenoId = empenoId, tipo = "PRESTAMO", valor = 100_000, fecha = inicio.ms()))
    }

    @After
    fun cerrar() = db.close()

    private fun movimientos() = db.cobroDao().movimientos(empenoId).map { it.tipo to it.valor }

    @Test
    fun `el detalle dice cuanto debe hoy y cuanto lleva`() = runBlocking {
        hoy = inicio.plusMonths(1).plusDays(10)
        val detalle = vm().cargar(empenoId)!!
        assertEquals(140_000, detalle.deuda.total)
        assertEquals(40_000, detalle.deuda.interes)
        assertEquals("1 mes y 10 días", detalle.lleva)
        assertEquals(listOf("PRESTAMO" to 100_000L), detalle.movimientos.map { it.tipo to it.valor })
    }

    @Test
    fun `pagar y entregar cobra todo, cierra el empeno y borra la clave del telefono`() = runBlocking {
        hoy = inicio.plusMonths(1).plusDays(10)
        val resultado = vm().pagarYEntregar(empenoId, esperado = 140_000)
        assertTrue(resultado is ResultadoCobro.Hecho)
        val empeno = db.empenoDao().porId(empenoId)!!
        assertEquals("ENTREGADO", empeno.estado)
        assertEquals(0, empeno.capital)
        assertEquals(listOf("PRESTAMO" to 100_000L, "INTERES" to 40_000L, "PAGO_CAPITAL" to 100_000L), movimientos())
        val articulo = db.articuloDao().porId(empeno.articuloId)!!
        assertEquals("NINGUNO", articulo.tipoBloqueo)
        assertNull(articulo.patronCifrado)
        assertNull(articulo.patronIv)
        assertTrue(db.listaDao().activos().isEmpty())
    }

    @Test
    fun `si la cuenta cambio desde que se mostro no cobra`() = runBlocking {
        hoy = inicio.plusMonths(1).plusDays(1)
        val resultado = vm().pagarYEntregar(empenoId, esperado = 120_000)
        assertTrue(resultado is ResultadoCobro.Error)
        assertEquals("ACTIVO", db.empenoDao().porId(empenoId)!!.estado)
        assertEquals(1, movimientos().size)
    }

    @Test
    fun `renovar cobra los intereses y el plazo arranca de nuevo hoy`() = runBlocking {
        hoy = inicio.plusDays(28)
        assertTrue(vm().renovar(empenoId, esperado = 20_000) is ResultadoCobro.Hecho)
        val empeno = db.empenoDao().porId(empenoId)!!
        assertEquals("ACTIVO", empeno.estado)
        assertEquals(100_000, empeno.capital)
        assertEquals(hoy.ms(), empeno.inicioPeriodo)
        assertEquals(hoy.plusDays(30).ms(), empeno.fechaVencimiento)
        assertEquals("INTERES" to 20_000L, movimientos().last())
        // Recién renovado, vuelve a deber un mes.
        assertEquals(120_000, vm().cargar(empenoId)!!.deuda.total)
    }

    @Test
    fun `abonar cobra intereses y baja el capital`() = runBlocking {
        hoy = inicio.plusDays(10)
        assertTrue(vm().abonar(empenoId, abono = 40_000, esperado = 20_000) is ResultadoCobro.Hecho)
        val empeno = db.empenoDao().porId(empenoId)!!
        assertEquals(60_000, empeno.capital)
        assertEquals(hoy.ms(), empeno.inicioPeriodo)
        assertEquals(listOf("INTERES" to 20_000L, "ABONO" to 40_000L), movimientos().drop(1))
        assertEquals(72_000, vm().cargar(empenoId)!!.deuda.total)
    }

    @Test
    fun `un abono de todo el capital o de cero no se acepta`() = runBlocking {
        assertEquals(
            ResultadoCobro.Error("Eso es todo lo que debe: usa Pagar y entregar"),
            vm().abonar(empenoId, abono = 100_000, esperado = 20_000),
        )
        assertEquals(ResultadoCobro.Error("Escribe cuánto abona"), vm().abonar(empenoId, abono = 0, esperado = 20_000))
        assertEquals(1, movimientos().size)
    }

    @Test
    fun `pasar a venta solo despues de los dias de espera y sin plata`() = runBlocking {
        hoy = inicio.plusDays(30 + 30)
        assertFalse(vm().cargar(empenoId)!!.puedePasarAVenta)
        assertTrue(vm().pasarAVenta(empenoId) is ResultadoCobro.Error)
        hoy = inicio.plusDays(30 + 31)
        assertTrue(vm().cargar(empenoId)!!.puedePasarAVenta)
        assertTrue(vm().pasarAVenta(empenoId) is ResultadoCobro.Hecho)
        assertEquals("EN_VENTA", db.empenoDao().porId(empenoId)!!.estado)
        assertEquals(1, movimientos().size)
        // Sigue en la lista, ahora como en venta.
        assertEquals(listOf("EN_VENTA"), db.listaDao().activos().map { it.estado })
    }

    @Test
    fun `registrar la venta anota el precio y lo saca de la lista`() = runBlocking {
        hoy = inicio.plusDays(61)
        vm().pasarAVenta(empenoId)
        assertTrue(vm().registrarVenta(empenoId, precio = 180_000) is ResultadoCobro.Hecho)
        assertEquals("VENDIDO", db.empenoDao().porId(empenoId)!!.estado)
        assertEquals("VENTA" to 180_000L, movimientos().last())
        assertTrue(db.listaDao().activos().isEmpty())
    }

    @Test
    fun `un empeno entregado ya no se puede cobrar otra vez`() = runBlocking {
        vm().pagarYEntregar(empenoId, esperado = 120_000)
        assertTrue(vm().renovar(empenoId, esperado = 20_000) is ResultadoCobro.Error)
        assertTrue(vm().pagarYEntregar(empenoId, esperado = 120_000) is ResultadoCobro.Error)
        assertEquals(3, movimientos().size)
    }

    @Test
    fun `agregar fotos desde el detalle y el detalle las trae`() = runBlocking {
        val articuloId = db.empenoDao().porId(empenoId)!!.articuloId
        db.fotoDao().insertar(com.empenos.app.data.db.FotoEntidad(articuloId = articuloId, archivo = "a.jpg", fecha = 1, portada = true))

        val resultado = vm().agregarFotos(empenoId, listOf("b.jpg"))

        assertEquals(ResultadoCobro.Hecho("Foto agregada"), resultado)
        assertEquals(listOf("a.jpg", "b.jpg"), vm().cargar(empenoId)!!.fotos.map { it.archivo })
    }

    @Test
    fun `cambiar la portada desde el visor`() = runBlocking {
        val articuloId = db.empenoDao().porId(empenoId)!!.articuloId
        db.fotoDao().insertar(com.empenos.app.data.db.FotoEntidad(articuloId = articuloId, archivo = "a.jpg", fecha = 1, portada = true))
        val segunda = db.fotoDao().insertar(com.empenos.app.data.db.FotoEntidad(articuloId = articuloId, archivo = "b.jpg", fecha = 2))

        vm().ponerPortada(empenoId, segunda)

        assertEquals("b.jpg", vm().cargar(empenoId)!!.fotos.first().archivo)
    }

    @Test
    fun `no se pasa de 8 fotos desde el detalle`() = runBlocking {
        val resultado = vm().agregarFotos(empenoId, (1..9).map { "$it.jpg" })
        assertEquals(ResultadoCobro.Error("Máximo 8 fotos por artículo"), resultado)
    }

    private fun entro(r: ResultadoCobro) = (r as ResultadoCobro.Hecho).entroPlata

    @Test
    fun `renovar, abonar y pagar un empeno es plata que entra`() = runBlocking {
        assertTrue(entro(vm().renovar(empenoId, vm().cargar(empenoId)!!.deuda.interes)))
        assertTrue(entro(vm().abonar(empenoId, 40_000, vm().cargar(empenoId)!!.deuda.interes)))
        assertTrue(entro(vm().pagarYEntregar(empenoId, vm().cargar(empenoId)!!.deuda.total)))
    }

    @Test
    fun `una venta solo es plata que entra si se anota el precio`() = runBlocking {
        val empeno = db.empenoDao().porId(empenoId)!!
        db.cobroDao().aplicar(empeno.copy(estado = "EN_VENTA"), emptyList())
        assertFalse(entro(vm().registrarVenta(empenoId, null)))
        db.cobroDao().aplicar(empeno.copy(estado = "EN_VENTA"), emptyList())
        assertTrue(entro(vm().registrarVenta(empenoId, 180_000)))
    }
}
