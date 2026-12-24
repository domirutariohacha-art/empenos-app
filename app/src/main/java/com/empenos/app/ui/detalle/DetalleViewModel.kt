package com.empenos.app.ui.detalle

import com.empenos.app.data.db.ArticuloDao
import com.empenos.app.data.db.ArticuloEntidad
import com.empenos.app.data.db.ClienteDao
import com.empenos.app.data.db.ClienteEntidad
import com.empenos.app.data.db.CobroDao
import com.empenos.app.data.db.EmpenoDao
import com.empenos.app.data.db.EmpenoEntidad
import com.empenos.app.data.db.FotoDao
import com.empenos.app.data.db.FotoEntidad
import com.empenos.app.fotos.MAXIMO_FOTOS
import com.empenos.app.data.db.MovimientoEntidad
import com.empenos.app.domain.Alerta
import com.empenos.app.domain.Deuda
import com.empenos.app.domain.deuda
import com.empenos.app.domain.estadoAlerta
import com.empenos.app.domain.puedePasarAVenta
import com.empenos.app.domain.tiempoQueLleva
import com.empenos.app.ui.formatoPesos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Todo lo que muestra la pantalla de un empeño. */
data class DetalleEmpeno(
    val empeno: EmpenoEntidad,
    val articulo: ArticuloEntidad,
    val cliente: ClienteEntidad,
    val deuda: Deuda,
    /** "1 mes y 10 días" desde que corre el interés. */
    val lleva: String,
    val vencimiento: LocalDate,
    val alerta: Alerta,
    val puedePasarAVenta: Boolean,
    val movimientos: List<MovimientoEntidad>,
    /** Fotos del artículo, la portada primero. */
    val fotos: List<FotoEntidad> = emptyList(),
)

sealed interface ResultadoCobro {
    /** [entroPlata]: la persona del negocio recibió plata; con eso la app hace sonar el aviso. */
    data class Hecho(val mensaje: String, val entroPlata: Boolean = false) : ResultadoCobro
    data class Error(val motivo: String) : ResultadoCobro
}

/**
 * Lo que pasa después de empeñar: pagar y entregar, renovar, abonar y pasar a venta.
 * Cada cobro anota sus movimientos y cambia el empeño en una sola transacción.
 * Cada cobro recibe lo que se le mostró a la persona ([esperado]): si la cuenta cambió (pasó la
 * medianoche y empezó otro mes), no cobra y pide revisarla.
 */
class DetalleViewModel(
    private val empenoDao: EmpenoDao,
    private val articuloDao: ArticuloDao,
    private val clienteDao: ClienteDao,
    private val cobroDao: CobroDao,
    private val fotoDao: FotoDao? = null,
    private val diasEspera: () -> Int,
    private val ahora: () -> Long = System::currentTimeMillis,
    private val zona: ZoneId = ZoneId.systemDefault(),
) {

    suspend fun cargar(id: Long): DetalleEmpeno? = withContext(Dispatchers.IO) {
        val empeno = empenoDao.porId(id) ?: return@withContext null
        val articulo = articuloDao.porId(empeno.articuloId) ?: return@withContext null
        val cliente = clienteDao.porId(empeno.clienteId) ?: return@withContext null
        val hoy = hoy()
        val vence = empeno.fechaVencimiento.aFecha()
        DetalleEmpeno(
            empeno = empeno,
            articulo = articulo,
            cliente = cliente,
            deuda = deuda(empeno.capital, empeno.tasa, empeno.inicioPeriodo.aFecha(), hoy),
            lleva = tiempoQueLleva(empeno.inicioPeriodo.aFecha(), hoy),
            vencimiento = vence,
            alerta = estadoAlerta(vence, hoy),
            puedePasarAVenta = empeno.estado == ACTIVO && puedePasarAVenta(vence, hoy, diasEspera()),
            movimientos = cobroDao.movimientos(id),
            fotos = fotoDao?.deArticulo(articulo.id).orEmpty(),
        )
    }

    /** Agrega fotos ya guardadas en la carpeta (por ejemplo, al entregar). Las de antes no se tocan. */
    suspend fun agregarFotos(id: Long, archivos: List<String>): ResultadoCobro = withContext(Dispatchers.IO) {
        val dao = fotoDao ?: return@withContext ResultadoCobro.Error("No se pudieron guardar las fotos")
        val empeno = empenoDao.porId(id) ?: return@withContext ResultadoCobro.Error("Ese empeño ya no existe")
        val previas = dao.deArticulo(empeno.articuloId)
        if (previas.size + archivos.size > MAXIMO_FOTOS) {
            return@withContext ResultadoCobro.Error("Máximo $MAXIMO_FOTOS fotos por artículo")
        }
        val momento = ahora()
        archivos.forEachIndexed { i, archivo ->
            dao.insertar(
                FotoEntidad(
                    articuloId = empeno.articuloId,
                    archivo = archivo,
                    fecha = momento + i,
                    portada = i == 0 && previas.none { it.portada },
                )
            )
        }
        ResultadoCobro.Hecho(if (archivos.size == 1) "Foto agregada" else "${archivos.size} fotos agregadas")
    }

    /** La foto que sale en la lista para reconocer el artículo. */
    suspend fun ponerPortada(id: Long, fotoId: Long) = withContext(Dispatchers.IO) {
        val empeno = empenoDao.porId(id) ?: return@withContext
        fotoDao?.ponerPortada(empeno.articuloId, fotoId)
    }

    /** Cobra intereses + capital, el empeño queda ENTREGADO y se borra la clave del teléfono. */
    suspend fun pagarYEntregar(id: Long, esperado: Long): ResultadoCobro = cobrar(id) { empeno, articulo, debe, momento ->
        if (debe.total != esperado) return@cobrar cambio()
        val movimientos = listOfNotNull(
            movimiento(id, INTERES, debe.interes, momento),
            movimiento(id, PAGO_CAPITAL, debe.capital, momento),
        )
        // El teléfono vuelve a su dueño: la clave ya no se guarda (política de retención).
        val sinClave = articulo.copy(tipoBloqueo = SIN_BLOQUEO, patronCifrado = null, patronIv = null)
        cobroDao.aplicar(empeno.copy(estado = ENTREGADO, capital = 0), movimientos, sinClave)
        ResultadoCobro.Hecho("Pagó ${formatoPesos(debe.total)} y se entregó el artículo", entroPlata = true)
    }

    /** Cobra los intereses; el capital sigue igual y el plazo arranca de nuevo hoy. */
    suspend fun renovar(id: Long, esperado: Long): ResultadoCobro = cobrar(id) { empeno, _, debe, momento ->
        if (debe.interes != esperado) return@cobrar cambio()
        cobroDao.aplicar(nuevoPeriodo(empeno, momento), listOfNotNull(movimiento(id, INTERES, debe.interes, momento)))
        ResultadoCobro.Hecho("Renovado: pagó ${formatoPesos(debe.interes)} de intereses", entroPlata = debe.interes > 0)
    }

    /** Cobra los intereses y una parte del capital; el capital baja y el plazo arranca de nuevo hoy. */
    suspend fun abonar(id: Long, abono: Long, esperado: Long): ResultadoCobro = cobrar(id) { empeno, _, debe, momento ->
        if (abono <= 0) return@cobrar ResultadoCobro.Error("Escribe cuánto abona")
        if (abono >= debe.capital) return@cobrar ResultadoCobro.Error("Eso es todo lo que debe: usa Pagar y entregar")
        if (debe.interes != esperado) return@cobrar cambio()
        val movimientos = listOfNotNull(
            movimiento(id, INTERES, debe.interes, momento),
            movimiento(id, ABONO, abono, momento),
        )
        cobroDao.aplicar(nuevoPeriodo(empeno, momento).copy(capital = empeno.capital - abono), movimientos)
        ResultadoCobro.Hecho("Abonó ${formatoPesos(abono)}: ahora debe ${formatoPesos(empeno.capital - abono)} de capital", entroPlata = true)
    }

    /** Lo decide alguien del local, nunca solo, y solo después de los días de espera. No mueve plata. */
    suspend fun pasarAVenta(id: Long): ResultadoCobro = withContext(Dispatchers.IO) {
        val empeno = empenoDao.porId(id)?.takeIf { it.estado == ACTIVO }
            ?: return@withContext ResultadoCobro.Error("Este empeño ya no está activo")
        if (!puedePasarAVenta(empeno.fechaVencimiento.aFecha(), hoy(), diasEspera())) {
            return@withContext ResultadoCobro.Error("Todavía no se cumplen los días de espera")
        }
        cobroDao.aplicar(empeno.copy(estado = EN_VENTA), emptyList())
        ResultadoCobro.Hecho("Pasó a venta")
    }

    /** Vendido: con el precio (si se sabe) se anota la VENTA para ver ganancia o pérdida. */
    suspend fun registrarVenta(id: Long, precio: Long?): ResultadoCobro = withContext(Dispatchers.IO) {
        val empeno = empenoDao.porId(id)?.takeIf { it.estado == EN_VENTA }
            ?: return@withContext ResultadoCobro.Error("Este artículo no está en venta")
        val momento = ahora()
        cobroDao.aplicar(empeno.copy(estado = VENDIDO), listOfNotNull(precio?.let { movimiento(id, VENTA, it, momento) }))
        ResultadoCobro.Hecho(if (precio == null) "Vendido" else "Vendido en ${formatoPesos(precio)}", entroPlata = (precio ?: 0) > 0)
    }

    private suspend fun cobrar(
        id: Long,
        accion: (EmpenoEntidad, ArticuloEntidad, Deuda, Long) -> ResultadoCobro,
    ): ResultadoCobro = withContext(Dispatchers.IO) {
        val empeno = empenoDao.porId(id)?.takeIf { it.estado == ACTIVO }
            ?: return@withContext ResultadoCobro.Error("Este empeño ya no está activo")
        val articulo = articuloDao.porId(empeno.articuloId)
            ?: return@withContext ResultadoCobro.Error("Este empeño ya no está activo")
        val debe = deuda(empeno.capital, empeno.tasa, empeno.inicioPeriodo.aFecha(), hoy())
        accion(empeno, articulo, debe, ahora())
    }

    private fun nuevoPeriodo(empeno: EmpenoEntidad, momento: Long): EmpenoEntidad {
        val hoy = momento.aFecha()
        return empeno.copy(
            inicioPeriodo = hoy.aMillis(),
            fechaVencimiento = hoy.plusDays(empeno.plazoDias.toLong()).aMillis(),
        )
    }

    private fun cambio() = ResultadoCobro.Error("La cuenta cambió desde que la abriste. Revísala otra vez.")

    /** Un movimiento de 0 (por ejemplo, interés de una tasa en 0 %) no se anota. */
    private fun movimiento(id: Long, tipo: String, valor: Long, momento: Long) =
        if (valor > 0) MovimientoEntidad(empenoId = id, tipo = tipo, valor = valor, fecha = momento) else null

    private fun hoy(): LocalDate = ahora().aFecha()
    private fun Long.aFecha(): LocalDate = Instant.ofEpochMilli(this).atZone(zona).toLocalDate()
    private fun LocalDate.aMillis(): Long = atStartOfDay(zona).toInstant().toEpochMilli()

    companion object {
        const val ACTIVO = "ACTIVO"
        const val ENTREGADO = "ENTREGADO"
        const val EN_VENTA = "EN_VENTA"
        const val VENDIDO = "VENDIDO"
        const val PRESTAMO = "PRESTAMO"
        const val INTERES = "INTERES"
        const val ABONO = "ABONO"
        const val PAGO_CAPITAL = "PAGO_CAPITAL"
        const val VENTA = "VENTA"
        private const val SIN_BLOQUEO = "NINGUNO"
    }
}
