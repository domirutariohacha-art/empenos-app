package com.empenos.app.ui.lista

import com.empenos.app.domain.normalizarPlaca
import com.empenos.app.data.db.FilaCruda
import com.empenos.app.data.db.ListaDao
import com.empenos.app.domain.Alerta
import com.empenos.app.domain.estadoAlerta
import com.empenos.app.domain.deuda
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class FilaEmpeno(
    val id: Long,
    val descripcion: String,
    val alerta: Alerta,
    val vencimiento: LocalDate,
    val nombreCliente: String,
    val cedula: String,
    val imei: String?,
    val placa: String? = null,
    val monto: Long = 0,
    val tipo: String = "",
    val marca: String = "",
    val modelo: String = "",
    /** Capital + intereses a hoy; en venta, lo que se prestó. */
    val debeHoy: Long = monto,
    val enVenta: Boolean = false,
    /** Archivo de la foto de portada; sin ella, la tarjeta muestra el logo de la marca. */
    val portada: String? = null,
)

/**
 * Filtros de la lista: por tipo de artículo y por estado de vencimiento.
 * Un filtro en null no filtra. Se conserva el orden (vencidos primero).
 */
fun filtrarEmpenos(filas: List<FilaEmpeno>, tipo: String?, alerta: Alerta?): List<FilaEmpeno> =
    filas.filter { (tipo == null || it.tipo == tipo) && (alerta == null || it.alerta == alerta) }

/**
 * Lista los empeños activos. Los vencidos van primero, luego los próximos a vencer.
 * La búsqueda acepta IMEI, placa, cédula, nombre del cliente o número de tiquete.
 */
class ListaViewModel(
    private val listaDao: ListaDao,
    private val hoy: () -> LocalDate = { LocalDate.now() },
) {
    private val _empenos = MutableStateFlow<List<FilaEmpeno>>(emptyList())
    val empenos: StateFlow<List<FilaEmpeno>> = _empenos.asStateFlow()

    suspend fun cargar(busqueda: String = "") = withContext(Dispatchers.IO) {
        val fechaHoy = hoy()
        val texto = busqueda.trim()
        _empenos.value = listaDao.activos()
            .map { it.aFila(fechaHoy) }
            .filter { coincide(it, texto) }
            .sortedWith(compareBy<FilaEmpeno>({ prioridad(it.alerta) }, { it.vencimiento }))
    }

    private fun FilaCruda.aFila(fechaHoy: LocalDate): FilaEmpeno {
        val vence = Instant.ofEpochMilli(vencimiento).atZone(ZoneId.systemDefault()).toLocalDate()
        val enVenta = estado == "EN_VENTA"
        val inicio = Instant.ofEpochMilli(inicioPeriodo).atZone(ZoneId.systemDefault()).toLocalDate()
        return FilaEmpeno(
            id = id,
            descripcion = "$tipo $marca $modelo".trim(),
            alerta = estadoAlerta(vence, fechaHoy),
            vencimiento = vence,
            nombreCliente = nombreCliente,
            cedula = cedula,
            imei = imei,
            placa = placa,
            monto = monto,
            tipo = tipo,
            marca = marca,
            modelo = modelo,
            debeHoy = if (enVenta) capital else deuda(capital, tasa, inicio, fechaHoy).total,
            enVenta = enVenta,
            portada = portada,
        )
    }

    private fun coincide(fila: FilaEmpeno, texto: String): Boolean = texto.isEmpty() ||
        fila.imei?.contains(texto) == true ||
        normalizarPlaca(texto).let { p -> p.isNotEmpty() && fila.placa?.contains(p) == true } ||
        fila.cedula.contains(texto) ||
        fila.nombreCliente.contains(texto, ignoreCase = true) ||
        fila.id.toString() == texto

    private fun prioridad(alerta: Alerta): Int = when (alerta) {
        Alerta.VENCIDO -> 0
        Alerta.PROXIMO_VENCIMIENTO -> 1
        Alerta.NINGUNA -> 2
    }
}
