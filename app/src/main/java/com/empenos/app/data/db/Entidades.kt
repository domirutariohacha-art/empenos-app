package com.empenos.app.data.db

import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

/** La cédula es única: un cliente que vuelve es el mismo registro. */
@Entity(tableName = "clientes", indices = [Index(value = ["cedula"], unique = true)])
data class ClienteEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    val cedula: String,
    val telefono: String,
)

/** Un artículo empeñado: celular, moto o bicicleta. */
@Entity(tableName = "articulos")
data class ArticuloEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tipo: String,
    val marca: String,
    val modelo: String,
    val imei: String?,
    val metodoImei: String,
    val valorAvaluo: Long,
    val tipoBloqueo: String,
    val patronCifrado: ByteArray?,
    val patronIv: ByteArray?,
    val creadoEn: Long,
)

@Entity(tableName = "empenos")
data class EmpenoEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val articuloId: Long,
    val clienteId: Long,
    val monto: Long,
    val fechaInicio: Long,
    val fechaVencimiento: Long,
    val estado: String,
)

/** Registro de cada consulta de IMEI con su resultado, para tener evidencia. */
@Entity(tableName = "consultas_imei")
data class ConsultaImeiEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val imei: String,
    val estado: String,
    val fechaHora: Long,
    val consultadoPor: String,
    val metodoImei: String,
)

@Entity(tableName = "tiquetes")
data class TiqueteEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val empenoId: Long,
    val numeroConsecutivo: Long,
    val creadoEn: Long,
)

/** Cada vez que alguien mira la clave de un teléfono empeñado queda anotado aquí. */
@Entity(tableName = "vistas_clave")
data class VistaClaveEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val articuloId: Long,
    val fechaHora: Long,
)
