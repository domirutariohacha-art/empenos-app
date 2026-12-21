package com.empenos.app.ui.prestamos

import com.empenos.app.data.db.MovimientoPrestamoEntidad
import com.empenos.app.data.db.PrestamoDao
import com.empenos.app.data.db.PrestamoEntidad
import com.empenos.app.domain.Alerta
import com.empenos.app.domain.Deuda
import com.empenos.app.domain.EstadoCuenta
import com.empenos.app.domain.MOV_ABONO
import com.empenos.app.domain.MOV_INTERES
import com.empenos.app.domain.MOV_PAGO_CAPITAL
import com.empenos.app.domain.MOV_PRESTAMO
import com.empenos.app.domain.MOV_PRESTAMO_MAS
import com.empenos.app.domain.MovPrestamo
import com.empenos.app.domain.deudaPrestamo
import com.empenos.app.domain.estadoAlerta
import com.empenos.app.domain.estadoDePrestamo
import com.empenos.app.domain.tramosDe
import com.empenos.app.ui.detalle.ResultadoCobro
import com.empenos.app.ui.formatoPesos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

const val ME_DEBEN = "ME_DEBEN"
const val YO_DEBO = "YO_DEBO"
private const val ACTIVO = "ACTIVO"
private const val PAGADO = "PAGADO"

data class DatosPrestamo(
    val lado: String,
    val nombre: String,
    val celular: String,
    val monto: Long,
    val tasa: Int,
    val plazoDias: Int,
    val inicio: LocalDate,
    val nota: String?,
    val foto: String?,
    val firma: String?,
)

enum class CampoPrestamo(val etiqueta: String) { NOMBRE("Nombre y apellido"), MONTO("Monto") }

/** Lo que falta para poder guardar, en el orden de la pantalla. */
fun camposPrestamo(d: DatosPrestamo): List<CampoPrestamo> = buildList {
    if (d.nombre.isBlank()) add(CampoPrestamo.NOMBRE)
    if (d.monto <= 0) add(CampoPrestamo.MONTO)
}

data class FilaPrestamo(val prestamo: PrestamoEntidad, val debe: Deuda, val vence: LocalDate, val alerta: Alerta)

data class DetallePrestamo(
    val prestamo: PrestamoEntidad,
    val debe: Deuda,
    val vence: LocalDate,
    val alerta: Alerta,
    val movimientos: List<MovimientoPrestamoEntidad>,
)

/**
 * Los préstamos de dinero: se cobran igual que los empeños (renovar, abonar, pagar todo)
 * y además se puede prestar más sobre el mismo préstamo.
 */
class PrestamosViewModel(
    private val dao: PrestamoDao,
    private val ahora: () -> Long = System::currentTimeMillis,
    private val zona: ZoneId = ZoneId.systemDefault(),
) {
    suspend fun crear(d: DatosPrestamo): Long = withContext(Dispatchers.IO) {
        val inicio = d.inicio.aMillis()
        dao.crear(
            PrestamoEntidad(
                lado = d.lado, nombre = d.nombre.trim(), celular = d.celular.trim(), monto = d.monto, tasa = d.tasa,
                plazoDias = d.plazoDias, fechaInicio = inicio, fechaVencimiento = d.inicio.plusDays(d.plazoDias.toLong()).aMillis(),
                nota = d.nota?.trim()?.ifEmpty { null }, foto = d.foto, firma = d.firma,
            ),
            MovimientoPrestamoEntidad(prestamoId = 0, tipo = MOV_PRESTAMO, valor = d.monto, fecha = inicio),
        )
    }

    suspend fun lista(lado: String): List<FilaPrestamo> = withContext(Dispatchers.IO) {
        val hoy = hoy()
        dao.activos(lado).map { p ->
            val vence = p.fechaVencimiento.aFecha()
            FilaPrestamo(p, debe(p, dao.movimientos(p.id), hoy), vence, estadoAlerta(vence, hoy))
        }
    }

    suspend fun total(lado: String): Long = lista(lado).sumOf { it.debe.total }

    suspend fun cargar(id: Long): DetallePrestamo? = withContext(Dispatchers.IO) {
        val p = dao.porId(id) ?: return@withContext null
        val movs = dao.movimientos(id)
        val hoy = hoy()
        val vence = p.fechaVencimiento.aFecha()
        DetallePrestamo(p, debe(p, movs, hoy), vence, estadoAlerta(vence, hoy), movs)
    }

    suspend fun renovar(id: Long, esperado: Long): ResultadoCobro = cobrar(id) { p, debe, momento ->
        if (debe.interes != esperado) return@cobrar cambio()
        dao.aplicar(nuevoPeriodo(p, momento), listOfNotNull(movimiento(id, MOV_INTERES, debe.interes, momento)))
        ResultadoCobro.Hecho("Renovado: pagó ${formatoPesos(debe.interes)} de intereses")
    }

    suspend fun abonar(id: Long, abono: Long, esperado: Long): ResultadoCobro = cobrar(id) { p, debe, momento ->
        if (abono <= 0) return@cobrar ResultadoCobro.Error("Escribe cuánto abona")
        if (abono >= debe.capital) return@cobrar ResultadoCobro.Error("Eso es todo lo que debe: usa Pagar y cerrar")
        if (debe.interes != esperado) return@cobrar cambio()
        dao.aplicar(
            nuevoPeriodo(p, momento),
            listOfNotNull(movimiento(id, MOV_INTERES, debe.interes, momento), movimiento(id, MOV_ABONO, abono, momento)),
        )
        ResultadoCobro.Hecho("Abonó ${formatoPesos(abono)}: ahora debe ${formatoPesos(debe.capital - abono)} de capital")
    }

    /** Más plata sobre el mismo préstamo: corre sus meses desde hoy. El vencimiento no cambia. */
    suspend fun prestarMas(id: Long, valor: Long): ResultadoCobro = cobrar(id) { p, debe, momento ->
        if (valor <= 0) return@cobrar ResultadoCobro.Error("Escribe cuánto más se presta")
        dao.aplicar(p, listOf(MovimientoPrestamoEntidad(prestamoId = id, tipo = MOV_PRESTAMO_MAS, valor = valor, fecha = momento)))
        ResultadoCobro.Hecho("Se sumaron ${formatoPesos(valor)}: ahora el capital es ${formatoPesos(debe.capital + valor)}")
    }

    suspend fun pagarTodo(id: Long, esperado: Long): ResultadoCobro = cobrar(id) { p, debe, momento ->
        if (debe.total != esperado) return@cobrar cambio()
        dao.aplicar(
            p.copy(estado = PAGADO),
            listOfNotNull(movimiento(id, MOV_INTERES, debe.interes, momento), movimiento(id, MOV_PAGO_CAPITAL, debe.capital, momento)),
        )
        ResultadoCobro.Hecho("Pagado: ${formatoPesos(debe.total)}")
    }

    /** Corrige los datos de la persona; la plata no se toca. */
    suspend fun corregir(id: Long, nombre: String, celular: String, nota: String?, foto: String?, firma: String?): ResultadoCobro =
        withContext(Dispatchers.IO) {
            if (nombre.isBlank()) return@withContext ResultadoCobro.Error("Falta el nombre")
            val p = dao.porId(id) ?: return@withContext ResultadoCobro.Error("Este préstamo ya no existe")
            dao.actualizar(
                p.copy(nombre = nombre.trim(), celular = celular.trim(), nota = nota?.trim()?.ifEmpty { null }, foto = foto, firma = firma)
            )
            ResultadoCobro.Hecho("Datos guardados")
        }

    fun estado(d: DetallePrestamo): EstadoCuenta = estadoDePrestamo(movs(d.movimientos), d.prestamo.tasa, hoy())

    private suspend fun cobrar(
        id: Long,
        accion: (PrestamoEntidad, Deuda, Long) -> ResultadoCobro,
    ): ResultadoCobro = withContext(Dispatchers.IO) {
        val p = dao.porId(id)?.takeIf { it.estado == ACTIVO }
            ?: return@withContext ResultadoCobro.Error("Este préstamo ya no está activo")
        accion(p, debe(p, dao.movimientos(id), hoy()), ahora())
    }

    private fun debe(p: PrestamoEntidad, movimientos: List<MovimientoPrestamoEntidad>, hoy: LocalDate): Deuda =
        deudaPrestamo(tramosDe(movs(movimientos)), p.tasa, hoy)

    private fun movs(movimientos: List<MovimientoPrestamoEntidad>) =
        movimientos.map { MovPrestamo(it.tipo, it.valor, it.fecha.aFecha()) }

    private fun nuevoPeriodo(p: PrestamoEntidad, momento: Long): PrestamoEntidad =
        p.copy(fechaVencimiento = momento.aFecha().plusDays(p.plazoDias.toLong()).aMillis())

    private fun cambio() = ResultadoCobro.Error("La cuenta cambió desde que la abriste. Revísala otra vez.")

    /** Un movimiento de 0 (interés con tasa 0 %) no se anota. */
    private fun movimiento(id: Long, tipo: String, valor: Long, momento: Long) =
        if (valor > 0) MovimientoPrestamoEntidad(prestamoId = id, tipo = tipo, valor = valor, fecha = momento) else null

    private fun hoy(): LocalDate = ahora().aFecha()
    private fun Long.aFecha(): LocalDate = Instant.ofEpochMilli(this).atZone(zona).toLocalDate()
    private fun LocalDate.aMillis(): Long = atStartOfDay(zona).toInstant().toEpochMilli()
}
