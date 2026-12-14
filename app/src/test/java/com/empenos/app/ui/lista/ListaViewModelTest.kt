package com.empenos.app.ui.lista

import com.empenos.app.data.db.FilaCruda
import com.empenos.app.data.db.ListaDao
import com.empenos.app.domain.Alerta
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ListaViewModelTest {

    private val hoy = LocalDate.of(2026, 12, 13)

    private fun milis(fecha: LocalDate) = fecha.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private val filas = listOf(
        // Vigente (vence en 2027-03-01)
        FilaCruda(1, milis(LocalDate.of(2027, 3, 1)), 100_000, "CELULAR", "Motorola", "G20", "490154203237518", "Luis Pérez", "555"),
        // Vencido (venció el 2026-12-10)
        FilaCruda(2, milis(LocalDate.of(2026, 12, 10)), 80_000, "MOTO", "Yamaha", "FZ", null, "María Gómez", "123"),
        // Próximo a vencer (vence el 2026-12-18)
        FilaCruda(3, milis(LocalDate.of(2026, 12, 18)), 50_000, "BICICLETA", "Ghost", "Tour", null, "Ana Ruiz", "999"),
    )

    private fun vm(): ListaViewModel = ListaViewModel(
        listaDao = object : ListaDao {
            override fun activos(): List<FilaCruda> = filas
        },
        hoy = { hoy },
    )

    @Test
    fun `muestra primero los vencidos`() = runBlocking {
        val vm = vm()
        vm.cargar()
        assertEquals(Alerta.VENCIDO, vm.empenos.value.first().alerta)
    }

    @Test
    fun `ordena vencidos, luego proximos a vencer y luego vigentes`() = runBlocking {
        val vm = vm()
        vm.cargar()
        assertEquals(
            listOf(Alerta.VENCIDO, Alerta.PROXIMO_VENCIMIENTO, Alerta.NINGUNA),
            vm.empenos.value.map { it.alerta },
        )
    }

    @Test
    fun `incluye el monto prestado y el tipo de articulo`() = runBlocking {
        val vm = vm()
        vm.cargar()
        val vencido = vm.empenos.value.first()
        assertEquals(80_000L, vencido.monto)
        assertEquals("MOTO", vencido.tipo)
    }

    @Test
    fun `trae la marca sola para buscar su logo`() = runBlocking {
        val vm = vm()
        vm.cargar()
        assertEquals("Yamaha", vm.empenos.value.first().marca)
    }

    @Test
    fun `describe el articulo con tipo, marca y modelo`() = runBlocking {
        val vm = vm()
        vm.cargar()
        assertEquals("MOTO Yamaha FZ", vm.empenos.value.first().descripcion)
    }

    @Test
    fun `busca por cedula`() = runBlocking {
        val vm = vm()
        vm.cargar("123")
        assertEquals(listOf(2L), vm.empenos.value.map { it.id })
    }

    @Test
    fun `busca por IMEI`() = runBlocking {
        val vm = vm()
        vm.cargar("490154203237518")
        assertEquals(listOf(1L), vm.empenos.value.map { it.id })
    }

    @Test
    fun `busca por numero de tiquete incluye ese tiquete`() = runBlocking {
        val vm = vm()
        vm.cargar("3")
        // "3" también aparece dentro de otros IMEI y cédulas, así que solo exigimos que esté el tiquete 3.
        assertTrue(vm.empenos.value.map { it.id }.contains(3L))
    }

    @Test
    fun `busca por nombre sin importar mayusculas`() = runBlocking {
        val vm = vm()
        vm.cargar("luis pÉREZ")
        assertEquals(listOf(1L), vm.empenos.value.map { it.id })
    }

    @Test
    fun `busqueda sin coincidencias deja la lista vacia`() = runBlocking {
        val vm = vm()
        vm.cargar("no existe")
        assertEquals(emptyList<Long>(), vm.empenos.value.map { it.id })
    }
}
