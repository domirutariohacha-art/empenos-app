package com.empenos.app.ui.registro

import com.empenos.app.domain.ConsultaRunt
import com.empenos.app.domain.normalizarPlaca
import com.empenos.app.domain.normalizarSerie
import com.empenos.app.domain.problemaPlacaMoto
import com.empenos.app.data.db.ArticuloDao
import com.empenos.app.data.db.ArticuloEntidad
import com.empenos.app.data.db.ClienteDao
import com.empenos.app.data.db.ClienteEntidad
import com.empenos.app.data.db.ConsultaDao
import com.empenos.app.data.db.ConsultaImeiEntidad
import com.empenos.app.data.db.EmpenoDao
import com.empenos.app.data.db.EmpenoEntidad
import com.empenos.app.domain.Alerta
import com.empenos.app.domain.Imei
import com.empenos.app.domain.ModeloTac
import com.empenos.app.domain.escribirFichaTecnica
import com.empenos.app.domain.leerFichaTecnica
import com.empenos.app.domain.estadoAlerta
import com.empenos.app.domain.normalizarMarca
import com.empenos.app.domain.Resultado
import com.empenos.app.domain.ResultadoImei
import com.empenos.app.domain.validarFechas
import com.empenos.app.red.ConsultaImeiRemota
import com.empenos.app.red.EstadoImei
import com.empenos.app.data.db.VistaClaveEntidad
import com.empenos.app.data.db.CobroDao
import com.empenos.app.data.db.MovimientoEntidad
import com.empenos.app.data.db.FotoDao
import com.empenos.app.data.db.FotoEntidad
import com.empenos.app.fotos.MAXIMO_FOTOS
import java.time.temporal.ChronoUnit
import com.empenos.app.domain.ClaveGuardada
import com.empenos.app.seguridad.AlmacenPatron
import com.empenos.app.seguridad.PatronCifrado
import com.empenos.app.red.LecturaFoto
import com.empenos.app.red.ResultadoFoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DatosRegistro(
    val tipo: String,
    val marca: String,
    val modelo: String,
    val imei: String,
    val metodoImei: String,
    val valorAvaluo: Long,
    val nombreCliente: String,
    val cedula: String,
    val telefono: String,
    val monto: Long,
    val fechaInicio: LocalDate,
    val fechaVencimiento: LocalDate,
    /** Lo que la persona vio al consultar el IMEI en imeicolombia.com.co; null si no consultó ahí. */
    val consultaColombia: EstadoImei? = null,
    /** La clave del teléfono que se escribió ahora; null deja la que tenía (o ninguna si es nuevo). */
    val claveNueva: ClaveNueva? = null,
    /** Nombres de las fotos tomadas ahora (ya en la carpeta de fotos), en el orden en que se tomaron. */
    val fotosNuevas: List<String> = emptyList(),
    /** Ficha técnica traída de imei.info ahora; null deja la que tenía. */
    val fichaTecnica: List<Pair<String, String>>? = null,
    /** Imagen del modelo ya guardada en la carpeta de fotos; null deja la que tenía. */
    val imagenReferencia: String? = null,
    /** Solo motos. */
    val placa: String = "",
    val numeroMotor: String = "",
    val numeroChasis: String = "",
    /** Lo que se vio en el RUNT ahora; null deja lo que tenía si la placa no cambió. */
    val consultaRunt: ConsultaRunt? = null,
)

/** Datos de una moto guardada, para el detalle y para corregir. */
data class DatosMoto(val placa: String, val numeroMotor: String?, val numeroChasis: String?, val consultaRunt: ConsultaRunt?)

/** Clave escrita en el formulario. Con [clave] null se quita la que tenía. */
data class ClaveNueva(val clave: ClaveGuardada?)

/** Lo que sale al pedir ver la clave de un teléfono empeñado. */
sealed interface VistaClave {
    data class Mostrar(val clave: ClaveGuardada) : VistaClave
    data object SinClave : VistaClave

    /** Se guardó en otro teléfono (copia de seguridad) o no se pudo descifrar. */
    data object NoSePuedeLeer : VistaClave
}

sealed interface ResultadoGuardado {
    data class Guardado(val empenoId: Long) : ResultadoGuardado
    data class Error(val motivo: String) : ResultadoGuardado

    /** El IMEI aparece robado o con mora: no se guarda hasta que el usuario lo confirme. */
    data class RequiereConfirmacion(val estado: EstadoImei) : ResultadoGuardado
}

/** Un cliente que ya vino antes, con lo que tiene pendiente. */
data class ClienteConocido(
    val nombre: String,
    val telefono: String,
    val activos: Int,
    val vencidos: Int,
    val total: Int,
)

/**
 * Guarda un empeño completo: cliente, artículo, consulta del IMEI y empeño.
 * Si el teléfono está robado o bloqueado, exige una confirmación explícita y la deja registrada.
 */
class RegistroViewModel(
    private val clienteDao: ClienteDao,
    private val articuloDao: ArticuloDao,
    private val empenoDao: EmpenoDao,
    private val consultaDao: ConsultaDao,
    private val consultaRemota: ConsultaImeiRemota,
    private val ahora: () -> Long = System::currentTimeMillis,
    private val lecturaFoto: LecturaFoto? = null,
    private val buscarTac: (String) -> ModeloTac? = { null },
    private val almacenClave: AlmacenPatron? = null,
    private val cobroDao: CobroDao? = null,
    /** La tasa mensual que puso el dueño en Ajustes; cada empeño nuevo guarda la de ese día. */
    private val tasaActual: () -> Int = { 20 },
    private val fotoDao: FotoDao? = null,
) {

    /**
     * Guarda un empeño nuevo o, con [editando], corrige uno que ya existe (mismo número de tiquete).
     * Al corregir, el IMEI solo se vuelve a consultar si cambió.
     */
    suspend fun guardar(
        datos: DatosRegistro,
        confirmadoPorUsuario: Boolean = false,
        editando: Long? = null,
    ): ResultadoGuardado = withContext(Dispatchers.IO) {
        validarCampos(datos)?.let { return@withContext ResultadoGuardado.Error(it) }
        val fechas = validarFechas(datos.fechaInicio, datos.fechaVencimiento)
        if (fechas is Resultado.Error) return@withContext ResultadoGuardado.Error(fechas.motivo)

        val anterior = editando?.let { id ->
            val empeno = empenoDao.porId(id)?.takeIf { it.estado == ESTADO_ACTIVO }
            val articulo = empeno?.let { articuloDao.porId(it.articuloId) }
            if (empeno == null || articulo == null) {
                return@withContext ResultadoGuardado.Error("Ese empeño ya no existe")
            }
            empeno to articulo
        }
        // Con pagos hechos, lo que pesa en la plata (monto y fechas) ya no se corrige: solo los datos.
        val movimientosPrevios = anterior?.let { cobroDao?.movimientos(it.first.id) }.orEmpty()
        val conPagos = movimientosPrevios.any { it.tipo != MOV_PRESTAMO }
        if (anterior != null && conPagos) {
            val viejo = anterior.first
            if (datos.monto != viejo.monto || datos.fechaInicio.aMillis() != viejo.fechaInicio ||
                datos.fechaVencimiento.aMillis() != viejo.fechaVencimiento
            ) {
                return@withContext ResultadoGuardado.Error("Ya tiene pagos: el monto y las fechas no se pueden cambiar")
            }
        }

        val fotosPrevias = anterior?.let { fotoDao?.deArticulo(it.second.id) }.orEmpty()
        if (fotosPrevias.size + datos.fotosNuevas.size > MAXIMO_FOTOS) {
            return@withContext ResultadoGuardado.Error("Máximo $MAXIMO_FOTOS fotos por artículo")
        }

        val esCelular = datos.tipo == TIPO_CELULAR
        val esMoto = datos.tipo == TIPO_MOTO
        val placa = normalizarPlaca(datos.placa).takeIf { esMoto }
        val nuevaClave = datos.claveNueva?.clave?.takeIf { esCelular }
        nuevaClave?.clave?.problema()?.let { return@withContext ResultadoGuardado.Error(it) }
        if (nuevaClave != null && almacenClave == null) {
            return@withContext ResultadoGuardado.Error("No se pudo guardar la clave del teléfono")
        }
        var imeiLimpio: String? = null
        var estado: EstadoImei? = null
        if (esCelular) {
            when (val imei = Imei.validar(datos.imei)) {
                is ResultadoImei.Invalido -> return@withContext ResultadoGuardado.Error(imei.motivo)
                is ResultadoImei.Valido -> imeiLimpio = imei.imei
            }
            if (imeiLimpio != anterior?.second?.imei) {
                val consulta = datos.consultaColombia ?: consultaRemota.consultar(imeiLimpio!!)
                val bloqueado = consulta is EstadoImei.Robado || consulta is EstadoImei.BloqueadoPorMora
                if (bloqueado && !confirmadoPorUsuario) {
                    return@withContext ResultadoGuardado.RequiereConfirmacion(consulta)
                }
                estado = consulta
            }
        }

        val momento = ahora()
        val cifrada = nuevaClave?.let { almacenClave!!.cifrarTexto(it.aTexto()) }
        val tipoBloqueo = nuevaClave?.clave?.tipo ?: TIPO_BLOQUEO_NINGUNO
        // Al corregir sin tocar la clave, se deja la que tenía (si sigue siendo celular).
        val conservarClave = datos.claveNueva == null && esCelular && anterior != null
        val clienteId = guardarCliente(datos, anterior?.first?.clienteId)
        val marca = normalizarMarca(datos.marca, datos.tipo, articuloDao.marcasUsadas(datos.tipo))
        val articulo = ArticuloEntidad(
            tipo = datos.tipo,
            marca = marca,
            modelo = datos.modelo,
            imei = imeiLimpio,
            metodoImei = if (esCelular) datos.metodoImei else METODO_NINGUNO,
            valorAvaluo = datos.valorAvaluo,
            tipoBloqueo = tipoBloqueo,
            patronCifrado = cifrada?.datos,
            patronIv = cifrada?.iv,
            creadoEn = momento,
            fichaTecnica = datos.fichaTecnica?.takeIf { esCelular }?.let(::escribirFichaTecnica),
            imagenReferencia = datos.imagenReferencia?.takeIf { esCelular },
            placa = placa,
            numeroMotor = normalizarSerie(datos.numeroMotor).takeIf { esMoto },
            numeroChasis = normalizarSerie(datos.numeroChasis).takeIf { esMoto },
            consultaRunt = datos.consultaRunt?.name?.takeIf { esMoto },
        )
        val articuloId = if (anterior == null) {
            articuloDao.insertar(articulo)
        } else {
            val viejo = anterior.second
            articuloDao.actualizar(
                articulo.copy(
                    id = viejo.id,
                    tipoBloqueo = if (conservarClave) viejo.tipoBloqueo else articulo.tipoBloqueo,
                    patronCifrado = if (conservarClave) viejo.patronCifrado else articulo.patronCifrado,
                    patronIv = if (conservarClave) viejo.patronIv else articulo.patronIv,
                    creadoEn = viejo.creadoEn,
                    fichaTecnica = if (datos.fichaTecnica == null) viejo.fichaTecnica else articulo.fichaTecnica,
                    imagenReferencia = datos.imagenReferencia ?: viejo.imagenReferencia,
                    // Sin consultar otra vez, vale lo de antes solo si es la misma placa.
                    consultaRunt = articulo.consultaRunt
                        ?: viejo.consultaRunt.takeIf { esMoto && viejo.placa == placa },
                )
            )
            viejo.id
        }
        datos.fotosNuevas.forEachIndexed { i, archivo ->
            fotoDao?.insertar(
                FotoEntidad(
                    articuloId = articuloId,
                    archivo = archivo,
                    fecha = momento + i,
                    portada = i == 0 && fotosPrevias.none { it.portada },
                )
            )
        }
        if (imeiLimpio != null && estado != null) {
            val quienConfirma = if (datos.consultaColombia != null) CONSULTA_IMEI_COLOMBIA else if (confirmadoPorUsuario && estado is EstadoImei.Robado ||
                confirmadoPorUsuario && estado is EstadoImei.BloqueadoPorMora
            ) CONFIRMADO_POR_USUARIO else CONSULTA_AUTOMATICA
            consultaDao.insertar(
                ConsultaImeiEntidad(
                    imei = imeiLimpio,
                    estado = etiqueta(estado),
                    fechaHora = momento,
                    consultadoPor = quienConfirma,
                    metodoImei = datos.metodoImei,
                )
            )
        }
        val empeno = EmpenoEntidad(
            articuloId = articuloId,
            clienteId = clienteId,
            monto = datos.monto,
            fechaInicio = datos.fechaInicio.aMillis(),
            fechaVencimiento = datos.fechaVencimiento.aMillis(),
            estado = ESTADO_ACTIVO,
            tasa = anterior?.first?.tasa ?: tasaActual(),
            capital = datos.monto,
            inicioPeriodo = datos.fechaInicio.aMillis(),
            plazoDias = ChronoUnit.DAYS.between(datos.fechaInicio, datos.fechaVencimiento).toInt(),
        )
        val empenoId = if (anterior == null) {
            val id = empenoDao.insertar(empeno)
            cobroDao?.insertarMovimiento(
                MovimientoEntidad(empenoId = id, tipo = MOV_PRESTAMO, valor = datos.monto, fecha = empeno.fechaInicio)
            )
            id
        } else if (conPagos) {
            // Solo cambian el artículo y el cliente; la plata del empeño queda como está.
            empenoDao.actualizar(anterior.first.copy(articuloId = articuloId, clienteId = clienteId))
            anterior.first.id
        } else {
            empenoDao.actualizar(empeno.copy(id = anterior.first.id))
            // Todavía sin pagos: es el mismo préstamo con el valor bien escrito.
            movimientosPrevios.firstOrNull { it.tipo == MOV_PRESTAMO }?.let {
                cobroDao?.actualizarMovimiento(it.copy(valor = datos.monto, fecha = empeno.fechaInicio))
            }
            anterior.first.id
        }
        ResultadoGuardado.Guardado(empenoId)
    }

    /** Los datos de un empeño activo, para llenar el formulario al corregirlo. Null si no existe o se eliminó. */
    suspend fun cargar(id: Long): DatosRegistro? = withContext(Dispatchers.IO) {
        val empeno = empenoDao.porId(id)?.takeIf { it.estado == ESTADO_ACTIVO } ?: return@withContext null
        val articulo = articuloDao.porId(empeno.articuloId) ?: return@withContext null
        val cliente = clienteDao.porId(empeno.clienteId) ?: return@withContext null
        DatosRegistro(
            tipo = articulo.tipo,
            marca = articulo.marca,
            modelo = articulo.modelo,
            imei = articulo.imei.orEmpty(),
            metodoImei = if (articulo.metodoImei == METODO_NINGUNO) "MANUAL" else articulo.metodoImei,
            valorAvaluo = articulo.valorAvaluo,
            nombreCliente = cliente.nombre,
            cedula = cliente.cedula,
            telefono = cliente.telefono,
            monto = empeno.monto,
            fechaInicio = empeno.fechaInicio.aFecha(),
            fechaVencimiento = empeno.fechaVencimiento.aFecha(),
            placa = articulo.placa.orEmpty(),
            numeroMotor = articulo.numeroMotor.orEmpty(),
            numeroChasis = articulo.numeroChasis.orEmpty(),
        )
    }

    /** La tasa con la que se haría un empeño hoy, para la vista previa del registro. */
    fun tasa(): Int = tasaActual()

    /** Saca el empeño de la lista. No se borra: queda ANULADO para poder deshacer. */
    /** Las fotos del artículo de un empeño, la portada primero. */
    suspend fun fotos(empenoId: Long): List<FotoEntidad> = withContext(Dispatchers.IO) {
        val empeno = empenoDao.porId(empenoId) ?: return@withContext emptyList()
        fotoDao?.deArticulo(empeno.articuloId).orEmpty()
    }

    /** La ficha técnica guardada del artículo de ese empeño, para verla al corregir. */
    suspend fun fichaTecnica(empenoId: Long): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val empeno = empenoDao.porId(empenoId) ?: return@withContext emptyList()
        leerFichaTecnica(articuloDao.porId(empeno.articuloId)?.fichaTecnica)
    }

    suspend fun datosMoto(empenoId: Long): DatosMoto? = withContext(Dispatchers.IO) {
        val empeno = empenoDao.porId(empenoId) ?: return@withContext null
        val a = articuloDao.porId(empeno.articuloId) ?: return@withContext null
        val placa = a.placa ?: return@withContext null
        DatosMoto(placa, a.numeroMotor, a.numeroChasis, a.consultaRunt?.let { runCatching { ConsultaRunt.valueOf(it) }.getOrNull() })
    }

    suspend fun imagenReferencia(empenoId: Long): String? = withContext(Dispatchers.IO) {
        val empeno = empenoDao.porId(empenoId) ?: return@withContext null
        articuloDao.porId(empeno.articuloId)?.imagenReferencia
    }

    suspend fun eliminar(id: Long) = withContext(Dispatchers.IO) { empenoDao.cambiarEstado(id, ESTADO_ANULADO) }

    suspend fun deshacerEliminar(id: Long) = withContext(Dispatchers.IO) { empenoDao.cambiarEstado(id, ESTADO_ACTIVO) }

    /**
     * Descifra la clave del teléfono de un empeño y deja anotado que se vio.
     * Quien llama ya pidió la huella o la contraseña de la app.
     */
    suspend fun verClave(empenoId: Long): VistaClave = withContext(Dispatchers.IO) {
        val empeno = empenoDao.porId(empenoId) ?: return@withContext VistaClave.SinClave
        val articulo = articuloDao.porId(empeno.articuloId) ?: return@withContext VistaClave.SinClave
        val datos = articulo.patronCifrado
        val iv = articulo.patronIv
        if (articulo.tipoBloqueo == TIPO_BLOQUEO_NINGUNO || datos == null || iv == null) {
            return@withContext VistaClave.SinClave
        }
        val texto = runCatching { almacenClave?.descifrar(PatronCifrado(datos, iv)) }.getOrNull()
            ?: return@withContext VistaClave.NoSePuedeLeer
        val clave = ClaveGuardada.leer(articulo.tipoBloqueo, texto) ?: return@withContext VistaClave.NoSePuedeLeer
        articuloDao.anotarVistaClave(VistaClaveEntidad(articuloId = articulo.id, fechaHora = ahora()))
        VistaClave.Mostrar(clave)
    }

    /** Qué clase de clave tiene guardada un empeño ("PIN", "PATRON"...), o null si no tiene. */
    suspend fun tipoDeClave(empenoId: Long): String? = withContext(Dispatchers.IO) {
        val empeno = empenoDao.porId(empenoId) ?: return@withContext null
        articuloDao.porId(empeno.articuloId)?.tipoBloqueo?.takeIf { it != TIPO_BLOQUEO_NINGUNO }
    }

    /** Si la cédula ya existe, devuelve el cliente con su historial; si no, null. */
    suspend fun buscarCliente(cedula: String): ClienteConocido? = withContext(Dispatchers.IO) {
        // Sin cédula no hay a quién buscar: los clientes sin cédula son cada uno distinto.
        if (cedula.isBlank()) return@withContext null
        val cliente = clienteDao.porCedula(cedula.trim()) ?: return@withContext null
        val hoy = Instant.ofEpochMilli(ahora()).atZone(ZoneId.systemDefault()).toLocalDate()
        val vencimientos = empenoDao.vencimientosActivos(cliente.id).map { milis ->
            Instant.ofEpochMilli(milis).atZone(ZoneId.systemDefault()).toLocalDate()
        }
        ClienteConocido(
            nombre = cliente.nombre,
            telefono = cliente.telefono,
            activos = vencimientos.size,
            vencidos = vencimientos.count { estadoAlerta(it, hoy) == Alerta.VENCIDO },
            total = empenoDao.totalPorCliente(cliente.id),
        )
    }

    /** Marcas ya registradas para un tipo, para las sugerencias del formulario. */
    suspend fun marcasUsadas(tipo: String): List<String> = withContext(Dispatchers.IO) {
        articuloDao.marcasUsadas(tipo)
    }

    /** Marca y modelo según el IMEI (base TAC), con la marca escrita como las demás. Carga la base fuera del hilo principal. */
    suspend fun modeloPorImei(imei: String): ModeloTac? = withContext(Dispatchers.IO) {
        val encontrado = buscarTac(imei) ?: return@withContext null
        encontrado.copy(marca = normalizarMarca(encontrado.marca, TIPO_CELULAR, articuloDao.marcasUsadas(TIPO_CELULAR)))
    }

    /** Lee la foto del artículo con la IA del servidor y deja la marca escrita como las demás. */
    suspend fun leerFoto(jpeg: ByteArray, tipo: String): ResultadoFoto {
        val lectura = lecturaFoto ?: return ResultadoFoto.NoLeido("La lectura de fotos no está disponible")
        return when (val r = lectura.identificar(jpeg, tipo)) {
            is ResultadoFoto.NoLeido -> r
            is ResultadoFoto.Leido -> {
                val marca = if (r.marca.isBlank()) "" else normalizarMarca(r.marca, tipo, marcasUsadas(tipo))
                ResultadoFoto.Leido(marca, r.modelo.trim())
            }
        }
    }

    /**
     * Un cliente por cédula: si ya existe se reutiliza y se actualizan nombre y teléfono.
     * Sin cédula siempre es un cliente nuevo, para no juntar a personas distintas en una sola.
     */
    private fun guardarCliente(datos: DatosRegistro, clienteAnterior: Long?): Long {
        val existente = if (datos.cedula.isNotBlank()) {
            clienteDao.porCedula(datos.cedula)
        } else {
            // Al corregir un empeño sin cédula se sigue usando su mismo cliente.
            clienteAnterior?.let(clienteDao::porId)?.takeIf { it.cedula.isBlank() }
        }
            ?: return clienteDao.insertar(
                ClienteEntidad(nombre = datos.nombreCliente, cedula = datos.cedula, telefono = datos.telefono)
            )
        val actualizado = existente.copy(
            nombre = datos.nombreCliente.ifBlank { existente.nombre },
            telefono = datos.telefono.ifBlank { existente.telefono },
        )
        if (actualizado != existente) clienteDao.actualizar(actualizado)
        return existente.id
    }

    private fun validarCampos(datos: DatosRegistro): String? = when {
        datos.marca.isBlank() -> "Falta la marca"
        datos.nombreCliente.isBlank() -> "Falta el nombre del cliente"
        datos.monto <= 0 -> "El monto debe ser mayor a cero"
        datos.valorAvaluo <= 0 -> "El avalúo debe ser mayor a cero"
        datos.tipo == TIPO_MOTO -> problemaPlacaMoto(datos.placa)
        else -> null
    }

    private fun etiqueta(estado: EstadoImei?): String = when (estado) {
        EstadoImei.Limpio -> "LIMPIO"
        EstadoImei.Robado -> "ROBADO"
        EstadoImei.BloqueadoPorMora -> "MORA"
        is EstadoImei.Pendiente, null -> "PENDIENTE"
    }

    private fun LocalDate.aMillis(): Long =
        atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun Long.aFecha(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

    companion object {
        const val TIPO_CELULAR = "CELULAR"
        const val TIPO_MOTO = "MOTO"
        private const val METODO_NINGUNO = "NINGUNO"
        private const val TIPO_BLOQUEO_NINGUNO = "NINGUNO"
        private const val MOV_PRESTAMO = "PRESTAMO"
        private const val ESTADO_ACTIVO = "ACTIVO"
        private const val ESTADO_ANULADO = "ANULADO"
        private const val CONSULTA_AUTOMATICA = "APP"
        private const val CONFIRMADO_POR_USUARIO = "CONFIRMADO_POR_USUARIO"
        private const val CONSULTA_IMEI_COLOMBIA = "IMEI_COLOMBIA"
    }
}
