package com.empenos.app.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update

@Dao
interface ClienteDao {
    @Insert
    fun insertar(cliente: ClienteEntidad): Long

    @Query("SELECT * FROM clientes WHERE cedula = :cedula LIMIT 1")
    fun porCedula(cedula: String): ClienteEntidad?

    @Query("SELECT * FROM clientes WHERE id = :id")
    fun porId(id: Long): ClienteEntidad?

    @Update
    fun actualizar(cliente: ClienteEntidad)
}

@Dao
interface ArticuloDao {
    @Insert
    fun insertar(articulo: ArticuloEntidad): Long

    @Query("SELECT * FROM articulos WHERE id = :id")
    fun porId(id: Long): ArticuloEntidad?

    @Update
    fun actualizar(articulo: ArticuloEntidad)

    @Query("SELECT * FROM articulos WHERE imei = :imei LIMIT 1")
    fun buscarPorImei(imei: String): ArticuloEntidad?

    /** Marcas ya registradas en un tipo, de la más usada a la menos usada. */
    @Query("SELECT marca FROM articulos WHERE tipo = :tipo GROUP BY marca ORDER BY COUNT(*) DESC")
    fun marcasUsadas(tipo: String): List<String>

    @Insert
    fun anotarVistaClave(vista: VistaClaveEntidad): Long
}

@Dao
interface EmpenoDao {
    @Insert
    fun insertar(empeno: EmpenoEntidad): Long

    @Query("SELECT * FROM empenos WHERE id = :id")
    fun porId(id: Long): EmpenoEntidad?

    @Update
    fun actualizar(empeno: EmpenoEntidad)

    /** Eliminar no borra la fila: la marca ANULADO para poder deshacer y no perder el historial del IMEI. */
    @Query("UPDATE empenos SET estado = :estado WHERE id = :id")
    fun cambiarEstado(id: Long, estado: String)

    @Query("SELECT fechaVencimiento FROM empenos WHERE clienteId = :clienteId AND estado = 'ACTIVO'")
    fun vencimientosActivos(clienteId: Long): List<Long>

    @Query("SELECT COUNT(*) FROM empenos WHERE clienteId = :clienteId")
    fun totalPorCliente(clienteId: Long): Int
}

@Dao
interface ConsultaDao {
    @Insert
    fun insertar(consulta: ConsultaImeiEntidad): Long

    @Query("SELECT * FROM consultas_imei WHERE imei = :imei ORDER BY fechaHora DESC LIMIT 1")
    fun ultimaPorImei(imei: String): ConsultaImeiEntidad?
}

/** Una fila de la lista de empeños activos o en venta, ya unida con su artículo y su cliente. */
data class FilaCruda(
    val id: Long,
    val vencimiento: Long,
    val monto: Long,
    val tipo: String,
    val marca: String,
    val modelo: String,
    val imei: String?,
    val nombreCliente: String,
    val cedula: String,
    val estado: String = "ACTIVO",
    val capital: Long = monto,
    val tasa: Int = 20,
    val inicioPeriodo: Long = 0,
    /** Archivo de la foto de portada, si tiene. */
    val portada: String? = null,
    /** Solo motos. */
    val placa: String? = null,
)

@Dao
interface ListaDao {
    @Query(
        """
        SELECT e.id AS id, e.fechaVencimiento AS vencimiento, e.monto AS monto,
               a.tipo AS tipo, a.marca AS marca, a.modelo AS modelo, a.imei AS imei,
               c.nombre AS nombreCliente, c.cedula AS cedula,
               e.estado AS estado, e.capital AS capital, e.tasa AS tasa, e.inicioPeriodo AS inicioPeriodo,
               f.archivo AS portada, a.placa AS placa
        FROM empenos e
        JOIN articulos a ON a.id = e.articuloId
        JOIN clientes c ON c.id = e.clienteId
        LEFT JOIN fotos f ON f.articuloId = a.id AND f.portada = 1
        WHERE e.estado IN ('ACTIVO', 'EN_VENTA')
        ORDER BY e.fechaVencimiento ASC
        """
    )
    fun activos(): List<FilaCruda>
}

/** Cobros de un empeño: el movimiento y el cambio del empeño van juntos o no va ninguno. */
@Dao
interface CobroDao {
    @Insert
    fun insertarMovimiento(movimiento: MovimientoEntidad): Long

    /** Solo para corregir el PRESTAMO de un empeño que todavía no tiene ningún pago. */
    @Update
    fun actualizarMovimiento(movimiento: MovimientoEntidad)

    @Update
    fun actualizarEmpeno(empeno: EmpenoEntidad)

    @Update
    fun actualizarArticulo(articulo: ArticuloEntidad)

    @Query("SELECT * FROM movimientos WHERE empenoId = :empenoId ORDER BY fecha ASC, id ASC")
    fun movimientos(empenoId: Long): List<MovimientoEntidad>

    /** Anota los movimientos y guarda el empeño (y el artículo, si cambia) en una sola transacción. */
    @Transaction
    fun aplicar(empeno: EmpenoEntidad, movimientos: List<MovimientoEntidad>, articulo: ArticuloEntidad? = null) {
        movimientos.forEach { insertarMovimiento(it) }
        actualizarEmpeno(empeno)
        if (articulo != null) actualizarArticulo(articulo)
    }
}

@Dao
interface FotoDao {
    @Insert
    fun insertar(foto: FotoEntidad): Long

    @Query("SELECT * FROM fotos WHERE articuloId = :articuloId ORDER BY portada DESC, fecha, id")
    fun deArticulo(articuloId: Long): List<FotoEntidad>

    @Query("SELECT * FROM fotos WHERE portada = 1")
    fun portadas(): List<FotoEntidad>

    /** Todos los archivos que se usan: fotos e imágenes de referencia de los modelos. */
    @Query("SELECT archivo FROM fotos UNION SELECT imagenReferencia FROM articulos WHERE imagenReferencia IS NOT NULL")
    fun archivos(): List<String>

    @Query("UPDATE fotos SET portada = (id = :fotoId) WHERE articuloId = :articuloId")
    fun ponerPortada(articuloId: Long, fotoId: Long)
}

@Dao
interface PrestamoDao {
    @Insert
    fun insertar(prestamo: PrestamoEntidad): Long

    @Update
    fun actualizar(prestamo: PrestamoEntidad)

    @Insert
    fun insertarMovimiento(movimiento: MovimientoPrestamoEntidad): Long

    @Query("SELECT * FROM prestamos WHERE id = :id")
    fun porId(id: Long): PrestamoEntidad?

    @Query("SELECT * FROM prestamos WHERE lado = :lado AND estado = 'ACTIVO' ORDER BY fechaVencimiento ASC, id ASC")
    fun activos(lado: String): List<PrestamoEntidad>

    /** Fotos y firmas de los préstamos, para que la limpieza de fotos no las borre. */
    @Query("SELECT foto FROM prestamos WHERE foto IS NOT NULL UNION SELECT firma FROM prestamos WHERE firma IS NOT NULL")
    fun archivos(): List<String>

    @Query("SELECT * FROM movimientos_prestamo WHERE prestamoId = :prestamoId ORDER BY fecha ASC, id ASC")
    fun movimientos(prestamoId: Long): List<MovimientoPrestamoEntidad>

    /** Guarda el préstamo con su primer movimiento (la plata que se prestó). */
    @Transaction
    fun crear(prestamo: PrestamoEntidad, inicial: MovimientoPrestamoEntidad): Long {
        val id = insertar(prestamo)
        insertarMovimiento(inicial.copy(prestamoId = id))
        return id
    }

    @Update
    fun actualizarMovimiento(movimiento: MovimientoPrestamoEntidad)

    @Query("UPDATE prestamos SET estado = :nuevo WHERE id = :id AND estado = :antes")
    fun cambiarEstado(id: Long, antes: String, nuevo: String): Int

    /** Corrige la plata de un préstamo que solo tiene su primer movimiento: los dos cambian o ninguno. */
    @Transaction
    fun corregirPlata(prestamo: PrestamoEntidad, inicial: MovimientoPrestamoEntidad) {
        actualizarMovimiento(inicial)
        actualizar(prestamo)
    }

    /** Anota los movimientos y guarda el préstamo en una sola transacción. */
    @Transaction
    fun aplicar(prestamo: PrestamoEntidad, movimientos: List<MovimientoPrestamoEntidad>) {
        movimientos.forEach { insertarMovimiento(it) }
        actualizar(prestamo)
    }
}
