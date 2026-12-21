package com.empenos.app.ui.registro

import com.empenos.app.domain.ConsultaRunt
import com.empenos.app.data.db.ArticuloDao
import com.empenos.app.domain.leerFichaTecnica
import com.empenos.app.data.db.ArticuloEntidad
import com.empenos.app.data.db.ClienteDao
import com.empenos.app.data.db.ClienteEntidad
import com.empenos.app.data.db.ConsultaDao
import com.empenos.app.data.db.ConsultaImeiEntidad
import com.empenos.app.data.db.EmpenoDao
import com.empenos.app.data.db.EmpenoEntidad
import com.empenos.app.data.db.CobroDao
import com.empenos.app.data.db.MovimientoEntidad
import com.empenos.app.data.db.FotoDao
import com.empenos.app.data.db.FotoEntidad
import com.empenos.app.data.db.VistaClaveEntidad
import com.empenos.app.domain.ClaveGuardada
import com.empenos.app.domain.ClaveTelefono
import com.empenos.app.seguridad.AlmacenPatron
import javax.crypto.KeyGenerator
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
    private lateinit var vistas: MutableList<VistaClaveEntidad>
    private lateinit var movs: MutableList<MovimientoEntidad>
    private var tasa = 20
    private var fotos = mutableListOf<FotoEntidad>()
    private val almacen = AlmacenPatron(KeyGenerator.getInstance("AES").apply { init(256) }.generateKey())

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
        vistas = mutableListOf()
        movs = mutableListOf()
        fotos = mutableListOf()
        tasa = 20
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
            override fun porId(id: Long): ClienteEntidad? = clientes.firstOrNull { it.id == id }
            override fun actualizar(cliente: ClienteEntidad) {
                clientes[clientes.indexOfFirst { it.id == cliente.id }] = cliente
            }
        },
        articuloDao = object : ArticuloDao {
            override fun insertar(articulo: ArticuloEntidad): Long {
                articulos += articulo.copy(id = articulos.size + 1L); return articulos.size.toLong()
            }
            override fun porId(id: Long): ArticuloEntidad? = articulos.getOrNull(id.toInt() - 1)
            override fun actualizar(articulo: ArticuloEntidad) { articulos[articulo.id.toInt() - 1] = articulo }
            override fun buscarPorImei(imei: String): ArticuloEntidad? = articulos.firstOrNull { it.imei == imei }
            override fun marcasUsadas(tipo: String): List<String> =
                articulos.filter { it.tipo == tipo }.map { it.marca }.distinct()
            override fun anotarVistaClave(vista: VistaClaveEntidad): Long { vistas += vista; return vistas.size.toLong() }
        },
        empenoDao = object : EmpenoDao {
            override fun insertar(empeno: EmpenoEntidad): Long {
                empenos += empeno.copy(id = empenos.size + 1L); return empenos.size.toLong()
            }
            override fun actualizar(empeno: EmpenoEntidad) { empenos[empeno.id.toInt() - 1] = empeno }
            override fun cambiarEstado(id: Long, estado: String) {
                empenos[id.toInt() - 1] = empenos[id.toInt() - 1].copy(estado = estado)
            }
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
        almacenClave = almacen,
        cobroDao = object : CobroDao {
            override fun insertarMovimiento(movimiento: MovimientoEntidad): Long {
                movs += movimiento.copy(id = movs.size + 1L); return movs.size.toLong()
            }
            override fun actualizarMovimiento(movimiento: MovimientoEntidad) { movs[movimiento.id.toInt() - 1] = movimiento }
            override fun actualizarEmpeno(empeno: EmpenoEntidad) { empenos[empeno.id.toInt() - 1] = empeno }
            override fun actualizarArticulo(articulo: ArticuloEntidad) { articulos[articulo.id.toInt() - 1] = articulo }
            override fun movimientos(empenoId: Long): List<MovimientoEntidad> = movs.filter { it.empenoId == empenoId }
        },
        tasaActual = { tasa },
        fotoDao = object : FotoDao {
            override fun insertar(foto: FotoEntidad): Long { fotos += foto.copy(id = fotos.size + 1L); return fotos.size.toLong() }
            override fun deArticulo(articuloId: Long) = fotos.filter { it.articuloId == articuloId }.sortedByDescending { it.portada }
            override fun portadas() = fotos.filter { it.portada }
            override fun archivos() = fotos.map { it.archivo }
            override fun ponerPortada(articuloId: Long, fotoId: Long) {
                fotos.replaceAll { if (it.articuloId == articuloId) it.copy(portada = it.id == fotoId) else it }
            }
        },
        buscarTac = { if (it.startsWith("86751306")) ModeloTac("XIAOMI", "Redmi 9A") else null },
    )

    private fun datos(
        tipo: String = "CELULAR",
        imei: String = "490154203237518",
        marca: String = "Samsung",
        cedula: String = "123",
        nombre: String = "Ana",
        telefono: String = "300",
        consultaColombia: EstadoImei? = null,
        claveNueva: ClaveNueva? = null,
        placa: String = if (tipo == "MOTO") "ABC12D" else "",
    ) = DatosRegistro(
        tipo = tipo, marca = marca, modelo = "A14", imei = imei, metodoImei = "ESCANEADO",
        valorAvaluo = 400_000, nombreCliente = nombre, cedula = cedula, telefono = telefono,
        monto = 250_000, fechaInicio = inicio, fechaVencimiento = vencimiento,
        consultaColombia = consultaColombia,
        claveNueva = claveNueva,
        placa = placa,
    )

    @Test
    fun `un empeno nuevo guarda la tasa de hoy, su capital y anota el prestamo`() = runBlocking {
        tasa = 15
        vm().guardar(datos())
        val empeno = empenos.single()
        assertEquals(15, empeno.tasa)
        assertEquals(250_000, empeno.capital)
        assertEquals(empeno.fechaInicio, empeno.inicioPeriodo)
        assertEquals(31, empeno.plazoDias)
        assertEquals(listOf("PRESTAMO" to 250_000L), movs.map { it.tipo to it.valor })
        assertEquals(1L, movs.single().empenoId)
    }

    @Test
    fun `cambiar la tasa no toca un empeno que ya existe`() = runBlocking {
        vm().guardar(datos())
        tasa = 10
        vm().guardar(datos().copy(modelo = "A15"), editando = 1)
        assertEquals(20, empenos.single().tasa)
    }

    @Test
    fun `corregir el monto antes de cualquier pago corrige tambien el prestamo`() = runBlocking {
        vm().guardar(datos())
        assertEquals(ResultadoGuardado.Guardado(1), vm().guardar(datos().copy(monto = 300_000), editando = 1))
        assertEquals(300_000, empenos.single().capital)
        assertEquals(listOf("PRESTAMO" to 300_000L), movs.map { it.tipo to it.valor })
    }

    @Test
    fun `con pagos hechos no se cambia el monto ni las fechas, el resto si`() = runBlocking {
        vm().guardar(datos())
        movs += MovimientoEntidad(id = 2, empenoId = 1, tipo = "INTERES", valor = 50_000, fecha = ahora)
        empenos[0] = empenos[0].copy(capital = 250_000, inicioPeriodo = ahora + 1)
        assertEquals(
            ResultadoGuardado.Error("Ya tiene pagos: el monto y las fechas no se pueden cambiar"),
            vm().guardar(datos().copy(monto = 300_000), editando = 1),
        )
        assertEquals(ResultadoGuardado.Guardado(1), vm().guardar(datos().copy(modelo = "A15"), editando = 1))
        assertEquals("A15", articulos.single().modelo)
        assertEquals(ahora + 1, empenos.single().inicioPeriodo)
        assertEquals(2, movs.size)
    }

    @Test
    fun `carga un empeno guardado para editarlo`() = runBlocking {
        vm().guardar(datos())
        val cargado = vm().cargar(1)!!
        assertTrue(cargado.marca.equals("Samsung", ignoreCase = true))
        assertEquals(datos().copy(marca = cargado.marca), cargado)
    }

    @Test
    fun `editar cambia los datos sin crear otro empeno`() = runBlocking {
        vm().guardar(datos())
        val resultado = vm().guardar(datos().copy(monto = 300_000, modelo = "A15"), editando = 1)
        assertEquals(ResultadoGuardado.Guardado(1), resultado)
        assertEquals(1, empenos.size)
        assertEquals(1, articulos.size)
        assertEquals(300_000L, empenos[0].monto)
        assertEquals("A15", articulos[0].modelo)
        assertEquals("ACTIVO", empenos[0].estado)
    }

    @Test
    fun `editar sin cambiar el IMEI no lo vuelve a consultar`() = runBlocking {
        vm().guardar(datos())
        val antes = remota.llamadas
        vm().guardar(datos().copy(monto = 300_000), editando = 1)
        assertEquals(antes, remota.llamadas)
        assertEquals(1, consultas.size)
    }

    @Test
    fun `editar con un IMEI robado pide confirmacion y no cambia nada`() = runBlocking {
        vm().guardar(datos())
        remota.estado = EstadoImei.Robado
        val resultado = vm().guardar(datos(imei = "356938035643809"), editando = 1)
        assertEquals(ResultadoGuardado.RequiereConfirmacion(EstadoImei.Robado), resultado)
        assertEquals("490154203237518", articulos[0].imei)
    }

    @Test
    fun `editar con otra cedula pasa el empeno a ese cliente`() = runBlocking {
        vm().guardar(datos())
        vm().guardar(datos(cedula = "999").copy(nombreCliente = "Luis"), editando = 1)
        assertEquals(2, clientes.size)
        assertEquals(2L, empenos[0].clienteId)
        assertEquals("Ana", clientes[0].nombre)
    }

    @Test
    fun `eliminar lo saca de los activos y deshacer lo devuelve`() = runBlocking {
        vm().guardar(datos())
        vm().eliminar(1)
        assertEquals("ANULADO", empenos[0].estado)
        assertNull(vm().cargar(1))
        vm().deshacerEliminar(1)
        assertEquals("ACTIVO", empenos[0].estado)
    }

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
    fun `lo que se vio en IMEI Colombia se guarda en vez de consultar al servidor`() = runBlocking {
        remota.estado = EstadoImei.Pendiente("Sin conexión")
        val resultado = vm().guardar(datos(consultaColombia = EstadoImei.Limpio))
        assertTrue(resultado is ResultadoGuardado.Guardado)
        assertEquals(0, remota.llamadas)
        assertEquals("LIMPIO", consultas.last().estado)
        assertEquals("IMEI_COLOMBIA", consultas.last().consultadoPor)
    }

    @Test
    fun `reportado en IMEI Colombia pide confirmacion y no guarda nada`() = runBlocking {
        val resultado = vm().guardar(datos(consultaColombia = EstadoImei.Robado))
        assertEquals(ResultadoGuardado.RequiereConfirmacion(EstadoImei.Robado), resultado)
        assertTrue(empenos.isEmpty())
    }

    @Test
    fun `reportado en IMEI Colombia y confirmado queda como robado`() = runBlocking {
        val resultado = vm().guardar(datos(consultaColombia = EstadoImei.Robado), confirmadoPorUsuario = true)
        assertTrue(resultado is ResultadoGuardado.Guardado)
        assertEquals("ROBADO", consultas.last().estado)
        assertEquals("IMEI_COLOMBIA", consultas.last().consultadoPor)
    }

    @Test
    fun `guarda la clave del telefono cifrada, nunca en texto`() = runBlocking {
        val pin = ClaveGuardada(ClaveTelefono.Pin("4821"), probada = true)
        vm().guardar(datos(claveNueva = ClaveNueva(pin)))
        val articulo = articulos.single()
        assertEquals("PIN", articulo.tipoBloqueo)
        assertTrue(articulo.patronCifrado != null && articulo.patronIv != null)
        assertTrue(!String(articulo.patronCifrado!!, Charsets.ISO_8859_1).contains("4821"))
    }

    @Test
    fun `ver la clave la descifra y deja anotado cuando se vio`() = runBlocking {
        val patron = ClaveGuardada(ClaveTelefono.Patron(listOf(0, 4, 8, 5)), probada = false)
        val id = (vm().guardar(datos(claveNueva = ClaveNueva(patron))) as ResultadoGuardado.Guardado).empenoId
        assertEquals(VistaClave.Mostrar(patron), vm().verClave(id))
        assertEquals(1, vistas.size)
        assertEquals(articulos.single().id, vistas.single().articuloId)
    }

    @Test
    fun `sin clave no hay nada que ver ni que anotar`() = runBlocking {
        val id = (vm().guardar(datos()) as ResultadoGuardado.Guardado).empenoId
        assertEquals("NINGUNO", articulos.single().tipoBloqueo)
        assertEquals(VistaClave.SinClave, vm().verClave(id))
        assertTrue(vistas.isEmpty())
    }

    @Test
    fun `una clave mal escrita no deja guardar`() = runBlocking {
        val corto = ClaveGuardada(ClaveTelefono.Pin("12"), probada = false)
        val resultado = vm().guardar(datos(claveNueva = ClaveNueva(corto)))
        assertEquals(ResultadoGuardado.Error("El PIN debe tener al menos 4 números"), resultado)
        assertTrue(empenos.isEmpty())
    }

    @Test
    fun `al corregir sin tocar la clave se conserva, y se puede quitar`() = runBlocking {
        val pin = ClaveGuardada(ClaveTelefono.Pin("4821"), probada = true)
        val id = (vm().guardar(datos(claveNueva = ClaveNueva(pin))) as ResultadoGuardado.Guardado).empenoId
        vm().guardar(datos(marca = "Xiaomi"), editando = id)
        assertEquals(VistaClave.Mostrar(pin), vm().verClave(id))
        vm().guardar(datos(claveNueva = ClaveNueva(null)), editando = id)
        assertEquals(VistaClave.SinClave, vm().verClave(id))
    }

    @Test
    fun `una moto no guarda clave de telefono`() = runBlocking {
        val pin = ClaveGuardada(ClaveTelefono.Pin("4821"), probada = true)
        vm().guardar(datos(tipo = "MOTO", imei = "", claveNueva = ClaveNueva(pin)))
        assertEquals("NINGUNO", articulos.single().tipoBloqueo)
        assertNull(articulos.single().patronCifrado)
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
    fun `se guarda sin cedula`() = runBlocking {
        val resultado = vm().guardar(datos(tipo = "MOTO", imei = "", cedula = ""))
        assertTrue(resultado !is ResultadoGuardado.Error)
        assertEquals(1, empenos.size)
    }

    @Test
    fun `dos clientes sin cedula quedan cada uno con su nombre`() = runBlocking {
        val vm = vm()
        vm.guardar(datos(tipo = "MOTO", imei = "", cedula = "", nombre = "Ana"))
        vm.guardar(datos(tipo = "MOTO", imei = "", cedula = "", nombre = "Luis"))
        assertEquals(listOf("Ana", "Luis"), clientes.map { it.nombre })
        assertEquals(listOf(1L, 2L), empenos.map { it.clienteId })
    }

    @Test
    fun `corregir un empeno sin cedula no crea otro cliente y le cambia el nombre`() = runBlocking {
        vm().guardar(datos(cedula = "", nombre = "Ana"))
        vm().guardar(datos(cedula = "", nombre = "Ana María"), editando = 1)
        assertEquals(1, clientes.size)
        assertEquals("Ana María", clientes[0].nombre)
        assertEquals(1L, empenos[0].clienteId)
    }

    @Test
    fun `una cedula en blanco no trae a nadie como cliente conocido`() = runBlocking {
        val vm = vm()
        vm.guardar(datos(tipo = "MOTO", imei = "", cedula = ""))
        assertNull(vm.buscarCliente(""))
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

    @Test
    fun `guarda las fotos con el articulo y la primera es portada`() = runBlocking {
        vm().guardar(datos().copy(fotosNuevas = listOf("a.jpg", "b.jpg")))
        assertEquals(listOf("a.jpg", "b.jpg"), fotos.map { it.archivo })
        assertEquals(listOf(true, false), fotos.map { it.portada })
        assertEquals(setOf(articulos.single().id), fotos.map { it.articuloId }.toSet())
    }

    @Test
    fun `al corregir agrega fotos sin quitar las que habia`() = runBlocking {
        vm().guardar(datos().copy(fotosNuevas = listOf("a.jpg")))
        vm().guardar(datos().copy(fotosNuevas = listOf("c.jpg")), editando = 1)
        assertEquals(listOf("a.jpg", "c.jpg"), fotos.map { it.archivo })
        assertEquals(1, fotos.count { it.portada })
        assertEquals(listOf("a.jpg", "c.jpg"), vm().fotos(1).sortedBy { it.id }.map { it.archivo })
    }

    @Test
    fun `no deja pasar de 8 fotos`() = runBlocking {
        vm().guardar(datos().copy(fotosNuevas = (1..6).map { "$it.jpg" }))
        val resultado = vm().guardar(datos().copy(fotosNuevas = listOf("x.jpg", "y.jpg", "z.jpg")), editando = 1)
        assertEquals(ResultadoGuardado.Error("Máximo 8 fotos por artículo"), resultado)
        assertEquals(6, fotos.size)
    }

    @Test
    fun `una moto no guarda la ficha tecnica ni la foto de referencia de un celular`() = runBlocking {
        val ficha = listOf("Chipset" to "Mediatek Dimensity 7300")
        vm().guardar(datos(tipo = "MOTO", imei = "").copy(fichaTecnica = ficha, imagenReferencia = "modelo.jpg"))
        assertEquals(null, articulos.single().fichaTecnica)
        assertEquals(null, articulos.single().imagenReferencia)
    }

    @Test
    fun `guarda la ficha tecnica con el articulo`() = runBlocking {
        val ficha = listOf("Chipset" to "Mediatek Dimensity 7300", "Batería" to "Li-Po, 5200 mah")
        vm().guardar(datos().copy(fichaTecnica = ficha))
        assertEquals(ficha, leerFichaTecnica(articulos.single().fichaTecnica))
    }

    @Test
    fun `al corregir sin ficha nueva deja la que tenia`() = runBlocking {
        val ficha = listOf("Chipset" to "Mediatek Dimensity 7300")
        vm().guardar(datos().copy(fichaTecnica = ficha))
        vm().guardar(datos(), editando = 1)
        assertEquals(ficha, leerFichaTecnica(articulos.single().fichaTecnica))
    }

    @Test
    fun `al corregir se ve la ficha que se guardo`() = runBlocking {
        val ficha = listOf("Chipset" to "Mediatek Dimensity 7300")
        vm().guardar(datos().copy(fichaTecnica = ficha))
        assertEquals(ficha, vm().fichaTecnica(1))
        assertEquals(emptyList<Pair<String, String>>(), vm().fichaTecnica(99))
    }

    @Test
    fun `guarda la imagen de referencia y al corregir sin otra la deja`() = runBlocking {
        vm().guardar(datos().copy(imagenReferencia = "modelo.jpg"))
        assertEquals("modelo.jpg", articulos.single().imagenReferencia)
        vm().guardar(datos(), editando = 1)
        assertEquals("modelo.jpg", articulos.single().imagenReferencia)
        assertEquals("modelo.jpg", vm().imagenReferencia(1))
        vm().guardar(datos().copy(imagenReferencia = "otra.jpg"), editando = 1)
        assertEquals("otra.jpg", articulos.single().imagenReferencia)
    }

    @Test
    fun `una moto sin placa o con placa mal escrita no se guarda`() = runBlocking {
        assertEquals(ResultadoGuardado.Error("Falta la placa de la moto"), vm().guardar(datos(tipo = "MOTO", imei = "", placa = "")))
        assertEquals(
            ResultadoGuardado.Error("La placa de moto es como ABC12D"),
            vm().guardar(datos(tipo = "MOTO", imei = "", placa = "AB12")),
        )
        assertEquals(0, articulos.size)
    }

    @Test
    fun `guarda placa, motor, chasis y lo que salio en el RUNT de la moto`() = runBlocking {
        vm().guardar(
            datos(tipo = "MOTO", imei = "", placa = " abc-12d ").copy(
                numeroMotor = " jc52e1234567 ",
                numeroChasis = "9c2jc5210pr123456",
                consultaRunt = ConsultaRunt.CON_ALERTAS,
            )
        )
        val articulo = articulos.single()
        assertEquals("ABC12D", articulo.placa)
        assertEquals("JC52E1234567", articulo.numeroMotor)
        assertEquals("9C2JC5210PR123456", articulo.numeroChasis)
        assertEquals("CON_ALERTAS", articulo.consultaRunt)
        assertEquals(DatosMoto("ABC12D", "JC52E1234567", "9C2JC5210PR123456", ConsultaRunt.CON_ALERTAS), vm().datosMoto(1))
    }

    @Test
    fun `al corregir sin consultar otra vez el RUNT deja lo que habia`() = runBlocking {
        vm().guardar(datos(tipo = "MOTO", imei = "").copy(consultaRunt = ConsultaRunt.SIN_PROBLEMAS))
        vm().guardar(datos(tipo = "MOTO", imei = ""), editando = 1)
        assertEquals("SIN_PROBLEMAS", articulos.single().consultaRunt)
        vm().guardar(datos(tipo = "MOTO", imei = "", placa = "XYZ98A"), editando = 1)
        assertEquals(null, articulos.single().consultaRunt)
    }

    @Test
    fun `un celular no guarda datos de moto`() = runBlocking {
        vm().guardar(datos(placa = "ABC12D").copy(numeroMotor = "123", consultaRunt = ConsultaRunt.SIN_PROBLEMAS))
        val articulo = articulos.single()
        assertEquals(null, articulo.placa)
        assertEquals(null, articulo.numeroMotor)
        assertEquals(null, articulo.consultaRunt)
    }
}
