package com.empenos.app.seguridad

/**
 * Reglas de plata que decide el dueño: la tasa mensual de los empeños nuevos y cuántos días
 * esperar después del vencimiento antes de poder pasar un artículo a venta.
 */
class AjustesCobro(private val prefs: Preferencias) {

    val tasa: Int get() = prefs.numero(TASA)?.toInt() ?: TASA_INICIAL
    val diasEspera: Int get() = prefs.numero(DIAS_ESPERA)?.toInt() ?: ESPERA_INICIAL

    /** Guarda los dos valores. Devuelve qué está mal, o null si quedó guardado. */
    fun guardar(tasa: Int, diasEspera: Int): String? {
        if (tasa !in 1..100) return "La tasa va de 1 a 100 %"
        if (diasEspera !in 0..365) return "Los días de espera van de 0 a 365"
        prefs.ponerNumero(TASA, tasa.toLong())
        prefs.ponerNumero(DIAS_ESPERA, diasEspera.toLong())
        return null
    }

    private companion object {
        const val TASA = "tasa_mensual"
        const val DIAS_ESPERA = "dias_espera"
        const val TASA_INICIAL = 20
        const val ESPERA_INICIAL = 30
    }
}
