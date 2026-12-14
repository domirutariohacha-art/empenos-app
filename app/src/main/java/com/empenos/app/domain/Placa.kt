package com.empenos.app.domain

/** Placa escrita a mano: sin espacios ni guiones y en mayúsculas ("abc-12 d" → "ABC12D"). */
fun normalizarPlaca(texto: String): String = texto.uppercase().filter(Char::isLetterOrDigit)

// Moto nueva ABC12D, moto vieja ABC12 y motocarro 123ABC.
private val PLACA_MOTO = Regex("^([A-Z]{3}[0-9]{2}[A-Z]?|[0-9]{3}[A-Z]{3})$")

/** null si la placa sirve; si no, el motivo para mostrarlo. */
fun problemaPlacaMoto(placa: String): String? {
    val limpia = normalizarPlaca(placa)
    return when {
        limpia.isEmpty() -> "Falta la placa de la moto"
        !PLACA_MOTO.matches(limpia) -> "La placa de moto es como ABC12D"
        else -> null
    }
}

/** Número de motor o de chasis: mayúsculas y sin espacios; vacío queda null. */
fun normalizarSerie(texto: String): String? = texto.uppercase().filter(Char::isLetterOrDigit).ifEmpty { null }

/** Lo que la persona vio en el RUNT al consultar la placa. */
enum class ConsultaRunt { SIN_PROBLEMAS, CON_ALERTAS }
