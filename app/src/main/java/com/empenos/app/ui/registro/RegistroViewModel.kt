package com.empenos.app.ui.registro

import com.empenos.app.data.db.ArticuloDao
import com.empenos.app.data.db.ArticuloEntidad
import com.empenos.app.data.db.ClienteDao
import com.empenos.app.data.db.ClienteEntidad
import com.empenos.app.data.db.ConsultaDao
import com.empenos.app.data.db.ConsultaImeiEntidad
import com.empenos.app.data.db.EmpenoDao
import com.empenos.app.data.db.EmpenoEntidad
import com.empenos.app.domain.Imei
import com.empenos.app.domain.Resultado
import com.empenos.app.domain.ResultadoImei
import com.empenos.app.domain.validarFechas
import com.empenos.app.red.ConsultaImeiRemota
import com.empenos.app.red.EstadoImei
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
)

sealed interface ResultadoGuardado {
    data class Guardado(val empenoId: Long) : ResultadoGuardado
    data class Error(val motivo: String) : ResultadoGuardado

    /** El IMEI aparece robado o con mora: no se guarda hasta que el usuario lo confirme. */
    data class RequiereConfirmacion(val estado: EstadoImei) : ResultadoGuardado
}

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
) {

    suspend fun guardar(datos: DatosRegistro, confirmadoPorUsuario: Boolean = false): ResultadoGuardado =
        withContext(Dispatchers.IO) {
            validarCampos(datos)?.let { return@withContext ResultadoGuardado.Error(it) }
            val fechas = validarFechas(datos.fechaInicio, datos.fechaVencimiento)
            if (fechas is Resultado.Error) return@withContext ResultadoGuardado.Error(fechas.motivo)

            val esCelular = datos.tipo == TIPO_CELULAR
            var imeiLimpio: String? = null
            var estado: EstadoImei? = null
            if (esCelular) {
                when (val imei = Imei.validar(datos.imei)) {
                    is ResultadoImei.Invalido -> return@withContext ResultadoGuardado.Error(imei.motivo)
                    is ResultadoImei.Valido -> imeiLimpio = imei.imei
                }
                val consulta = consultaRemota.consultar(imeiLimpio!!)
                val bloqueado = consulta is EstadoImei.Robado || consulta is EstadoImei.BloqueadoPorMora
                if (bloqueado && !confirmadoPorUsuario) {
                    return@withContext ResultadoGuardado.RequiereConfirmacion(consulta)
                }
                estado = consulta
            }

            val momento = ahora()
            val clienteId = clienteDao.insertar(
                ClienteEntidad(nombre = datos.nombreCliente, cedula = datos.cedula, telefono = datos.telefono)
            )
            val articuloId = articuloDao.insertar(
                ArticuloEntidad(
                    tipo = datos.tipo,
                    marca = datos.marca,
                    modelo = datos.modelo,
                    imei = imeiLimpio,
                    metodoImei = if (esCelular) datos.metodoImei else METODO_NINGUNO,
                    valorAvaluo = datos.valorAvaluo,
                    tipoBloqueo = TIPO_BLOQUEO_NINGUNO,
                    patronCifrado = null,
                    patronIv = null,
                    creadoEn = momento,
                )
            )
            if (imeiLimpio != null && estado != null) {
                val quienConfirma = if (confirmadoPorUsuario && estado is EstadoImei.Robado ||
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
            val empenoId = empenoDao.insertar(
                EmpenoEntidad(
                    articuloId = articuloId,
                    clienteId = clienteId,
                    monto = datos.monto,
                    fechaInicio = datos.fechaInicio.aMillis(),
                    fechaVencimiento = datos.fechaVencimiento.aMillis(),
                    estado = ESTADO_ACTIVO,
                )
            )
            ResultadoGuardado.Guardado(empenoId)
        }

    private fun validarCampos(datos: DatosRegistro): String? = when {
        datos.marca.isBlank() -> "Falta la marca"
        datos.nombreCliente.isBlank() -> "Falta el nombre del cliente"
        datos.cedula.isBlank() -> "Falta la cédula"
        datos.monto <= 0 -> "El monto debe ser mayor a cero"
        datos.valorAvaluo <= 0 -> "El avalúo debe ser mayor a cero"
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

    companion object {
        const val TIPO_CELULAR = "CELULAR"
        private const val METODO_NINGUNO = "NINGUNO"
        private const val TIPO_BLOQUEO_NINGUNO = "NINGUNO"
        private const val ESTADO_ACTIVO = "ACTIVO"
        private const val CONSULTA_AUTOMATICA = "APP"
        private const val CONFIRMADO_POR_USUARIO = "CONFIRMADO_POR_USUARIO"
    }
}
