package com.empenos.app.red

sealed interface EstadoImei {
    data object Limpio : EstadoImei
    data object Robado : EstadoImei
    data object BloqueadoPorMora : EstadoImei

    /** No se pudo consultar (sin conexión, error del servidor o IMEI inválido). Se reintenta luego. */
    data class Pendiente(val motivo: String) : EstadoImei
}
