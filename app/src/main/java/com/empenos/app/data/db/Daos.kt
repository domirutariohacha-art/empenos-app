package com.empenos.app.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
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

/** Una fila de la lista de empeños activos, ya unida con su artículo y su cliente. */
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
)

@Dao
interface ListaDao {
    @Query(
        """
        SELECT e.id AS id, e.fechaVencimiento AS vencimiento, e.monto AS monto,
               a.tipo AS tipo, a.marca AS marca, a.modelo AS modelo, a.imei AS imei,
               c.nombre AS nombreCliente, c.cedula AS cedula
        FROM empenos e
        JOIN articulos a ON a.id = e.articuloId
        JOIN clientes c ON c.id = e.clienteId
        WHERE e.estado = 'ACTIVO'
        ORDER BY e.fechaVencimiento ASC
        """
    )
    fun activos(): List<FilaCruda>
}
