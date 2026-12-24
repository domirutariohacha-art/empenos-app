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
import com.empenos.app.ui.fechaCorta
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
private const val ANULADO = "ANULADO"
const val MAXIMO_TASA = 100

/** El error del interés escrito, o null si sirve. */
fun errorTasa(texto: String): String? = texto.toIntOrNull()?.let { if (it > MAXIMO_TASA) "Máximo 100 %" else null }

/** La plata (monto, fecha, interés y plazo) solo se corrige si nadie ha pagado ni pedido más. */
fun puedeCorregirPlata(d: DetallePrestamo): Boolean =
    d.prestamo.estado == ACTIVO && d.movimientos.size == 1 && d.movimientos[0].tipo == MOV_PRESTAMO

private fun sinTildes(texto: String): String =
    java.text.Normalizer.normalize(texto.trim().lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

/** Busca por nombre o celular, sin importar tildes, mayúsculas ni espacios del celular. */
fun filtrarPrestamos(filas: List<FilaPrestamo>, texto: String): List<FilaPrestamo> {
    val buscado = sinTildes(texto)
    if (buscado.isEmpty()) return filas
    val digitos = buscado.filter(Char::isDigit)
    return filas.filter { f ->
        sinTildes(f.prestamo.nombre).contains(buscado) ||
            (digitos.length >= 3 && digitos.length == buscado.replace(" ", "").length &&
                f.prestamo.celular.filter(Char::isDigit).contains(digitos))
    }
}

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

/** La plata corregida de un préstamo: monto, fecha de inicio, interés mensual y plazo. */
data class PlataCorregida(val monto: Long, val inicio: LocalDate, val tasa: Int, val plazoDias: Int)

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

    /** Lo que se debía en [fecha]: sirve para anotar un pago de días atrás. */
    fun debeEl(d: DetallePrestamo, fecha: LocalDate): Deuda = debe(d.prestamo, d.movimientos, fecha)

    /** Un pago no puede ir antes del último movimiento: así el estado de cuenta queda en orden. */
    fun primerDiaParaPagar(d: DetallePrestamo): LocalDate = d.movimientos.maxOf { it.fecha }.aFecha()

    suspend fun renovar(id: Long, esperado: Long, fecha: LocalDate? = null): ResultadoCobro = cobrar(id, fecha) { p, debe, momento ->
        if (debe.interes != esperado) return@cobrar cambio()
        dao.aplicar(nuevoPeriodo(p, momento), listOfNotNull(movimiento(id, MOV_INTERES, debe.interes, momento)))
        ResultadoCobro.Hecho("Renovado: pagó ${formatoPesos(debe.interes)} de intereses", entroPlata = p.lado == ME_DEBEN && debe.interes > 0)
    }

    suspend fun abonar(id: Long, abono: Long, esperado: Long, fecha: LocalDate? = null): ResultadoCobro = cobrar(id, fecha) { p, debe, momento ->
        if (abono <= 0) return@cobrar ResultadoCobro.Error("Escribe cuánto abona")
        if (abono >= debe.capital) return@cobrar ResultadoCobro.Error("Eso es todo lo que debe: usa Pagar y cerrar")
        if (debe.interes != esperado) return@cobrar cambio()
        dao.aplicar(
            nuevoPeriodo(p, momento),
            listOfNotNull(movimiento(id, MOV_INTERES, debe.interes, momento), movimiento(id, MOV_ABONO, abono, momento)),
        )
        ResultadoCobro.Hecho("Abonó ${formatoPesos(abono)}: ahora debe ${formatoPesos(debe.capital - abono)} de capital", entroPlata = p.lado == ME_DEBEN)
    }

    /** Más plata sobre el mismo préstamo: corre sus meses desde hoy. El vencimiento no cambia. */
    suspend fun prestarMas(id: Long, valor: Long, fecha: LocalDate? = null): ResultadoCobro = cobrar(id, fecha) { p, debe, momento ->
        if (valor <= 0) return@cobrar ResultadoCobro.Error("Escribe cuánto más se presta")
        dao.aplicar(p, listOf(MovimientoPrestamoEntidad(prestamoId = id, tipo = MOV_PRESTAMO_MAS, valor = valor, fecha = momento)))
        ResultadoCobro.Hecho("Se sumaron ${formatoPesos(valor)}: ahora el capital es ${formatoPesos(debe.capital + valor)}")
    }

    suspend fun pagarTodo(id: Long, esperado: Long, fecha: LocalDate? = null): ResultadoCobro = cobrar(id, fecha) { p, debe, momento ->
        if (debe.total != esperado) return@cobrar cambio()
        dao.aplicar(
            p.copy(estado = PAGADO),
            listOfNotNull(movimiento(id, MOV_INTERES, debe.interes, momento), movimiento(id, MOV_PAGO_CAPITAL, debe.capital, momento)),
        )
        ResultadoCobro.Hecho("Pagado: ${formatoPesos(debe.total)}", entroPlata = p.lado == ME_DEBEN)
    }

    /**
     * Corrige los datos de la persona y, si [plata] trae algo distinto, también la plata. Se guarda todo o nada.
     * Si la plata no cambió no se toca: así no se pierde el vencimiento de una renovación.
     */
    suspend fun corregir(
        id: Long, nombre: String, celular: String, nota: String?, foto: String?, firma: String?,
        plata: PlataCorregida? = null,
    ): ResultadoCobro = withContext(Dispatchers.IO) {
        if (nombre.isBlank()) return@withContext ResultadoCobro.Error("Falta el nombre")
        val p = dao.porId(id) ?: return@withContext ResultadoCobro.Error("Este préstamo ya no existe")
        val persona = p.copy(nombre = nombre.trim(), celular = celular.trim(), nota = nota?.trim()?.ifEmpty { null }, foto = foto, firma = firma)
        val cambio = plata?.takeIf {
            it.monto != p.monto || it.inicio != p.fechaInicio.aFecha() || it.tasa != p.tasa || it.plazoDias != p.plazoDias
        }
        if (cambio == null) {
            dao.actualizar(persona)
        } else {
            when (val r = conPlata(persona, cambio)) {
                is ResultadoCobro.Error -> return@withContext r
                is ResultadoCobro.Hecho -> Unit
            }
        }
        ResultadoCobro.Hecho("Datos guardados")
    }

    /** Saca el préstamo de la lista y de los totales. Los movimientos quedan; se puede deshacer. */
    suspend fun anular(id: Long): ResultadoCobro = withContext(Dispatchers.IO) {
        if (dao.cambiarEstado(id, ACTIVO, ANULADO) == 1) ResultadoCobro.Hecho("Préstamo anulado")
        else ResultadoCobro.Error("Este préstamo ya no está activo")
    }

    suspend fun deshacerAnular(id: Long) = withContext(Dispatchers.IO) { dao.cambiarEstado(id, ANULADO, ACTIVO) }

    /** Corrige monto, fecha, interés y plazo de un préstamo al que nadie le ha pagado ni pedido más. */
    suspend fun corregirPlata(id: Long, monto: Long, inicio: LocalDate, tasa: Int, plazoDias: Int): ResultadoCobro =
        withContext(Dispatchers.IO) {
            val p = dao.porId(id) ?: return@withContext ResultadoCobro.Error("Este préstamo ya no existe")
            conPlata(p, PlataCorregida(monto, inicio, tasa, plazoDias))
        }

    /** Guarda [p] con la plata nueva y el primer movimiento cambiado, en una transacción. */
    private fun conPlata(p: PrestamoEntidad, plata: PlataCorregida): ResultadoCobro {
        if (plata.monto <= 0) return ResultadoCobro.Error("Escribe el monto")
        if (plata.tasa > MAXIMO_TASA) return ResultadoCobro.Error("Máximo 100 %")
        if (plata.tasa < 0 || plata.plazoDias <= 0) return ResultadoCobro.Error("Revisa el interés y el plazo")
        if (plata.inicio.isAfter(hoy())) return ResultadoCobro.Error("La fecha no puede ser después de hoy")
        if (p.estado != ACTIVO) return ResultadoCobro.Error("Este préstamo ya no está activo")
        val inicial = dao.movimientos(p.id).singleOrNull()?.takeIf { it.tipo == MOV_PRESTAMO }
            ?: return ResultadoCobro.Error("Ya tiene pagos: la plata no se cambia, anúlalo y anótalo de nuevo")
        val desde = plata.inicio.aMillis()
        dao.corregirPlata(
            p.copy(
                monto = plata.monto, tasa = plata.tasa, plazoDias = plata.plazoDias, fechaInicio = desde,
                fechaVencimiento = plata.inicio.plusDays(plata.plazoDias.toLong()).aMillis(),
            ),
            inicial.copy(valor = plata.monto, fecha = desde),
        )
        return ResultadoCobro.Hecho("Datos guardados")
    }

    fun estado(d: DetallePrestamo): EstadoCuenta = estadoDePrestamo(movs(d.movimientos), d.prestamo.tasa, hoy())

    /**
     * Cobra o presta con la cuenta del día del pago: hoy, o [fecha] si se anota algo de días atrás
     * (una deuda vieja con sus abonos). La fecha va entre el último movimiento y hoy.
     */
    private suspend fun cobrar(
        id: Long,
        fecha: LocalDate?,
        accion: (PrestamoEntidad, Deuda, Long) -> ResultadoCobro,
    ): ResultadoCobro = withContext(Dispatchers.IO) {
        val p = dao.porId(id)?.takeIf { it.estado == ACTIVO }
            ?: return@withContext ResultadoCobro.Error("Este préstamo ya no está activo")
        val movs = dao.movimientos(id)
        val hoy = hoy()
        val dia = fecha ?: hoy
        if (dia.isAfter(hoy)) return@withContext ResultadoCobro.Error("La fecha no puede ser después de hoy")
        val ultimo = movs.maxOfOrNull { it.fecha }
        if (ultimo != null && dia.isBefore(ultimo.aFecha())) {
            return@withContext ResultadoCobro.Error("La fecha no puede ser antes del último movimiento (${fechaCorta(ultimo.aFecha())})")
        }
        // Un pago de días atrás se anota al mediodía, y siempre después del último movimiento.
        val momento = if (dia == hoy) ahora() else maxOf(dia.atTime(12, 0).atZone(zona).toInstant().toEpochMilli(), (ultimo ?: 0) + 1)
        accion(p, debe(p, movs, dia), momento)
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
