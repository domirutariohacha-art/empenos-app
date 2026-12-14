package com.empenos.app.domain

/**
 * La clave con la que el cliente desbloquea su teléfono. Se guarda cifrada y solo se muestra
 * con la huella o la contraseña de la app. Nunca sale en el tiquete.
 */
sealed interface ClaveTelefono {
    /** Nombre que se guarda en la base de datos (columna tipoBloqueo). */
    val tipo: String

    /** La clave como texto, que es lo que se cifra. */
    val texto: String

    /** Qué tiene de malo, o null si se puede guardar. */
    fun problema(): String?

    /** Puntos de la cuadrícula de 3x3, numerados de 0 a 8 por filas, en el orden en que se unen. */
    data class Patron(val puntos: List<Int>) : ClaveTelefono {
        override val tipo = "PATRON"
        override val texto get() = puntos.joinToString("")

        override fun problema(): String? = when {
            puntos.any { it !in 0..8 } -> "Ese punto no está en la cuadrícula"
            puntos.toSet().size != puntos.size -> "Un punto no puede repetirse"
            puntos.size < 4 -> "Une al menos 4 puntos"
            else -> null
        }
    }

    data class Pin(val digitos: String) : ClaveTelefono {
        override val tipo = "PIN"
        override val texto get() = digitos

        override fun problema(): String? = when {
            !digitos.all(Char::isDigit) -> "El PIN solo lleva números"
            digitos.length < 4 -> "El PIN debe tener al menos 4 números"
            digitos.length > 16 -> "El PIN no puede pasar de 16 números"
            else -> null
        }
    }

    data class Contrasena(override val texto: String) : ClaveTelefono {
        override val tipo = "CONTRASENA"

        override fun problema(): String? = when {
            texto.isEmpty() -> "Escribe la contraseña"
            texto.length > 64 -> "La contraseña no puede pasar de 64 letras"
            else -> null
        }
    }
}

/** La clave junto con si se probó desbloqueando el teléfono. Así se guarda, cifrada. */
data class ClaveGuardada(val clave: ClaveTelefono, val probada: Boolean) {

    /** "1|clave" si se probó, "0|clave" si no. El texto de la clave puede llevar "|". */
    fun aTexto(): String = (if (probada) "1|" else "0|") + clave.texto

    companion object {
        const val SIN_BLOQUEO = "NINGUNO"

        /** Lee lo descifrado según el tipo guardado. Null si no hay clave o el texto no es válido. */
        fun leer(tipo: String, texto: String): ClaveGuardada? {
            if (texto.length < 2 || texto[1] != '|') return null
            val probada = texto[0] == '1'
            val crudo = texto.substring(2)
            val clave = when (tipo) {
                "PATRON" -> ClaveTelefono.Patron(crudo.map { it.digitToIntOrNull() ?: return null })
                "PIN" -> ClaveTelefono.Pin(crudo)
                "CONTRASENA" -> ClaveTelefono.Contrasena(crudo)
                else -> return null
            }
            return ClaveGuardada(clave, probada)
        }
    }
}
