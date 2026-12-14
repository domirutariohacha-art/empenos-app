package com.empenos.app.ui.registro

import com.empenos.app.data.db.ArticuloDao
import com.empenos.app.data.db.ArticuloEntidad
import com.empenos.app.data.db.ClienteDao
import com.empenos.app.data.db.ClienteEntidad
import com.empenos.app.data.db.ConsultaDao
import com.empenos.app.data.db.ConsultaImeiEntidad
import com.empenos.app.data.db.EmpenoDao
import com.empenos.app.data.db.EmpenoEntidad
import com.empenos.app.domain.ModeloTac
import com.empenos.app.red.ConsultaImeiRemota
import com.empenos.app.red.EstadoImei
import com.empenos.app.red.ResultadoFoto
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class RegistroViewModelTest {

    private lateinit var clientes: MutableList<ClienteEntidad>
    private lateinit var articulos: MutableList<ArticuloEntidad>
    private lateinit var empenos: MutableList<EmpenoEntidad>
    private lateinit var consultas: MutableList<ConsultaImeiEntidad>
    private lateinit var remota: FakeConsulta

    private val inicio = LocalDate.of(2026, 12, 13)
    private val vencimiento = LocalDate.of(2027, 1, 13)
    private var foto: ResultadoFoto = ResultadoFoto.Leido("", "")
    private var ahora = inicio.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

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
            override fun insertar(cliente: ClienteEntidad): Long {
                val id = clientes.size + 1L
                clientes += cliente.copy(id = id)
                return id
            }
            override fun porCedula(cedula: String): ClienteEntidad? = clientes.firstOrNull { it.cedula == cedula }
            override fun actualizar(cliente: ClienteEntidad) {
                clientes[clientes.indexOfFirst { it.id == cliente.id }] = cliente
            }
        },
        articuloDao = object : ArticuloDao {
            override fun insertar(articulo: ArticuloEntidad): Long { articulos += articulo; return articulos.size.toLong() }
            override fun buscarPorImei(imei: String): ArticuloEntidad? = articulos.firstOrNull { it.imei == imei }
            override fun marcasUsadas(tipo: String): List<String> =
                articulos.filter { it.tipo == tipo }.map { it.marca }.distinct()
        },
        empenoDao = object : EmpenoDao {
            override fun insertar(empeno: EmpenoEntidad): Long { empenos += empeno; return empenos.size.toLong() }
            override fun porId(id: Long): EmpenoEntidad? = empenos.getOrNull(id.toInt() - 1)
            override fun vencimientosActivos(clienteId: Long): List<Long> =
                empenos.filter { it.clienteId == clienteId && it.estado == "ACTIVO" }.map { it.fechaVencimiento }
            override fun totalPorCliente(clienteId: Long): Int = empenos.count { it.clienteId == clienteId }
        },
        consultaDao = object : ConsultaDao {
            override fun insertar(consulta: ConsultaImeiEntidad): Long { consultas += consulta; return consultas.size.toLong() }
            override fun ultimaPorImei(imei: String): ConsultaImeiEntidad? = consultas.lastOrNull { it.imei == imei }
        },
        consultaRemota = remota,
        ahora = { ahora },
        lecturaFoto = { _, _ -> foto },
        buscarTac = { if (it.startsWith("86751306")) ModeloTac("XIAOMI", "Redmi 9A") else null },
    )

    private fun datos(
        tipo: String = "CELULAR",
        imei: String = "490154203237518",
        marca: String = "Samsung",
        cedula: String = "123",
        telefono: String = "300",
    ) = DatosRegistro(
        tipo = tipo, marca = marca, modelo = "A14", imei = imei, metodoImei = "ESCANEADO",
        valorAvaluo = 400_000, nombreCliente = "Ana", cedula = cedula, telefono = telefono,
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

    @Test
    fun `si la cedula ya existe usa el mismo cliente`() = runBlocking {
        val vm = vm()
        vm.guardar(datos(tipo = "MOTO", imei = ""))
        vm.guardar(datos(tipo = "MOTO", imei = ""))
        assertEquals(1, clientes.size)
        assertEquals(listOf(1L, 1L), empenos.map { it.clienteId })
    }

    @Test
    fun `actualiza el telefono de un cliente que ya vino`() = runBlocking {
        val vm = vm()
        vm.guardar(datos(tipo = "MOTO", imei = "", telefono = "300"))
        vm.guardar(datos(tipo = "MOTO", imei = "", telefono = "3105550000"))
        assertEquals("3105550000", clientes.single().telefono)
    }

    @Test
    fun `un telefono vacio no borra el que ya tenia`() = runBlocking {
        val vm = vm()
        vm.guardar(datos(tipo = "MOTO", imei = "", telefono = "300"))
        vm.guardar(datos(tipo = "MOTO", imei = "", telefono = ""))
        assertEquals("300", clientes.single().telefono)
    }

    @Test
    fun `busca un cliente conocido con su historial`() = runBlocking {
        val vm = vm()
        vm.guardar(datos(tipo = "MOTO", imei = ""))
        // Un segundo empeño que ya venció: se guarda con fechas pasadas.
        vm.guardar(
            datos(tipo = "MOTO", imei = "").copy(
                fechaInicio = inicio.minusDays(40),
                fechaVencimiento = inicio.minusDays(10),
            )
        )
        val conocido = vm.buscarCliente("123")!!
        assertEquals("Ana", conocido.nombre)
        assertEquals("300", conocido.telefono)
        assertEquals(2, conocido.activos)
        assertEquals(1, conocido.vencidos)
        assertEquals(2, conocido.total)
    }

    @Test
    fun `una cedula nueva no es cliente conocido`() = runBlocking {
        assertNull(vm().buscarCliente("999"))
    }

    @Test
    fun `las marcas usadas salen en las sugerencias`() = runBlocking {
        val vm = vm()
        vm.guardar(datos(tipo = "MOTO", imei = "", marca = "Kymco"))
        assertEquals("Kymco", vm.marcasUsadas("MOTO").first())
    }

    @Test
    fun `guarda la marca bien escrita`() = runBlocking {
        vm().guardar(datos(marca = "samsung "))
        assertEquals("Samsung", articulos.single().marca)
    }

    @Test
    fun `la foto deja la marca bien escrita y el modelo como viene`() = runBlocking {
        foto = ResultadoFoto.Leido("SAMSUNG", "Galaxy A15")
        assertEquals(ResultadoFoto.Leido("Samsung", "Galaxy A15"), vm().leerFoto(ByteArray(10), "CELULAR"))
    }

    @Test
    fun `la foto usa como se escribio antes una marca ya registrada`() = runBlocking {
        val vm = vm()
        vm.guardar(datos(tipo = "MOTO", imei = "", marca = "Kymco"))
        foto = ResultadoFoto.Leido("KYMCO", "")
        assertEquals(ResultadoFoto.Leido("Kymco", ""), vm.leerFoto(ByteArray(10), "MOTO"))
    }

    @Test
    fun `si la foto no se pudo leer lo devuelve igual`() = runBlocking {
        foto = ResultadoFoto.NoLeido("Sin conexión")
        assertEquals(ResultadoFoto.NoLeido("Sin conexión"), vm().leerFoto(ByteArray(10), "CELULAR"))
    }

    @Test
    fun `reconoce el modelo por el IMEI y deja la marca bien escrita`() = runBlocking {
        assertEquals(ModeloTac("Xiaomi", "Redmi 9A"), vm().modeloPorImei("86751306"))
        assertNull(vm().modeloPorImei("12345678"))
    }

    private class FakeConsulta(var estado: EstadoImei) : ConsultaImeiRemota {
        var llamadas = 0
        override suspend fun consultar(imei: String): EstadoImei {
            llamadas++
            return estado
        }
    }
}
