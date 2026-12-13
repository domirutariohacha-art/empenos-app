package com.empenos.app.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query

@Dao
interface ClienteDao {
    @Insert
    fun insertar(cliente: ClienteEntidad): Long
}

@Dao
interface ArticuloDao {
    @Insert
    fun insertar(articulo: ArticuloEntidad): Long

    @Query("SELECT * FROM articulos WHERE imei = :imei LIMIT 1")
    fun buscarPorImei(imei: String): ArticuloEntidad?
}

@Dao
interface EmpenoDao {
    @Insert
    fun insertar(empeno: EmpenoEntidad): Long

    @Query("SELECT * FROM empenos WHERE id = :id")
    fun porId(id: Long): EmpenoEntidad?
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
