package com.empenos.app.data.db

import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

/** Un cliente que vuelve con la misma cédula es el mismo registro. La cédula puede quedar vacía. */
@Entity(tableName = "clientes", indices = [Index(value = ["cedula"])])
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
    /** Características del teléfono sacadas de imei.info (ver FichaTecnica.kt); null si no se consultó. */
    val fichaTecnica: String? = null,
    /** Imagen de catálogo del modelo (de imei.info), en la carpeta de fotos. No es foto de este teléfono. */
    val imagenReferencia: String? = null,
    /** Solo motos: placa sin espacios ni guiones (ABC12D). */
    val placa: String? = null,
    /** Solo motos: números grabados, para comparar con la tarjeta de propiedad. */
    val numeroMotor: String? = null,
    val numeroChasis: String? = null,
    /** Solo motos: SIN_PROBLEMAS o CON_ALERTAS según lo que se vio en el RUNT; null si no se consultó. */
    val consultaRunt: String? = null,
)

@Entity(tableName = "empenos")
data class EmpenoEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val articuloId: Long,
    val clienteId: Long,
    val monto: Long,
    val fechaInicio: Long,
    val fechaVencimiento: Long,
    /** ACTIVO, ENTREGADO (pagó y se lo llevó), EN_VENTA, VENDIDO o ANULADO (eliminado). */
    val estado: String,
    /** Interés mensual en %, el que regía cuando se hizo el empeño. Cambiar la tasa no toca los viejos. */
    val tasa: Int = 20,
    /** Lo que aún debe de capital. Baja con los abonos; queda en 0 al pagar y entregar. */
    val capital: Long = monto,
    /** Desde cuándo corre el interés: el inicio, o el último pago de intereses (renovar o abonar). */
    val inicioPeriodo: Long = fechaInicio,
    /** Días del plazo; al renovar o abonar vence de nuevo en este plazo. */
    val plazoDias: Int = 30,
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

/**
 * Cada movimiento de plata de un empeño. Las finanzas salen de aquí. Nunca se edita ni se borra.
 * PRESTAMO sale de la caja; INTERES, ABONO, PAGO_CAPITAL y VENTA entran. El valor siempre es positivo.
 */
@Entity(tableName = "movimientos", indices = [Index(value = ["empenoId"])])
data class MovimientoEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val empenoId: Long,
    val tipo: String,
    val valor: Long,
    val fecha: Long,
    val nota: String? = null,
)

/**
 * Foto de un artículo. El JPEG vive en filesDir/fotos con el nombre [archivo]; aquí solo va la referencia.
 * Una vez guardada no se borra: es la prueba de cómo llegó el artículo. [portada] marca la que sale en la lista.
 */
@Entity(tableName = "fotos", indices = [Index(value = ["articuloId"])])
data class FotoEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val articuloId: Long,
    val archivo: String,
    val fecha: Long,
    val portada: Boolean = false,
)

/**
 * Un préstamo de dinero, sin artículo. [lado] es ME_DEBEN (yo presté) o YO_DEBO (me prestaron).
 * Lo que se debe hoy sale de sus movimientos. [foto] y [firma] son nombres de archivo en la carpeta de fotos.
 */
@Entity(tableName = "prestamos")
data class PrestamoEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val lado: String,
    val nombre: String,
    val celular: String = "",
    val monto: Long,
    val tasa: Int,
    val plazoDias: Int = 30,
    val fechaInicio: Long,
    val fechaVencimiento: Long,
    /** ACTIVO, PAGADO o ANULADO. */
    val estado: String = "ACTIVO",
    val nota: String? = null,
    val foto: String? = null,
    val firma: String? = null,
)

/** Cada movimiento de plata de un préstamo: PRESTAMO, PRESTAMO_MAS, INTERES, ABONO o PAGO_CAPITAL. No se borra. */
@Entity(tableName = "movimientos_prestamo", indices = [Index(value = ["prestamoId"])])
data class MovimientoPrestamoEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val prestamoId: Long,
    val tipo: String,
    val valor: Long,
    val fecha: Long,
)
