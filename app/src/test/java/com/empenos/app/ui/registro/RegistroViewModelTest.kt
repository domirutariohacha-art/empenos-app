package com.empenos.app.ui.registro

import com.empenos.app.data.db.ArticuloDao
import com.empenos.app.data.db.ArticuloEntidad
import com.empenos.app.data.db.ClienteDao
import com.empenos.app.data.db.ClienteEntidad
import com.empenos.app.data.db.ConsultaDao
import com.empenos.app.data.db.ConsultaImeiEntidad
import com.empenos.app.data.db.EmpenoDao
import com.empenos.app.data.db.EmpenoEntidad
import com.empenos.app.red.ConsultaImeiRemota
import com.empenos.app.red.EstadoImei
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class RegistroViewModelTest {

    private lateinit var clientes: MutableList<ClienteEntidad>
    private lateinit var articulos: MutableList<ArticuloEntidad>
    private lateinit var empenos: MutableList<EmpenoEntidad>
    private lateinit var consultas: MutableList<ConsultaImeiEntidad>
    private lateinit var remota: FakeConsulta

    private val inicio = LocalDate.of(2026, 12, 13)
    private val vencimiento = LocalDate.of(2027, 1, 13)

    @Before
    fun preparar() {
        clientes = mutableListOf()
        articulos = mutableListOf()
        empenos = mutableListOf()
        consultas = mutableListOf()
        remota = FakeConsulta(EstadoImei.Limpio)
    }

    private fun vm() = RegistroViewModel(
        clienteDao = object : ClienteDao {
            override fun insertar(cliente: ClienteEntidad): Long { clientes += cliente; return clientes.size.toLong() }
        },
        articuloDao = object : ArticuloDao {
            override fun insertar(articulo: ArticuloEntidad): Long { articulos += articulo; return articulos.size.toLong() }
            override fun buscarPorImei(imei: String): ArticuloEntidad? = articulos.firstOrNull { it.imei == imei }
        },
        empenoDao = object : EmpenoDao {
            override fun insertar(empeno: EmpenoEntidad): Long { empenos += empeno; return empenos.size.toLong() }
            override fun porId(id: Long): EmpenoEntidad? = empenos.getOrNull(id.toInt() - 1)
        },
        consultaDao = object : ConsultaDao {
            override fun insertar(consulta: ConsultaImeiEntidad): Long { consultas += consulta; return consultas.size.toLong() }
            override fun ultimaPorImei(imei: String): ConsultaImeiEntidad? = consultas.lastOrNull { it.imei == imei }
        },
        consultaRemota = remota,
        ahora = { 1_000L },
    )

    private fun datos(
        tipo: String = "CELULAR",
        imei: String = "490154203237518",
        marca: String = "Samsung",
    ) = DatosRegistro(
        tipo = tipo, marca = marca, modelo = "A14", imei = imei, metodoImei = "ESCANEADO",
        valorAvaluo = 400_000, nombreCliente = "Ana", cedula = "123", telefono = "300",
        monto = 250_000, fechaInicio = inicio, fechaVencimiento = vencimiento,
    )

    @Test
    fun `no guarda si el IMEI es invalido`() = runBlocking {
        val resultado = vm().guardar(datos(imei = "49015420323751"))
        assertTrue(resultado is ResultadoGuardado.Error)
        assertTrue(articulos.isEmpty())
        assertTrue(clientes.isEmpty())
    }

    @Test
    fun `guarda con consulta pendiente cuando no hay conexion`() = runBlocking {
        remota.estado = EstadoImei.Pendiente("Sin conexión")
        val resultado = vm().guardar(datos())
        assertTrue(resultado is ResultadoGuardado.Guardado)
        assertEquals("PENDIENTE", consultas.last().estado)
        assertEquals(1, empenos.size)
    }

    @Test
    fun `robado pide confirmacion y no guarda nada`() = runBlocking {
        remota.estado = EstadoImei.Robado
        val resultado = vm().guardar(datos())
        assertEquals(ResultadoGuardado.RequiereConfirmacion(EstadoImei.Robado), resultado)
        assertTrue(articulos.isEmpty())
        assertTrue(empenos.isEmpty())
    }

    @Test
    fun `robado confirmado se guarda y queda en el historial`() = runBlocking {
        remota.estado = EstadoImei.Robado
        val resultado = vm().guardar(datos(), confirmadoPorUsuario = true)
        assertTrue(resultado is ResultadoGuardado.Guardado)
        assertEquals("ROBADO", consultas.last().estado)
        assertEquals("CONFIRMADO_POR_USUARIO", consultas.last().consultadoPor)
    }

    @Test
    fun `mora pide confirmacion`() = runBlocking {
        remota.estado = EstadoImei.BloqueadoPorMora
        val resultado = vm().guardar(datos())
        assertTrue(resultado is ResultadoGuardado.RequiereConfirmacion)
    }

    @Test
    fun `una moto se guarda sin IMEI y sin consultar`() = runBlocking {
        val resultado = vm().guardar(datos(tipo = "MOTO", imei = ""))
        assertTrue(resultado is ResultadoGuardado.Guardado)
        assertNull(articulos.single().imei)
        assertEquals(0, remota.llamadas)
    }

    @Test
    fun `rechaza vencimiento anterior al inicio`() = runBlocking {
        val malo = datos().copy(fechaVencimiento = LocalDate.of(2026, 12, 1))
        assertTrue(vm().guardar(malo) is ResultadoGuardado.Error)
        assertTrue(empenos.isEmpty())
    }

    @Test
    fun `rechaza marca vacia`() = runBlocking {
        assertTrue(vm().guardar(datos(marca = " ")) is ResultadoGuardado.Error)
    }

    private class FakeConsulta(var estado: EstadoImei) : ConsultaImeiRemota {
        var llamadas = 0
        override suspend fun consultar(imei: String): EstadoImei {
            llamadas++
            return estado
        }
    }
}
