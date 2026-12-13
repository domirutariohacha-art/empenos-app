package com.empenos.app.domain

sealed interface ResultadoImei {
    data class Valido(val imei: String) : ResultadoImei
    data class Invalido(val motivo: String) : ResultadoImei
}

object Imei {

    private const val LONGITUD = 15

    /**
     * Valida un IMEI escrito a mano o escaneado.
     * Quita espacios y guiones, exige 15 dígitos y verifica el dígito de control (Luhn).
     */
    fun validar(texto: String): ResultadoImei {
        val limpio = texto.replace(" ", "").replace("-", "")
        if (!limpio.all { it.isDigit() }) {
            return ResultadoImei.Invalido("El IMEI solo puede tener números")
        }
        if (limpio.length != LONGITUD) {
            return ResultadoImei.Invalido("El IMEI debe tener $LONGITUD dígitos")
        }
        if (!esLuhnValido(limpio)) {
            return ResultadoImei.Invalido("El IMEI no es válido, revisa los números")
        }
        return ResultadoImei.Valido(limpio)
    }

    /** Algoritmo de Luhn sobre los 15 dígitos del IMEI. */
    fun esLuhnValido(imei: String): Boolean {
        var suma = 0
        imei.reversed().forEachIndexed { indice, caracter ->
            var digito = caracter - '0'
            if (indice % 2 == 1) {
                digito *= 2
                if (digito > 9) digito -= 9
            }
            suma += digito
        }
        return suma % 10 == 0
    }
}
